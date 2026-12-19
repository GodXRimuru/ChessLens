package com.chesslens.core;

import java.io.IOException;
import java.util.*;

/** Chess.com-style move rating on top of Stockfish. Thresholds are expected-points lost (win chance, 0-100%). */
public final class Rater {
    private Rater() {}
    public static int DEPTH = 16;

    public static double wp(double cp) { return 50 + 50 * (2 / (1 + Math.exp(-0.00368208 * cp)) - 1); }

    public static String decide(boolean isBest, double loss, double wpPlayed, int cpBefore, boolean onlyMove, boolean sacrifice,
                                Double oppPrevLoss, boolean tricky, boolean alreadyWinning) {
        if (sacrifice && loss <= 2 && wpPlayed >= 45 && !alreadyWinning) return "Brilliant";
        if (isBest && onlyMove && wp(cpBefore) < 90) return "Great";
        if (isBest || loss < 0.3) return "Best";
        if (loss <= 2) return "Excellent";
        if (loss <= 5) return tricky ? "Tricky" : "Good";
        if (loss <= 10) return tricky ? "Tricky" : "Inaccuracy";
        if (oppPrevLoss != null && oppPrevLoss >= 10 && wpPlayed >= 40) return "Miss";
        if (loss <= 20) return "Mistake";
        return "Blunder";
    }

    public static Rating rate(Engine e, String prevFen, String move, Double oppPrevLoss, Book book) throws IOException {
        char mover = Fen.side(prevFen);
        Engine.Pos after = e.after(prevFen, move);
        if (book != null && book.contains(after.fen)) return new Rating("Book", move, 0, 0, 0, false);
        List<Engine.Line> info = e.analyse(prevFen, DEPTH, 3);
        if (info.isEmpty() || info.get(0).pv.isEmpty()) return null;
        Engine.Line b0 = info.get(0);
        String best = b0.pv.get(0);
        int cpBest = b0.score(), cpBefore = cpBest; boolean mateBefore = b0.mate != 0;
        Integer cpSecond = info.size() > 1 ? info.get(1).score() : null;
        Set<String> top3 = new HashSet<>(); for (Engine.Line l : info) if (!l.pv.isEmpty()) top3.add(l.pv.get(0));
        int cpPlayed; List<String> pvAfter;
        if (move.equals(best)) { cpPlayed = cpBest; pvAfter = b0.pv.subList(1, b0.pv.size()); }
        else {
            List<Engine.Line> ia = e.analyse(after.fen, DEPTH, 1);
            if (ia.isEmpty() || ia.get(0).pv.isEmpty()) { cpPlayed = after.inCheck ? 10000 : 0; pvAfter = new ArrayList<>(); }
            else { cpPlayed = -ia.get(0).score(); pvAfter = ia.get(0).pv; }
            Engine.Pos ab = e.after(prevFen, best);
            List<Engine.Line> ib = e.analyse(ab.fen, DEPTH, 1);
            cpBest = (ib.isEmpty() || ib.get(0).pv.isEmpty()) ? (ab.inCheck ? 10000 : 0) : -ib.get(0).score();
        }
        double loss = Math.max(0, wp(cpBest) - wp(cpPlayed));
        if (loss < 0.3 && !move.equals(best)) best = move;
        boolean isBest = move.equals(best);

        // sacrifice: a piece (not pawn/king) is given up and material really drops along the engine's best-defence line
        boolean sac = false;
        char pc = Fen.pieceAt(prevFen, Fen.sq(move.substring(0, 2)));
        if (Character.toLowerCase(pc) != 'p' && Character.toLowerCase(pc) != 'k' && !pvAfter.isEmpty()) {
            char taken = Fen.pieceAt(after.fen, Fen.sq(pvAfter.get(0).substring(2, 4)));
            if (taken != 0 && Fen.value(taken) >= 2) {
                Engine.Pos p4 = e.after(after.fen, new ArrayList<>(pvAfter.subList(0, Math.min(4, pvAfter.size()))));
                sac = Fen.material(p4.fen, mover) - Fen.material(prevFen, mover) <= -2;
            }
        }
        boolean onlyMove = isBest && cpSecond != null && (wp(cpBest) - wp(cpSecond)) >= 15;
        boolean alreadyWinning = cpBefore >= 500 && !mateBefore;

        // Tricky (approximation): Good/Inaccuracy-sized move, not in the engine's top 3, not a plain recapture,
        // that either gives up a piece or sets up a big threat (what White/Black would win if the opponent "passed")
        boolean tricky = false;
        if (loss > 2 && loss <= 10 && !top3.contains(move)) {
            char cap = Fen.pieceAt(prevFen, Fen.sq(move.substring(2, 4)));
            boolean simpleRecapture = cap != 0 && Fen.value(cap) >= Fen.value(pc);
            if (!simpleRecapture) {
                if (sac) tricky = true;
                else if (!after.inCheck) {
                    List<Engine.Line> th = e.analyse(Fen.flipSide(after.fen), DEPTH - 2, 1);
                    if (!th.isEmpty() && !th.get(0).pv.isEmpty()) {
                        Engine.Line t = th.get(0);
                        if ((t.mate > 0) || t.score() - cpPlayed >= 500) tricky = true;
                    }
                }
            }
        }
        String label = decide(isBest, loss, wp(cpPlayed), cpBefore, onlyMove, sac, oppPrevLoss, tricky, alreadyWinning);
        return new Rating(label, best, loss, cpPlayed, cpBest, sac);
    }
}

package com.chesslens.core;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Post-game review of a completed move list. Every position is searched once; move quality comes from
 * comparing the engine's best line with the move actually played. Not used by the live scanner.
 */
public final class Review {
    private Review() {}

    public interface Progress { void at(int done, int total); }

    /** One engine line for a position. cp is from White's point of view (mates are +-(10000 - n)). */
    public static final class PvLine {
        public final String uci, san; public final int cp;
        public PvLine(String uci, int cp, String san) { this.uci = uci; this.cp = cp; this.san = san; }
    }

    public static final class MoveReview {
        public boolean white, forced;
        public String uci, san, fenAfter, bestUci = "", bestSan = "", label, explanation;
        public int before, after, cpl; public double loss;
        /** Engine lines for the position after this move (the next player's options). */
        public List<PvLine> lines = new ArrayList<>();
    }

    public static final class Report {
        public List<PvLine> startLines = new ArrayList<>(); public int startCp;
        public final List<MoveReview> moves = new ArrayList<>();
    }

    private static final class Node { int cp; List<PvLine> lines = new ArrayList<>(); }

    private static final Map<String, Node> CACHE = new LinkedHashMap<String, Node>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Node> e) { return size() > 600; }
    };

    public static Report run(Engine engine, Book book, String startFen, List<String> uci, int depth, int moveTimeMs,
                             int multipv, AtomicBoolean cancel, Progress progress) throws IOException {
        // Validate the whole game before spending engine time.
        Chess check = new Chess(startFen);
        for (int i = 0; i < uci.size(); i++)
            if (!check.play(uci.get(i))) throw new IllegalArgumentException("Move " + (i + 1) + " is not legal from the saved start position");

        int n = uci.size();
        Chess[] positions = new Chess[n + 1];
        positions[0] = new Chess(startFen);
        for (int i = 0; i < n; i++) { positions[i + 1] = positions[i].copy(); positions[i + 1].play(uci.get(i)); }

        // Search from the end of the game backwards: the engine's hash then carries what was found later
        // (a mate, a lost piece) into the earlier positions.
        Node[] nodes = new Node[n + 1];
        for (int i = n; i >= 0; i--) {
            nodes[i] = node(engine, positions[i], startFen, uci.subList(0, i), depth, moveTimeMs, multipv, cancel);
            if (progress != null) progress.at(n + 1 - i, n + 1);
        }

        Report report = new Report();
        report.startLines = nodes[0].lines; report.startCp = nodes[0].cp;
        for (int i = 0; i < n; i++) {
            String move = uci.get(i);
            Chess before = positions[i], after = positions[i + 1];
            MoveReview m = new MoveReview();
            m.uci = move; m.white = before.whiteToMove(); m.san = before.san(move);
            m.forced = before.legalMoves().size() == 1;
            m.fenAfter = after.fen();
            judge(m, before, after, nodes[i], nodes[i + 1], book);
            m.lines = nodes[i + 1].lines;
            report.moves.add(m);
        }
        return report;
    }

    private static Node node(Engine engine, Chess chess, String startFen, List<String> played, int depth, int moveTimeMs,
                             int multipv, AtomicBoolean cancel) throws IOException {
        if (cancel != null && cancel.get()) throw new CancellationException();
        Node n = new Node();
        List<String> legal = chess.legalMoves();
        if (legal.isEmpty()) { n.cp = chess.inCheck() ? (chess.whiteToMove() ? -10000 : 10000) : 0; return n; }
        if (chess.insufficientMaterial()) return n;   // dead draw
        int pvs = Math.max(2, Math.min(multipv, 3));
        String key = startFen + "|" + String.join(" ", played) + "|" + depth + "|" + moveTimeMs + "|" + pvs;
        synchronized (CACHE) { Node hit = CACHE.get(key); if (hit != null) return hit; }
        String go = "depth " + depth + (moveTimeMs > 0 ? " movetime " + moveTimeMs : "");
        Engine.Search s = engine.search(startFen, played, pvs, go);
        if (cancel != null && cancel.get()) throw new CancellationException();   // a stopped search is partial: never cache it
        for (Engine.Line l : s.lines) {
            if (l.pv.isEmpty() || !legal.contains(l.pv.get(0))) continue;
            n.lines.add(new PvLine(l.pv.get(0), chess.whiteToMove() ? l.score() : -l.score(), sanLine(chess, l.pv, 8)));
        }
        if (n.lines.isEmpty()) throw new IOException("Engine returned no evaluation");
        n.cp = n.lines.get(0).cp;
        synchronized (CACHE) { CACHE.put(key, n); }
        return n;
    }

    /** SAN for as much of a principal variation as is legal. */
    public static String sanLine(Chess from, List<String> pv, int max) {
        Chess c = from.copy(); StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pv.size() && i < max; i++) {
            if (!c.isLegal(pv.get(i))) break;
            String san = c.san(pv.get(i)); c.play(pv.get(i));
            if (c.inCheck() && c.legalMoves().isEmpty()) san = san.replace("+", "") + "#";
            if (sb.length() > 0) sb.append(' ');
            sb.append(san);
        }
        return sb.toString();
    }

    private static int clampCp(int cp) { return Math.max(-1000, Math.min(1000, cp)); }

    private static void judge(MoveReview m, Chess before, Chess after, Node here, Node next, Book book) {
        int sign = m.white ? 1 : -1;
        m.before = here.cp; m.after = next.cp;
        PvLine best = here.lines.isEmpty() ? null : here.lines.get(0);
        int bestCp = best == null ? here.cp : best.cp;
        // Score the played move from the same search as the best move when possible (less search noise).
        int playedCp = next.cp;
        for (PvLine l : here.lines) if (l.uci.equals(m.uci)) playedCp = l.cp;
        boolean mates = after.inCheck() && after.legalMoves().isEmpty();
        boolean isBest = mates || (best != null && best.uci.equals(m.uci));
        if (isBest) playedCp = bestCp;
        double wpBest = Rater.wp(sign * bestCp), wpPlayed = Rater.wp(sign * playedCp);
        m.loss = isBest ? 0 : Math.max(0, wpBest - wpPlayed);
        m.cpl = isBest ? 0 : Math.max(0, sign * (clampCp(bestCp) - clampCp(playedCp)));
        if (best != null) { m.bestUci = best.uci; m.bestSan = before.san(best.uci); }
        if (mates) { m.bestUci = m.uci; m.bestSan = m.san = m.san.replace("+", "") + "#"; }

        boolean sacrifice = !mates && sacrifice(m.uci, before, after, next);
        boolean recapture = before.pieceAt(Fen.sq(m.uci.substring(2, 4))) != 0;
        boolean onlyMove = isBest && !m.forced && !recapture && here.lines.size() > 1
                && wpBest - Rater.wp(sign * here.lines.get(1).cp) >= 10;
        if (!mates && book != null && book.contains(after.fen()) && m.loss <= 10) { m.label = "Book"; m.loss = 0; m.cpl = 0; }
        else if (mates || m.forced) m.label = "Best";
        else m.label = Rater.decide(isBest, m.loss, wpPlayed, sign * bestCp, onlyMove, sacrifice, null, false, sign * bestCp >= 500);
        m.explanation = explain(m, before, after, next, sign * bestCp, sign * playedCp);
    }

    /** A piece (not pawn/king) is offered and the engine's reply line leaves the mover at least 2 points down. */
    private static boolean sacrifice(String move, Chess before, Chess after, Node next) {
        char pc = Character.toLowerCase(before.pieceAt(Fen.sq(move.substring(0, 2))));
        if (pc == 'p' || pc == 'k' || next.lines.isEmpty()) return false;
        String reply = next.lines.get(0).uci;
        char taken = after.pieceAt(Fen.sq(reply.substring(2, 4)));
        if (taken == 0 || Fen.value(taken) < 2) return false;
        char side = before.whiteToMove() ? 'w' : 'b';
        return materialAfter(after, next.lines.get(0).san, side) - Fen.material(before.fen(), side) <= -2;
    }

    /** Material for `side` after following a SAN line about four plies, then finishing any capture sequence. */
    private static int materialAfter(Chess from, String sanLine, char side) {
        Chess c = from.copy(); int ply = 0;
        for (String san : sanLine.split(" ")) {
            String uci = null;
            for (String m : c.legalMoves()) if (strip(c.san(m)).equals(strip(san))) { uci = m; break; }
            if (uci == null || (ply >= 4 && !san.contains("x"))) break;
            c.play(uci); ply++;
        }
        return Fen.material(c.fen(), side);
    }
    private static String strip(String san) { return san.replace("+", "").replace("#", ""); }

    private static String pawns(int cp) {
        if (Math.abs(cp) >= 9000) return cp > 0 ? "a forced mate" : "getting mated";
        return String.format(Locale.US, "%+.2f", cp / 100.0);
    }

    /** Plain statements drawn only from the board and the engine lines. cp values are from the mover's side. */
    private static String explain(MoveReview m, Chess before, Chess after, Node next, int bestCp, int playedCp) {
        if (m.san.endsWith("#")) return "Checkmate.";
        String reply = next.lines.isEmpty() ? "" : next.lines.get(0).san;
        if (m.forced) return "The only legal move.";
        switch (m.label) {
            case "Book": return "A known opening position.";
            case "Brilliant": return "Offers material, and the engine still rates the result " + pawns(playedCp) + " for the mover.";
            case "Great": return "The one move that clearly holds up: the engine's second choice is much weaker.";
            case "Best": return "Matches the engine's first choice.";
            default:
        }
        StringBuilder s = new StringBuilder();
        if (playedCp <= -9000 && bestCp > -9000) s.append("Allows a forced mate in ").append(10000 + playedCp).append(". ");
        else if (bestCp >= 9000 && playedCp < 9000) s.append("Misses a forced mate in ").append(10000 - bestCp).append(". ");
        else if (!reply.isEmpty() && m.loss > 5) {
            char side = m.white ? 'w' : 'b';
            int lost = Fen.material(before.fen(), side) - materialAfter(after, reply, side);
            if (lost > 0) s.append("The reply line ").append(firstMoves(reply, 4)).append(" leaves the mover ").append(lost).append(lost == 1 ? " point" : " points").append(" of material down. ");
        }
        if (m.loss <= 2) s.append("Nearly as good as ").append(m.bestSan).append(".");
        else s.append(m.bestSan).append(" kept ").append(pawns(bestCp)).append("; this move leaves ").append(pawns(playedCp)).append(".");
        return s.toString();
    }

    public static String firstMoves(String line, int n) {
        String[] t = line.split(" ");
        return String.join(" ", Arrays.copyOf(t, Math.min(n, t.length)));
    }

    /** What the recommended move does, from the board and its line. */
    public static String describe(String fen, PvLine line) {
        Chess c = new Chess(fen);
        if (!c.isLegal(line.uci)) return "";
        boolean white = c.whiteToMove(); int from = Fen.sq(line.uci.substring(0, 2)), to = Fen.sq(line.uci.substring(2, 4));
        char piece = Character.toLowerCase(c.pieceAt(from)), target = c.pieceAt(to);
        List<String> facts = new ArrayList<>();
        if (piece == 'k' && Math.abs(to - from) == 2) facts.add("castles");
        if (target != 0) facts.add("captures the " + pieceName(target));
        else if (piece == 'p' && from % 8 != to % 8) facts.add("captures en passant");
        if (line.uci.length() > 4) facts.add("promotes");
        Chess a = c.copy(); a.play(line.uci);
        if (a.inCheck()) facts.add(a.legalMoves().isEmpty() ? "gives checkmate" : "gives check");
        char side = white ? 'w' : 'b';
        int gain = materialAfter(c, line.san, side) - Fen.material(fen, side);
        if (gain > 0) facts.add("its line wins " + gain + (gain == 1 ? " point" : " points") + " of material");
        if (facts.isEmpty()) return "The engine's preferred continuation.";
        String s = String.join(", ", facts);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1) + ".";
    }
    private static String pieceName(char p) {
        switch (Character.toLowerCase(p)) { case 'p': return "pawn"; case 'n': return "knight"; case 'b': return "bishop"; case 'r': return "rook"; case 'q': return "queen"; default: return "king"; }
    }
}

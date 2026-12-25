package com.chesslens.core;

import java.io.IOException;
import java.util.List;

/** Follows a game scan by scan: validates each new position against the previous one and rates the move that was played. */
public final class GameTracker {
    public static final class Result {
        public Rating rating; public String moveUci; public int playedTo, bestFrom, bestTo;
        public boolean white; public String san, bestSan, fenBefore, fenAfter; public int evalCp;   // evalCp: white's point of view
    }
    private final Engine eng; private final Book book;
    private String knownFen; private Double lastLoss;

    public synchronized String fen() { return knownFen; }

    public GameTracker(Engine eng, Book book) { this.eng = eng; this.book = book; }

    /** Resolves a board image against legal one-ply transitions, tolerating missing last-move highlights. */
    public static String resolveMove(String fen, BoardReader.Scan scan) {
        if (fen == null || scan == null || scan.placement == null) return null;
        Chess position;
        try { position = new Chess(fen); } catch (RuntimeException e) { return null; }

        if (scan.fromSq >= 0 && scan.toSq >= 0) {
            String move = Fen.sqName(scan.fromSq) + Fen.sqName(scan.toSq);
            char piece = position.pieceAt(scan.fromSq);
            if (Character.toLowerCase(piece) == 'p' && (scan.toSq / 8 == 0 || scan.toSq / 8 == 7)
                    && scan.b64[scan.toSq] != 0)
                move += Character.toLowerCase(scan.b64[scan.toSq]);
            if (position.isLegal(move)) {
                Chess after = position.copy();
                if (after.play(move) && Fen.placement(after.fen()).equals(scan.placement)) return move;
            }
        }

        String match = null;
        for (String move : position.legalMoves()) {
            Chess after = position.copy();
            if (!after.play(move) || !Fen.placement(after.fen()).equals(scan.placement)) continue;
            if (match != null) return null;
            match = move;
        }
        return match;
    }

    private static boolean plausible(char[] board) {
        int whiteKings = 0, blackKings = 0, whitePawns = 0, blackPawns = 0;
        for (int sq = 0; sq < board.length; sq++) {
            char p = board[sq];
            if (p == 'K') whiteKings++;
            else if (p == 'k') blackKings++;
            else if (p == 'P') {
                if (sq / 8 == 0 || sq / 8 == 7 || ++whitePawns > 8) return false;
            } else if (p == 'p') {
                if (sq / 8 == 0 || sq / 8 == 7 || ++blackPawns > 8) return false;
            }
        }
        return whiteKings == 1 && blackKings == 1;
    }

    /** Returns null when nothing changed or the move couldn't be linked to the previous position. */
    public synchronized Result onScan(BoardReader.Scan s) throws IOException {
        if (s == null || s.confidence < 0.38) return null;
        if (knownFen != null && s.placement.equals(Fen.placement(knownFen))) {
            char moved = s.toSq >= 0 ? s.b64[s.toSq] : 0;
            char nextSide = moved == 0 ? Fen.side(knownFen) : (Character.isUpperCase(moved) ? 'b' : 'w');
            if (nextSide == Fen.side(knownFen)) return null;
        }
        Result res = null;
        if (knownFen != null) {
            String mv = resolveMove(knownFen, s);
            if (mv != null) {
                Chess before = new Chess(knownFen);
                List<String> legal = before.legalMoves();
                Engine.Pos a = eng.after(knownFen, mv);
                if (Fen.placement(a.fen).equals(s.placement)) {
                    Rating r = Rater.rate(eng, knownFen, mv, lastLoss, book);
                    String prev = knownFen; knownFen = a.fen;
                    if (r != null) {
                        lastLoss = r.loss;
                        res = new Result(); res.rating = r; res.moveUci = mv; res.playedTo = Fen.sq(mv.substring(2, 4));
                        res.bestFrom = Fen.sq(r.best.substring(0, 2)); res.bestTo = Fen.sq(r.best.substring(2, 4));
                        res.white = Fen.side(prev) == 'w'; res.fenBefore = prev; res.fenAfter = a.fen; res.evalCp = res.white ? r.cpPlayed : -r.cpPlayed;
                        res.san = San.of(prev, mv, legal, a.inCheck); res.bestSan = San.of(prev, r.best, legal, false);
                    }
                    return res;
                }
            }
        }
        if (plausible(s.b64)) {
            knownFen = Fen.guess(s.b64, s.fromSq, s.toSq);   // first scan or a jump: use only a structurally valid position
            lastLoss = null;
        }
        return null;
    }
}

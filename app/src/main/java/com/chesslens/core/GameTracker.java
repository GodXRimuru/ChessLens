package com.chesslens.core;

import java.io.IOException;
import java.util.List;

/** Follows a game scan by scan: validates each new position against the previous one and rates the move that was played. */
public final class GameTracker {
    public static final class Result {
        public Rating rating; public String moveUci; public int playedTo, bestFrom, bestTo;
        public boolean white; public String san, bestSan, fenAfter; public int evalCp;   // evalCp: white's point of view
    }
    private final Engine eng; private final Book book;
    private String knownFen, lastPlacement; private Double lastLoss;

    public synchronized String fen() { return knownFen; }

    public GameTracker(Engine eng, Book book) { this.eng = eng; this.book = book; }

    /** Returns null when nothing changed or the move couldn't be linked to the previous position. */
    public synchronized Result onScan(BoardReader.Scan s) throws IOException {
        if (s == null || s.confidence < 0.38) return null;
        if (s.placement.equals(lastPlacement)) return null;
        lastPlacement = s.placement;
        Result res = null;
        if (knownFen != null && s.fromSq >= 0 && s.toSq >= 0) {
            String mv = Fen.sqName(s.fromSq) + Fen.sqName(s.toSq);
            char pc = Fen.pieceAt(knownFen, s.fromSq);
            if (Character.toLowerCase(pc) == 'p' && (s.toSq / 8 == 0 || s.toSq / 8 == 7) && s.b64[s.toSq] != 0)
                mv += Character.toLowerCase(s.b64[s.toSq]);
            List<String> legal = eng.legalMoves(knownFen);
            if (legal.contains(mv)) {
                Engine.Pos a = eng.after(knownFen, mv);
                if (Fen.placement(a.fen).equals(s.placement)) {
                    Rating r = Rater.rate(eng, knownFen, mv, lastLoss, book);
                    String prev = knownFen; knownFen = a.fen;
                    if (r != null) {
                        lastLoss = r.loss;
                        res = new Result(); res.rating = r; res.moveUci = mv; res.playedTo = s.toSq;
                        res.bestFrom = Fen.sq(r.best.substring(0, 2)); res.bestTo = Fen.sq(r.best.substring(2, 4));
                        res.white = Fen.side(prev) == 'w'; res.fenAfter = a.fen; res.evalCp = res.white ? r.cpPlayed : -r.cpPlayed;
                        res.san = San.of(prev, mv, legal, a.inCheck); res.bestSan = San.of(prev, r.best, legal, false);
                    }
                    return res;
                }
            }
        }
        knownFen = Fen.guess(s.b64, s.fromSq, s.toSq);   // lost the thread (first scan or a jump): resync
        lastLoss = null;
        return null;
    }
}

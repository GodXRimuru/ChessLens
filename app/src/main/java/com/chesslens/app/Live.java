package com.chesslens.app;

import com.chesslens.core.Fen;

/** Live state published by ScanService and read by the UI (no Android/Context references, so no leaks). */
final class Live {
    private Live() {}
    static final class Suggestion {
        final String fen, uci, san;
        final int evalCp;
        final boolean whiteToMove;
        Suggestion(String fen, String uci, String san, int evalCp) {
            this.fen = fen; this.uci = uci; this.san = san; this.evalCp = evalCp;
            this.whiteToMove = Fen.side(fen) == 'w';
        }
    }
    static volatile boolean running, paused, arrowsHidden;
    static volatile String status = "Idle";
    static volatile String opening = "";
    static volatile Game current;                // game being tracked right now (also persisted in GameStore)
    static volatile Suggestion suggestion;        // best move for the currently recognized position
    static volatile boolean engineMissing;
}

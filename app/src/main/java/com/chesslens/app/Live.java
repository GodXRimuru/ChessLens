package com.chesslens.app;

/** Live state published by ScanService and read by the UI (no Android/Context references, so no leaks). */
final class Live {
    private Live() {}
    static volatile boolean running, paused, arrowsHidden;
    static volatile String status = "Idle";
    static volatile Game current;                // game being tracked right now (also persisted in GameStore)
    static volatile boolean engineMissing;
}

package com.chesslens.core;

public final class Rating {
    public final String label, best;      // best = engine's top move (uci); equals the played move when it was as good
    public final double loss;             // win-chance lost vs the best move, in percentage points
    public final int cpPlayed, cpBest;    // from the mover's point of view
    public final boolean sacrifice;
    public Rating(String label, String best, double loss, int cpPlayed, int cpBest, boolean sacrifice) {
        this.label = label; this.best = best; this.loss = loss; this.cpPlayed = cpPlayed; this.cpBest = cpBest; this.sacrifice = sacrifice;
    }
}

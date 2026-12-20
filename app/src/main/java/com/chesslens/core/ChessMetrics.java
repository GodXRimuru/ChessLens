package com.chesslens.core;

import java.util.List;

/** Transparent evaluation-based accuracy calculations; not an attempt to reproduce a proprietary rating formula. */
public final class ChessMetrics {
    public static final class Report {
        public final double whiteAccuracy, blackAccuracy, overallAccuracy;
        public final double openingAccuracy, middlegameAccuracy, endgameAccuracy;
        public final int whiteMoves, blackMoves;

        Report(double white, double black, double overall, double opening, double middle, double end,
                int whiteMoves, int blackMoves) {
            whiteAccuracy = white; blackAccuracy = black;
            overallAccuracy = overall;
            openingAccuracy = opening; middlegameAccuracy = middle; endgameAccuracy = end;
            this.whiteMoves = whiteMoves; this.blackMoves = blackMoves;
        }
    }

    private static final class Group {
        double sum;
        int count;
        void add(double value) { sum += value; count++; }
        double average() { return count == 0 ? -1 : sum / count; }
    }

    private ChessMetrics() {}

    /** Expected score, in percent, using a standard logistic mapping of centipawns. */
    public static double expectedScore(int whiteCentipawns) {
        double cp = Math.max(-10000, Math.min(10000, whiteCentipawns));
        return 100.0 / (1.0 + Math.exp(-0.00368208 * cp));
    }

    /** Win-probability points lost by the mover between consecutive White-perspective evaluations. */
    public static double loss(int beforeWhiteCp, int afterWhiteCp, boolean whiteMoved) {
        double before = expectedScore(beforeWhiteCp), after = expectedScore(afterWhiteCp);
        return Math.max(0, Math.min(100, whiteMoved ? before - after : after - before));
    }

    /** Converts a win-probability loss to a bounded move accuracy score. */
    public static double accuracyForLoss(double loss) {
        double bounded = Math.max(0, Math.min(100, Double.isFinite(loss) ? loss : 100));
        return Math.max(0, Math.min(100, 103.1668 * Math.exp(-0.04354 * bounded) - 3.1669));
    }

    /** A forced/only legal engine choice is treated as fully accurate. */
    public static double accuracyForLoss(double loss, boolean forced) {
        return forced ? 100 : accuracyForLoss(loss);
    }

    /** Scores a game from per-ply White-perspective centipawn evaluations after each move. */
    public static Report fromEvaluations(List<Integer> afterMoveCp, List<String> fenAfter) {
        if (afterMoveCp == null) throw new IllegalArgumentException("Evaluations are required");
        Group white = new Group(), black = new Group(), all = new Group(), opening = new Group(), middle = new Group(), end = new Group();
        int before = 0;
        for (int i = 0; i < afterMoveCp.size(); i++) {
            Integer value = afterMoveCp.get(i);
            if (value == null) continue;
            boolean whiteMoved = (i & 1) == 0;
            double accuracy = accuracyForLoss(loss(before, value, whiteMoved));
            (whiteMoved ? white : black).add(accuracy);
            all.add(accuracy);
            String fen = fenAfter != null && i < fenAfter.size() ? fenAfter.get(i) : null;
            int phase = phase(fen, i);
            if (phase == 0) opening.add(accuracy);
            else if (phase == 1) middle.add(accuracy);
            else if (phase == 2) end.add(accuracy);
            before = value;
        }
        return new Report(white.average(), black.average(), all.average(), opening.average(), middle.average(), end.average(), white.count, black.count);
    }

    /** Scores engine-calculated expected-score loss for each move, separated by side and game phase. */
    public static Report fromMoveLosses(List<Double> losses, List<Boolean> whiteMoves, List<String> fenAfter) {
        return fromMoveLosses(losses, whiteMoves, null, fenAfter);
    }

    public static Report fromMoveLosses(List<Double> losses, List<Boolean> whiteMoves,
                                        List<Boolean> forcedMoves, List<String> fenAfter) {
        if (losses == null || whiteMoves == null) throw new IllegalArgumentException("Move losses and mover colours are required");
        Group white = new Group(), black = new Group(), all = new Group(), opening = new Group(), middle = new Group(), end = new Group();
        int n = Math.min(losses.size(), whiteMoves.size());
        for (int i = 0; i < n; i++) {
            Double loss = losses.get(i); Boolean whiteMoved = whiteMoves.get(i);
            if (loss == null || whiteMoved == null) continue;
            boolean forced = forcedMoves != null && i < forcedMoves.size() && Boolean.TRUE.equals(forcedMoves.get(i));
            double accuracy = accuracyForLoss(loss, forced);
            (whiteMoved ? white : black).add(accuracy);
            all.add(accuracy);
            String fen = fenAfter != null && i < fenAfter.size() ? fenAfter.get(i) : null;
            int phase = phase(fen, i);
            if (phase == 0) opening.add(accuracy);
            else if (phase == 1) middle.add(accuracy);
            else if (phase == 2) end.add(accuracy);
        }
        return new Report(white.average(), black.average(), all.average(), opening.average(), middle.average(), end.average(), white.count, black.count);
    }

    /** Scores already-computed per-move loss values, preserving only sides with actual observations. */
    public static double sideAccuracy(List<Double> losses, List<Boolean> whiteMoves, boolean side) {
        if (losses == null || whiteMoves == null) return -1;
        double sum = 0; int count = 0;
        int n = Math.min(losses.size(), whiteMoves.size());
        for (int i = 0; i < n; i++) {
            if (whiteMoves.get(i) == null || whiteMoves.get(i) != side || losses.get(i) == null) continue;
            sum += accuracyForLoss(losses.get(i)); count++;
        }
        return count == 0 ? -1 : sum / count;
    }

    private static int phase(String fen, int ply) {
        if (fen == null) return ply < 20 ? 0 : 1;
        char[] board;
        try { board = Fen.expand(fen); } catch (RuntimeException e) { return -1; }
        int nonPawnMaterial = 0;
        for (char piece : board) {
            switch (Character.toLowerCase(piece)) {
                case 'q': nonPawnMaterial += 9; break;
                case 'r': nonPawnMaterial += 5; break;
                case 'b': case 'n': nonPawnMaterial += 3; break;
            }
        }
        if (nonPawnMaterial <= 13) return 2;
        if (ply < 20 && nonPawnMaterial >= 45) return 0;
        return 1;
    }

}

package com.chesslens.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Small bundled set of checked mate-in-one exercises; each entry is verified against the legal move generator. */
public final class TrainingPuzzles {
    public static final class Puzzle {
        public final String id, title, fen, solution, explanation;
        public Puzzle(String id, String title, String fen, String solution, String explanation) {
            this.id = id; this.title = title; this.fen = fen; this.solution = solution; this.explanation = explanation;
        }

        public boolean isCorrect(String move) {
            if (!solution.equals(move)) return false;
            Chess board = new Chess(fen);
            return board.play(move) && board.end() == Chess.End.CHECKMATE;
        }
    }

    private static final List<Puzzle> BUNDLED;
    static {
        List<Puzzle> puzzles = new ArrayList<>();
        puzzles.add(new Puzzle("queen-king-net-a", "Queen and king mating net",
                "7k/8/5KQ1/8/8/8/8/8 w - - 0 1", "g6g7",
                "The queen checks along the diagonal. The king protects g7, while the queen covers g8 and h7."));
        puzzles.add(new Puzzle("queen-king-net-b", "Queen and king mating net",
                "k7/8/1QK5/8/8/8/8/8 w - - 0 1", "b6b7",
                "The queen gives a protected diagonal check; the king covers the escape squares."));
        puzzles.add(new Puzzle("queen-king-net-c", "Queen and king mating net",
                "8/8/8/8/8/5KQ1/8/7k w - - 0 1", "g3g2",
                "The queen checks on the diagonal, protected by the king, and controls the remaining flight squares."));
        puzzles.add(new Puzzle("queen-king-net-d", "Queen and king mating net",
                "8/8/8/8/8/1QK5/8/k7 w - - 0 1", "b3b2",
                "The queen delivers a protected diagonal check; the king and queen cover every escape."));
        for (Puzzle puzzle : puzzles) {
            Chess board = new Chess(puzzle.fen);
            if (!board.isLegal(puzzle.solution) || !puzzle.isCorrect(puzzle.solution))
                throw new IllegalStateException("Invalid bundled training puzzle: " + puzzle.id);
        }
        BUNDLED = Collections.unmodifiableList(puzzles);
    }

    private TrainingPuzzles() {}
    public static List<Puzzle> bundled() { return BUNDLED; }
}

import com.chesslens.core.*;
import java.io.FileInputStream;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Run from the repo root: java -cp <out> ReviewTests /path/to/stockfish */
public class ReviewTests {
    static int failed;
    static void ok(boolean c, String name) { System.out.println((c ? "PASS " : "FAIL ") + name); if (!c) failed++; }

    static Review.Report run(Engine e, Book book, String pgn) throws Exception {
        Pgn.GameData g = Pgn.parse(pgn).get(0);
        return Review.run(e, book, g.startFen, g.moves, 12, 0, 3, new AtomicBoolean(), null);
    }
    static void dump(Review.Report r) {
        for (Review.MoveReview m : r.moves) System.out.println("  " + (m.white ? "W " : "B ") + m.san + " | " + m.label + " | " + m.before + " -> " + m.after + " cpl " + m.cpl + " | " + m.explanation);
    }
    static boolean linesLegal(Review.Report r) {
        for (Review.MoveReview m : r.moves) for (Review.PvLine l : m.lines) if (!new Chess(m.fenAfter).isLegal(l.uci) || l.san.isEmpty()) return false;
        return true;
    }

    public static void main(String[] args) throws Exception {
        Book book = Book.load(new FileInputStream("app/src/main/assets/book.txt"));
        try (Engine e = new Engine(args[0], 1, 64)) {
            Engine.Search live = e.search(Fen.START, Collections.emptyList(), 3, "depth 10 movetime 250");
            ok(new Chess(Fen.START).isLegal(live.best), "live position search returns a legal best move");
            ok(!live.lines.isEmpty() && live.lines.get(0).pv.get(0).equals(live.best), "live search includes a scored principal variation");

            Review.Report fool = run(e, book, "1. f3 e5 2. g4 Qh4# 0-1");
            dump(fool);
            ok(fool.moves.get(2).label.equals("Blunder"), "allowing mate in one is a blunder");
            ok(fool.moves.get(3).after == -10000 && fool.moves.get(3).label.equals("Best") && fool.moves.get(3).lines.isEmpty(), "checkmate scored for Black with no lines");
            ok(fool.moves.get(2).after <= -9000, "mate score reported from White's view");

            String opera = "1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6 7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7 12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+ Nxb8 17. Rd8# 1-0";
            long t = System.currentTimeMillis();
            Review.Report r = run(e, book, opera);
            long first = System.currentTimeMillis() - t;
            dump(r);
            ok(r.moves.size() == 33, "full game reviewed");
            ok(r.moves.get(0).label.equals("Book"), "1.e4 is book");
            ok(r.moves.get(32).san.equals("Rd8#") && r.moves.get(32).after == 10000, "final mate");
            ok(linesLegal(r), "every engine line starts with a legal move");
            boolean labelled = true; for (Review.MoveReview m : r.moves) labelled &= m.label != null && m.cpl >= 0 && m.loss >= 0 && !m.explanation.isEmpty();
            ok(labelled, "every move has a label, CPL and explanation");
            t = System.currentTimeMillis(); run(e, book, opera); long second = System.currentTimeMillis() - t;
            ok(second < first / 4 + 100, "cached second run (" + first + " ms then " + second + " ms)");

            Review.Report black = Review.run(e, null, "4k3/8/8/3q4/8/8/3R4/4K3 w - - 0 1", List.of("e1f1"), 12, 500, 2, new AtomicBoolean(), null);
            ok(black.startLines.get(0).uci.equals("d2d5") && black.startCp > 300, "custom start FEN: best move takes the queen");
            ok(black.moves.get(0).label.equals("Blunder") || black.moves.get(0).label.equals("Mistake"), "ignoring the free queen is penalised: " + black.moves.get(0).label);
            ok(Review.describe("4k3/8/8/3q4/8/8/3R4/4K3 w - - 0 1", black.startLines.get(0)).contains("aptures the queen"), "best move description");

            Review.Report stale = Review.run(e, null, "7k/8/6K1/8/8/8/8/5Q2 w - - 0 1", List.of("f1f7"), 10, 0, 2, new AtomicBoolean(), null);
            ok(stale.moves.get(0).after == 0 && !stale.moves.get(0).label.equals("Best"), "stalemating a won game: 0.00, " + stale.moves.get(0).label);

            AtomicBoolean cancel = new AtomicBoolean(); boolean threw = false;
            try { Review.run(e, null, Fen.START, List.of("a2a3", "a7a6"), 11, 0, 3, cancel, (d, n) -> cancel.set(true)); }
            catch (CancellationException x) { threw = true; }
            ok(threw, "cancel stops the review");
            ok(Review.run(e, null, Fen.START, List.of("a2a3"), 8, 0, 3, new AtomicBoolean(), null).moves.size() == 1, "engine usable after cancel");
            threw = false;
            try { Review.run(e, null, Fen.START, List.of("e2e5"), 8, 0, 2, new AtomicBoolean(), null); } catch (IllegalArgumentException x) { threw = true; }
            ok(threw, "illegal move rejected before analysis");
        }
        System.out.println(failed == 0 ? "ALL PASSED" : failed + " FAILED");
        if (failed > 0) System.exit(1);
    }
}

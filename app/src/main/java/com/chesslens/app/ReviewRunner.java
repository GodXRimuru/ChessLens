package com.chesslens.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.chesslens.core.Book;
import com.chesslens.core.Engine;
import com.chesslens.core.Review;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Runs one game review at a time off the UI thread, with a single short-lived engine. Screens poll its state. */
final class ReviewRunner {
    private ReviewRunner() {}
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static AtomicBoolean cancel;
    private static volatile Engine engine;

    // read on the UI thread
    static Game running;
    static volatile int done, total;
    static String error; static Game errorGame;
    static int version;   // bumped whenever a review finishes

    static void start(Context context, Game game) {
        cancel();
        Context app = context.getApplicationContext();
        AtomicBoolean stop = new AtomicBoolean(); cancel = stop;
        running = game; done = 0; error = null;
        List<String> moves = new ArrayList<>();
        synchronized (game) { for (Game.Move m : game.moves) moves.add(m.uci); }
        total = moves.size() + 1;
        int depth = Prefs.depth(app), time = Prefs.reviewTime(app), multipv = Prefs.multipv(app), threads = Prefs.threads(app), hash = Prefs.hash(app);
        String startFen = game.startFen;
        WORKER.execute(() -> {
            Engine e = null;
            try {
                if (stop.get()) return;
                File exe = new File(app.getApplicationInfo().nativeLibraryDir, "libstockfish.so");
                if (!exe.exists()) throw new java.io.IOException("Stockfish is missing from this build (arm64 phones only).");
                Book book = Book.load(app.getAssets().open("book.txt"));
                e = new Engine(exe.getPath(), threads, hash); engine = e;
                Review.Report report = Review.run(e, book, startFen, moves, depth, time, multipv, stop, (d, t) -> { if (!stop.get()) done = d; });
                MAIN.post(() -> {
                    if (cancel != stop || stop.get()) return;
                    if (game.apply(report, depth)) { GameStore.save(app, game); version++; }
                    running = null;
                });
            } catch (CancellationException ignored) {
            } catch (Exception ex) {
                MAIN.post(() -> {
                    if (cancel != stop || stop.get()) return;
                    running = null; errorGame = game; error = ex.getMessage() == null ? "Analysis failed" : ex.getMessage();
                });
            } finally {
                engine = null;
                if (e != null) e.close();
            }
        });
    }

    /** Call on the UI thread. */
    static void cancel() {
        if (cancel != null) cancel.set(true);
        Engine e = engine;
        if (e != null) new Thread(e::stopSearch, "review-stop").start();
        running = null;
    }
}

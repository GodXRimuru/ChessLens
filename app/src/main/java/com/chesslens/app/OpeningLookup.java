package com.chesslens.app;

import android.content.Context;
import android.os.Handler;

import com.chesslens.core.Book;
import com.chesslens.core.Openings;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Loads opening theory once and identifies stored games away from the UI thread. */
final class OpeningLookup {
    interface Callback { void done(Openings.Info info, Exception error); }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static Openings openings;
    private static Book book;

    private OpeningLookup() {}

    interface AtCallback { void done(Openings.Info info, boolean known); }

    /** Deepest named opening after the first `plies` moves, and whether that exact position is a named one. */
    static void at(Context context, List<String> moves, int plies, String startFen, Handler main, AtCallback callback) {
        List<String> copy = new ArrayList<>(moves.subList(0, plies));
        Context app = context.getApplicationContext();
        WORKER.execute(() -> {
            try {
                if (openings == null) openings = Openings.load(app.getAssets().open("openings.txt"));
                if (book == null) book = Book.load(app.getAssets().open("book.txt"));
                com.chesslens.core.Chess c = new com.chesslens.core.Chess(startFen);
                Openings.Info best = openings.lookup(c.fen());
                for (String m : copy) { if (!c.play(m)) break; Openings.Info i = openings.lookup(c.fen()); if (i != null) best = i; }
                boolean known = plies == 0 || book.contains(c.fen()) || openings.inBook(c.fen());
                Openings.Info found = best;
                main.post(() -> callback.done(found, known));
            } catch (IOException ignored) {}
        });
    }

    static void identify(Context context, Game game, Handler main, Callback callback) {
        List<String> moves = new ArrayList<>();
        synchronized (game) {
            for (Game.Move move : game.moves) if (move.uci != null && !move.uci.isEmpty()) moves.add(move.uci);
        }
        Context app = context.getApplicationContext();
        WORKER.execute(() -> {
            try {
                if (openings == null) openings = Openings.load(app.getAssets().open("openings.txt"));
                Openings.Info info = openings.identify(moves);
                main.post(() -> callback.done(info, null));
            } catch (IOException e) {
                main.post(() -> callback.done(null, e));
            }
        });
    }
}

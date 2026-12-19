package com.chesslens.app;

import android.content.Context;
import android.os.Handler;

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

    private OpeningLookup() {}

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

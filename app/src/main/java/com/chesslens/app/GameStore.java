package com.chesslens.app;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Stores analysed games in files/games.json (newest first, capped). All disk access runs on one background thread. */
final class GameStore {
    private GameStore() {}
    static final int MAX_GAMES = 50, MAX_MOVES = 250;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final List<Game> games = new ArrayList<>();
    private static boolean loaded;

    interface Callback { void done(List<Game> list); }

    private static File file(Context c) { return new File(c.getApplicationContext().getFilesDir(), "games.json"); }

    private static synchronized void ensure(Context c) {
        if (loaded) return;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(file(c)), "UTF-8"))) {
            StringBuilder sb = new StringBuilder(); String l; while ((l = r.readLine()) != null) sb.append(l);
            JSONArray a = new JSONArray(sb.toString());
            for (int i = 0; i < a.length(); i++) games.add(Game.of(a.getJSONObject(i)));
        } catch (Exception ignored) {}
        loaded = true;
    }

    /** Loads (if needed) and returns a snapshot on the main thread via the callback. */
    static void list(Context c, android.os.Handler main, Callback cb) {
        Context app = c.getApplicationContext();
        IO.execute(() -> { ensure(app); List<Game> snap; synchronized (GameStore.class) { snap = new ArrayList<>(games); } main.post(() -> cb.done(snap)); });
    }

    /** Insert or update a game, then write the file. Called from the service worker thread. */
    static void save(Context c, Game g) {
        Context app = c.getApplicationContext();
        IO.execute(() -> {
            ensure(app);
            synchronized (GameStore.class) {
                for (int i = games.size() - 1; i >= 0; i--) if (games.get(i).id == g.id) games.remove(i);
                games.add(0, g);
                while (games.size() > MAX_GAMES) games.remove(games.size() - 1);
            }
            flush(app);
        });
    }

    static void saveAll(Context c, List<Game> imported, Runnable after, android.os.Handler main) {
        Context app = c.getApplicationContext();
        IO.execute(() -> {
            ensure(app);
            synchronized (GameStore.class) {
                for (int n = imported.size() - 1; n >= 0; n--) {
                    Game g = imported.get(n);
                    for (int i = games.size() - 1; i >= 0; i--) if (games.get(i).id == g.id) games.remove(i);
                    games.add(0, g);
                }
                while (games.size() > MAX_GAMES) games.remove(games.size() - 1);
            }
            flush(app);
            main.post(after);
        });
    }

    static void delete(Context c, Game g, Runnable after, android.os.Handler main) {
        Context app = c.getApplicationContext();
        IO.execute(() -> { ensure(app); synchronized (GameStore.class) { games.remove(g); } flush(app); main.post(after); });
    }

    static void clear(Context c, Runnable after, android.os.Handler main) {
        Context app = c.getApplicationContext();
        IO.execute(() -> { ensure(app); synchronized (GameStore.class) { games.clear(); } flush(app); main.post(after); });
    }

    private static void flush(Context app) {
        try {
            JSONArray a = new JSONArray();
            synchronized (GameStore.class) { for (Game g : games) a.put(g.json()); }
            File tmp = new File(app.getFilesDir(), "games.json.tmp");
            try (Writer w = new OutputStreamWriter(new FileOutputStream(tmp), "UTF-8")) { w.write(a.toString()); }
            if (!tmp.renameTo(file(app))) { file(app).delete(); tmp.renameTo(file(app)); }
        } catch (Exception ignored) {}
    }
}

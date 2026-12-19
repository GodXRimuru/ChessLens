package com.chesslens.app;

import android.content.Context;
import android.content.SharedPreferences;

/** All user settings in one place (SharedPreferences "chesslens"). Read by the UI and by ScanService. */
final class Prefs {
    private Prefs() {}
    static final int OV_COLLAPSED = 0, OV_EXPANDED = 1, OV_MINIMAL = 2;
    private static SharedPreferences sp;

    static SharedPreferences sp(Context c) {
        if (sp == null) sp = c.getApplicationContext().getSharedPreferences("chesslens", Context.MODE_PRIVATE);
        return sp;
    }
    static boolean bool(Context c, String k, boolean d) { return sp(c).getBoolean(k, d); }
    static int num(Context c, String k, int d) { return sp(c).getInt(k, d); }
    static void put(Context c, String k, boolean v) { sp(c).edit().putBoolean(k, v).apply(); }
    static void put(Context c, String k, int v) { sp(c).edit().putInt(k, v).apply(); }
    static void reset(Context c) { sp(c).edit().clear().apply(); }

    // keys + defaults
    static final String THREADS = "threads", HASH = "hash", DEPTH = "depth", FPS = "fps",
            ARROW = "arrow", BADGE = "badge", OPACITY = "opacity", FLOATER = "floater", OV_STATE = "ov_state", EVALBAR = "evalbar",
            HAPTICS = "haptics", SOUND = "sound", WHITE_BOTTOM = "white_bottom";
    static int threads(Context c) { return num(c, THREADS, 2); }
    static int hash(Context c) { return num(c, HASH, 64); }
    static int depth(Context c) { return num(c, DEPTH, 16); }
    static int fps(Context c) { return num(c, FPS, 3); }
    static boolean arrow(Context c) { return bool(c, ARROW, true); }
    static boolean badge(Context c) { return bool(c, BADGE, true); }
    static int opacity(Context c) { return num(c, OPACITY, 100); }
    static boolean floater(Context c) { return bool(c, FLOATER, true); }
    static boolean evalBar(Context c) { return bool(c, EVALBAR, true); }
    static int ovState(Context c) { return num(c, OV_STATE, OV_COLLAPSED); }
    static boolean haptics(Context c) { return bool(c, HAPTICS, true); }
    static boolean sound(Context c) { return bool(c, SOUND, false); }
    static boolean whiteBottom(Context c) { return bool(c, WHITE_BOTTOM, true); }
}

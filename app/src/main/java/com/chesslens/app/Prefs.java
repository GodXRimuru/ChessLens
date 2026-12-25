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
            HAPTICS = "haptics", SOUND = "sound", WHITE_BOTTOM = "white_bottom", BOARD_THEME = "board_theme",
            PIECE_SET = "piece_set", COORDS = "coords", LEGAL_HINTS = "legal_hints", LAST_MOVE = "last_move", CHECK_MARK = "check_mark",
            MULTIPV = "multipv", PLAYER_NAME = "player_name", LIVE_TIME = "live_time";
    static int threads(Context c) { return Math.max(1, Math.min(Math.min(8, Runtime.getRuntime().availableProcessors()), num(c, THREADS, 2))); }
    static int hash(Context c) { return Math.max(16, Math.min(512, num(c, HASH, 64))); }
    static int depth(Context c) { return Math.max(8, Math.min(24, num(c, DEPTH, 12))); }
    static int liveTime(Context c) { return Math.max(100, Math.min(3000, num(c, LIVE_TIME, 600))); }
    static int fps(Context c) { return Math.max(1, Math.min(5, num(c, FPS, 3))); }
    static boolean arrow(Context c) { return bool(c, ARROW, true); }
    static boolean badge(Context c) { return bool(c, BADGE, true); }
    static int opacity(Context c) { return Math.max(30, Math.min(100, num(c, OPACITY, 100))); }
    static boolean floater(Context c) { return bool(c, FLOATER, true); }
    static boolean evalBar(Context c) { return bool(c, EVALBAR, true); }
    static int ovState(Context c) { return Math.max(OV_COLLAPSED, Math.min(OV_MINIMAL, num(c, OV_STATE, OV_COLLAPSED))); }
    static boolean haptics(Context c) { return bool(c, HAPTICS, true); }
    static boolean sound(Context c) { return bool(c, SOUND, false); }
    static boolean whiteBottom(Context c) { return bool(c, WHITE_BOTTOM, true); }
    static int boardTheme(Context c) { return num(c, BOARD_THEME, 0); }
    static int pieceSet(Context c) { return num(c, PIECE_SET, 0); }
    static boolean coordinates(Context c) { return bool(c, COORDS, true); }
    static boolean legalHints(Context c) { return bool(c, LEGAL_HINTS, true); }
    static boolean lastMove(Context c) { return bool(c, LAST_MOVE, true); }
    static boolean checkMark(Context c) { return bool(c, CHECK_MARK, true); }
    static int multipv(Context c) { return Math.max(1, Math.min(3, num(c, MULTIPV, 3))); }
    static final String REVIEW_TIME = "review_time", BEST_ARROWS = "review_arrows";
    /** Per-position time cap for game review in ms; 0 = depth only. */
    static int reviewTime(Context c) { int value = num(c, REVIEW_TIME, 2000); return value == 0 ? 0 : Math.max(100, Math.min(10000, value)); }
    static boolean reviewArrows(Context c) { return bool(c, BEST_ARROWS, true); }
    static String playerName(Context c) { return sp(c).getString(PLAYER_NAME, "Player"); }
}

package com.chesslens.app;

import android.app.AlertDialog;
import android.content.pm.PackageInfo;
import android.view.View;
import android.widget.LinearLayout;

final class SettingsScreen extends Screen {
    SettingsScreen(MainActivity a) { super(a); }

    @Override View build() {
        LinearLayout root = Ui.vbox(a); root.addView(Ui.topBar(a, "Settings", null, null));
        LinearLayout c = Ui.vbox(a);

        c.addView(Ui.label(a, "General"));
        LinearLayout g = Ui.group(a);
        Ui.addRows(g, Ui.infoRow(a, "Theme", "Dark charcoal", Ui.TEXT2), Ui.navRow(a, "Notification preferences", null, v -> a.openNotifSettings())); c.addView(g);

        c.addView(Ui.label(a, "Board & feedback"));
        LinearLayout pref = Ui.group(a);
        Ui.addRows(pref, Ui.toggleRow(a, "Haptic feedback", "Vibration on board taps and moves", Prefs.haptics(a), on -> Prefs.put(a, Prefs.HAPTICS, on)),
                Ui.toggleRow(a, "Sound effects", "Short confirmation sound for moves", Prefs.sound(a), on -> Prefs.put(a, Prefs.SOUND, on)),
                Ui.toggleRow(a, "White at bottom", "Use the White-side board orientation", Prefs.whiteBottom(a), on -> Prefs.put(a, Prefs.WHITE_BOTTOM, on)));
        c.addView(pref);

        c.addView(Ui.label(a, "Board customization"));
        LinearLayout board = Ui.group(a);
        Ui.addRows(board, Ui.segRow(a, "Board theme", new String[]{"Classic", "Wood", "Ocean", "Forest"}, Prefs.boardTheme(a), i -> Prefs.put(a, Prefs.BOARD_THEME, i)),
                Ui.segRow(a, "Piece style", new String[]{"Classic", "Serif"}, Prefs.pieceSet(a), i -> Prefs.put(a, Prefs.PIECE_SET, i)),
                Ui.toggleRow(a, "Coordinates", null, Prefs.coordinates(a), on -> Prefs.put(a, Prefs.COORDS, on)),
                Ui.toggleRow(a, "Legal move hints", null, Prefs.legalHints(a), on -> Prefs.put(a, Prefs.LEGAL_HINTS, on)),
                Ui.toggleRow(a, "Last move highlight", null, Prefs.lastMove(a), on -> Prefs.put(a, Prefs.LAST_MOVE, on)),
                Ui.toggleRow(a, "Check highlight", null, Prefs.checkMark(a), on -> Prefs.put(a, Prefs.CHECK_MARK, on)));
        c.addView(board);

        c.addView(Ui.label(a, "Analysis"));
        LinearLayout an = Ui.group(a);
        Ui.addRows(an, Ui.toggleRow(a, "Show evaluation bar", null, Prefs.evalBar(a), on -> Prefs.put(a, Prefs.EVALBAR, on)),
                Ui.toggleRow(a, "Highlight best moves", "Draw the engine's best-move arrow on the board", Prefs.arrow(a), on -> Prefs.put(a, Prefs.ARROW, on)),
                Ui.toggleRow(a, "Show move badges", "Brilliant, Blunder... on the played square", Prefs.badge(a), on -> Prefs.put(a, Prefs.BADGE, on))); c.addView(an);

        c.addView(Ui.label(a, "Engine"));
        LinearLayout en = Ui.group(a);
        Ui.addRows(en, Ui.navRow(a, "Chess engine", "Stockfish", v -> go(new EngineSettingsScreen(a))), Ui.navRow(a, "Max search depth", Prefs.depth(a) + " plies", v -> go(new EngineSettingsScreen(a))),
                Ui.navRow(a, "CPU threads", "" + Prefs.threads(a), v -> go(new EngineSettingsScreen(a))), Ui.navRow(a, "Hash table size", Prefs.hash(a) + " MB", v -> go(new EngineSettingsScreen(a)))); c.addView(en);

        c.addView(Ui.label(a, "Overlay"));
        LinearLayout ov = Ui.group(a);
        Ui.addRows(ov, Ui.toggleRow(a, "Floating evaluator", "Applies the next time analysis starts", Prefs.floater(a), on -> Prefs.put(a, Prefs.FLOATER, on)),
                Ui.sliderRow(a, "Opacity", null, 30, 100, 5, Prefs.opacity(a), "%", v -> Prefs.put(a, Prefs.OPACITY, v)),
                Ui.navRow(a, "Overlay settings", null, v -> go(new OverlaySettingsScreen(a)))); c.addView(ov);

        c.addView(Ui.label(a, "Screen capture"));
        LinearLayout sc = Ui.group(a);
        Ui.addRows(sc, Ui.navRow(a, "Capture rate", Prefs.fps(a) + " FPS", v -> go(new CaptureScreen(a, true))), Ui.navRow(a, "Permissions", null, v -> go(new CaptureScreen(a, true)))); c.addView(sc);

        c.addView(Ui.label(a, "About ChessLens"));
        String ver = "-"; try { PackageInfo pi = a.getPackageManager().getPackageInfo(a.getPackageName(), 0); ver = pi.versionName; } catch (Exception ignored) {}
        LinearLayout ab = Ui.group(a);
        Ui.addRows(ab, Ui.infoRow(a, "App version", ver, Ui.TEXT2), Ui.infoRow(a, "Engine", "Stockfish (GPL-3.0)", Ui.TEXT2),
                Ui.navRow(a, "Reset all settings", null, v -> new AlertDialog.Builder(a).setTitle("Reset all settings?").setMessage("Engine, overlay and capture settings go back to their defaults. Saved games are kept.")
                        .setNegativeButton("Cancel", null).setPositiveButton("Reset", (d, w) -> { Prefs.reset(a); markDirty(); a.selectTab(MainActivity.SETTINGS); }).show())); c.addView(ab);
        root.addView(Ui.page(a, c), new LinearLayout.LayoutParams(-1, 0, 1)); return root;
    }

    private void go(Screen s) { markDirty(); a.push(s); }
}

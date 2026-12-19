package com.chesslens.app;

import android.view.View;
import android.widget.*;

final class CaptureScreen extends Screen {
    private final boolean pushed;
    private TextView state, stateSub; private TextView startBtn; private View permOverlay, permNotif; private boolean init, shownRun;
    private TextView ovVal, ntVal;

    CaptureScreen(MainActivity a) { this(a, false); }
    CaptureScreen(MainActivity a, boolean pushed) { super(a); this.pushed = pushed; }

    @Override View build() {
        LinearLayout root = Ui.vbox(a); root.addView(Ui.topBar(a, "Screen Recognition & Capture", pushed ? a::pop : null, null));
        LinearLayout c = Ui.vbox(a);
        LinearLayout card = Ui.card(a); card.addView(Ui.text(a, "SCREEN RECORDING", 11, Ui.TEXT2, true));
        state = Ui.text(a, "", 20, Ui.ACCENT, true); state.setPadding(0, Ui.dp(a, 8), 0, 0); stateSub = Ui.text(a, "", 12, Ui.TEXT2, false); stateSub.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 14));
        card.addView(state); card.addView(stateSub);
        startBtn = Ui.button(a, "Start analysis", true, v -> { if (Live.running) a.stopAnalysis(); else a.startAnalysis(); refresh(); }); card.addView(startBtn, Ui.lp(-1, -2)); c.addView(card);

        c.addView(Ui.label(a, "Permissions"));
        LinearLayout perms = Ui.group(a);
        View r1 = Ui.navRow(a, "Display over other apps", null, v -> a.openOverlaySettings()); ovVal = Ui.text(a, "", 13, Ui.TEXT2, true);
        View r2 = Ui.navRow(a, "Notifications", null, v -> { if (a.hasNotifPermission()) a.openNotifSettings(); else a.requestNotif(); }); ntVal = Ui.text(a, "", 13, Ui.TEXT2, true);
        ((LinearLayout) r1).addView(ovVal, ((LinearLayout) r1).getChildCount() - 1); ((LinearLayout) r2).addView(ntVal, ((LinearLayout) r2).getChildCount() - 1);
        ovVal.setPadding(0, 0, Ui.dp(a, 6), 0); ntVal.setPadding(0, 0, Ui.dp(a, 6), 0);
        Ui.addRows(perms, r1, r2, Ui.infoRow(a, "Screen capture", "Asked on each start", Ui.TEXT2)); c.addView(perms);

        c.addView(Ui.label(a, "Capture settings"));
        LinearLayout cs = Ui.group(a); int fps = Prefs.fps(a); int sel = fps <= 1 ? 0 : fps >= 5 ? 2 : 1;
        cs.addView(Ui.segRow(a, "Capture rate", new String[]{"1 FPS", "3 FPS", "5 FPS"}, sel, i -> Prefs.put(a, Prefs.FPS, i == 0 ? 1 : i == 2 ? 5 : 3)));
        TextView hint = Ui.text(a, "1 FPS saves battery, 3 FPS is recommended, 5 FPS reacts fastest. Applies immediately while analysing.", 12, Ui.TEXT2, false); hint.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 14), Ui.dp(a, 14)); cs.addView(hint); c.addView(cs);

        c.addView(Ui.label(a, "Supported boards"));
        LinearLayout sup = Ui.card(a); sup.addView(Ui.text(a, "ChessLens reads the Chess.com app with the green board theme and default pieces. Other themes are not recognised yet.", 13, Ui.TEXT2, false)); c.addView(sup);

        c.addView(Ui.label(a, "Privacy & security"));
        LinearLayout pr = Ui.card(a); pr.addView(Ui.text(a, "Frames are analysed on this device only and are never saved or uploaded. ChessLens requests no network permission, and Stockfish runs locally.", 13, Ui.TEXT2, false)); c.addView(pr);
        root.addView(Ui.page(a, c), new LinearLayout.LayoutParams(-1, 0, 1)); return root;
    }

    @Override void onShow() { init = false; }

    @Override void refresh() {
        boolean run = Live.running;
        ovVal.setText(a.hasOverlayPermission() ? "GRANTED" : "REQUIRED"); ovVal.setTextColor(a.hasOverlayPermission() ? Ui.ACCENT : Ui.GOLD);
        ntVal.setText(a.hasNotifPermission() ? "GRANTED" : "REQUIRED"); ntVal.setTextColor(a.hasNotifPermission() ? Ui.ACCENT : Ui.GOLD);
        state.setText(run ? "\u2713 ACTIVE" : "NOT RUNNING"); state.setTextColor(run ? Ui.ACCENT : Ui.GOLD);
        stateSub.setText(run ? Live.status : "Permission is requested each time you start.");
        if (!init || run != shownRun) { init = true; shownRun = run; startBtn.setText(run ? "STOP ANALYSIS" : "START ANALYSIS"); }
    }
}

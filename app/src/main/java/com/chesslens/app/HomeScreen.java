package com.chesslens.app;

import com.chesslens.R;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import java.io.File;
import java.util.List;

final class HomeScreen extends Screen {
    private TextView pill, startLabel, startSub, capVal, capSub, sfVal, sfSub, stGames, stMoves, stAcc;
    private LinearLayout startBox, recent; private IconView startIcon; private List<Game> games; private boolean engineOk, shownRunning, init;

    HomeScreen(MainActivity a) { super(a); }

    @Override View build() {
        engineOk = new File(a.getApplicationInfo().nativeLibraryDir, "libstockfish.so").exists();
        LinearLayout c = Ui.vbox(a);
        LinearLayout head = Ui.hbox(a); ImageView logo = new ImageView(a); logo.setImageResource(R.drawable.logo_mark); head.addView(logo, Ui.lp(Ui.dp(a, 32), Ui.dp(a, 32)));
        TextView name = Ui.text(a, "CHESSLENS", 18, Ui.TEXT, true); name.setLetterSpacing(0.1f); name.setPadding(Ui.dp(a, 10), 0, 0, 0); head.addView(name, Ui.weight(1));
        pill = Ui.chip(a, "", 0x2200D99A, Ui.ACCENT); pill.setTextSize(10.5f); head.addView(pill); head.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 4)); c.addView(head);

        TextView w1 = Ui.text(a, "PLAY \u00B7 REVIEW \u00B7 IMPROVE", 11.5f, Ui.GOLD, true); w1.setLetterSpacing(0.09f); w1.setPadding(Ui.dp(a, 2), Ui.dp(a, 18), 0, 0); c.addView(w1);
        TextView w2 = Ui.text(a, "Every move,\nunderstood.", 28, Ui.TEXT, true); w2.setPadding(Ui.dp(a, 2), Ui.dp(a, 6), 0, Ui.dp(a, 18)); c.addView(w2);

        startBox = Ui.vbox(a); startBox.setGravity(Gravity.CENTER); startBox.setPadding(Ui.dp(a, 16), Ui.dp(a, 24), Ui.dp(a, 16), Ui.dp(a, 24));
        startIcon = new IconView(a, IconView.CAPTURE, 0xFF06241B, 32); startLabel = Ui.text(a, "START ANALYSIS", 18, 0xFF06241B, true); startLabel.setLetterSpacing(0.05f); startLabel.setPadding(0, Ui.dp(a, 10), 0, 0);
        startSub = Ui.text(a, "Scan board, capture screen, rate every move", 12, 0xFF0B4F3B, false); startSub.setPadding(0, Ui.dp(a, 5), 0, 0);
        startBox.addView(startIcon); startBox.addView(startLabel); startBox.addView(startSub); startBox.setOnClickListener(v -> { if (Live.running) a.stopAnalysis(); else a.startAnalysis(); refresh(); });
        c.addView(startBox, Ui.lp(-1, -2));
        c.addView(Ui.button(a, "Play vs Stockfish", false, v -> a.push(new PlayScreen(a))),
                Ui.margins(Ui.lp(-1, -2), a, 0, 10, 0, 0));
        c.addView(Ui.button(a, "Play vs bots", false, v -> a.push(new BotsScreen(a))),
                Ui.margins(Ui.lp(-1, -2), a, 0, 8, 0, 0));
        c.addView(Ui.button(a, "Daily chess puzzle", false, v -> a.push(new TrainingScreen(a))),
                Ui.margins(Ui.lp(-1, -2), a, 0, 8, 0, 0));

        LinearLayout two = Ui.hbox(a); two.setPadding(0, Ui.dp(a, 12), 0, 0); two.setBaselineAligned(false);
        LinearLayout cap = Ui.card(a); cap.setOnClickListener(v -> a.push(new CaptureScreen(a, false))); cap.addView(new IconView(a, IconView.CAPTURE, Ui.ACCENT, 24));
        TextView ct = Ui.text(a, "SCREEN CAPTURE", 12, Ui.TEXT, true); ct.setPadding(0, Ui.dp(a, 10), 0, 0); capSub = Ui.text(a, "", 11.5f, Ui.TEXT2, false); capSub.setPadding(0, Ui.dp(a, 4), 0, 0);
        capVal = Ui.text(a, "", 11.5f, Ui.ACCENT, true); capVal.setPadding(0, Ui.dp(a, 6), 0, 0); cap.addView(ct); cap.addView(capSub); cap.addView(capVal);
        LinearLayout sf = Ui.card(a); sf.setOnClickListener(v -> a.push(new EngineSettingsScreen(a))); sf.addView(new IconView(a, IconView.ANALYSIS, Ui.ACCENT, 24));
        TextView st = Ui.text(a, "STOCKFISH STATUS", 12, Ui.TEXT, true); st.setPadding(0, Ui.dp(a, 10), 0, 0); sfSub = Ui.text(a, "", 11.5f, Ui.TEXT2, false); sfSub.setPadding(0, Ui.dp(a, 4), 0, 0);
        sfVal = Ui.text(a, "", 11.5f, Ui.ACCENT, true); sfVal.setPadding(0, Ui.dp(a, 6), 0, 0); sf.addView(st); sf.addView(sfSub); sf.addView(sfVal);
        two.addView(cap, Ui.margins(Ui.weight(1), a, 0, 0, 6, 0)); two.addView(sf, Ui.margins(Ui.weight(1), a, 6, 0, 0, 0)); c.addView(two);

        c.addView(Ui.label(a, "Quick stats"));
        LinearLayout stats = Ui.hbox(a); stats.setBaselineAligned(false);
        stGames = stat(stats, "GAMES", 0); stMoves = stat(stats, "TOTAL MOVES", 6); stAcc = stat(stats, "AVG ACCURACY", 6); c.addView(stats);

        LinearLayout rh = Ui.hbox(a); rh.setPadding(0, Ui.dp(a, 18), 0, Ui.dp(a, 8)); TextView rt = Ui.text(a, "RECENT GAMES", 11.5f, Ui.TEXT2, true); rt.setLetterSpacing(0.08f); rt.setPadding(Ui.dp(a, 4), 0, 0, 0);
        TextView all = Ui.text(a, "VIEW ALL", 11.5f, Ui.ACCENT, true); all.setOnClickListener(v -> a.selectTab(MainActivity.LIBRARY)); rh.addView(rt, Ui.weight(1)); rh.addView(all); c.addView(rh);
        recent = Ui.vbox(a); c.addView(recent);
        return Ui.page(a, c);
    }

    private TextView stat(LinearLayout row, String label, int left) {
        LinearLayout card = Ui.card(a); TextView v = Ui.text(a, "-", 22, Ui.TEXT, true); TextView l = Ui.text(a, label, 9.5f, Ui.TEXT2, true); l.setLetterSpacing(0.06f); l.setPadding(0, Ui.dp(a, 6), 0, 0);
        card.addView(v); card.addView(l); row.addView(card, Ui.margins(Ui.weight(1), a, left, 0, 0, 0)); return v;
    }

    @Override void onShow() { GameStore.list(a, new android.os.Handler(android.os.Looper.getMainLooper()), l -> { games = l; fill(); }); }

    private void fill() {
        if (games == null || stGames == null) return;
        int moves = 0, accSum = 0, accN = 0; for (Game g : games) { moves += g.moves.size(); int ac = g.accuracy(); if (ac >= 0) { accSum += ac; accN++; } }
        stGames.setText("" + games.size()); stMoves.setText("" + moves); stAcc.setText(accN == 0 ? "-" : Math.round(accSum / (float) accN) + "%");
        recent.removeAllViews();
        if (games.isEmpty()) { TextView e = Ui.text(a, "No analysed games yet. Tap Start Analysis, then open a game in the Chess.com app.", 13, Ui.TEXT2, false); LinearLayout k = Ui.card(a); k.addView(e); recent.addView(k); return; }
        for (int i = 0; i < Math.min(3, games.size()); i++) {
            Game g = games.get(i); LinearLayout row = Ui.card(a); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout t = Ui.vbox(a); t.addView(Ui.text(a, g.title(), 14, Ui.TEXT, true));
            String moveLabel = g.mode.equals("Analysis") ? "moves rated" : "moves played";
            TextView s = Ui.text(a, g.moves.size() + " " + moveLabel + " \u00B7 " + g.mode, 12, Ui.TEXT2, false); s.setPadding(0, Ui.dp(a, 4), 0, 0); t.addView(s);
            row.addView(t, Ui.weight(1)); int ac = g.accuracy(); if (ac >= 0) row.addView(Ui.chip(a, ac + "% Accuracy", 0x2200D99A, Ui.ACCENT));
            row.setOnClickListener(v -> a.openGame(g)); recent.addView(row, Ui.margins(Ui.lp(-1, -2), a, 0, 0, 0, 8));
        }
    }

    @Override void refresh() {
        boolean run = Live.running;
        pill.setText(!engineOk ? "STOCKFISH \u00B7 MISSING" : run ? "STOCKFISH \u00B7 RUNNING" : "STOCKFISH \u00B7 READY");
        pill.setTextColor(engineOk ? Ui.ACCENT : Ui.RED); pill.setBackground(Ui.rounded(a, engineOk ? 0x2200D99A : 0x22E42024, 20, 0));
        if (!init || run != shownRunning) {
            init = true; shownRunning = run;
            startBox.setBackground(run ? Ui.rounded(a, Ui.CARD, 16, Ui.ACCENT) : Ui.rounded(a, Ui.ACCENT, 16, 0));
            startIcon.set(run ? IconView.CLOSE : IconView.CAPTURE, run ? Ui.ACCENT : 0xFF06241B);
            startLabel.setText(run ? "STOP ANALYSIS" : "START ANALYSIS"); startLabel.setTextColor(run ? Ui.ACCENT : 0xFF06241B);
            startSub.setText(run ? Live.status : "Scan board, capture screen, rate every move"); startSub.setTextColor(run ? Ui.TEXT2 : 0xFF0B4F3B);
        }
        if (run) startSub.setText(Live.status);
        capSub.setText(run ? "Live board tracking" : "Starts with analysis"); capVal.setText(run ? "\u25CF ACTIVE" : "\u25CB IDLE"); capVal.setTextColor(run ? Ui.ACCENT : Ui.TEXT2);
        sfSub.setText("Depth " + Prefs.depth(a) + " \u00B7 " + Prefs.threads(a) + " threads"); sfVal.setText(!engineOk ? "NOT INSTALLED" : run ? (Live.paused ? "\u25CF PAUSED" : "\u25CF ANALYSING") : "\u25CF READY");
        sfVal.setTextColor(!engineOk ? Ui.RED : Live.paused ? Ui.GOLD : Ui.ACCENT);
    }
}

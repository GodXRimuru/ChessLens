package com.chesslens.app;

import com.chesslens.R;
import com.chesslens.core.Fen;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.List;

final class HomeScreen extends Screen {
    private TextView startLabel, startSub, stGames, stMoves, stAcc;
    private LinearLayout startBox, recent;
    private IconView startIcon;
    private List<Game> games;
    private boolean engineOk, shownRunning, init;

    HomeScreen(MainActivity a) { super(a); }

    @Override View build() {
        engineOk = new File(a.getApplicationInfo().nativeLibraryDir, "libstockfish.so").exists();
        LinearLayout c = Ui.vbox(a);
        LinearLayout head = Ui.hbox(a);
        ImageView logo = new ImageView(a); logo.setImageResource(R.drawable.logo_mark);
        head.addView(logo, Ui.lp(Ui.dp(a, 30), Ui.dp(a, 30)));
        TextView name = Ui.text(a, "ChessLens", 19, Ui.TEXT, true);
        name.setPadding(Ui.dp(a, 8), 0, 0, 0); head.addView(name, Ui.weight(1));
        IconView profile = new IconView(a, IconView.PROFILE, Ui.TEXT2, 23);
        profile.setPadding(Ui.dp(a, 2), 0, Ui.dp(a, 2), 0);
        profile.setOnClickListener(v -> a.selectTab(MainActivity.PROFILE));
        head.addView(profile, Ui.margins(Ui.lp(Ui.dp(a, 34), Ui.dp(a, 34)), a, 0, 0, 6, 0));
        TextView importPgn = Ui.chip(a, "IMPORT PGN", 0x2229A77A, Ui.ACCENT);
        importPgn.setTextSize(10); importPgn.setOnClickListener(v -> a.choosePgnImport());
        head.addView(importPgn); head.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 8)); c.addView(head);

        TextView eyebrow = Ui.text(a, "PLAY  \u00B7  REVIEW  \u00B7  IMPROVE", 10.5f, Ui.ACCENT, true);
        eyebrow.setLetterSpacing(0.1f); eyebrow.setPadding(Ui.dp(a, 2), Ui.dp(a, 8), 0, 0); c.addView(eyebrow);
        TextView headline = Ui.text(a, "Every move,\nunderstood.", 27, Ui.TEXT, true);
        headline.setPadding(Ui.dp(a, 2), Ui.dp(a, 6), 0, Ui.dp(a, 16)); c.addView(headline);

        startBox = new LinearLayout(a); startBox.setOrientation(LinearLayout.HORIZONTAL);
        startBox.setGravity(Gravity.CENTER_VERTICAL); startBox.setPadding(Ui.dp(a, 16), Ui.dp(a, 15), Ui.dp(a, 15), Ui.dp(a, 15));
        startIcon = new IconView(a, IconView.CAPTURE, Ui.ACCENT, 30); startBox.addView(startIcon);
        LinearLayout startCopy = Ui.vbox(a); startCopy.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
        startLabel = Ui.text(a, "START ANALYSIS", 14, Ui.TEXT, true); startLabel.setLetterSpacing(0.04f);
        startSub = Ui.text(a, "Scan board, capture screen, rate every move", 11.5f, Ui.TEXT2, false);
        startSub.setPadding(0, Ui.dp(a, 4), 0, 0); startCopy.addView(startLabel); startCopy.addView(startSub);
        startBox.addView(startCopy, Ui.weight(1));
        FrameLayout launch = new FrameLayout(a); launch.setBackground(Ui.rounded(a, Ui.ACCENT, 22, 0));
        launch.addView(new IconView(a, IconView.PLAY, 0xFF06241B, 22), new FrameLayout.LayoutParams(-1, -1));
        startBox.addView(launch, Ui.lp(Ui.dp(a, 40), Ui.dp(a, 40)));
        startBox.setOnClickListener(v -> { if (Live.running) a.stopAnalysis(); else a.startAnalysis(); refresh(); });
        c.addView(startBox, Ui.margins(Ui.lp(-1, -2), a, 0, 0, 0, 10));

        LinearLayout actions = Ui.hbox(a); actions.setBaselineAligned(false);
        actions.addView(actionCard(IconView.PLAY, "PLAY VS STOCKFISH", "Build your strength", v -> a.push(new PlayScreen(a))),
                Ui.margins(Ui.weight(1), a, 0, 0, 5, 0));
        actions.addView(actionCard(IconView.CHECK, "PLAY VS BOTS", "Pick a personality", v -> a.push(new BotsScreen(a))),
                Ui.margins(Ui.weight(1), a, 5, 0, 0, 0));
        c.addView(actions);

        LinearLayout puzzle = Ui.card(a); puzzle.setOrientation(LinearLayout.HORIZONTAL); puzzle.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout puzzleCopy = Ui.vbox(a); puzzleCopy.addView(Ui.text(a, "DAILY CHESS PUZZLE", 11, Ui.TEXT, true));
        TextView puzzleHint = Ui.text(a, "Find the winning move", 11.5f, Ui.TEXT2, false);
        puzzleHint.setPadding(0, Ui.dp(a, 5), 0, 0); puzzleCopy.addView(puzzleHint);
        TextView puzzleAction = Ui.text(a, "Solve today\u2019s puzzle  \u203A", 10.5f, Ui.ACCENT, true);
        puzzleAction.setPadding(0, Ui.dp(a, 7), 0, 0); puzzleCopy.addView(puzzleAction);
        puzzle.addView(puzzleCopy, Ui.weight(1));
        BoardView mini = new BoardView(a); mini.setCoords(false); mini.set(Fen.START, false, -1, -1, -1);
        puzzle.addView(mini, Ui.lp(Ui.dp(a, 72), Ui.dp(a, 72)));
        puzzle.setOnClickListener(v -> a.selectTab(MainActivity.TRAINING));
        c.addView(puzzle, Ui.margins(Ui.lp(-1, -2), a, 0, 10, 0, 0));

        c.addView(Ui.label(a, "Quick stats"));
        LinearLayout stats = Ui.hbox(a); stats.setBaselineAligned(false);
        stGames = stat(stats, "GAMES", 0); stMoves = stat(stats, "TOTAL MOVES", 5); stAcc = stat(stats, "AVG ACCURACY", 5);
        c.addView(stats);

        LinearLayout recentHead = Ui.hbox(a); recentHead.setPadding(0, Ui.dp(a, 16), 0, Ui.dp(a, 8));
        TextView recentTitle = Ui.text(a, "RECENT GAMES", 11, Ui.TEXT2, true); recentTitle.setLetterSpacing(0.08f);
        recentHead.addView(recentTitle, Ui.weight(1));
        TextView openings = Ui.text(a, "OPENINGS", 10, Ui.ACCENT, true);
        openings.setPadding(0, 0, Ui.dp(a, 12), 0); openings.setOnClickListener(v -> a.push(new OpeningsScreen(a)));
        TextView all = Ui.text(a, "VIEW ALL", 10, Ui.ACCENT, true);
        all.setOnClickListener(v -> a.push(new LibraryScreen(a)));
        recentHead.addView(openings); recentHead.addView(all); c.addView(recentHead);
        recent = Ui.vbox(a); c.addView(recent);
        return Ui.page(a, c);
    }

    private LinearLayout actionCard(int icon, String title, String subtitle, View.OnClickListener click) {
        LinearLayout card = Ui.card(a); card.setOnClickListener(click);
        card.addView(new IconView(a, icon, Ui.ACCENT, 21));
        TextView name = Ui.text(a, title, 10.5f, Ui.TEXT, true); name.setPadding(0, Ui.dp(a, 9), 0, 0); card.addView(name);
        TextView sub = Ui.text(a, subtitle, 10, Ui.TEXT2, false); sub.setPadding(0, Ui.dp(a, 4), 0, 0); card.addView(sub);
        return card;
    }

    private TextView stat(LinearLayout row, String label, int left) {
        LinearLayout card = Ui.card(a); card.setPadding(Ui.dp(a, 11), Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12));
        TextView value = Ui.text(a, "\u2014", 20, Ui.TEXT, true);
        TextView l = Ui.text(a, label, 9, Ui.TEXT2, true); l.setLetterSpacing(0.04f); l.setPadding(0, Ui.dp(a, 5), 0, 0);
        card.addView(value); card.addView(l); row.addView(card, Ui.margins(Ui.weight(1), a, left, 0, 0, 0));
        return value;
    }

    @Override void onShow() {
        GameStore.list(a, new android.os.Handler(android.os.Looper.getMainLooper()), list -> { games = list; fill(); });
    }

    private void fill() {
        if (games == null || stGames == null) return;
        int moves = 0, accSum = 0, accN = 0;
        for (Game g : games) {
            moves += g.moves.size(); int accuracy = g.accuracy();
            if (accuracy >= 0) { accSum += accuracy; accN++; }
        }
        stGames.setText(String.valueOf(games.size())); stMoves.setText(String.valueOf(moves));
        stAcc.setText(accN == 0 ? "\u2014" : Math.round(accSum / (float) accN) + "%");
        recent.removeAllViews();
        if (games.isEmpty()) {
            LinearLayout empty = Ui.card(a);
            empty.addView(Ui.text(a, "Your recent games will appear here.", 13, Ui.TEXT2, false));
            recent.addView(empty); return;
        }
        for (int i = 0; i < Math.min(2, games.size()); i++) {
            Game game = games.get(i); LinearLayout row = Ui.card(a);
            row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
            TextView chess = Ui.text(a, "\u265F", 22, Ui.TEXT2, true); row.addView(chess);
            LinearLayout copy = Ui.vbox(a); copy.setPadding(Ui.dp(a, 10), 0, Ui.dp(a, 6), 0);
            copy.addView(Ui.text(a, game.title(), 12.5f, Ui.TEXT, true));
            TextView sub = Ui.text(a, game.moves.size() + " moves  \u00B7  " + game.mode, 10.5f, Ui.TEXT2, false);
            sub.setPadding(0, Ui.dp(a, 4), 0, 0); copy.addView(sub); row.addView(copy, Ui.weight(1));
            int accuracy = game.accuracy();
            String result = resultLabel(game);
            row.addView(Ui.chip(a, result, result.equals("WIN") ? 0x2229A77A : result.equals("LOSS") ? 0x22E46B67 : Ui.BG2,
                    result.equals("WIN") ? Ui.ACCENT : result.equals("LOSS") ? Ui.RED : Ui.TEXT2));
            if (accuracy >= 0) {
                TextView score = Ui.text(a, accuracy + "%", 11, Ui.ACCENT, true);
                score.setPadding(Ui.dp(a, 8), 0, 0, 0); row.addView(score);
            }
            row.setOnClickListener(v -> a.openGame(game));
            recent.addView(row, Ui.margins(Ui.lp(-1, -2), a, 0, 0, 0, 7));
        }
    }

    private String resultLabel(Game game) {
        String result = game.result.toLowerCase(java.util.Locale.ROOT);
        if (result.startsWith("draw")) return "DRAW";
        if (result.startsWith("white wins")) return game.userWhite ? "WIN" : "LOSS";
        if (result.startsWith("black wins")) return game.userWhite ? "LOSS" : "WIN";
        return "LIVE";
    }

    @Override void refresh() {
        boolean running = Live.running;
        if (!init || running != shownRunning) {
            init = true; shownRunning = running;
            startBox.setBackground(running
                    ? Ui.rounded(a, Ui.CARD, 16, Ui.BORDER)
                    : new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                            new int[]{0xFF126348, 0xFF103D30}));
            startIcon.set(running ? IconView.PAUSE : IconView.CAPTURE, Ui.ACCENT);
            startLabel.setText(running ? "ANALYSIS RUNNING" : "START ANALYSIS");
            startSub.setTextColor(Ui.TEXT2);
        }
        startSub.setText(!engineOk ? "Stockfish is not installed"
                : running ? Live.status : "Scan board, capture screen, rate every move");
        startLabel.setTextColor(running ? Ui.ACCENT : Ui.TEXT);
    }
}

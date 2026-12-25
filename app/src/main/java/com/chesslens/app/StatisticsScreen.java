package com.chesslens.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Real local-game statistics calculated from GameStore. */
final class StatisticsScreen extends Screen {
    private static final String[] SECTIONS = {"Overview", "Openings", "Quality"};
    private LinearLayout content;
    private List<Game> games = Collections.emptyList();
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private int section;

    StatisticsScreen(MainActivity a) { super(a); }

    @Override View build() {
        LinearLayout root = Ui.vbox(a);
        root.addView(Ui.topBar(a, "Statistics", null, null));
        content = Ui.vbox(a); root.addView(Ui.page(a, content), new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    @Override void onShow() { GameStore.list(a, main, list -> { games = list; render(); }); }

    private void render() {
        if (content == null) return;
        content.removeAllViews();
        content.addView(sectionTabs());
        Metrics m = summarize();
        if (section == 1) {
            addOpenings(m);
        } else if (section == 2) {
            content.addView(Ui.label(a, "Game quality"));
            content.addView(qualityCard(m));
        } else {
            addOverview(m);
        }
    }

    private View sectionTabs() {
        LinearLayout row = Ui.hbox(a);
        row.setBackground(Ui.rounded(a, Ui.BG2, 12, Ui.BORDER));
        row.setPadding(Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3));
        for (int i = 0; i < SECTIONS.length; i++) {
            final int index = i;
            TextView tab = Ui.text(a, SECTIONS[i], 11.5f, i == section ? Ui.TEXT : Ui.TEXT2, true);
            tab.setGravity(Gravity.CENTER); tab.setPadding(0, Ui.dp(a, 9), 0, Ui.dp(a, 9));
            tab.setBackground(Ui.rounded(a, i == section ? Ui.CARD : 0x00000000, 9, i == section ? Ui.BORDER : 0));
            tab.setOnClickListener(v -> { section = index; render(); });
            row.addView(tab, Ui.weight(1));
        }
        return row;
    }

    private Metrics summarize() {
        Metrics m = new Metrics();
        Map<String, OpeningStats> openingMap = new HashMap<>();
        for (Game game : games) {
            m.moves += game.moves.size();
            int acc = game.accuracy();
            if (acc >= 0) { m.accuracySum += acc; m.accuracyCount++; }
            m.brilliant += game.count("Brilliant");
            m.great += game.count("Great");
            m.accurate += game.count("Best") + game.count("Excellent") + game.count("Good") + game.count("Book");
            m.inaccuracies += game.count("Inaccuracy");
            m.mistakes += game.count("Mistake") + game.count("Miss");
            m.blunders += game.count("Blunder");
            String result = game.result.toLowerCase(Locale.ROOT);
            boolean whiteWin = result.startsWith("white wins");
            boolean blackWin = result.startsWith("black wins");
            boolean draw = result.startsWith("draw");
            if (whiteWin || blackWin) {
                if ((game.userWhite && whiteWin) || (!game.userWhite && blackWin)) m.wins++;
                else m.losses++;
            } else if (draw) m.draws++;

            if (!game.opening.isEmpty() && (whiteWin || blackWin || draw)) {
                OpeningStats stats = openingMap.computeIfAbsent(game.opening, key -> new OpeningStats());
                stats.games++;
                if ((game.userWhite && whiteWin) || (!game.userWhite && blackWin)) stats.wins++;
                else if (draw) stats.draws++;
                else if (whiteWin || blackWin) stats.losses++;
            }
        }
        m.completed = m.wins + m.losses + m.draws;
        m.winPct = m.completed == 0 ? 0 : Math.round(100f * m.wins / m.completed);
        m.openings = new ArrayList<>(openingMap.entrySet());
        m.openings.sort((x, y) -> Integer.compare(y.getValue().winRate(), x.getValue().winRate()));
        return m;
    }

    private void addOverview(Metrics m) {
        content.addView(Ui.label(a, "Premium stats"));
        LinearLayout premium = Ui.card(a);
        LinearLayout summary = Ui.hbox(a);
        summary.setGravity(Gravity.CENTER_VERTICAL);
        summary.addView(new WinDonut(a, m.winPct, m.completed),
                Ui.margins(Ui.lp(Ui.dp(a, 92), Ui.dp(a, 92)), a, 0, 0, 14, 0));
        LinearLayout results = Ui.vbox(a);
        results.addView(Ui.text(a, "WIN RATE", 10, Ui.TEXT2, true));
        results.addView(Ui.text(a, m.completed == 0 ? "No completed games" : m.winPct + "% wins", 16, Ui.TEXT, true));
        results.addView(new ResultBar(a, m.wins, m.losses, m.draws),
                Ui.margins(Ui.lp(-1, Ui.dp(a, 8)), a, 0, 10, 0, 0));
        TextView legend = Ui.text(a, m.wins + " wins   " + m.losses + " losses   " + m.draws + " draws", 10, Ui.TEXT2, false);
        legend.setPadding(0, Ui.dp(a, 5), 0, 0); results.addView(legend);
        summary.addView(results, Ui.weight(1)); premium.addView(summary);

        LinearLayout badges = Ui.hbox(a); badges.setBaselineAligned(false);
        badges.addView(metric("Games", String.valueOf(games.size()), null), Ui.margins(Ui.weight(1), a, 0, 12, 4, 0));
        badges.addView(metric("Avg accuracy", m.accuracyCount == 0 ? "\u2014" : Math.round(m.accuracySum / (float) m.accuracyCount) + "%", null),
                Ui.margins(Ui.weight(1), a, 4, 12, 4, 0));
        badges.addView(metric("Best rating", "\u2014", "Not tracked"), Ui.margins(Ui.weight(1), a, 4, 12, 0, 0));
        premium.addView(badges); content.addView(premium);

        content.addView(Ui.label(a, "Game quality"));
        content.addView(qualityCard(m));
        content.addView(Ui.label(a, "Best openings"));
        addOpeningRows(m, 3);
    }

    private View metric(String label, String value, String hint) {
        LinearLayout card = Ui.card(a); card.setGravity(Gravity.CENTER);
        card.setPadding(Ui.dp(a, 6), Ui.dp(a, 9), Ui.dp(a, 6), Ui.dp(a, 9));
        card.addView(Ui.text(a, value, 16, Ui.TEXT, true));
        TextView caption = Ui.text(a, label, 9, Ui.TEXT2, true);
        caption.setGravity(Gravity.CENTER); caption.setPadding(0, Ui.dp(a, 4), 0, 0); card.addView(caption);
        if (hint != null) {
            TextView note = Ui.text(a, hint, 8, Ui.TEXT2, false); note.setGravity(Gravity.CENTER);
            note.setPadding(0, Ui.dp(a, 3), 0, 0); card.addView(note);
        }
        return card;
    }

    private LinearLayout qualityCard(Metrics m) {
        LinearLayout card = Ui.card(a);
        int max = Math.max(1, Math.max(m.brilliant, Math.max(m.great, Math.max(m.accurate,
                Math.max(m.inaccuracies, Math.max(m.mistakes, m.blunders))))));
        addQualityRow(card, "Brilliant", m.brilliant, max, 0xFF35C8B5);
        addQualityRow(card, "Great", m.great, max, 0xFF4B9BD4);
        addQualityRow(card, "Accurate", m.accurate, max, 0xFF92BF62);
        addQualityRow(card, "Inaccuracies", m.inaccuracies, max, 0xFFE3B75D);
        addQualityRow(card, "Mistakes", m.mistakes, max, 0xFFE68A56);
        addQualityRow(card, "Blunders", m.blunders, max, Ui.RED);
        return card;
    }

    private void addQualityRow(LinearLayout card, String label, int count, int max, int color) {
        LinearLayout row = Ui.hbox(a); row.setPadding(0, Ui.dp(a, 5), 0, Ui.dp(a, 5));
        TextView name = Ui.text(a, label, 10.5f, Ui.TEXT2, false);
        row.addView(name, Ui.lp(Ui.dp(a, 86), -2));
        ProgressBar progress = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(max); progress.setProgress(count);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(color));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF27322E));
        row.addView(progress, Ui.margins(Ui.weight(1), a, 4, 0, 8, 0));
        TextView value = Ui.text(a, String.valueOf(count), 10, Ui.TEXT, true); value.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        row.addView(value, Ui.lp(Ui.dp(a, 24), -2)); card.addView(row);
    }

    private void addOpenings(Metrics m) {
        content.addView(Ui.label(a, "Opening performance"));
        if (m.openings.isEmpty()) {
            content.addView(emptyCard("Opening statistics appear after analyzed games are saved."));
            return;
        }
        addOpeningRows(m, m.openings.size());
    }

    private void addOpeningRows(Metrics m, int limit) {
        if (m.openings.isEmpty()) {
            content.addView(emptyCard("Opening statistics appear after analyzed games are saved."));
            return;
        }
        for (int i = 0; i < Math.min(limit, m.openings.size()); i++) {
            Map.Entry<String, OpeningStats> entry = m.openings.get(i);
            OpeningStats stats = entry.getValue();
            LinearLayout row = Ui.card(a); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
            TextView piece = Ui.text(a, "\u265E", 24, Ui.ACCENT, true);
            row.addView(piece, Ui.margins(Ui.lp(Ui.dp(a, 34), Ui.dp(a, 34)), a, 0, 0, 10, 0));
            LinearLayout copy = Ui.vbox(a); copy.addView(Ui.text(a, entry.getKey(), 12, Ui.TEXT, true));
            TextView sub = Ui.text(a, stats.games + " games  \u00B7  " + stats.wins + "W " + stats.losses + "L " + stats.draws + "D", 10, Ui.TEXT2, false);
            sub.setPadding(0, Ui.dp(a, 4), 0, 0); copy.addView(sub); row.addView(copy, Ui.weight(1));
            row.addView(Ui.text(a, stats.winRate() + "%", 12, Ui.ACCENT, true));
            content.addView(row, Ui.margins(Ui.lp(-1, -2), a, 0, 0, 0, 7));
        }
    }

    private View emptyCard(String message) {
        LinearLayout card = Ui.card(a); card.addView(Ui.text(a, message, 12, Ui.TEXT2, false)); return card;
    }

    private static final class Metrics {
        int wins, losses, draws, completed, winPct, moves, accuracySum, accuracyCount;
        int brilliant, great, accurate, inaccuracies, mistakes, blunders;
        List<Map.Entry<String, OpeningStats>> openings = Collections.emptyList();
    }

    private static final class OpeningStats {
        int games, wins, losses, draws;
        int winRate() { return games == 0 ? 0 : Math.round(100f * wins / games); }
    }

    private static final class WinDonut extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int percent, completed;
        WinDonut(Context context, int percent, int completed) { super(context); this.percent = percent; this.completed = completed; }
        @Override protected void onDraw(Canvas canvas) {
            float stroke = Ui.dp(getContext(), 7);
            float inset = stroke / 2 + Ui.dp(getContext(), 2);
            RectF ring = new RectF(inset, inset, getWidth() - inset, getHeight() - inset);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(stroke); paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0xFF26342E); canvas.drawArc(ring, -90, 360, false, paint);
            paint.setColor(Ui.ACCENT); canvas.drawArc(ring, -90, 3.6f * percent, false, paint);
            paint.setStyle(Paint.Style.FILL); paint.setTextAlign(Paint.Align.CENTER); paint.setColor(Ui.TEXT);
            paint.setTypeface(Ui.BOLD); paint.setTextSize(Ui.dp(getContext(), 19));
            canvas.drawText(completed == 0 ? "\u2014" : percent + "%", getWidth() / 2f, getHeight() / 2f + Ui.dp(getContext(), 3), paint);
            paint.setColor(Ui.TEXT2); paint.setTypeface(Ui.MEDIUM); paint.setTextSize(Ui.dp(getContext(), 7));
            canvas.drawText("WIN RATE", getWidth() / 2f, getHeight() / 2f + Ui.dp(getContext(), 17), paint);
        }
    }

    private static final class ResultBar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int wins, losses, draws;
        ResultBar(Context context, int wins, int losses, int draws) { super(context); this.wins = wins; this.losses = losses; this.draws = draws; }
        @Override protected void onMeasure(int width, int height) {
            setMeasuredDimension(MeasureSpec.getSize(width), Ui.dp(getContext(), 8));
        }
        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), radius = h / 2f;
            paint.setColor(0xFF26342E); canvas.drawRoundRect(0, 0, w, h, radius, radius, paint);
            int total = wins + losses + draws; if (total == 0) return;
            float winWidth = w * wins / total, lossWidth = w * losses / total;
            paint.setColor(Ui.ACCENT); canvas.drawRoundRect(0, 0, winWidth, h, radius, radius, paint);
            paint.setColor(Ui.RED); canvas.drawRect(winWidth, 0, winWidth + lossWidth, h, paint);
            paint.setColor(Ui.GOLD); canvas.drawRoundRect(winWidth + lossWidth, 0, w, h, radius, radius, paint);
        }
    }
}

package com.chesslens.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Real local-game statistics calculated from GameStore. */
final class StatisticsScreen extends Screen {
    private LinearLayout content;
    private List<Game> games = Collections.emptyList();
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());

    StatisticsScreen(MainActivity a) { super(a); }

    @Override View build() {
        LinearLayout root = Ui.vbox(a); root.addView(Ui.topBar(a, "Statistics", a::pop, null));
        content = Ui.vbox(a); root.addView(Ui.page(a, content), new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    @Override void onShow() { GameStore.list(a, main, list -> { games = list; render(); }); }

    private void render() {
        content.removeAllViews();
        int wins = 0, losses = 0, draws = 0, moves = 0, mistakes = 0, blunders = 0, inaccuracies = 0, accSum = 0, accN = 0;
        Map<String, OpeningStats> openings = new HashMap<>();
        for (Game g : games) {
            moves += g.moves.size();
            mistakes += g.count("Mistake");
            blunders += g.count("Blunder");
            inaccuracies += g.count("Inaccuracy");
            int acc = g.accuracy(); if (acc >= 0) { accSum += acc; accN++; }
            String r = g.result.toLowerCase(Locale.ROOT);
            if (r.startsWith("white wins") || r.startsWith("black wins")) {
                if ((g.userWhite && r.startsWith("white")) || (!g.userWhite && r.startsWith("black"))) wins++; else losses++;
            } else if (r.startsWith("draw")) draws++;
            if (!g.opening.isEmpty()) {
                OpeningStats os = openings.get(g.opening); if (os == null) { os = new OpeningStats(); openings.put(g.opening, os); }
                os.games++;
                if ((g.userWhite && r.startsWith("white")) || (!g.userWhite && r.startsWith("black"))) os.wins++;
                else if (r.startsWith("draw")) os.draws++;
                else os.losses++;
            }
        }
        int total = games.size(), winPct = total == 0 ? 0 : Math.round(100f * wins / total);
        content.addView(Ui.label(a, "Overview"));
        LinearLayout cards = Ui.hbox(a);
        cards.addView(statCard("GAMES", "" + total), Ui.margins(Ui.weight(1), a, 0, 0, 4, 0));
        cards.addView(statCard("WIN RATE", winPct + "%"), Ui.margins(Ui.weight(1), a, 4, 0, 4, 0));
        cards.addView(statCard("AVG ACC", accN == 0 ? "-" : Math.round(accSum / (float) accN) + "%"), Ui.margins(Ui.weight(1), a, 4, 0, 0, 0));
        content.addView(cards);

        content.addView(Ui.label(a, "Results"));
        LinearLayout result = Ui.card(a);
        result.addView(Ui.text(a, wins + " wins  \u00B7  " + losses + " losses  \u00B7  " + draws + " draws", 14, Ui.TEXT, true));
        result.addView(new ResultBar(a, wins, losses, draws)); content.addView(result);

        content.addView(Ui.label(a, "Game quality"));
        LinearLayout quality = Ui.card(a);
        quality.addView(Ui.text(a, moves + " total moves", 14, Ui.TEXT, true));
        quality.addView(Ui.text(a, blunders + " blunders  \u00B7  " + mistakes + " mistakes  \u00B7  " + inaccuracies + " inaccuracies", 12, Ui.TEXT2, false));
        quality.addView(Ui.text(a, "Average game length: " + (total == 0 ? "-" : (moves / total) + " moves"), 12, Ui.TEXT2, false));
        content.addView(quality);

        content.addView(Ui.label(a, "Best opening performance"));
        List<Map.Entry<String, OpeningStats>> entries = new ArrayList<>(openings.entrySet());
        Collections.sort(entries, (x, y) -> Integer.compare(y.getValue().performance(), x.getValue().performance()));
        if (entries.isEmpty()) content.addView(Ui.text(a, "Opening statistics appear after games are saved.", 12, Ui.TEXT2, false));
        for (int i = 0; i < Math.min(8, entries.size()); i++) {
            Map.Entry<String, OpeningStats> e = entries.get(i); OpeningStats os = e.getValue();
            LinearLayout card = Ui.card(a); card.addView(Ui.text(a, e.getKey(), 13, Ui.TEXT, true));
            int pct = os.games == 0 ? 0 : Math.round(100f * (os.wins + os.draws * 0.5f) / os.games);
            card.addView(Ui.text(a, os.games + " games  \u00B7  " + pct + "% score  \u00B7  " + os.wins + "W " + os.losses + "L " + os.draws + "D", 12, Ui.TEXT2, false));
            content.addView(card, Ui.margins(Ui.lp(-1, -2), a, 0, 0, 0, 8));
        }
    }

    private LinearLayout statCard(String label, String value) {
        LinearLayout card = Ui.card(a); card.setGravity(android.view.Gravity.CENTER);
        card.addView(Ui.text(a, value, 20, Ui.TEXT, true)); TextView l = Ui.text(a, label, 9.5f, Ui.TEXT2, true); l.setPadding(0, Ui.dp(a, 5), 0, 0); card.addView(l); return card;
    }

    private static final class OpeningStats {
        int games, wins, losses, draws;
        int performance() { return games == 0 ? 0 : Math.round(100 * (wins + draws) / (float) games); }
    }

    private static final class ResultBar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final int wins, losses, draws;
        ResultBar(Context c, int w, int l, int d) { super(c); wins = w; losses = l; draws = d; }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 18)); }
        @Override protected void onDraw(Canvas canvas) {
            int total = wins + losses + draws; if (total == 0) { paint.setColor(Ui.BORDER); canvas.drawRoundRect(0, 0, getWidth(), getHeight(), 9, 9, paint); return; }
            float w = getWidth(), x = 0;
            float[] vals = {w * wins / total, w * losses / total, w * draws / total}; int[] cols = {Ui.ACCENT, Ui.RED, Ui.GOLD};
            for (int i = 0; i < 3; i++) { paint.setColor(cols[i]); canvas.drawRect(x, 0, x + vals[i], getHeight(), paint); x += vals[i]; }
        }
    }
}

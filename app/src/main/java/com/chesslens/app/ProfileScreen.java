package com.chesslens.app;

import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Local player profile with no account or network dependency. */
final class ProfileScreen extends Screen {
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private TextView games, winRate, accuracy, favourite, activity;
    private EditText name;

    ProfileScreen(MainActivity a) { super(a); }

    @Override View build() {
        LinearLayout root = Ui.vbox(a); root.addView(Ui.topBar(a, "Profile", a::pop, null));
        LinearLayout c = Ui.vbox(a);
        c.addView(Ui.label(a, "Player"));
        LinearLayout person = Ui.card(a); person.setOrientation(LinearLayout.HORIZONTAL); person.setGravity(Gravity.CENTER_VERTICAL);
        com.chesslens.app.IconView avatar = new com.chesslens.app.IconView(a, com.chesslens.app.IconView.SETTINGS, Ui.ACCENT, 44); person.addView(avatar);
        LinearLayout fields = Ui.vbox(a); fields.setPadding(Ui.dp(a, 12), 0, 0, 0);
        name = new EditText(a); name.setText(Prefs.playerName(a)); name.setTextColor(Ui.TEXT); name.setTextSize(18); name.setTypeface(Ui.BOLD);
        name.setBackground(null); name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS); name.setSingleLine(true); fields.addView(name);
        person.addView(fields, Ui.weight(1)); c.addView(person);
        c.addView(Ui.button(a, "Save display name", true, v -> { Prefs.sp(a).edit().putString(Prefs.PLAYER_NAME, name.getText().toString().trim()).apply(); Toast.makeText(a, "Profile saved", Toast.LENGTH_SHORT).show(); }), Ui.margins(Ui.lp(-1, -2), a, 0, 10, 0, 0));

        c.addView(Ui.label(a, "Performance"));
        LinearLayout stats = Ui.hbox(a);
        games = stat(stats, "GAMES"); winRate = stat(stats, "WIN RATE"); accuracy = stat(stats, "AVG ACC"); c.addView(stats);
        favourite = Ui.text(a, "Favourite opening: -", 13, Ui.TEXT, true); favourite.setPadding(0, Ui.dp(a, 14), 0, 0); c.addView(favourite);
        activity = Ui.text(a, "Recent activity: -", 13, Ui.TEXT2, false); activity.setPadding(0, Ui.dp(a, 8), 0, 0); c.addView(activity);

        c.addView(Ui.label(a, "Training"));
        int total = Prefs.num(a, "puzzle_total", 0), streak = Prefs.num(a, "puzzle_streak", 0);
        LinearLayout training = Ui.card(a); training.addView(Ui.text(a, total + " puzzles solved", 15, Ui.TEXT, true));
        training.addView(Ui.text(a, streak + " day streak", 13, Ui.GOLD, false)); c.addView(training);
        root.addView(Ui.page(a, c), new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    private TextView stat(LinearLayout row, String label) {
        LinearLayout card = Ui.card(a); TextView value = Ui.text(a, "-", 20, Ui.TEXT, true);
        TextView l = Ui.text(a, label, 9.5f, Ui.TEXT2, true); l.setPadding(0, Ui.dp(a, 5), 0, 0); card.addView(value); card.addView(l);
        row.addView(card, Ui.margins(Ui.weight(1), a, 0, 0, 6, 0)); return value;
    }

    @Override void onShow() { GameStore.list(a, main, this::fill); }
    private void fill(List<Game> all) {
        int wins = 0, accSum = 0, accN = 0; Map<String, Integer> counts = new HashMap<>(); Game recent = all.isEmpty() ? null : all.get(0);
        for (Game g : all) {
            String r = g.result.toLowerCase(Locale.ROOT);
            if ((g.userWhite && r.startsWith("white wins")) || (!g.userWhite && r.startsWith("black wins"))) wins++;
            int acc = g.accuracy(); if (acc >= 0) { accSum += acc; accN++; }
            if (!g.opening.isEmpty()) counts.put(g.opening, counts.getOrDefault(g.opening, 0) + 1);
        }
        games.setText("" + all.size()); winRate.setText(all.isEmpty() ? "-" : Math.round(100f * wins / all.size()) + "%");
        accuracy.setText(accN == 0 ? "-" : Math.round(accSum / (float) accN) + "%");
        String fav = "-"; int max = 0; for (Map.Entry<String, Integer> e : counts.entrySet()) if (e.getValue() > max) { max = e.getValue(); fav = e.getKey(); }
        favourite.setText("Favourite opening: " + fav);
        activity.setText(recent == null ? "Recent activity: no saved games" : "Recent activity: " + recent.title() + " \u00B7 " + recent.result);
    }
}

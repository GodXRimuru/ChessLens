package com.chesslens.app;

import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.chesslens.core.Openings;

import java.util.ArrayList;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

/** Offline opening explorer with a private, persistent repertoire. */
final class OpeningsScreen extends Screen {
    private LinearLayout list; private Openings openings; private String query = ""; private int side = 0;
    private final Handler main = new Handler(Looper.getMainLooper());

    OpeningsScreen(MainActivity a) { super(a); }

    @Override View build() {
        LinearLayout root = Ui.vbox(a); root.addView(Ui.topBar(a, "Opening Explorer", a::pop, null));
        try { openings = Openings.load(a.getAssets().open("openings.txt")); } catch (Exception e) { openings = null; }

        LinearLayout head = Ui.vbox(a); head.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 16), Ui.dp(a, 8));
        LinearLayout sb = Ui.hbox(a); sb.setBackground(Ui.rounded(a, Ui.CARD, 12, Ui.BORDER)); sb.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 6), 0);
        EditText search = new EditText(a); search.setHint("Search ECO, opening or variation"); search.setHintTextColor(Ui.TEXT2); search.setTextColor(Ui.TEXT);
        search.setBackground(null); search.setSingleLine(true); search.setTextSize(14); search.setPadding(Ui.dp(a, 8), Ui.dp(a, 13), Ui.dp(a, 8), Ui.dp(a, 13));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
            public void onTextChanged(CharSequence s, int x, int y, int z) { query = s.toString().trim().toLowerCase(Locale.ROOT); render(); }
            public void afterTextChanged(Editable s) {}
        });
        sb.addView(search, Ui.weight(1)); head.addView(sb);
        head.addView(Ui.segRow(a, "Repertoire side", new String[]{"All", "White", "Black"}, side, i -> { side = i; render(); }));
        root.addView(head);

        list = Ui.vbox(a); root.addView(Ui.page(a, list), new LinearLayout.LayoutParams(-1, 0, 1));
        render();
        return root;
    }

    private void render() {
        if (list == null) return;
        list.removeAllViews();
        list.addView(Ui.label(a, "Personal repertoire"));
        JSONArray repertoire = readRepertoire();
        if (repertoire.length() == 0) {
            LinearLayout empty = Ui.card(a); empty.addView(Ui.text(a, "No saved repertoire lines", 14, Ui.TEXT, true));
            empty.addView(Ui.text(a, "Save an opening below to build a repeatable White or Black repertoire.", 12, Ui.TEXT2, false));
            list.addView(empty);
        } else {
            for (int i = 0; i < repertoire.length(); i++) {
                JSONObject r = repertoire.optJSONObject(i); if (r == null) continue;
                LinearLayout card = Ui.card(a); card.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
                card.addView(Ui.text(a, r.optString("name"), 14, Ui.TEXT, true));
                card.addView(Ui.text(a, r.optString("side") + " \u00B7 " + r.optString("moves"), 12, Ui.TEXT2, false));
                int index = i;
                card.setOnLongClickListener(v -> { confirmRemove(index); return true; });
                list.addView(card, Ui.margins(Ui.lp(-1, -2), a, 0, 0, 0, 8));
            }
        }

        list.addView(Ui.label(a, "Known opening lines"));
        if (openings == null) { list.addView(Ui.text(a, "Opening data could not be loaded.", 13, Ui.RED, false)); return; }
        int shown = 0;
        for (Openings.Info info : openings.all()) {
            String hay = (info.eco + " " + info.name + " " + info.variation + " " + info.moves).toLowerCase(Locale.ROOT);
            if (!query.isEmpty() && hay.indexOf(query) < 0) continue;
            LinearLayout card = Ui.card(a);
            TextView eco = Ui.text(a, info.eco + "  " + info.title(), 14, Ui.TEXT, true); card.addView(eco);
            TextView moves = Ui.text(a, info.moves, 12, Ui.GOLD, false); moves.setPadding(0, Ui.dp(a, 6), 0, 0); card.addView(moves);
            card.setOnClickListener(v -> addRepertoire(info));
            list.addView(card, Ui.margins(Ui.lp(-1, -2), a, 0, 0, 0, 8));
            if (++shown >= 100) break;
        }
        if (shown == 0) list.addView(Ui.text(a, "No opening matches that search.", 13, Ui.TEXT2, false));
    }

    private void addRepertoire(Openings.Info info) {
        String[] sides = {"Both", "White", "Black"};
        final int[] chosen = {side == 1 ? 1 : side == 2 ? 2 : 0};
        LinearLayout form = Ui.vbox(a); form.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        EditText name = new EditText(a); name.setHint(info.title()); name.setText(info.title()); name.setTextColor(Ui.TEXT); name.setHintTextColor(Ui.TEXT2);
        form.addView(name); EditText note = new EditText(a); note.setHint("Optional note"); note.setTextColor(Ui.TEXT); note.setHintTextColor(Ui.TEXT2); form.addView(note);
        form.addView(Ui.segRow(a, "Repertoire side", sides, chosen[0], i -> chosen[0] = i));
        new AlertDialog.Builder(a).setTitle("Save to repertoire")
                .setView(form)
                .setPositiveButton("Save", (d, w) -> {
                    JSONArray arr = readRepertoire();
                    JSONObject r = new JSONObject();
                    try {
                        r.put("name", name.getText().toString().trim().isEmpty() ? info.title() : name.getText().toString().trim());
                        r.put("eco", info.eco); r.put("moves", info.moves); r.put("side", sides[chosen[0]]);
                        r.put("note", note.getText().toString().trim()); r.put("saved", System.currentTimeMillis());
                        arr.put(r); writeRepertoire(arr); render();
                    } catch (Exception ignored) {}
                })
                .setNegativeButton("Cancel", null).show();
        // The side choice is also available from the explorer filter and stored as Both by default.
    }

    private JSONArray readRepertoire() {
        try { return new JSONArray(Prefs.sp(a).getString("opening_repertoire", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    private void writeRepertoire(JSONArray arr) { Prefs.sp(a).edit().putString("opening_repertoire", arr.toString()).apply(); }
    private void confirmRemove(int index) {
        JSONArray arr = readRepertoire(); if (index >= arr.length()) return;
        new AlertDialog.Builder(a).setTitle("Remove repertoire entry?")
                .setNegativeButton("Cancel", null).setPositiveButton("Remove", (d, w) -> {
                    JSONArray next = new JSONArray(); for (int i = 0; i < arr.length(); i++) if (i != index) next.put(arr.opt(i));
                    writeRepertoire(next); render();
                }).show();
    }
}

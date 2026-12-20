package com.chesslens.app;

import com.chesslens.R;
import android.app.AlertDialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import java.util.List;
import java.util.Locale;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.chesslens.core.Pgn;

final class LibraryScreen extends Screen {
    private static final String[] FILTERS = {"All games", "Accurate 80%+", "Brilliant / Great", "With blunders"};
    private List<Game> all; private int filter; private String query = ""; private LinearLayout listBox; private final TextView[] chips = new TextView[FILTERS.length]; private LinearLayout chipRow;
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private final ExecutorService importWorker = Executors.newSingleThreadExecutor();

    LibraryScreen(MainActivity a) { super(a); }

    @Override View build() {
        LinearLayout root = Ui.vbox(a);
        LinearLayout actions = Ui.hbox(a);
        TextView importButton = Ui.text(a, "IMPORT PGN", 10.5f, Ui.ACCENT, true); importButton.setPadding(Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10));
        importButton.setOnClickListener(v -> a.choosePgnImport()); actions.addView(importButton);
        TextView clear = Ui.text(a, "CLEAR", 10.5f, Ui.RED, true); clear.setPadding(Ui.dp(a, 8), Ui.dp(a, 10), 0, Ui.dp(a, 10));
        clear.setOnClickListener(v -> confirmClear());
        actions.addView(clear);
        root.addView(Ui.topBar(a, "Game History", null, actions));
        LinearLayout head = Ui.vbox(a); head.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 16), Ui.dp(a, 8));
        LinearLayout sb = Ui.hbox(a); sb.setBackground(Ui.rounded(a, Ui.CARD, 12, Ui.BORDER)); sb.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 6), 0);
        sb.addView(new IconView(a, IconView.SEARCH, Ui.TEXT2, 20));
        EditText et = new EditText(a); et.setHint("Search date, move or rating..."); et.setHintTextColor(Ui.TEXT2); et.setTextColor(Ui.TEXT); et.setTextSize(14); et.setBackground(null); et.setSingleLine(true); et.setPadding(Ui.dp(a, 10), Ui.dp(a, 13), Ui.dp(a, 10), Ui.dp(a, 13));
        et.addTextChangedListener(new TextWatcher() { public void beforeTextChanged(CharSequence s, int x, int y, int z) {} public void onTextChanged(CharSequence s, int x, int y, int z) {}
            public void afterTextChanged(Editable e) { query = e.toString().trim().toLowerCase(Locale.ROOT); render(); } });
        sb.addView(et, Ui.weight(1));
        IconView clr = new IconView(a, IconView.CLOSE, Ui.TEXT2, 18); clr.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 6), 0); clr.setOnClickListener(v -> et.setText("")); sb.addView(clr);
        head.addView(sb);
        HorizontalScrollView hs = new HorizontalScrollView(a); hs.setHorizontalScrollBarEnabled(false); chipRow = Ui.hbox(a); chipRow.setPadding(0, Ui.dp(a, 10), 0, 0); hs.addView(chipRow); head.addView(hs);
        buildChips(); root.addView(head);
        listBox = Ui.vbox(a); root.addView(Ui.page(a, listBox), new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    private void buildChips() {
        chipRow.removeAllViews();
        for (int i = 0; i < FILTERS.length; i++) { final int k = i; TextView c = Ui.filterChip(a, FILTERS[i], i == filter, v -> { filter = k; buildChips(); render(); }); chipRow.addView(c, Ui.margins(Ui.lp(-2, -2), a, 0, 0, 8, 0)); }
    }

    @Override void onShow() { GameStore.list(a, main, l -> { all = l; render(); }); }

    void importPgn(android.net.Uri uri) {
        importWorker.execute(() -> {
            try {
                String pgn;
                try (InputStream input = a.getContentResolver().openInputStream(uri);
                     ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
                    if (input == null) throw new java.io.IOException("Could not open the selected PGN file.");
                    byte[] buffer = new byte[8192]; int n; int total = 0;
                    while ((n = input.read(buffer)) != -1) {
                        total += n;
                        if (total > 5 * 1024 * 1024) throw new java.io.IOException("PGN file exceeds the 5 MB import limit.");
                        bytes.write(buffer, 0, n);
                    }
                    pgn = bytes.toString(StandardCharsets.UTF_8.name());
                }
                List<Pgn.GameData> parsed = Pgn.parse(pgn);
                if (parsed.size() > GameStore.MAX_GAMES) throw new IllegalArgumentException("The file contains " + parsed.size() + " games; import 50 or fewer at a time.");
                List<Game> imported = new ArrayList<>();
                long baseId = System.currentTimeMillis();
                for (int i = 0; i < parsed.size(); i++) {
                    Game g = Game.fromPgn(parsed.get(i)); g.id = baseId + i; imported.add(g);
                }
                GameStore.saveAll(a, imported, () -> GameStore.list(a, main, l -> { all = l; render(); }), main);
                main.post(() -> Toast.makeText(a, "Imported " + imported.size() + " PGN game" + (imported.size() == 1 ? "" : "s"), Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                main.post(() -> new AlertDialog.Builder(a).setTitle("PGN import failed")
                        .setMessage(e.getMessage() == null ? "The selected file could not be imported." : e.getMessage())
                        .setPositiveButton("OK", null).show());
            }
        });
    }

    private boolean matches(Game g) {
        int ac = g.accuracy();
        if (filter == 1 && ac < 80) return false;
        if (filter == 2 && g.count("Brilliant") + g.count("Great") == 0) return false;
        if (filter == 3 && g.count("Blunder") == 0) return false;
        if (query.isEmpty()) return true;
        StringBuilder sb = new StringBuilder(g.title().toLowerCase(Locale.ROOT));
        for (Game.Move m : g.moves) sb.append(' ').append(m.san.toLowerCase(Locale.ROOT)).append(' ').append(m.label.toLowerCase(Locale.ROOT));
        return sb.indexOf(query) >= 0;
    }

    private void render() {
        if (all == null) return; listBox.removeAllViews(); int shown = 0;
        for (Game g : all) { if (!matches(g)) continue; shown++; listBox.addView(item(g), Ui.margins(Ui.lp(-1, -2), a, 0, 0, 0, 10)); }
        if (shown == 0) {
            LinearLayout e = Ui.vbox(a); e.setGravity(Gravity.CENTER); e.setPadding(Ui.dp(a, 20), Ui.dp(a, 40), Ui.dp(a, 20), 0);
            ImageView logo = new ImageView(a); logo.setImageResource(R.drawable.logo_mark); logo.setAlpha(0.4f); e.addView(logo, Ui.lp(Ui.dp(a, 84), Ui.dp(a, 84)));
            TextView t = Ui.text(a, all.isEmpty() ? "No analysed games yet" : "No games found", 16, Ui.TEXT, true); t.setPadding(0, Ui.dp(a, 14), 0, 0);
            TextView s = Ui.text(a, all.isEmpty() ? "Games you analyse with ChessLens are stored here on this device." : "Try a different search or filter.", 13, Ui.TEXT2, false); s.setGravity(Gravity.CENTER); s.setPadding(0, Ui.dp(a, 6), 0, 0);
            e.addView(t); e.addView(s); listBox.addView(e);
        } else { TextView h = Ui.text(a, "Tap to review \u00B7 long-press to delete", 11.5f, Ui.TEXT2, false); h.setGravity(Gravity.CENTER); h.setPadding(0, Ui.dp(a, 6), 0, 0); listBox.addView(h); }
    }

    private View item(Game g) {
        LinearLayout c = Ui.card(a); c.setOrientation(LinearLayout.HORIZONTAL); c.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout t = Ui.vbox(a); int ac = g.accuracy();
        LinearLayout top = Ui.hbox(a); top.addView(Ui.text(a, g.title(), 15, Ui.TEXT, true), Ui.weight(1));
        TextView export = Ui.text(a, "PGN", 10.5f, Ui.GOLD, true); export.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        export.setOnClickListener(v -> a.choosePgnExport(g)); top.addView(export);
        TextView replay = Ui.text(a, "REPLAY", 10.5f, Ui.ACCENT, true); top.addView(replay); t.addView(top);
        TextView s1 = Ui.text(a, g.mode + " \u00B7 " + g.result + " \u00B7 " + g.fullMoves() + " moves", 12, Ui.TEXT2, false); s1.setPadding(0, Ui.dp(a, 6), 0, 0); t.addView(s1);
        if (!g.opening.isEmpty()) { TextView op = Ui.text(a, g.opening, 11.5f, Ui.GOLD, false); op.setPadding(0, Ui.dp(a, 4), 0, 0); t.addView(op); }
        LinearLayout chips = Ui.hbox(a); chips.setPadding(0, Ui.dp(a, 8), 0, 0);
        if (ac >= 0) chips.addView(Ui.chip(a, ac + "% accuracy", 0x2200D99A, Ui.ACCENT));
        int good = g.count("Brilliant") + g.count("Great"), bad = g.count("Blunder") + g.count("Mistake") + g.count("Miss");
        if (good > 0) chips.addView(Ui.chip(a, good + " brilliant/great", 0x331E90FF, 0xFF7FB8FF), Ui.margins(Ui.lp(-2, -2), a, 6, 0, 0, 0));
        if (bad > 0) chips.addView(Ui.chip(a, bad + " errors", 0x33E42024, 0xFFFF7A7A), Ui.margins(Ui.lp(-2, -2), a, 6, 0, 0, 0));
        t.addView(chips);
        c.addView(t, Ui.weight(1));
        BoardView mini = new BoardView(a); mini.setCoords(false); mini.setClickable(false); Game.Move last = g.moves.isEmpty() ? null : g.moves.get(g.moves.size() - 1);
        mini.set(last == null ? null : last.fen, !Prefs.whiteBottom(a), -1, -1, -1); c.addView(mini, Ui.margins(Ui.lp(Ui.dp(a, 84), Ui.dp(a, 84)), a, 10, 0, 0, 0));
        c.setOnClickListener(v -> a.openGame(g));
        c.setOnLongClickListener(v -> { new AlertDialog.Builder(a).setTitle("Delete this game?").setMessage(g.title()).setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> GameStore.delete(a, g, () -> { if (all != null) all.remove(g); render(); }, main)).show(); return true; });
        return c;
    }

    private void confirmClear() {
        new AlertDialog.Builder(a).setTitle("Clear all games?")
                .setMessage("This permanently deletes every saved game from this device.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear all", (dialog, which) -> GameStore.clear(a, () -> { if (all != null) all.clear(); render(); }, main))
                .show();
    }
}

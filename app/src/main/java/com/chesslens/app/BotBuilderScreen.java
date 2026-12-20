package com.chesslens.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.chesslens.core.BotSpec;
import com.chesslens.core.EngineSpec;

import java.util.ArrayList;
import java.util.List;

/** Make or edit a bot: pick an engine, set how strong and how human it plays, and save it. */
final class BotBuilderScreen extends Screen {
    private static final String[] FACES_A = {"\uD83E\uDD16", "\uD83D\uDC23", "\uD83D\uDE42", "\u2694\uFE0F", "\u265F\uFE0F"};
    private static final String[] FACES_B = {"\uD83E\uDDF1", "\uD83C\uDFAF", "\uD83D\uDC51", "\uD83E\uDD8A", "\uD83D\uDD25"};
    private final BotSpec bot; private final boolean isNew;
    private TextView engineHint;

    BotBuilderScreen(MainActivity a, BotSpec existing) {
        super(a);
        isNew = existing == null;
        bot = isNew ? new BotSpec() : BotSpec.decode(existing.encode());   // edit a copy; Save writes it back
        if (isNew) bot.id = System.currentTimeMillis();
        else bot.id = existing.id;
    }

    private static int indexOf(String[] arr, String v) { for (int i = 0; i < arr.length; i++) if (arr[i].equals(v)) return i; return -1; }

    private void hint() {
        EngineSpec e = bot.engine();
        String s = e.blurb + " Plays between " + e.minElo + " and " + e.maxElo + (e.multiPv ? "." : ". It has no candidate list, so \"mistakes\" are random moves.");
        engineHint.setText(s);
    }

    @Override View build() {
        LinearLayout root = Ui.vbox(a);
        root.addView(Ui.topBar(a, isNew ? "New bot" : "Edit bot", a::pop, null));
        LinearLayout c = Ui.vbox(a); c.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), Ui.dp(a, 24));

        c.addView(Ui.label(a, "Name"));
        EditText name = new EditText(a); name.setText(bot.name); name.setTextColor(Ui.TEXT); name.setTextSize(16); name.setSingleLine(true);
        name.setBackground(Ui.rounded(a, Ui.CARD, 12, Ui.BORDER)); name.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        name.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int i, int j, int k) {}
            public void onTextChanged(CharSequence s, int i, int j, int k) {}
            public void afterTextChanged(Editable s) { bot.name = s.toString().trim().isEmpty() ? "My Bot" : s.toString().trim(); }
        });
        c.addView(name, Ui.lp(-1, -2));

        c.addView(Ui.label(a, "Avatar"));
        int ia = indexOf(FACES_A, bot.emoji), ib = indexOf(FACES_B, bot.emoji);
        final View[] rows = new View[2];
        c.addView(Ui.segRow(a, "", FACES_A, ia, i -> bot.emoji = FACES_A[i]), Ui.lp(-1, -2));
        c.addView(Ui.segRow(a, "", FACES_B, ib, i -> bot.emoji = FACES_B[i]), Ui.margins(Ui.lp(-1, -2), a, 0, 6, 0, 0));

        c.addView(Ui.label(a, "Engine"));
        List<EngineSpec> ready = new ArrayList<>(); for (EngineSpec e : EngineSpec.ALL) if (e.ready) ready.add(e);
        String[] names = new String[ready.size()]; int sel = 0;
        for (int i = 0; i < names.length; i++) { names[i] = ready.get(i).name; if (ready.get(i).id.equals(bot.engineId)) sel = i; }
        c.addView(Ui.segRow(a, "Plays with", names, sel, i -> { bot.engineId = ready.get(i).id; hint(); }), Ui.lp(-1, -2));
        engineHint = Ui.text(a, "", 12, Ui.TEXT2, false); engineHint.setPadding(Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 4)); c.addView(engineHint); hint();

        c.addView(Ui.label(a, "Strength and style"));
        LinearLayout g = Ui.group(a);
        Ui.addRows(g,
            Ui.sliderRow(a, "Target strength", "Roughly how strong it plays (Elo)", 400, 3200, 50, Math.max(400, Math.min(3200, bot.elo)), "", v -> bot.elo = v),
            Ui.sliderRow(a, "Mistakes", "How often it plays a weaker move on purpose", 0, 60, 1, bot.blunder, " %", v -> bot.blunder = v),
            Ui.sliderRow(a, "Variety", "Chooses between near-equal moves instead of always the same", 0, 100, 5, bot.variety, "", v -> bot.variety = v),
            Ui.sliderRow(a, "Thinking time", "Per move. More time = stronger", 100, 3000, 100, Math.max(100, Math.min(3000, bot.thinkMs)), " ms", v -> bot.thinkMs = v),
            Ui.toggleRow(a, "Opening book", "Plays known opening theory at the start", bot.useBook, on -> bot.useBook = on));
        c.addView(g);

        c.addView(Ui.button(a, "Save bot", true, v -> {
            BotStore.upsert(a, bot); Toast.makeText(a, "Saved " + bot.name, Toast.LENGTH_SHORT).show(); a.pop();
        }), Ui.margins(Ui.lp(-1, -2), a, 0, 18, 0, 0));
        c.addView(Ui.button(a, "Share (copy to clipboard)", false, v -> {
            ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("ChessLens bot", bot.encode()));
            Toast.makeText(a, "Copied. Paste it to a friend; they tap Import a bot.", Toast.LENGTH_LONG).show();
        }), Ui.margins(Ui.lp(-1, -2), a, 0, 8, 0, 0));
        if (!isNew && !bot.builtIn) c.addView(Ui.button(a, "Delete bot", false, v -> { BotStore.delete(a, bot.id); a.pop(); }), Ui.margins(Ui.lp(-1, -2), a, 0, 8, 0, 0));

        ScrollView sv = new ScrollView(a); sv.addView(c);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }
}

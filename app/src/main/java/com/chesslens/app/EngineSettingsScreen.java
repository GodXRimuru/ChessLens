package com.chesslens.app;

import com.chesslens.R;
import android.view.View;
import android.widget.*;

final class EngineSettingsScreen extends Screen {
    EngineSettingsScreen(MainActivity a) { super(a); }

    @Override View build() {
        LinearLayout root = Ui.vbox(a); root.addView(Ui.topBar(a, "Engine Configuration", a::pop, null));
        LinearLayout c = Ui.vbox(a);
        c.addView(Ui.label(a, "Active engine"));
        LinearLayout card = Ui.card(a); card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(android.view.Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(a); logo.setImageResource(R.drawable.logo_mark); card.addView(logo, Ui.lp(Ui.dp(a, 44), Ui.dp(a, 44)));
        LinearLayout t = Ui.vbox(a); t.setPadding(Ui.dp(a, 12), 0, 0, 0); t.addView(Ui.text(a, "Stockfish", 17, Ui.TEXT, true));
        LinearLayout tags = Ui.hbox(a); tags.setPadding(0, Ui.dp(a, 6), 0, 0); tags.addView(Ui.chip(a, "NNUE", 0x2200D99A, Ui.ACCENT)); TextView s = Ui.text(a, "Bundled with the app", 11.5f, Ui.TEXT2, false); s.setPadding(Ui.dp(a, 8), 0, 0, 0); tags.addView(s); t.addView(tags);
        card.addView(t, Ui.weight(1)); c.addView(card);

        c.addView(Ui.label(a, "Engines in this build"));
        LinearLayout eg = Ui.group(a); java.io.File libDir = new java.io.File(a.getApplicationInfo().nativeLibraryDir);
        for (com.chesslens.core.EngineSpec e : com.chesslens.core.EngineSpec.ALL) {
            boolean ok = e.installed(libDir);
            LinearLayout r = Ui.vbox(a); r.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
            LinearLayout top = Ui.hbox(a); top.addView(Ui.text(a, e.name, 15, Ui.TEXT, true), Ui.weight(1));
            top.addView(Ui.chip(a, ok ? "Installed" : (e.ready ? "Missing" : "Coming soon"), ok ? 0x2200D99A : 0x22888888, ok ? Ui.ACCENT : Ui.TEXT2));
            r.addView(top); r.addView(Ui.text(a, e.blurb + "  License: " + e.license, 12, Ui.TEXT2, false)); eg.addView(r);
        }
        c.addView(eg);

        c.addView(Ui.label(a, "Engine parameters"));
        LinearLayout g = Ui.group(a); int cores = Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors()));
        Ui.addRows(g, Ui.sliderRow(a, "Threads", "More threads are faster but use more battery", 1, cores, 1, Math.min(cores, Prefs.threads(a)), "", v -> Prefs.put(a, Prefs.THREADS, v)),
                Ui.sliderRow(a, "Hash size", "Memory for the transposition table", 16, 512, 16, Math.max(16, Math.min(512, Prefs.hash(a) / 16 * 16)), " MB", v -> Prefs.put(a, Prefs.HASH, v)),
                Ui.sliderRow(a, "Maximum search depth", "Deeper is more accurate and slower per move", 8, 24, 1, Prefs.depth(a), "", v -> Prefs.put(a, Prefs.DEPTH, v)),
                Ui.sliderRow(a, "Live analysis time", "Per recognized position; lower values save battery", 100, 3000, 100, Math.max(100, Math.min(3000, Prefs.liveTime(a) / 100 * 100)), " ms", v -> Prefs.put(a, Prefs.LIVE_TIME, v)),
                Ui.sliderRow(a, "Candidate moves", "Display and compare the top engine lines", 1, 3, 1, Prefs.multipv(a), "", v -> Prefs.put(a, Prefs.MULTIPV, v))); c.addView(g);
        TextView n = Ui.text(a, "Changes are saved as you move a slider and are sent to the running engine on the next scan.", 12, Ui.TEXT2, false); n.setPadding(Ui.dp(a, 4), Ui.dp(a, 10), Ui.dp(a, 4), 0); c.addView(n);
        c.addView(Ui.button(a, "Reset to default", false, v -> { Prefs.put(a, Prefs.THREADS, 2); Prefs.put(a, Prefs.HASH, 64); Prefs.put(a, Prefs.DEPTH, 12); Prefs.put(a, Prefs.LIVE_TIME, 600); Prefs.put(a, Prefs.MULTIPV, 3); a.pop(); a.push(new EngineSettingsScreen(a)); }), Ui.margins(Ui.lp(-1, -2), a, 0, 18, 0, 0));
        root.addView(Ui.page(a, c), new LinearLayout.LayoutParams(-1, 0, 1)); return root;
    }
}

package com.chesslens.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.chesslens.core.BotSpec;
import com.chesslens.core.EngineSpec;

import java.io.File;

/** Your opponents: tap one to play, Edit to change it, or build a new one. */
final class BotsScreen extends Screen {
    BotsScreen(MainActivity a) { super(a); }

    @Override View build() {
        LinearLayout root = Ui.vbox(a);
        root.addView(Ui.topBar(a, "Bots", a::pop, null));
        LinearLayout list = Ui.vbox(a); list.setPadding(Ui.dp(a, 16), Ui.dp(a, 8), Ui.dp(a, 16), Ui.dp(a, 16));
        File libDir = new File(a.getApplicationInfo().nativeLibraryDir);
        for (BotSpec b : BotStore.all(a)) {
            LinearLayout card = Ui.card(a); card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
            TextView face = Ui.text(a, b.emoji, 28, Ui.TEXT, false); face.setPadding(0, 0, Ui.dp(a, 12), 0); card.addView(face);
            LinearLayout t = Ui.vbox(a);
            t.addView(Ui.text(a, b.name, 16, Ui.TEXT, true));
            LinearLayout tags = Ui.hbox(a); tags.setPadding(0, Ui.dp(a, 5), 0, 0);
            EngineSpec e = b.engine();
            tags.addView(Ui.chip(a, "~" + b.elo, 0x2200D99A, Ui.ACCENT));
            TextView en = Ui.text(a, e.name + (e.installed(libDir) ? "" : " (not installed)"), 11.5f, e.installed(libDir) ? Ui.TEXT2 : 0xFFE5534B, false);
            en.setPadding(Ui.dp(a, 8), 0, 0, 0); tags.addView(en);
            t.addView(tags); card.addView(t, Ui.weight(1));
            TextView edit = Ui.text(a, "Edit", 13, Ui.ACCENT, true); edit.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
            edit.setOnClickListener(v -> a.push(new BotBuilderScreen(a, b))); card.addView(edit);
            card.setOnClickListener(v -> {
                if (!e.installed(libDir)) { Toast.makeText(a, e.name + " is not in this build yet.", Toast.LENGTH_LONG).show(); return; }
                a.push(new PlayScreen(a, b));
            });
            list.addView(card, Ui.margins(Ui.lp(-1, -2), a, 0, 0, 0, 8));
        }
        list.addView(Ui.button(a, "Create a bot", true, v -> a.push(new BotBuilderScreen(a, null))), Ui.margins(Ui.lp(-1, -2), a, 0, 8, 0, 0));
        list.addView(Ui.button(a, "Import a bot from clipboard", false, v -> importBot()), Ui.margins(Ui.lp(-1, -2), a, 0, 8, 0, 0));
        ScrollView sv = new ScrollView(a); sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    @Override void onShow() { markDirty(); }

    private void importBot() {
        ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
        String text = null;
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0 && cm.getPrimaryClip().getItemAt(0).getText() != null)
            text = cm.getPrimaryClip().getItemAt(0).getText().toString();
        BotSpec b = text == null ? null : BotSpec.decode(text);
        if (b == null) { Toast.makeText(a, "Copy a bot first (Edit > Share), then tap Import.", Toast.LENGTH_LONG).show(); return; }
        b.id = System.currentTimeMillis(); b.builtIn = false; BotStore.upsert(a, b);
        Toast.makeText(a, "Imported " + b.name, Toast.LENGTH_SHORT).show(); markDirty(); a.pop(); a.push(this);
    }
}

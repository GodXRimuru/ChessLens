package com.chesslens.app;

import android.content.Context;
import com.chesslens.core.BotSpec;

import java.util.ArrayList;
import java.util.List;

/** Saves the user's bots (plain text, one block per bot). Starter bots are added the first time. */
final class BotStore {
    private static final String KEY = "bots_v1", SEP = "\u0001";
    private BotStore() {}

    static List<BotSpec> all(Context c) {
        String raw = Prefs.sp(c).getString(KEY, null);
        List<BotSpec> out = new ArrayList<>();
        if (raw != null) for (String chunk : raw.split(SEP)) { BotSpec b = BotSpec.decode(chunk); if (b != null) out.add(b); }
        if (out.isEmpty()) { out = BotSpec.defaults(); save(c, out); }
        return out;
    }

    static void save(Context c, List<BotSpec> list) {
        StringBuilder sb = new StringBuilder();
        for (BotSpec b : list) { if (sb.length() > 0) sb.append(SEP); sb.append(b.encode()); }
        Prefs.sp(c).edit().putString(KEY, sb.toString()).apply();
    }

    static void upsert(Context c, BotSpec bot) {
        List<BotSpec> list = all(c); boolean found = false;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id == bot.id) { list.set(i, bot); found = true; }
        if (!found) list.add(bot);
        save(c, list);
    }

    static void delete(Context c, long id) {
        List<BotSpec> list = all(c);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        save(c, list);
    }
}

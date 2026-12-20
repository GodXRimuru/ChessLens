package com.chesslens.core;

import java.io.*;
import java.util.*;

/** A user-made opponent: which engine, how strong, and how human it plays. Saved as plain text so bots can be shared. */
public final class BotSpec {
    public long id = System.currentTimeMillis();
    public String name = "My Bot", emoji = "\uD83E\uDD16", engineId = "stockfish";
    public int elo = 1600;        // target strength
    public int blunder = 5;       // % of moves where it plays a weaker candidate on purpose
    public int variety = 20;      // 0-100: how much it varies between near-equal moves
    public int thinkMs = 400;     // thinking time per move (also a strength knob)
    public boolean useBook = true; public int bookPlies = 14;
    public boolean builtIn;

    public EngineSpec engine() { return EngineSpec.byId(engineId); }

    public String encode() {
        Properties p = new Properties();
        p.setProperty("id", "" + id); p.setProperty("name", name); p.setProperty("emoji", emoji); p.setProperty("engine", engineId);
        p.setProperty("elo", "" + elo); p.setProperty("blunder", "" + blunder); p.setProperty("variety", "" + variety); p.setProperty("thinkMs", "" + thinkMs);
        p.setProperty("book", "" + useBook); p.setProperty("bookPlies", "" + bookPlies); p.setProperty("builtIn", "" + builtIn);
        StringWriter w = new StringWriter();
        try { p.store(w, null); } catch (IOException ignored) {}
        StringBuilder sb = new StringBuilder();
        for (String l : w.toString().split("\n")) if (!l.startsWith("#")) sb.append(l).append('\n');
        return sb.toString();
    }

    public static BotSpec decode(String text) {
        Properties p = new Properties();
        try { p.load(new StringReader(text)); } catch (IOException e) { return null; }
        if (p.getProperty("name") == null) return null;
        BotSpec b = new BotSpec();
        try {
            b.id = Long.parseLong(p.getProperty("id", "" + b.id)); b.name = p.getProperty("name"); b.emoji = p.getProperty("emoji", b.emoji);
            b.engineId = p.getProperty("engine", b.engineId); b.elo = Integer.parseInt(p.getProperty("elo", "" + b.elo));
            b.blunder = Integer.parseInt(p.getProperty("blunder", "" + b.blunder)); b.variety = Integer.parseInt(p.getProperty("variety", "" + b.variety));
            b.thinkMs = Integer.parseInt(p.getProperty("thinkMs", "" + b.thinkMs)); b.useBook = Boolean.parseBoolean(p.getProperty("book", "true"));
            b.bookPlies = Integer.parseInt(p.getProperty("bookPlies", "" + b.bookPlies)); b.builtIn = Boolean.parseBoolean(p.getProperty("builtIn", "false"));
        } catch (NumberFormatException e) { return null; }
        b.elo = Math.max(400, Math.min(3200, b.elo)); b.blunder = Math.max(0, Math.min(60, b.blunder)); b.variety = Math.max(0, Math.min(100, b.variety));
        b.thinkMs = Math.max(20, Math.min(5000, b.thinkMs));
        return b;
    }

    private static BotSpec mk(long id, String name, String emoji, String engine, int elo, int blunder, int variety, int think, boolean book) {
        BotSpec b = new BotSpec(); b.id = id; b.name = name; b.emoji = emoji; b.engineId = engine; b.elo = elo; b.blunder = blunder;
        b.variety = variety; b.thinkMs = think; b.useBook = book; b.builtIn = true; return b;
    }

    /** Starter bots (ids 1-8 so they never clash with user-made ones). */
    public static List<BotSpec> defaults() {
        return new ArrayList<>(Arrays.asList(
            mk(1, "Rookie Rae", "\uD83D\uDC23", "mcumax", 700, 25, 0, 300, false),
            mk(2, "Casual Cass", "\uD83D\uDE42", "patricia", 1200, 15, 30, 300, true),
            mk(3, "Gambit Gus", "\u2694\uFE0F", "patricia", 1700, 8, 40, 400, true),
            mk(4, "Club Carla", "\u265F\uFE0F", "stockfish", 1600, 10, 25, 400, true),
            mk(5, "Steady Sam", "\uD83E\uDDF1", "stockfish", 2000, 3, 15, 500, true),
            mk(6, "Tactician Tess", "\uD83C\uDFAF", "patricia", 2300, 0, 15, 600, true),
            mk(7, "Master Mia", "\uD83D\uDC51", "stockfish", 2700, 0, 5, 800, true),
            mk(8, "Max", "\uD83E\uDD16", "stockfish", 3190, 0, 0, 1000, true)));
    }
}

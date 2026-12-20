package com.chesslens.core;

import java.io.File;
import java.util.*;

/** The engines ChessLens knows about. Each one is a separate UCI program shipped as lib<name>.so next to the app. */
public final class EngineSpec {
    /** How an engine's strength is lowered. */
    public enum Limiter { ELO_OPTION, SKILL_OPTION, NODES, NONE }

    public final String id, name, lib, license, blurb;
    public final Limiter limiter;
    public final int minElo, maxElo;
    public final boolean ready;      // false = planned, not in the APK yet
    public final boolean multiPv;    // prints several candidate lines (needed for human-like mistakes)

    private EngineSpec(String id, String name, String lib, String license, String blurb, Limiter l, int min, int max, boolean multiPv, boolean ready) {
        this.id = id; this.name = name; this.lib = lib; this.license = license; this.blurb = blurb; this.limiter = l;
        this.minElo = min; this.maxElo = max; this.multiPv = multiPv; this.ready = ready;
    }

    public static final List<EngineSpec> ALL = Collections.unmodifiableList(Arrays.asList(
        new EngineSpec("stockfish", "Stockfish", "libstockfish.so", "GPL-3.0", "Strongest all-rounder. Also does the ratings and analysis.", Limiter.ELO_OPTION, 1320, 3190, true, true),
        new EngineSpec("patricia", "Patricia", "libpatricia.so", "MIT", "Aggressive attacker with 20 strength levels.", Limiter.SKILL_OPTION, 500, 3000, true, true),
        new EngineSpec("mcumax", "mcu-max", "libmcumax.so", "MIT", "Tiny engine for beginner bots. Strength = how much it searches.", Limiter.NODES, 600, 2000, false, true),
        new EngineSpec("maia", "Maia (via Lc0)", "liblc0.so", "GPL-3.0", "Plays like a human of a given rating. Coming soon.", Limiter.NONE, 1100, 1900, true, false)));

    public static EngineSpec byId(String id) { for (EngineSpec e : ALL) if (e.id.equals(id)) return e; return ALL.get(0); }
    public File file(File libDir) { return new File(libDir, lib); }
    public boolean installed(File libDir) { return ready && file(libDir).isFile(); }
}

package com.chesslens.core;

/** Maps a target Elo to each engine's own strength control. mcu-max numbers were fitted with tools/BotLeague (4 games per pairing against Patricia levels, so they are rough: about +-150 Elo). */
public final class Strength {
    private Strength() {}
    /** Patricia's Skill_Level 1..20 and the Elo its README gives for each (21 = full strength). */
    static final int[] PATRICIA_ELO = {500, 800, 1000, 1200, 1300, 1400, 1500, 1600, 1700, 1800, 1900, 2000, 2100, 2200, 2300, 2400, 2500, 2650, 2800, 3000};
    /** mcu-max search size (nodes) for a few Elo points; in between it is interpolated on a log scale. */
    static final int[] MCU_ELO = {570, 900, 1150, 1550, 1830, 2070};
    static final int[] MCU_NODES = {20, 60, 200, 800, 3000, 10000};

    public static int patriciaLevel(int elo) {
        if (elo > 3000) return 21;
        int best = 0;
        for (int i = 0; i < PATRICIA_ELO.length; i++) if (Math.abs(PATRICIA_ELO[i] - elo) < Math.abs(PATRICIA_ELO[best] - elo)) best = i;
        return best + 1;
    }

    public static int mcumaxNodes(int elo) {
        if (elo <= MCU_ELO[0]) return MCU_NODES[0];
        for (int i = 1; i < MCU_ELO.length; i++) if (elo <= MCU_ELO[i]) {
            double t = (elo - MCU_ELO[i - 1]) / (double) (MCU_ELO[i] - MCU_ELO[i - 1]);
            return (int) Math.round(Math.exp(Math.log(MCU_NODES[i - 1]) + t * (Math.log(MCU_NODES[i]) - Math.log(MCU_NODES[i - 1]))));
        }
        return MCU_NODES[MCU_NODES.length - 1];
    }

    public static int clamp(EngineSpec e, int elo) { return Math.max(e.minElo, Math.min(e.maxElo, elo)); }
}

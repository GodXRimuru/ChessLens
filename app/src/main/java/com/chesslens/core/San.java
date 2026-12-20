package com.chesslens.core;

import java.util.List;

/** Standard algebraic notation for a UCI move, using the engine's legal-move list for disambiguation. */
public final class San {
    private San() {}

    public static String of(String fen, String uci, List<String> legal, boolean check) {
        int from = Fen.sq(uci.substring(0, 2)), to = Fen.sq(uci.substring(2, 4));
        char[] b = Fen.expand(fen); char pc = b[from]; char up = Character.toUpperCase(pc);
        String dest = uci.substring(2, 4), s;
        if (up == 'K' && Math.abs(to % 8 - from % 8) == 2) s = to % 8 > from % 8 ? "O-O" : "O-O-O";
        else if (up == 'P') {
            boolean cap = from % 8 != to % 8;
            s = (cap ? uci.charAt(0) + "x" : "") + dest;
            if (uci.length() > 4) s += "=" + Character.toUpperCase(uci.charAt(4));
        } else {
            boolean cap = b[to] != 0, sameFile = false, sameRank = false, other = false;
            if (legal != null) for (String m : legal) {
                if (m.equals(uci) || !m.substring(2, 4).equals(dest)) continue;
                int f = Fen.sq(m.substring(0, 2)); if (b[f] != pc) continue;
                other = true; if (f % 8 == from % 8) sameFile = true; if (f / 8 == from / 8) sameRank = true;
            }
            String d = !other ? "" : !sameFile ? "" + uci.charAt(0) : !sameRank ? "" + uci.charAt(1) : uci.substring(0, 2);
            s = up + d + (cap ? "x" : "") + dest;
        }
        return check ? s + "+" : s;
    }
}

package com.chesslens.core;

public final class Fen {
    private Fen() {}
    public static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    public static String placement(String fen) { return fen.split(" ")[0]; }
    public static char side(String fen) { return fen.split(" ")[1].charAt(0); }
    public static String sqName(int sq) { return "" + (char) ('a' + sq % 8) + (char) ('1' + sq / 8); }
    public static int sq(String n) { return (n.charAt(0) - 'a') + 8 * (n.charAt(1) - '1'); }

    public static char[] expand(String fen) {
        char[] b = new char[64]; String[] ranks = placement(fen).split("/");
        for (int i = 0; i < 8; i++) {
            int f = 0, rank = 7 - i;
            for (char c : ranks[i].toCharArray()) { if (Character.isDigit(c)) f += c - '0'; else b[f++ + 8 * rank] = c; }
        }
        return b;
    }

    public static char pieceAt(String fen, int sq) { return expand(fen)[sq]; }

    public static String placementOf(char[] b) {
        StringBuilder sb = new StringBuilder();
        for (int rank = 7; rank >= 0; rank--) {
            int e = 0;
            for (int f = 0; f < 8; f++) { char c = b[f + 8 * rank]; if (c == 0) e++; else { if (e > 0) sb.append(e); e = 0; sb.append(c); } }
            if (e > 0) sb.append(e);
            if (rank > 0) sb.append('/');
        }
        return sb.toString();
    }

    public static int value(char p) {
        switch (Character.toLowerCase(p)) { case 'p': return 1; case 'n': case 'b': return 3; case 'r': return 5; case 'q': return 9; default: return 0; }
    }

    /** Material balance from `sideChar`'s point of view. */
    public static int material(String fen, char sideChar) {
        int s = 0;
        for (char c : expand(fen)) { if (c == 0) continue; boolean white = Character.isUpperCase(c); s += (white == (sideChar == 'w') ? 1 : -1) * value(c); }
        return s;
    }

    public static String flipSide(String fen) {
        String[] p = fen.split(" ");
        return p[0] + " " + (p[1].equals("w") ? "b" : "w") + " " + p[2] + " - 0 1";
    }

    /** Best-effort full FEN from a single screenshot (side to move from the last-move highlight, castling from home squares). */
    public static String guess(char[] b, int fromSq, int toSq) {
        char side = 'w';
        if (toSq >= 0 && b[toSq] != 0) side = Character.isUpperCase(b[toSq]) ? 'b' : 'w';
        StringBuilder c = new StringBuilder();
        if (b[4] == 'K' && b[7] == 'R') c.append('K');
        if (b[4] == 'K' && b[0] == 'R') c.append('Q');
        if (b[60] == 'k' && b[63] == 'r') c.append('k');
        if (b[60] == 'k' && b[56] == 'r') c.append('q');
        String ep = "-";
        if (fromSq >= 0 && toSq >= 0 && Character.toLowerCase(b[toSq]) == 'p' && Math.abs(toSq / 8 - fromSq / 8) == 2)
            ep = sqName((fromSq + toSq) / 2);
        return placementOf(b) + " " + side + " " + (c.length() == 0 ? "-" : c) + " " + ep + " 0 1";
    }
}

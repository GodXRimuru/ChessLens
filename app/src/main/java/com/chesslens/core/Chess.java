package com.chesslens.core;

import java.util.*;

/** Self-contained chess rules (no engine needed): legal moves, make/undo-by-copy, check/mate/draw detection, SAN-free UCI moves. */
public final class Chess {
    public static final String START = Fen.START;
    // board[sq]: 0 empty, uppercase white, lowercase black. sq = file + 8*rank, a1 = 0.
    private char[] b = new char[64];
    private boolean white = true; private boolean wK, wQ, bK, bQ; private int ep = -1, half, full = 1;
    private final ArrayList<Long> history = new ArrayList<>();   // position hashes for repetition
    private final ArrayList<String> played = new ArrayList<>();

    public Chess() { this(START); }
    public Chess(String fen) { load(fen); }

    public void load(String fen) {
        String[] p = fen.trim().split("\\s+");
        b = Fen.expand(fen); white = p.length < 2 || p[1].equals("w");
        String c = p.length > 2 ? p[2] : "-"; wK = c.contains("K"); wQ = c.contains("Q"); bK = c.contains("k"); bQ = c.contains("q");
        ep = p.length > 3 && !p[3].equals("-") ? Fen.sq(p[3]) : -1;
        half = p.length > 4 ? Integer.parseInt(p[4]) : 0; full = p.length > 5 ? Integer.parseInt(p[5]) : 1;
        history.clear(); played.clear(); history.add(key());
    }

    public Chess copy() { Chess c = new Chess(fen()); c.history.clear(); c.history.addAll(history); c.played.addAll(played); return c; }

    public String fen() {
        StringBuilder c = new StringBuilder(); if (wK) c.append('K'); if (wQ) c.append('Q'); if (bK) c.append('k'); if (bQ) c.append('q');
        return Fen.placementOf(b) + " " + (white ? 'w' : 'b') + " " + (c.length() == 0 ? "-" : c) + " " + (ep < 0 ? "-" : Fen.sqName(ep)) + " " + half + " " + full;
    }
    public boolean whiteToMove() { return white; }
    public char pieceAt(int sq) { return b[sq]; }
    public int fullMoveNumber() { return full; }
    public List<String> moves() { return Collections.unmodifiableList(played); }
    public int halfmoveClock() { return half; }

    private long key() {   // placement + side + castling + ep (Zobrist-free; collisions irrelevant for a 64-bit string hash)
        long h = 1125899906842597L; String s = Fen.placementOf(b) + (white ? 'w' : 'b') + (wK ? 'K' : '-') + (wQ ? 'Q' : '-') + (bK ? 'k' : '-') + (bQ ? 'q' : '-') + (epCapturable() ? ep : -1);
        for (int i = 0; i < s.length(); i++) h = 31 * h + s.charAt(i); return h;
    }
    private boolean epCapturable() {
        if (ep < 0) return false; int dir = white ? -1 : 1; char pawn = white ? 'P' : 'p'; int f = ep % 8, r = ep / 8 + dir;
        if (r < 0 || r > 7) return false;
        for (int df = -1; df <= 1; df += 2) { int ff = f + df; if (ff >= 0 && ff < 8 && b[ff + 8 * r] == pawn) return true; }
        return false;
    }

    private static boolean isWhite(char c) { return c >= 'A' && c <= 'Z'; }
    private static final int[] KN = {17, 15, 10, 6, -6, -10, -15, -17}, KD = {1, -1, 8, -8, 9, 7, -9, -7};

    private static boolean step(int sq, int d) {   // d keeps us on the board without wrapping
        int t = sq + d; if (t < 0 || t > 63) return false; int df = Math.abs(t % 8 - sq % 8), dr = Math.abs(t / 8 - sq / 8);
        return (df <= 2 && dr <= 2) && ((Math.abs(d) == 1 || Math.abs(d) == 8) ? df + dr == 1 : (Math.abs(d) == 9 || Math.abs(d) == 7) ? (df == 1 && dr == 1) : (df == 1 && dr == 2) || (df == 2 && dr == 1));
    }

    /** Is `sq` attacked by the side `byWhite`? */
    public boolean attacked(int sq, boolean byWhite) {
        char P = byWhite ? 'P' : 'p', N = byWhite ? 'N' : 'n', B = byWhite ? 'B' : 'b', R = byWhite ? 'R' : 'r', Q = byWhite ? 'Q' : 'q', K = byWhite ? 'K' : 'k';
        int pr = byWhite ? -1 : 1, f = sq % 8, r = sq / 8 + pr;
        if (r >= 0 && r < 8) for (int df = -1; df <= 1; df += 2) { int ff = f + df; if (ff >= 0 && ff < 8 && b[ff + 8 * r] == P) return true; }
        for (int d : KN) if (step(sq, d) && b[sq + d] == N) return true;
        for (int i = 0; i < 8; i++) if (i < 4 || true) { int d = KD[i]; if (step(sq, d) && b[sq + d] == K) return true; }
        for (int i = 0; i < 8; i++) {
            int d = KD[i]; boolean diag = Math.abs(d) == 9 || Math.abs(d) == 7; int s = sq;
            while (step(s, d)) { s += d; char c = b[s]; if (c == 0) continue; if (c == Q || (diag ? c == B : c == R)) return true; break; }
        }
        return false;
    }
    private int king(boolean w) { char k = w ? 'K' : 'k'; for (int i = 0; i < 64; i++) if (b[i] == k) return i; return -1; }
    public boolean inCheck() { int k = king(white); return k >= 0 && attacked(k, !white); }

    private void gen(int from, List<String> out) {   // pseudo-legal
        char p = b[from]; if (p == 0 || isWhite(p) != white) return; char t = Character.toLowerCase(p); int f = from % 8, r = from / 8;
        if (t == 'p') {
            int dir = white ? 1 : -1, promoRank = white ? 7 : 0, startRank = white ? 1 : 6, to = from + 8 * dir;
            if (to >= 0 && to < 64 && b[to] == 0) { add(out, from, to, r + dir == promoRank); if (r == startRank && b[to + 8 * dir] == 0) add(out, from, to + 8 * dir, false); }
            for (int df = -1; df <= 1; df += 2) { int ff = f + df, rr = r + dir; if (ff < 0 || ff > 7 || rr < 0 || rr > 7) continue; int s = ff + 8 * rr;
                if ((b[s] != 0 && isWhite(b[s]) != white) || s == ep) add(out, from, s, rr == promoRank); }
        } else if (t == 'n') { for (int d : KN) if (step(from, d)) { char c = b[from + d]; if (c == 0 || isWhite(c) != white) add(out, from, from + d, false); } }
        else if (t == 'k') {
            for (int d : KD) if (step(from, d)) { char c = b[from + d]; if (c == 0 || isWhite(c) != white) add(out, from, from + d, false); }
            int home = white ? 4 : 60;
            if (from == home && !attacked(home, !white)) {
                if ((white ? wK : bK) && b[home + 1] == 0 && b[home + 2] == 0 && b[home + 3] == (white ? 'R' : 'r') && !attacked(home + 1, !white) && !attacked(home + 2, !white)) add(out, from, home + 2, false);
                if ((white ? wQ : bQ) && b[home - 1] == 0 && b[home - 2] == 0 && b[home - 3] == 0 && b[home - 4] == (white ? 'R' : 'r') && !attacked(home - 1, !white) && !attacked(home - 2, !white)) add(out, from, home - 2, false);
            }
        } else {
            for (int i = 0; i < 8; i++) { int d = KD[i]; boolean diag = Math.abs(d) == 9 || Math.abs(d) == 7; if (t == 'b' && !diag) continue; if (t == 'r' && diag) continue;
                int s = from; while (step(s, d)) { s += d; char c = b[s]; if (c == 0) { add(out, from, s, false); continue; } if (isWhite(c) != white) add(out, from, s, false); break; } }
        }
    }
    private static void add(List<String> out, int from, int to, boolean promo) {
        String m = Fen.sqName(from) + Fen.sqName(to);
        if (promo) { out.add(m + "q"); out.add(m + "r"); out.add(m + "b"); out.add(m + "n"); } else out.add(m);
    }

    /** Applies a UCI move without legality checks (used internally). */
    private void apply(String m) {
        int from = Fen.sq(m.substring(0, 2)), to = Fen.sq(m.substring(2, 4)); char p = b[from]; char t = Character.toLowerCase(p); boolean cap = b[to] != 0;
        if (t == 'p' && to == ep && !cap) { b[to + (white ? -8 : 8)] = 0; cap = true; }
        b[to] = p; b[from] = 0;
        if (m.length() > 4) b[to] = white ? Character.toUpperCase(m.charAt(4)) : Character.toLowerCase(m.charAt(4));
        if (t == 'k' && Math.abs(to - from) == 2) { if (to > from) { b[to - 1] = b[to + 1]; b[to + 1] = 0; } else { b[to + 1] = b[to - 2]; b[to - 2] = 0; } }
        ep = (t == 'p' && Math.abs(to - from) == 16) ? (from + to) / 2 : -1;
        if (p == 'K') { wK = wQ = false; } if (p == 'k') { bK = bQ = false; }
        if (from == 0 || to == 0) wQ = false; if (from == 7 || to == 7) wK = false; if (from == 56 || to == 56) bQ = false; if (from == 63 || to == 63) bK = false;
        half = (t == 'p' || cap) ? 0 : half + 1; if (!white) full++; white = !white;
    }

    public List<String> legalMoves() {
        List<String> ps = new ArrayList<>(), out = new ArrayList<>();
        for (int i = 0; i < 64; i++) gen(i, ps);
        for (String m : ps) { Chess c = quick(); c.apply(m); int k = c.king(!c.white); if (k >= 0 && !c.attacked(k, c.white)) out.add(m); }
        return out;
    }
    private Chess quick() { Chess c = new Chess(); c.b = b.clone(); c.white = white; c.wK = wK; c.wQ = wQ; c.bK = bK; c.bQ = bQ; c.ep = ep; c.half = half; c.full = full; return c; }
    public List<String> legalMovesFrom(int sq) { List<String> o = new ArrayList<>(); String pre = Fen.sqName(sq); for (String m : legalMoves()) if (m.startsWith(pre)) o.add(m); return o; }
    public boolean isLegal(String m) { return legalMoves().contains(m); }

    /** Plays a legal UCI move; returns false (and changes nothing) if it is illegal. */
    public boolean play(String m) { if (!isLegal(m)) return false; apply(m); played.add(m); history.add(key()); return true; }

    public enum End { NONE, CHECKMATE, STALEMATE, INSUFFICIENT, FIFTY, REPETITION }
    public int repetitions() { long k = history.get(history.size() - 1); int n = 0; for (long h : history) if (h == k) n++; return n; }
    public boolean insufficientMaterial() {
        int minors = 0, bishopsW = 0, bishopsB = 0; ArrayList<Integer> bishopSq = new ArrayList<>(); int knights = 0;
        for (int i = 0; i < 64; i++) { char c = Character.toLowerCase(b[i]); if (c == 0 || c == 'k') continue; if (c == 'p' || c == 'r' || c == 'q') return false;
            if (c == 'n') knights++; else bishopSq.add(i); }
        if (knights + bishopSq.size() <= 1) return true;
        if (knights == 0) { int col = -1; for (int s : bishopSq) { int c = (s % 8 + s / 8) % 2; if (col >= 0 && c != col) return false; col = c; } return true; }  // only same-colour bishops
        return false;
    }
    public End end() {
        List<String> lm = legalMoves();
        if (lm.isEmpty()) return inCheck() ? End.CHECKMATE : End.STALEMATE;
        if (insufficientMaterial()) return End.INSUFFICIENT;
        if (repetitions() >= 3) return End.REPETITION;
        if (half >= 100) return End.FIFTY;
        return End.NONE;
    }

    /** Convenience: SAN for a legal move. */
    public String san(String m) {
        List<String> legal = legalMoves(); Chess c = quick(); c.apply(m); boolean chk = c.inCheck();
        return San.of(fen(), m, legal, chk);
    }

    public static long perft(Chess c, int depth) {
        if (depth == 0) return 1; long n = 0;
        for (String m : c.legalMoves()) { if (depth == 1) { n++; continue; } Chess d = c.quick(); d.apply(m); n += perft(d, depth - 1); }
        return n;
    }
}

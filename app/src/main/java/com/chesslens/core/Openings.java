package com.chesslens.core;

import java.io.*;
import java.util.*;

/** Opening identification by ACTUAL POSITION (so transpositions work), from assets/openings.txt: ECO \t name \t variation \t SAN moves. */
public final class Openings {
    public static final class Info {
        public final String eco, name, variation, moves; public final int plies;
        Info(String e, String n, String v, String m, int p) { eco = e; name = n; variation = v; moves = m; plies = p; }
        public String title() { return variation.isEmpty() ? name : name + ": " + variation; }
        @Override public String toString() { return eco + " " + title(); }
    }
    private final Map<String, Info> byPos = new HashMap<>();   // placement + side -> deepest/most specific line reaching it
    private final List<Info> lines = new ArrayList<>();

    static String key(String fen) { return Fen.placement(fen) + " " + Fen.side(fen); }

    public static Openings load(InputStream in) throws IOException {
        Openings o = new Openings(); BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8")); String l;
        while ((l = br.readLine()) != null) {
            l = l.trim(); if (l.isEmpty() || l.startsWith("#")) continue;
            String[] t = l.split("\t", -1); if (t.length < 4) continue;
            Chess c = new Chess(); int ply = 0; boolean ok = true;
            for (String san : t[3].trim().split("\\s+")) {
                String want = san.replace("+", "").replace("#", ""), uci = null;
                for (String m : c.legalMoves()) if (c.san(m).replace("+", "").replace("#", "").equals(want)) { uci = m; break; }
                if (uci == null) { ok = false; break; }
                c.play(uci); ply++;
            }
            if (!ok) throw new IOException("bad opening line (" + t[0] + " " + t[1] + "): " + t[3]);
            Info in2 = new Info(t[0], t[1], t[2], t[3].trim(), ply); o.lines.add(in2);
            String k = key(c.fen()); Info prev = o.byPos.get(k);
            if (prev == null || prev.plies <= ply) o.byPos.put(k, in2);   // more specific (longer) naming wins
        }
        return o;
    }
    public int size() { return lines.size(); }
    public List<Info> all() { return Collections.unmodifiableList(lines); }

    /** Opening for a position (FEN), or null if it isn't a known opening position. */
    public Info lookup(String fen) { return byPos.get(key(fen)); }

    /** Deepest opening reached anywhere along a move sequence (UCI) from the start position: the "current opening" even after leaving theory. */
    public Info identify(List<String> uciMoves) {
        Chess c = new Chess(); Info best = lookup(c.fen());
        for (String m : uciMoves) { if (!c.play(m)) break; Info i = lookup(c.fen()); if (i != null) best = i; }
        return best;
    }
    /** True while the position is still inside known theory. */
    public boolean inBook(String fen) { return byPos.containsKey(key(fen)); }
}

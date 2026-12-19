package com.chesslens.core;

import java.io.*;
import java.util.*;

/** Learned piece silhouettes (48x48) and rank-label shapes (40x40). */
public final class Templates {
    public final Map<Character, float[]> piece = new LinkedHashMap<>();
    public final Map<Character, float[]> label = new LinkedHashMap<>();

    public static Templates load(InputStream in) throws IOException {
        Templates t = new Templates();
        BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        String line;
        while ((line = br.readLine()) != null) {
            String[] p = line.trim().split(" ");
            if (p.length < 3) continue;
            float[] v = new float[p.length - 2];
            for (int i = 2; i < p.length; i++) v[i - 2] = Float.parseFloat(p[i]);
            if (p[0].equals("P")) t.piece.put(p[1].charAt(0), v); else t.label.put(p[1].charAt(0), v);
        }
        return t;
    }

    public void write(Writer w) throws IOException {
        for (Map.Entry<Character, float[]> e : piece.entrySet()) w.write(line("P", e.getKey(), e.getValue()));
        for (Map.Entry<Character, float[]> e : label.entrySet()) w.write(line("L", e.getKey(), e.getValue()));
    }

    private static String line(String k, char c, float[] v) {
        StringBuilder sb = new StringBuilder(k).append(' ').append(c);
        for (float f : v) sb.append(' ').append(String.format(Locale.US, "%.3f", f));
        return sb.append('\n').toString();
    }

    /** Best piece type (lower-case letter) by intersection-over-union of silhouettes. */
    public char bestPiece(float[] sil) {
        return bestPieceMatch(sil).piece;
    }

    public static final class Match {
        public final char piece;
        public final double confidence;
        Match(char piece, double confidence) { this.piece = piece; this.confidence = confidence; }
    }

    /** Best piece type and its overlap score; callers can reject uncertain readings. */
    public Match bestPieceMatch(float[] sil) {
        char best = '?'; double bs = -1;
        for (Map.Entry<Character, float[]> e : piece.entrySet()) {
            float[] t = e.getValue(); double mn = 0, mx = 0;
            for (int i = 0; i < sil.length; i++) { mn += Math.min(sil[i], t[i]); mx += Math.max(sil[i], t[i]); }
            double s = mx > 0 ? mn / mx : 0;
            if (s > bs) { bs = s; best = e.getKey(); }
        }
        return new Match(best, Math.max(0, bs));
    }

    /** '8' => white at bottom, '1' => white at top. */
    public char bestLabel(float[] d) {
        char best = '8'; double bs = -1;
        double ds = 0; for (float f : d) ds += f;
        for (Map.Entry<Character, float[]> e : label.entrySet()) {
            float[] t = e.getValue(); double dot = 0, ts = 0;
            for (int i = 0; i < d.length; i++) { dot += d[i] * t[i]; ts += t[i]; }
            double s = dot / Math.max(1.0, Math.sqrt(ds * ts));
            if (s > bs) { bs = s; best = e.getKey(); }
        }
        return best;
    }
}

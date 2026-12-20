package com.chesslens.core;

/** Finds the Chess.com (green theme) board in a screenshot and reads the position + last-move highlight. */
public final class BoardReader {
    private BoardReader() {}
    static final int LR = 238, LG = 238, LB = 210, DR = 118, DG = 150, DB = 85;
    public static final int N = 48, LBL = 40;

    public static final class Board {
        public final int left, top, size;
        public Board(int l, int t, int s) { left = l; top = t; size = s; }
        public double sq() { return size / 8.0; }
    }

    public static final class Info { public float[] sil; public double luma; public boolean highlighted; }

    public static final class Scan {
        public Board board;
        public char[][] rows = new char[8][8];   // as seen on screen, row 0 = top
        public char[] b64 = new char[64];        // a1 = 0 ... h8 = 63, 0 = empty
        public boolean whiteAtBottom;
        public int fromSq = -1, toSq = -1;
        public String placement;
        /** Mean silhouette-template overlap for occupied squares, from 0 to 1. */
        public double confidence;
    }

    private static int[] longest(int[] counts, double thr) {
        int bs = 0, be = 0, s = -1;
        for (int i = 0; i <= counts.length; i++) {
            boolean on = i < counts.length && counts[i] > thr;
            if (on && s < 0) s = i;
            if (!on && s >= 0) { if (i - s > be - bs) { bs = s; be = i; } s = -1; }
        }
        return new int[]{bs, be};
    }

    private static boolean near(int r, int g, int b, int cr, int cg, int cb, int tol) {
        return Math.abs(r - cr) <= tol && Math.abs(g - cg) <= tol && Math.abs(b - cb) <= tol;
    }

    public static Board findBoard(int[] px, int w, int h) {
        int[] rc = new int[h], cc = new int[w];
        for (int y = 0; y < h; y++) {
            int o = y * w;
            for (int x = 0; x < w; x++) {
                int p = px[o + x], r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
                if (near(r, g, b, LR, LG, LB, 14) || near(r, g, b, DR, DG, DB, 14)) { rc[y]++; cc[x]++; }
            }
        }
        int[] rr = longest(rc, 0.30 * w), cr = longest(cc, 0.12 * h);
        int rl = rr[1] - rr[0], cl = cr[1] - cr[0];
        if (rl < 80 || cl < 80 || Math.abs(rl - cl) > 0.15 * Math.max(rl, cl)) return null;
        return new Board(cr[0], rr[0], Math.min(rl, cl));
    }

    private static int[] crop(int[] px, int w, int x0, int y0, int cw, int ch) {
        int[] o = new int[cw * ch];
        for (int y = 0; y < ch; y++) System.arraycopy(px, (y0 + y) * w + x0, o, y * cw, cw);
        return o;
    }

    private static int[] baseColor(int[] c) {
        int[] cnt = new int[32768];
        for (int p : c) cnt[(((p >> 19) & 31) << 10) | (((p >> 11) & 31) << 5) | ((p >> 3) & 31)]++;
        int bi = 0; for (int i = 1; i < cnt.length; i++) if (cnt[i] > cnt[bi]) bi = i;
        return new int[]{((bi >> 10) & 31) * 8 + 4, ((bi >> 5) & 31) * 8 + 4, (bi & 31) * 8 + 4};
    }

    private static Info analyse(int[] c, int cw, int ch) {
        Info info = new Info();
        int[] base = baseColor(c);
        info.highlighted = Math.max(Math.abs(base[0] - LR), Math.max(Math.abs(base[1] - LG), Math.abs(base[2] - LB))) > 25
                && Math.max(Math.abs(base[0] - DR), Math.max(Math.abs(base[1] - DG), Math.abs(base[2] - DB))) > 25;
        boolean[] m = new boolean[cw * ch]; int cnt = 0;
        for (int i = 0; i < m.length; i++) {
            int p = c[i];
            m[i] = Math.abs(((p >> 16) & 255) - base[0]) + Math.abs(((p >> 8) & 255) - base[1]) + Math.abs((p & 255) - base[2]) > 36;
            if (m[i]) cnt++;
        }
        if (cnt < 0.03 * m.length) return info;                       // empty square (labels only)
        m = Morph.erodeBox(Morph.dilateBox(m, cw, ch, 3), cw, ch, 3); // closing
        m = Morph.fillHoles(m, cw, ch);
        m = Morph.dilateBox(Morph.erodeBox(m, cw, ch, 7), cw, ch, 7); // opening
        int area = 0; for (boolean b : m) if (b) area++;
        if (area < 0.06 * m.length) return info;
        // piece body brightness (white vs black piece)
        boolean[] inner = m; for (int i = 0; i < 14; i++) inner = Morph.erodeCross(inner, cw, ch);
        double sum = 0; int n = 0;
        for (int i = 0; i < inner.length; i++) if (inner[i]) { int p = c[i]; sum += (((p >> 16) & 255) + ((p >> 8) & 255) + (p & 255)) / 3.0; n++; }
        if (n < 20) { sum = 0; n = 0; for (int i = 0; i < m.length; i++) if (m[i]) { int p = c[i]; sum += (((p >> 16) & 255) + ((p >> 8) & 255) + (p & 255)) / 3.0; n++; } }
        info.luma = sum / Math.max(1, n);
        boolean[] big = Morph.largest(m, cw, ch);
        int x0 = cw, x1 = -1, y0 = ch, y1 = -1;
        for (int y = 0; y < ch; y++) for (int x = 0; x < cw; x++) if (big[y * cw + x]) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; }
        int bw = x1 - x0 + 1, bh = y1 - y0 + 1;
        float[] s = new float[N * N];
        for (int ty = 0; ty < N; ty++) for (int tx = 0; tx < N; tx++) {   // box-average resample of the silhouette
            double sx0 = x0 + tx * bw / (double) N, sx1 = x0 + (tx + 1) * bw / (double) N;
            double sy0 = y0 + ty * bh / (double) N, sy1 = y0 + (ty + 1) * bh / (double) N;
            double acc = 0, wsum = 0;
            for (int yy = (int) Math.floor(sy0); yy < Math.ceil(sy1); yy++) for (int xx = (int) Math.floor(sx0); xx < Math.ceil(sx1); xx++) {
                double wx = Math.min(xx + 1, sx1) - Math.max(xx, sx0), wy = Math.min(yy + 1, sy1) - Math.max(yy, sy0);
                if (wx <= 0 || wy <= 0) continue;
                double wgt = wx * wy; wsum += wgt; if (big[yy * cw + xx]) acc += wgt;
            }
            s[ty * N + tx] = (float) (wsum > 0 ? acc / wsum : 0);
        }
        info.sil = s;
        return info;
    }

    public static Info[][] readGrid(int[] px, int w, int h, Board b) {
        Info[][] g = new Info[8][8]; double s = b.sq();
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) {
            int y0 = (int) Math.round(b.top + r * s), y1 = (int) Math.round(b.top + (r + 1) * s);
            int x0 = (int) Math.round(b.left + c * s), x1 = (int) Math.round(b.left + (c + 1) * s);
            if (y1 > h || x1 > w) { g[r][c] = new Info(); continue; }
            g[r][c] = analyse(crop(px, w, x0, y0, x1 - x0, y1 - y0), x1 - x0, y1 - y0);
        }
        return g;
    }

    /** Pattern of the rank digit in the top-left square (used to tell which side is at the bottom). */
    public static float[] labelPattern(int[] px, int w, int h, Board b) {
        double s = b.sq(); int sz = (int) Math.round(s);
        int[] c = crop(px, w, b.left, b.top, sz, sz); int[] base = baseColor(c);
        float[] d = new float[LBL * LBL];
        for (int y = 0; y < LBL; y++) for (int x = 0; x < LBL; x++) {
            int p = c[y * sz + x];
            d[y * LBL + x] = Math.abs(((p >> 16) & 255) - base[0]) + Math.abs(((p >> 8) & 255) - base[1]) + Math.abs((p & 255) - base[2]) > 40 ? 1f : 0f;
        }
        return d;
    }

    public static Scan scan(int[] px, int w, int h, Templates t) {
        return scan(px, w, h, t, null);
    }

    /** Reads a known board rectangle without the full-screen colour search. */
    public static Scan scan(int[] px, int w, int h, Templates t, Board knownBoard) {
        Board b = knownBoard == null ? findBoard(px, w, h) : knownBoard;
        if (b == null) return null;
        Info[][] g = readGrid(px, w, h, b);
        Scan s = new Scan(); s.board = b;
        s.whiteAtBottom = t.bestLabel(labelPattern(px, w, h, b)) == '8';
        double confidence = 0; int pieces = 0;
        java.util.ArrayList<Integer> to = new java.util.ArrayList<>(), from = new java.util.ArrayList<>();
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) {
            char ch = '.';
            if (g[r][c].sil != null) {
                Templates.Match match = t.bestPieceMatch(g[r][c].sil);
                ch = match.piece; confidence += match.confidence; pieces++;
                if (g[r][c].luma > 150) ch = Character.toUpperCase(ch);
            }
            s.rows[r][c] = ch;
            int sq = s.whiteAtBottom ? c + 8 * (7 - r) : (7 - c) + 8 * r;
            s.b64[sq] = ch == '.' ? 0 : ch;
            if (g[r][c].highlighted) { if (ch == '.') from.add(sq); else to.add(sq); }
        }
        if (!from.isEmpty() && !to.isEmpty()) { s.fromSq = from.get(0); s.toSq = to.get(0); }
        s.confidence = pieces == 0 ? 0 : confidence / pieces;
        s.placement = Fen.placementOf(s.b64);
        return s;
    }
}

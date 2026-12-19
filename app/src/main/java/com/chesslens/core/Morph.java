package com.chesslens.core;

/** Small binary-image helpers (squares are ~135x135, so plain loops are fast enough). */
final class Morph {
    private Morph() {}

    static boolean[] erodeBox(boolean[] m, int w, int h, int k) {
        int r = k / 2; boolean[] t = new boolean[w * h], o = new boolean[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            boolean v = true;
            for (int d = -r; d <= r && v; d++) { int xx = x + d; if (xx < 0 || xx >= w || !m[y * w + xx]) v = false; }
            t[y * w + x] = v;
        }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            boolean v = true;
            for (int d = -r; d <= r && v; d++) { int yy = y + d; if (yy < 0 || yy >= h || !t[yy * w + x]) v = false; }
            o[y * w + x] = v;
        }
        return o;
    }

    static boolean[] dilateBox(boolean[] m, int w, int h, int k) {
        int r = k / 2; boolean[] t = new boolean[w * h], o = new boolean[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            boolean v = false;
            for (int d = -r; d <= r && !v; d++) { int xx = x + d; if (xx >= 0 && xx < w && m[y * w + xx]) v = true; }
            t[y * w + x] = v;
        }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            boolean v = false;
            for (int d = -r; d <= r && !v; d++) { int yy = y + d; if (yy >= 0 && yy < h && t[yy * w + x]) v = true; }
            o[y * w + x] = v;
        }
        return o;
    }

    static boolean[] erodeCross(boolean[] m, int w, int h) {
        boolean[] o = new boolean[w * h];
        for (int y = 1; y < h - 1; y++) for (int x = 1; x < w - 1; x++) {
            int i = y * w + x;
            o[i] = m[i] && m[i - 1] && m[i + 1] && m[i - w] && m[i + w];
        }
        return o;
    }

    static boolean[] fillHoles(boolean[] m, int w, int h) {
        boolean[] bg = new boolean[w * h]; int[] q = new int[w * h]; int qh = 0, qt = 0;
        for (int x = 0; x < w; x++) { for (int y : new int[]{0, h - 1}) { int i = y * w + x; if (!m[i] && !bg[i]) { bg[i] = true; q[qt++] = i; } } }
        for (int y = 0; y < h; y++) { for (int x : new int[]{0, w - 1}) { int i = y * w + x; if (!m[i] && !bg[i]) { bg[i] = true; q[qt++] = i; } } }
        while (qh < qt) {
            int i = q[qh++], x = i % w, y = i / w;
            if (x > 0 && !m[i - 1] && !bg[i - 1]) { bg[i - 1] = true; q[qt++] = i - 1; }
            if (x < w - 1 && !m[i + 1] && !bg[i + 1]) { bg[i + 1] = true; q[qt++] = i + 1; }
            if (y > 0 && !m[i - w] && !bg[i - w]) { bg[i - w] = true; q[qt++] = i - w; }
            if (y < h - 1 && !m[i + w] && !bg[i + w]) { bg[i + w] = true; q[qt++] = i + w; }
        }
        boolean[] o = new boolean[w * h];
        for (int i = 0; i < o.length; i++) o[i] = !bg[i];
        return o;
    }

    static boolean[] largest(boolean[] m, int w, int h) {
        int[] lab = new int[w * h]; int[] q = new int[w * h]; int best = 0, bestSize = 0, n = 0;
        for (int s = 0; s < m.length; s++) {
            if (!m[s] || lab[s] != 0) continue;
            n++; int qh = 0, qt = 0; q[qt++] = s; lab[s] = n;
            while (qh < qt) {
                int i = q[qh++], x = i % w, y = i / w;
                if (x > 0 && m[i - 1] && lab[i - 1] == 0) { lab[i - 1] = n; q[qt++] = i - 1; }
                if (x < w - 1 && m[i + 1] && lab[i + 1] == 0) { lab[i + 1] = n; q[qt++] = i + 1; }
                if (y > 0 && m[i - w] && lab[i - w] == 0) { lab[i - w] = n; q[qt++] = i - w; }
                if (y < h - 1 && m[i + w] && lab[i + w] == 0) { lab[i + w] = n; q[qt++] = i + w; }
            }
            if (qt > bestSize) { bestSize = qt; best = n; }
        }
        boolean[] o = new boolean[w * h];
        for (int i = 0; i < o.length; i++) o[i] = lab[i] == best && best != 0;
        return o;
    }
}

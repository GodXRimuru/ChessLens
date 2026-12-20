package com.chesslens.tools;

import com.chesslens.core.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;

/** Desktop check of the core logic: trains templates, reads the screenshots, rates the Opera Game. */
public class JvmTest {
    static int[] w, h;
    static int[] load(String p, int[] wh) throws IOException {
        BufferedImage im = ImageIO.read(new File(p)); wh[0] = im.getWidth(); wh[1] = im.getHeight();
        int[] px = new int[wh[0] * wh[1]]; im.getRGB(0, 0, wh[0], wh[1], px, 0, wh[0]); return px;
    }
    public static void main(String[] a) throws Exception {
        String U = a[0], assets = a[1], sf = a[2]; int[] wh = new int[2];
        // ---- 1. train templates from the two starting-position screenshots ----
        String[][] starts = {
            {"1000622254.jpg", "RNBKQBNR PPPPPPPP ........ ........ ........ ........ pppppppp rnbkqbnr", "0"},
            {"1000622252.jpg", "rnbqkbnr pppppppp ........ ........ ........ ........ PPPPPPPP RNBQKBNR", "1"}};
        Map<Character, double[]> acc = new TreeMap<>(); Map<Character, Integer> cnt = new HashMap<>();
        Templates T = new Templates();
        for (String[] s : starts) {
            int[] px = load(U + "/" + s[0], wh); BoardReader.Board b = BoardReader.findBoard(px, wh[0], wh[1]);
            BoardReader.Info[][] g = BoardReader.readGrid(px, wh[0], wh[1], b); String[] rows = s[1].split(" ");
            for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) {
                char ch = rows[r].charAt(c); if (ch == '.') continue; char k = Character.toLowerCase(ch);
                double[] d = acc.computeIfAbsent(k, x -> new double[BoardReader.N * BoardReader.N]);
                for (int i = 0; i < d.length; i++) d[i] += g[r][c].sil[i];
                cnt.merge(k, 1, Integer::sum);
            }
            T.label.put(s[2].equals("1") ? '8' : '1', BoardReader.labelPattern(px, wh[0], wh[1], b));
        }
        for (Map.Entry<Character, double[]> e : acc.entrySet()) {
            float[] f = new float[e.getValue().length]; for (int i = 0; i < f.length; i++) f[i] = (float) (e.getValue()[i] / cnt.get(e.getKey()));
            T.piece.put(e.getKey(), f);
        }
        try (Writer wr = new FileWriter(assets + "/templates.txt")) { T.write(wr); }
        T = Templates.load(new FileInputStream(assets + "/templates.txt"));   // round-trip through the file the app will read

        // ---- 2. read every screenshot and compare with the positions typed in by eye ----
        Object[][] truth = {
            {"1000622260.jpg", false, "..K..... ........ ..rq...P b.....P. P....... ...p...p pp...p.. .....k.."},
            {"1000622259.jpg", false, "........ ..K..... .r.B...P b..q..P. P....... ...p...p pp...p.. .....k.."},
            {"1000622258.jpg", false, ".KR..B.R P.....PP ..b.qP.. ........ ........ .......p pp.p.p.. r.bk...r"},
            {"1000622257.jpg", false, ".KR..B.R PP....PP ..P.qP.. .b.p.... ........ .......p pp.p.p.. r.bk...r"},
            {"1000622256.jpg", false, "R..K.B.R PPP.PPPP .....N.. .b..N... ....p... ..n.q..p pp.p.p.. r.bk...r"},
            {"1000622255.jpg", false, "R..KQB.R PPP.PPPP .....N.. .b...... ...Np... ..n..p.p pp.p.p.. r.bkq..r"},
            {"1000622264.jpg", true, "r.b..rk. p.....pp ..p.p... ....P... .Rp..... .....N.. P.P..PPP ...q.RK."},
            {"1000622263.jpg", true, "r.bq.rk. p..n.ppp ..p.p... ....P... .RpP.... .....N.. P.P..PPP ..BQ.RK."},
            {"1000622262.jpg", true, "r.bq.rk. pp.n.ppp ..p.p... ....P... .bBP.... .....N.. P.P..PPP .RBQ.RK."},
            {"1000622261.jpg", true, "r.bq.rk. pp.n.ppp ..p.p... ..b.P... ..BP.... .....N.. P.P..PPP R.BQ.RK."}};
        int ok = 0, tot = 0, orientOk = 0;
        for (Object[] t : truth) {
            int[] px = load(U + "/" + t[0], wh); long t0 = System.nanoTime();
            BoardReader.Scan s = BoardReader.scan(px, wh[0], wh[1], T); long ms = (System.nanoTime() - t0) / 1000000;
            String[] exp = ((String) t[2]).split(" "); int good = 0;
            for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) { tot++; if (s.rows[r][c] == exp[r].charAt(c)) { ok++; good++; } }
            boolean o = s.whiteAtBottom == (Boolean) t[1]; if (o) orientOk++;
            System.out.printf("%s  %d/64 squares, orientation %s, last move %s->%s  (%d ms)%n", t[0], good, o ? "OK" : "WRONG",
                s.fromSq >= 0 ? Fen.sqName(s.fromSq) : "-", s.toSq >= 0 ? Fen.sqName(s.toSq) : "-", ms);
        }
        System.out.printf("SCREENSHOTS: %d/%d squares, orientation %d/%d%n%n", ok, tot, orientOk, truth.length);

        // ---- 3. engine: rate Morphy's Opera Game ply by ply through the same GameTracker the app uses ----
        Book book = Book.load(new FileInputStream(assets + "/book.txt"));
        System.out.println("book positions: " + book.size());
        try (Engine eng = new Engine(sf, 1, 64)) {
            GameTracker gt = new GameTracker(eng, book);
            String fen = Fen.START;
            // first scan = the start position (no highlight), as the app would see it
            BoardReader.Scan s0 = new BoardReader.Scan(); s0.b64 = Fen.expand(fen); s0.placement = Fen.placement(fen);
            gt.onScan(s0);
            String[] game = ("e2e4 e7e5 g1f3 d7d6 d2d4 c8g4 d4e5 g4f3 d1f3 d6e5 f1c4 g8f6 f3b3 d8e7 b1c3 c7c6 c1g5 b7b5 c3b5 c6b5 c4b5 b8d7 " +
                "e1c1 a8d8 d1d7 d8d7 h1d1 e7e6 b5d7 f6d7 b3b8 d7b8 d1d8").split(" ");
            String[] names = ("e4 e5 Nf3 d6 d4 Bg4 dxe5 Bxf3 Qxf3 dxe5 Bc4 Nf6 Qb3 Qe7 Nc3 c6 Bg5 b5 Nxb5 cxb5 Bxb5+ Nbd7 O-O-O Rd8 " +
                "Rxd7 Rxd7 Rd1 Qe6 Bxd7+ Nxd7 Qb8+ Nxb8 Rd8#").split(" ");
            StringBuilder line = new StringBuilder(); String brilliant = null; int rated = 0;
            for (int i = 0; i < game.length; i++) {
                Engine.Pos p = eng.after(fen, game[i]);
                BoardReader.Scan s = new BoardReader.Scan(); s.b64 = Fen.expand(p.fen); s.placement = Fen.placement(p.fen);
                s.fromSq = Fen.sq(game[i].substring(0, 2)); s.toSq = Fen.sq(game[i].substring(2, 4));
                GameTracker.Result r = gt.onScan(s); fen = p.fen;
                if (r != null) { rated++; line.append(String.format("%d.%s %s  ", i / 2 + 1, i % 2 == 0 ? "" : "..", names[i] + "=" + r.rating.label)); if (r.rating.label.equals("Brilliant")) brilliant = names[i]; }
                else if (!p.inCheck || i < game.length - 1) line.append(names[i]).append("=(not rated)  ");
                if (i % 4 == 3) { System.out.println(line); line.setLength(0); }
            }
            System.out.println(line);
            System.out.println("plies rated: " + rated + " of " + game.length + " | Brilliant found at: " + brilliant);
        }
    }
}

package com.chesslens.tools;

import com.chesslens.core.*;
import java.util.*;

/** Desktop bot tests. Usage: BotLeague smoke | match <botA-spec> <botB-spec> <games> | calib
 *  Engine binaries come from -Dsf=, -Dpatricia=, -Dmcumax= (paths to Linux builds). */
public class BotLeague {
    static String path(String id) {
        switch (id) { case "stockfish": return System.getProperty("sf"); case "patricia": return System.getProperty("patricia"); default: return System.getProperty("mcumax"); }
    }
    static BotSpec bot(String engine, int elo, int blunder, int variety, int think) {
        BotSpec b = new BotSpec(); b.engineId = engine; b.elo = elo; b.blunder = blunder; b.variety = variety; b.thinkMs = think; b.useBook = false; b.name = engine + "@" + elo; return b;
    }

    /** Plays `games` games (colours alternate, 4 random opening plies) and returns A's score in [0,1]. */
    static double match(BotSpec a, BotSpec b, int games, long seed) throws Exception {
        try (Engine ea = new Engine(path(a.engineId), 1, 32); Engine eb = new Engine(path(b.engineId), 1, 32)) {
            double score = 0; Random rnd = new Random(seed);
            for (int g = 0; g < games; g++) {
                ea.newGame(); eb.newGame();
                BotPlayer pa = new BotPlayer(ea, a, null, seed + g), pb = new BotPlayer(eb, b, null, seed + 99 + g);
                pa.configure(); pb.configure();
                boolean aWhite = g % 2 == 0;
                Chess c = new Chess(); List<String> moves = new ArrayList<>();
                for (int i = 0; i < 4; i++) { List<String> l = c.legalMoves(); String m = l.get(rnd.nextInt(l.size())); c.play(m); moves.add(m); }
                double res = 0.5;
                for (int ply = 4; ply < 240; ply++) {
                    Chess.End end = c.end();
                    if (end != Chess.End.NONE) {
                        if (end.toString().contains("MATE")) res = (c.whiteToMove() == aWhite) ? 0 : 1; else res = 0.5; break;
                    }
                    boolean aTurn = c.whiteToMove() == aWhite;
                    String m = (aTurn ? pa : pb).chooseMove(Fen.START, moves);
                    if (m == null) break;
                    c.play(m); moves.add(m);
                }
                score += res;
            }
            return score / games;
        }
    }

    static double eloDiff(double s) { s = Math.max(0.02, Math.min(0.98, s)); return -400 * Math.log10(1 / s - 1); }

    public static void main(String[] a) throws Exception {
        if (a[0].equals("smoke")) {
            Book book = null;
            for (BotSpec b : BotSpec.defaults()) {
                try (Engine e = new Engine(path(b.engineId), 1, 32)) {
                    e.newGame(); BotPlayer p = new BotPlayer(e, b, book, 1); p.configure();
                    long t = System.nanoTime(); List<String> moves = new ArrayList<>(Arrays.asList("e2e4", "e7e5", "g1f3", "b8c6"));
                    String m = p.chooseMove(Fen.START, moves);
                    System.out.printf("%-16s %-9s elo %4d -> %s  (%d ms)%n", b.name, b.engineId, b.elo, m, (System.nanoTime() - t) / 1000000);
                }
            }
            // encode/decode round trip
            BotSpec x = BotSpec.defaults().get(2); BotSpec y = BotSpec.decode(x.encode());
            System.out.println("encode/decode round trip: " + (y != null && y.name.equals(x.name) && y.elo == x.elo && y.engineId.equals(x.engineId)));
        } else if (a[0].equals("calib")) {
            // mcu-max node counts against Patricia levels whose Elo is given in Patricia's README
            int[][] anchors = {{500}, {1000}, {1500}, {1800}};
            int[] nodes = {20, 60, 200, 800, 3000, 10000};
            for (int n : nodes) {
                BotSpec m = bot("mcumax", 0, 0, 0, 0); m.elo = 0;
                for (int[] an : anchors) {
                    BotSpec p = bot("patricia", an[0], 0, 0, 30);
                    // mcu-max strength is set through elo -> nodes; pick the elo that maps to this node count
                    int elo = 500; while (elo < 1900 && Strength.mcumaxNodes(elo) < n) elo += 25;
                    m.elo = elo;
                    double s = match(m, p, 4, 7 + n);
                    System.out.printf("mcumax nodes~%-6d (elo knob %d) vs patricia %4d : score %.2f  -> implies %+.0f vs anchor%n", n, elo, an[0], s, eloDiff(s));
                    System.out.flush();
                    if (s >= 0.95 || s <= 0.05) { /* far from this anchor, skip the neighbours that are even further */ }
                }
            }
        } else if (a[0].equals("ladder")) {
            // sanity check that the strength ladder is ordered: each bot plays the next weaker one
            int[][] ladder = {{1000}, {1400}, {1800}, {2200}};
            for (int i = 0; i + 1 < ladder.length; i++) {
                double s = match(bot("patricia", ladder[i + 1][0], 0, 0, 30), bot("patricia", ladder[i][0], 0, 0, 30), 6, 3 + i);
                System.out.printf("patricia %d vs %d : stronger side scores %.2f%n", ladder[i + 1][0], ladder[i][0], s);
            }
            double s = match(bot("stockfish", 2000, 0, 0, 50), bot("stockfish", 1500, 0, 0, 50), 6, 11);
            System.out.printf("stockfish 2000 vs 1500 : stronger side scores %.2f%n", s);
        }
    }
}

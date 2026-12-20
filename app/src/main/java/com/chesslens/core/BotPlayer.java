package com.chesslens.core;

import java.io.IOException;
import java.util.*;

/** Chooses moves for a BotSpec using one running engine: opening book, the engine's own strength limit, then human-like mistakes. */
public final class BotPlayer {
    private final Engine eng; private final BotSpec bot; private final Book book; private final Random rnd;

    public BotPlayer(Engine eng, BotSpec bot, Book book, long seed) { this.eng = eng; this.bot = bot; this.book = book; this.rnd = new Random(seed); }

    /** Call once per game, after newGame(). */
    public void configure() throws IOException {
        EngineSpec e = bot.engine(); int elo = Strength.clamp(e, bot.elo);
        switch (e.limiter) {
            case ELO_OPTION: eng.setStrength(20, bot.elo >= e.maxElo ? 0 : elo); break;
            case SKILL_OPTION: eng.optionRaw("Skill_Level", "" + Strength.patriciaLevel(bot.elo)); break;
            default: break;
        }
    }

    /** startFen + moves = the game so far. Returns a legal UCI move, or null if the game is over. Blocking: call off the main thread. */
    public String chooseMove(String startFen, List<String> moves) throws IOException {
        Chess c = new Chess(startFen);
        for (String m : moves) if (!c.play(m)) throw new IOException("illegal move in history: " + m);
        List<String> legal = c.legalMoves();
        if (legal.isEmpty()) return null;
        if (legal.size() == 1) return legal.get(0);

        if (bot.useBook && book != null && c.moves().size() < bot.bookPlies) {
            List<String> inBook = new ArrayList<>();
            for (String m : legal) { Chess d = c.copy(); d.play(m); if (book.contains(d.fen())) inBook.add(m); }
            if (!inBook.isEmpty() && rnd.nextDouble() < 0.9) return inBook.get(rnd.nextInt(inBook.size()));
        }

        EngineSpec e = bot.engine();
        boolean human = bot.blunder > 0 || bot.variety > 0;
        int pv = human && e.multiPv ? Math.min(legal.size(), 4) : 1;
        String go = e.limiter == EngineSpec.Limiter.NODES ? "nodes " + Strength.mcumaxNodes(bot.elo) : "movetime " + Math.max(20, bot.thinkMs);
        Engine.Search s = eng.search(startFen, moves, pv, go);
        String best = s.best != null && legal.contains(s.best) ? s.best : legal.get(rnd.nextInt(legal.size()));
        if (!human) return best;

        boolean slip = rnd.nextInt(100) < bot.blunder;
        if (!e.multiPv || s.lines.size() < 2) {              // engines without candidate lines: a slip is a random legal move
            return slip ? legal.get(rnd.nextInt(legal.size())) : best;
        }
        List<Engine.Line> ok = new ArrayList<>();
        for (Engine.Line l : s.lines) if (!l.pv.isEmpty() && legal.contains(l.pv.get(0))) ok.add(l);
        if (ok.size() < 2) return best;
        int top = ok.get(0).score();
        if (slip) {                                            // a weaker candidate; closer to the best is likelier
            double tot = 0; double[] w = new double[ok.size()];
            for (int i = 1; i < ok.size(); i++) { w[i] = Math.exp(-(top - ok.get(i).score()) / 150.0); tot += w[i]; }
            double r = rnd.nextDouble() * tot;
            for (int i = 1; i < ok.size(); i++) { r -= w[i]; if (r <= 0) return ok.get(i).pv.get(0); }
            return ok.get(ok.size() - 1).pv.get(0);
        }
        if (bot.variety > 0) {                                 // choose among near-equal moves
            double window = bot.variety * 1.5, tot = 0; double[] w = new double[ok.size()];
            for (int i = 0; i < ok.size(); i++) { double d = top - ok.get(i).score(); w[i] = d <= window ? Math.exp(-d / Math.max(10, window / 3)) : 0; tot += w[i]; }
            double r = rnd.nextDouble() * tot;
            for (int i = 0; i < ok.size(); i++) { r -= w[i]; if (r <= 0 && w[i] > 0) return ok.get(i).pv.get(0); }
        }
        return best;
    }
}

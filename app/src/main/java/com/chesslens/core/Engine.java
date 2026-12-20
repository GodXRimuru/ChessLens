package com.chesslens.core;

import java.io.*;
import java.util.*;

/** Talks UCI to a Stockfish executable (the board rules come from the engine itself). */
public final class Engine implements Closeable {
    public static final class Line {
        public int cp; public int mate; public List<String> pv = new ArrayList<>();
        /** Score from the side-to-move's point of view; mates become +-(10000 - distance). */
        public int score() { return mate != 0 ? (mate > 0 ? 10000 - mate : -10000 - mate) : cp; }
    }
    public static final class Pos { public String fen; public boolean inCheck; }

    private final Process proc; private final BufferedWriter out; private final BufferedReader in;

    public Engine(String path, int threads, int hashMb) throws IOException {
        proc = new ProcessBuilder(path).redirectErrorStream(true).start();
        out = new BufferedWriter(new OutputStreamWriter(proc.getOutputStream()));
        in = new BufferedReader(new InputStreamReader(proc.getInputStream()));
        send("uci"); readUntil("uciok", null);
        send("setoption name Threads value " + threads);
        send("setoption name Hash value " + hashMb);
        send("isready"); readUntil("readyok", null);
    }

    public synchronized void option(String name, int value) throws IOException { send("setoption name " + name + " value " + value); send("isready"); readUntil("readyok", null); }

    private void send(String s) throws IOException { out.write(s); out.write('\n'); out.flush(); }

    private void readUntil(String prefix, List<String> sink) throws IOException {
        String l;
        while ((l = in.readLine()) != null) { if (sink != null) sink.add(l); if (l.startsWith(prefix)) return; }
        throw new IOException("engine closed");
    }

    public synchronized List<String> legalMoves(String fen) throws IOException {
        send("position fen " + fen); send("go perft 1");
        List<String> lines = new ArrayList<>(); readUntil("Nodes searched", lines);
        List<String> mv = new ArrayList<>();
        for (String l : lines) { int i = l.indexOf(':'); if (i == 4 || i == 5) { String m = l.substring(0, i); if (m.matches("[a-h][1-8][a-h][1-8][qrbn]?")) mv.add(m); } }
        return mv;
    }

    public synchronized Pos after(String fen, List<String> moves) throws IOException {
        send("position fen " + fen + (moves.isEmpty() ? "" : " moves " + String.join(" ", moves)));
        send("d"); send("isready");
        List<String> lines = new ArrayList<>(); readUntil("readyok", lines);
        Pos p = new Pos();
        for (String l : lines) {
            if (l.startsWith("Fen:")) p.fen = l.substring(4).trim();
            if (l.startsWith("Checkers:")) p.inCheck = !l.substring(9).trim().isEmpty();
        }
        if (p.fen == null) throw new IOException("no fen from engine");
        return p;
    }
    public Pos after(String fen, String move) throws IOException { return after(fen, Collections.singletonList(move)); }

    public synchronized List<Line> analyse(String fen, int depth, int multipv) throws IOException {
        send("setoption name MultiPV value " + multipv);
        send("position fen " + fen); send("go depth " + depth);
        List<String> lines = new ArrayList<>(); readUntil("bestmove", lines);
        Map<Integer, Line> best = new TreeMap<>();
        for (String l : lines) {
            if (!l.startsWith("info") || !l.contains(" pv ") || !l.contains(" score ") || l.contains("bound")) continue;
            String[] t = l.split(" "); int mp = 1; Line ln = new Line();
            for (int i = 0; i < t.length; i++) {
                if (t[i].equals("multipv")) mp = Integer.parseInt(t[i + 1]);
                else if (t[i].equals("score")) { if (t[i + 1].equals("cp")) ln.cp = Integer.parseInt(t[i + 2]); else ln.mate = Integer.parseInt(t[i + 2]); }
                else if (t[i].equals("pv")) { for (int j = i + 1; j < t.length; j++) ln.pv.add(t[j]); break; }
            }
            best.put(mp, ln);
        }
        return new ArrayList<>(best.values());
    }

    /** Strength for play mode: skill 0..20 (Stockfish "Skill Level"); elo 0 = off, otherwise UCI_LimitStrength with that Elo (1320..3190). */
    public synchronized void setStrength(int skill, int elo) throws IOException {
        send("setoption name Skill Level value " + Math.max(0, Math.min(20, skill)));
        if (elo >= 1320) { send("setoption name UCI_LimitStrength value true"); send("setoption name UCI_Elo value " + Math.min(3190, elo)); }
        else send("setoption name UCI_LimitStrength value false");
        send("isready"); readUntil("readyok", null);
    }

    /** Best move (UCI, e.g. "e2e4" / "e7e8q") for a position given as start FEN + move list; null if there is none (mate/stalemate). Blocking: call off the main thread. */
    public synchronized String bestMove(String fen, List<String> moves, int moveTimeMs) throws IOException {
        send("setoption name MultiPV value 1");
        send("position fen " + fen + (moves.isEmpty() ? "" : " moves " + String.join(" ", moves)));
        send("go movetime " + Math.max(20, moveTimeMs));
        List<String> lines = new ArrayList<>(); readUntil("bestmove", lines);
        String last = lines.get(lines.size() - 1); String[] t = last.split(" ");
        return t.length < 2 || t[1].equals("(none)") || t[1].equals("0000") ? null : t[1];
    }

    public static final class Search { public final List<Line> lines; public final String best; Search(List<Line> l, String b) { lines = l; best = b; } }

    /** Raw UCI option with a text value (e.g. Skill_Level, UCI_LimitStrength true). Engines ignore options they do not know. */
    public synchronized void optionRaw(String name, String value) throws IOException { send("setoption name " + name + " value " + value); send("isready"); readUntil("readyok", null); }

    /** General search: goArgs is e.g. "movetime 300" or "nodes 5000". Returns the MultiPV lines seen (empty for engines that print none) and the engine's bestmove. */
    public synchronized Search search(String fen, List<String> moves, int multipv, String goArgs) throws IOException {
        send("setoption name MultiPV value " + multipv);
        send("position fen " + fen + (moves.isEmpty() ? "" : " moves " + String.join(" ", moves)));
        send("go " + goArgs);
        List<String> lines = new ArrayList<>(); readUntil("bestmove", lines);
        Map<Integer, Line> best = new TreeMap<>();
        for (String l : lines) {
            if (!l.startsWith("info") || !l.contains(" pv ") || !l.contains(" score ") || l.contains("bound")) continue;
            String[] t = l.split(" "); int mp = 1; Line ln = new Line();
            try {
                for (int i = 0; i < t.length; i++) {
                    if (t[i].equals("multipv")) mp = Integer.parseInt(t[i + 1]);
                    else if (t[i].equals("score")) { if (t[i + 1].equals("cp")) ln.cp = Integer.parseInt(t[i + 2]); else ln.mate = Integer.parseInt(t[i + 2]); }
                    else if (t[i].equals("pv")) { for (int j = i + 1; j < t.length; j++) ln.pv.add(t[j]); break; }
                }
            } catch (RuntimeException ex) { continue; }
            if (!ln.pv.isEmpty()) best.put(mp, ln);
        }
        String[] t = lines.get(lines.size() - 1).split(" ");
        String bm = t.length < 2 || t[1].equals("(none)") || t[1].equals("0000") ? null : t[1];
        return new Search(new ArrayList<>(best.values()), bm);
    }

    /** Stops a running search (safe to call from another thread; the pending bestMove() call then returns). */
    public void stopSearch() { try { synchronized (out) { send("stop"); } } catch (IOException ignored) {} }

    public synchronized void newGame() throws IOException { send("ucinewgame"); send("isready"); readUntil("readyok", null); }

    @Override public synchronized void close() { try { send("quit"); } catch (IOException ignored) {} proc.destroy(); }
}

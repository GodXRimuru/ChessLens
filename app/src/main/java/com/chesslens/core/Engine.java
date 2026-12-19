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

    @Override public synchronized void close() { try { send("quit"); } catch (IOException ignored) {} proc.destroy(); }
}

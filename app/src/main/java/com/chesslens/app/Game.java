package com.chesslens.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import com.chesslens.core.Chess;
import com.chesslens.core.Fen;
import com.chesslens.core.Pgn;
import com.chesslens.core.Review;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One analysed game (a run of rated moves) and its summary numbers. */
final class Game {
    static final class Move {
        boolean white; String san, bestSan, label, best, fen, uci, comment; int evalCp, playedTo, bestFrom, bestTo; double loss;
        int beforeCp, cpl; String explanation = ""; boolean forced;
        List<Review.PvLine> lines = new ArrayList<>();   // engine options for the position after this move
        JSONObject json() throws JSONException {
            return new JSONObject().put("bc", beforeCp).put("cpl", cpl).put("ex", explanation).put("fo", forced).put("lines", linesJson(lines)).put("w", white).put("san", san).put("l", label).put("b", best).put("bs", bestSan).put("f", fen).put("e", evalCp)
                    .put("t", playedTo).put("bf", bestFrom).put("bt", bestTo).put("ls", loss).put("u", uci).put("comment", comment);
        }
        static Move of(JSONObject o) {
            Move m = new Move(); m.white = o.optBoolean("w"); m.san = o.optString("san"); m.label = o.optString("l"); m.best = o.optString("b"); m.bestSan = o.optString("bs", null);
            m.fen = o.optString("f"); m.evalCp = o.optInt("e"); m.playedTo = o.optInt("t"); m.bestFrom = o.optInt("bf"); m.bestTo = o.optInt("bt"); m.loss = o.optDouble("ls"); m.uci = o.optString("u"); m.comment = o.optString("comment");
            m.beforeCp = o.optInt("bc"); m.cpl = o.optInt("cpl"); m.explanation = o.optString("ex"); m.forced = o.optBoolean("fo"); m.lines = linesOf(o.optJSONArray("lines"));
            return m;
        }
    }
    static JSONArray linesJson(List<Review.PvLine> lines) throws JSONException {
        JSONArray a = new JSONArray();
        for (Review.PvLine l : lines) a.put(new JSONObject().put("m", l.uci).put("c", l.cp).put("s", l.san));
        return a;
    }
    static List<Review.PvLine> linesOf(JSONArray a) {
        List<Review.PvLine> out = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(new Review.PvLine(o.optString("m"), o.optInt("c"), o.optString("s")));
        }
        return out;
    }
    /** Depth of the completed post-game review, 0 if none. */
    int reviewDepth, startCp; List<Review.PvLine> startLines = new ArrayList<>();
    long id, started, updated; boolean userWhite = true; String mode = "Analysis", result = "In progress", opening = "", pgnResult = "*", startFen = Fen.START;
    final Map<String, String> headers = new LinkedHashMap<>();
    final List<Move> moves = new ArrayList<>();

    int count(String label) { int n = 0; for (Move m : moves) if (m.label.equals(label)) n++; return n; }

    /** Accuracy of the side at the bottom of the screen (0-100), from the average win-chance lost per move. */
    int accuracy() {
        if (!"Analysis".equals(mode)) return -1;
        double sum = 0; int n = 0;
        for (Move m : moves) if (m.white == userWhite) { sum += com.chesslens.core.ChessMetrics.accuracyForLoss(m.loss, "Great".equals(m.label)); n++; }
        return n == 0 ? -1 : (int) Math.round(sum / n);
    }
    static String evalText(int cp) {
        if (Math.abs(cp) >= 10000) return cp > 0 ? "1-0" : "0-1";
        if (Math.abs(cp) >= 9000) return (cp > 0 ? "+M" : "-M") + (10000 - Math.abs(cp));
        return String.format(java.util.Locale.US, "%+.2f", cp / 100.0);
    }
    /** Stores a finished review. Imported comments and SAN survive. Returns false if the game changed meanwhile. */
    synchronized boolean apply(Review.Report r, int depth) {
        if (r.moves.size() != moves.size()) return false;
        for (int i = 0; i < moves.size(); i++) if (!moves.get(i).uci.equals(r.moves.get(i).uci)) return false;
        for (int i = 0; i < moves.size(); i++) {
            Review.MoveReview v = r.moves.get(i); Move m = moves.get(i);
            m.white = v.white; m.san = v.san; m.fen = v.fenAfter; m.label = v.label; m.best = v.bestUci; m.bestSan = v.bestSan;
            m.evalCp = v.after; m.beforeCp = v.before; m.cpl = v.cpl; m.loss = v.loss; m.forced = v.forced; m.explanation = v.explanation; m.lines = v.lines;
            m.playedTo = Fen.sq(v.uci.substring(2, 4));
            m.bestFrom = v.bestUci.isEmpty() ? -1 : Fen.sq(v.bestUci.substring(0, 2));
            m.bestTo = v.bestUci.isEmpty() ? -1 : Fen.sq(v.bestUci.substring(2, 4));
        }
        mode = "Analysis"; reviewDepth = depth; startCp = r.startCp; startLines = r.startLines;
        return true;
    }
    /** "14. Nxf7" / "14... Nxf7" label for move index i. */
    String numbered(int i) {
        Move m = moves.get(i); int n = (i + (moves.get(0).white ? 0 : 1)) / 2 + 1;
        return n + (m.white ? ". " : "... ") + m.san;
    }
    String date() { return new java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault()).format(new java.util.Date(started)); }
    String title() {
        String white = headers.get("White"), black = headers.get("Black");
        if (white != null || black != null) return (white == null ? "White" : white) + " vs " + (black == null ? "Black" : black);
        return "Game \u00B7 " + date();
    }
    int fullMoves() { return (moves.size() + 1) / 2; }

    static Game fromPgn(Pgn.GameData data) {
        Game g = new Game(); long now = System.currentTimeMillis(); g.id = now; g.started = now; g.updated = now;
        g.mode = "PGN"; g.startFen = data.startFen; g.pgnResult = data.result; g.headers.putAll(data.headers);
        g.result = data.result.equals("1-0") ? "White wins" : data.result.equals("0-1") ? "Black wins" : data.result.equals("1/2-1/2") ? "Draw" : "Imported";
        g.userWhite = true;
        Chess chess = new Chess(g.startFen);
        for (int i = 0; i < data.moves.size(); i++) {
            String uci = data.moves.get(i);
            if (!chess.isLegal(uci)) throw new IllegalArgumentException("Invalid imported move at ply " + (i + 1));
            Move move = new Move(); move.white = chess.whiteToMove(); move.uci = uci; move.san = chess.san(uci); move.label = "Imported";
            move.bestSan = ""; move.best = ""; move.comment = i < data.comments.size() ? data.comments.get(i) : ""; move.playedTo = Fen.sq(uci.substring(2, 4));
            move.bestFrom = move.bestTo = -1; move.loss = 0; chess.play(uci); move.fen = chess.fen();
            g.moves.add(move);
        }
        return g;
    }

    String toPgn() {
        List<String> uci = new ArrayList<>(), comments = new ArrayList<>();
        for (Move move : moves) { uci.add(move.uci); comments.add(move.comment == null ? "" : move.comment); }
        String result = pgnResult;
        if ("*".equals(result)) {
            if (this.result.startsWith("White wins")) result = "1-0";
            else if (this.result.startsWith("Black wins")) result = "0-1";
            else if (this.result.startsWith("Draw")) result = "1/2-1/2";
        }
        return Pgn.export(headers, startFen, uci, comments, result);
    }

    JSONObject json() throws JSONException {
        JSONArray a = new JSONArray(); for (Move m : moves) a.put(m.json());
        JSONObject h = new JSONObject(); for (Map.Entry<String, String> entry : headers.entrySet()) h.put(entry.getKey(), entry.getValue());
        return new JSONObject().put("rd", reviewDepth).put("sc", startCp).put("sl", linesJson(startLines)).put("id", id).put("s", started).put("u", updated).put("uw", userWhite)
                .put("mode", mode).put("result", result).put("opening", opening).put("pgnResult", pgnResult).put("startFen", startFen).put("headers", h).put("m", a);
    }
    static Game of(JSONObject o) {
        Game g = new Game(); g.id = o.optLong("id"); g.started = o.optLong("s"); g.updated = o.optLong("u"); g.userWhite = o.optBoolean("uw", true);
        g.mode = o.optString("mode", "Analysis"); g.result = o.optString("result", "In progress"); g.opening = o.optString("opening", "");
        g.reviewDepth = o.optInt("rd"); g.startCp = o.optInt("sc"); g.startLines = linesOf(o.optJSONArray("sl"));
        g.pgnResult = o.optString("pgnResult", "*"); g.startFen = o.optString("startFen", Fen.START);
        JSONObject h = o.optJSONObject("headers"); if (h != null) { java.util.Iterator<String> keys = h.keys(); while (keys.hasNext()) { String key = keys.next(); g.headers.put(key, h.optString(key)); } }
        JSONArray a = o.optJSONArray("m"); if (a != null) for (int i = 0; i < a.length(); i++) g.moves.add(Move.of(a.optJSONObject(i)));
        return g;
    }
}

package com.chesslens.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** One analysed game (a run of rated moves) and its summary numbers. */
final class Game {
    static final class Move {
        boolean white; String san, bestSan, label, best, fen, uci; int evalCp, playedTo, bestFrom, bestTo; double loss;
        JSONObject json() throws JSONException {
            return new JSONObject().put("w", white).put("san", san).put("l", label).put("b", best).put("bs", bestSan).put("f", fen).put("e", evalCp)
                    .put("t", playedTo).put("bf", bestFrom).put("bt", bestTo).put("ls", loss).put("u", uci);
        }
        static Move of(JSONObject o) {
            Move m = new Move(); m.white = o.optBoolean("w"); m.san = o.optString("san"); m.label = o.optString("l"); m.best = o.optString("b"); m.bestSan = o.optString("bs", null);
            m.fen = o.optString("f"); m.evalCp = o.optInt("e"); m.playedTo = o.optInt("t"); m.bestFrom = o.optInt("bf"); m.bestTo = o.optInt("bt"); m.loss = o.optDouble("ls"); m.uci = o.optString("u");
            return m;
        }
    }
    long id, started, updated; boolean userWhite = true; String mode = "Analysis", result = "In progress", opening = ""; final List<Move> moves = new ArrayList<>();

    int count(String label) { int n = 0; for (Move m : moves) if (m.label.equals(label)) n++; return n; }

    /** Accuracy of the side at the bottom of the screen (0-100), from the average win-chance lost per move. */
    int accuracy() {
        if (!"Analysis".equals(mode)) return -1;
        double sum = 0; int n = 0;
        for (Move m : moves) if (m.white == userWhite) { sum += Math.max(0, Math.min(100, 103.1668 * Math.exp(-0.04354 * m.loss) - 3.1669)); n++; }
        return n == 0 ? -1 : (int) Math.round(sum / n);
    }
    static String evalText(int cp) {
        if (Math.abs(cp) >= 9000) return (cp > 0 ? "+M" : "-M") + (10000 - Math.abs(cp));
        return String.format(java.util.Locale.US, "%+.2f", cp / 100.0);
    }
    /** "14. Nxf7" / "14... Nxf7" label for move index i. */
    String numbered(int i) {
        Move m = moves.get(i); int n = (i + (moves.get(0).white ? 0 : 1)) / 2 + 1;
        return n + (m.white ? ". " : "... ") + m.san;
    }
    String date() { return new java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault()).format(new java.util.Date(started)); }
    String title() { return "Game \u00B7 " + date(); }
    int fullMoves() { return (moves.size() + 1) / 2; }

    JSONObject json() throws JSONException {
        JSONArray a = new JSONArray(); for (Move m : moves) a.put(m.json());
        return new JSONObject().put("id", id).put("s", started).put("u", updated).put("uw", userWhite)
                .put("mode", mode).put("result", result).put("opening", opening).put("m", a);
    }
    static Game of(JSONObject o) {
        Game g = new Game(); g.id = o.optLong("id"); g.started = o.optLong("s"); g.updated = o.optLong("u"); g.userWhite = o.optBoolean("uw", true);
        g.mode = o.optString("mode", "Analysis"); g.result = o.optString("result", "In progress"); g.opening = o.optString("opening", "");
        JSONArray a = o.optJSONArray("m"); if (a != null) for (int i = 0; i < a.length(); i++) g.moves.add(Move.of(a.optJSONObject(i)));
        return g;
    }
}

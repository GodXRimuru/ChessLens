package com.chesslens.app;

import com.chesslens.R;
import com.chesslens.core.ChessMetrics;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.List;

final class AnalysisScreen extends Screen {
    private Game viewGame, shown; private int idx = -1, listCount = -1; private boolean follow = true, flipped;
    private View empty, body, controls; private BoardView board; private EvalBar bar; private EvalGraphView graph; private TextView topEval, bestSan, bestEval, bestSub, evalSub, openingText, accuracySummary; private LinearLayout chipHolder, list;
    private TextView[] rowViews = new TextView[0]; private LinearLayout[] rows = new LinearLayout[0];
    private Game openingGame; private int openingMoveCount = -1;

    AnalysisScreen(MainActivity a) { super(a); }

    /** Called from the Library: review a stored game instead of the live one. */
    void showGame(Game g) { viewGame = g; shown = null; }

    @Override View build() {
        LinearLayout root = Ui.vbox(a);
        topEval = Ui.chip(a, "", 0x00000000, Ui.GOLD); topEval.setBackground(Ui.rounded(a, 0x1AD9B45B, 20, Ui.GOLD)); topEval.setVisibility(View.GONE);
        TextView live = Ui.text(a, "", 11, Ui.TEXT2, true);
        root.addView(Ui.topBar(a, "ANALYSIS", null, topEval));

        // empty state
        LinearLayout e = Ui.vbox(a); e.setGravity(Gravity.CENTER); e.setPadding(Ui.dp(a, 32), 0, Ui.dp(a, 32), Ui.dp(a, 40));
        ImageView logo = new ImageView(a); logo.setImageResource(R.drawable.logo_mark); logo.setAlpha(0.45f); e.addView(logo, Ui.lp(Ui.dp(a, 96), Ui.dp(a, 96)));
        TextView t = Ui.text(a, "No analysis yet", 18, Ui.TEXT, true); t.setPadding(0, Ui.dp(a, 18), 0, 0); TextView s = Ui.text(a, "Start analysis and play or review a game in the Chess.com app. Rated moves appear here.", 13, Ui.TEXT2, false); s.setGravity(Gravity.CENTER); s.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 20));
        e.addView(t); e.addView(s); e.addView(Ui.button(a, "Start analysis", true, v -> a.startAnalysis()), Ui.lp(-2, -2)); empty = e;
        root.addView(e, new LinearLayout.LayoutParams(-1, 0, 1));

        // body: board + cards + move list, scrollable
        LinearLayout c = Ui.vbox(a);
        LinearLayout br = Ui.hbox(a); bar = new EvalBar(a); board = new BoardView(a);
        br.addView(bar, Ui.margins(Ui.lp(Ui.dp(a, 12), -1), a, 0, 0, 8, 0)); br.addView(board, Ui.lp(0, -2)); ((LinearLayout.LayoutParams) board.getLayoutParams()).weight = 1; c.addView(br);
        LinearLayout graphCard = Ui.card(a);
        TextView graphTitle = Ui.text(a, "EVALUATION GRAPH", 11, Ui.TEXT2, true); graphTitle.setLetterSpacing(0.08f); graphCard.addView(graphTitle);
        graph = new EvalGraphView(a); graph.setListener(move -> { idx = move; follow = move == shown.moves.size() - 1; refresh(); });
        graphCard.addView(graph, Ui.lp(-1, Ui.dp(a, 112))); c.addView(graphCard, Ui.margins(Ui.lp(-1, -2), a, 0, 12, 0, 0));
        accuracySummary = Ui.text(a, "", 12, Ui.TEXT2, false); accuracySummary.setPadding(Ui.dp(a, 2), Ui.dp(a, 8), 0, 0); c.addView(accuracySummary);
        LinearLayout opening = Ui.card(a); openingText = Ui.text(a, "Opening \u00B7 identifying...", 14, Ui.TEXT, true); opening.addView(openingText);
        c.addView(opening, Ui.margins(Ui.lp(-1, -2), a, 0, 12, 0, 0));
        LinearLayout best = Ui.card(a); LinearLayout bt = Ui.hbox(a); TextView cap = Ui.text(a, "BEST MOVE", 11, Ui.TEXT2, true); cap.setLetterSpacing(0.08f); bt.addView(cap, Ui.weight(1)); chipHolder = Ui.hbox(a); bt.addView(chipHolder); best.addView(bt);
        LinearLayout bl = Ui.hbox(a); bl.setPadding(0, Ui.dp(a, 8), 0, 0); bestSan = Ui.text(a, "", 22, Ui.TEXT, true); bestEval = Ui.text(a, "", 18, Ui.ACCENT, true); bestEval.setPadding(Ui.dp(a, 10), 0, 0, 0); bl.addView(bestSan); bl.addView(bestEval); best.addView(bl);
        bestSub = Ui.text(a, "", 12.5f, Ui.TEXT2, false); bestSub.setPadding(0, Ui.dp(a, 8), 0, 0); best.addView(bestSub); evalSub = Ui.text(a, "", 12, Ui.TEXT2, false); evalSub.setPadding(0, Ui.dp(a, 4), 0, 0); best.addView(evalSub);
        c.addView(best, Ui.margins(Ui.lp(-1, -2), a, 0, 12, 0, 0));
        list = Ui.group(a); c.addView(list, Ui.margins(Ui.lp(-1, -2), a, 0, 12, 0, 0));
        ScrollView sv = Ui.page(a, c); body = sv; root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        // playback controls
        LinearLayout ct = Ui.hbox(a); ct.setBackgroundColor(Ui.BG2); ct.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
        int[] ic = {IconView.FIRST, IconView.PREV, IconView.NEXT, IconView.LAST, IconView.FLIP};
        for (int i = 0; i < ic.length; i++) { final int k = i; FrameLayout f = new FrameLayout(a); f.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10)); IconView v = new IconView(a, ic[i], Ui.TEXT, 22);
            f.addView(v, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); f.setOnClickListener(x -> step(k)); ct.addView(f, new LinearLayout.LayoutParams(0, -2, 1)); }
        controls = ct; root.addView(ct, new LinearLayout.LayoutParams(-1, -2));
        return root;
    }

    private void step(int k) {
        if (shown == null || shown.moves.isEmpty()) return; int n = shown.moves.size();
        if (k == 0) idx = 0; else if (k == 1) idx = Math.max(0, idx - 1); else if (k == 2) idx = Math.min(n - 1, idx + 1); else if (k == 3) idx = n - 1; else flipped = !flipped;
        follow = idx == n - 1; refresh();
    }

    @Override void onShow() { shown = shown; }

    @Override void refresh() {
        Game g = viewGame != null ? viewGame : Live.current;
        boolean has = g != null && !g.moves.isEmpty(); empty.setVisibility(has ? View.GONE : View.VISIBLE); body.setVisibility(has ? View.VISIBLE : View.GONE); controls.setVisibility(has ? View.VISIBLE : View.GONE); topEval.setVisibility(has ? View.VISIBLE : View.GONE);
        if (!has) return;
        if (g != shown) { shown = g; idx = g.moves.size() - 1; follow = true; listCount = -1; flipped = !Prefs.whiteBottom(a); openingGame = null; openingMoveCount = -1; }
        int n; synchronized (g) { n = g.moves.size(); } if (follow) idx = n - 1; idx = Math.max(0, Math.min(idx, n - 1));
        if (openingGame != g || openingMoveCount != n) {
            openingGame = g; openingMoveCount = n;
            final int requestedMoves = n;
            openingText.setText(g.opening.isEmpty() ? "Opening \u00B7 identifying..." : "Opening \u00B7 " + g.opening);
            OpeningLookup.identify(a, g, new android.os.Handler(android.os.Looper.getMainLooper()), (info, error) -> {
                if (shown != g || openingMoveCount != requestedMoves) return;
                if (error != null) openingText.setText("Opening \u00B7 unavailable");
                else {
                    g.opening = info == null ? "Unclassified" : info.toString();
                    openingText.setText("Opening \u00B7 " + g.opening);
                }
            });
        }
        Game.Move m = g.moves.get(idx);
        boolean analyzed = "Analysis".equals(g.mode);
        graph.setGame(g, idx, analyzed);
        if (analyzed) {
            List<Double> losses = new java.util.ArrayList<>(); List<Boolean> movers = new java.util.ArrayList<>(); List<Boolean> forced = new java.util.ArrayList<>(); List<String> positions = new java.util.ArrayList<>();
            for (Game.Move move : g.moves) { losses.add(move.loss); movers.add(move.white); forced.add("Great".equals(move.label)); positions.add(move.fen); }
            ChessMetrics.Report metrics = ChessMetrics.fromMoveLosses(losses, movers, forced, positions);
            accuracySummary.setText("Accuracy  " + percent(metrics.overallAccuracy) + " overall  \u00B7  White " + percent(metrics.whiteAccuracy) +
                    "  \u00B7  Black " + percent(metrics.blackAccuracy) + "  \u00B7  Opening " + percent(metrics.openingAccuracy) + "  \u00B7  Endgame " + percent(metrics.endgameAccuracy) +
                    "\n" + g.count("Blunder") + " blunders  \u00B7  " + g.count("Mistake") + " mistakes  \u00B7  " +
                    g.count("Inaccuracy") + " inaccuracies  \u00B7  " + g.count("Miss") + " missed opportunities");
        } else {
            accuracySummary.setText(g.mode + " replay \u00B7 run analysis to populate accuracy and evaluation");
        }
        board.set(m.fen, flipped, m.bestFrom, m.bestTo, m.playedTo); bar.set(m.evalCp, flipped); bar.setVisibility(Prefs.evalBar(a) ? View.VISIBLE : View.GONE);
        topEval.setText(analyzed ? "Stockfish " + Game.evalText(m.evalCp) : "Replay");
        boolean top = m.label.equals("Best") || m.label.equals("Book") || m.loss < 0.3 || m.label.equals("Brilliant") || m.label.equals("Great");
        bestSan.setText(analyzed ? (m.bestSan != null && !m.bestSan.isEmpty() ? m.bestSan : (m.best == null ? "-" : m.best)) : "PGN move");
        bestEval.setText(!analyzed ? "" : m.label.equals("Book") ? "Book" : Game.evalText(m.evalCp));
        chipHolder.removeAllViews();
        chipHolder.addView(analyzed ? Ui.moveChip(a, m.label) : Ui.chip(a, "PGN", 0x223D4655, Ui.TEXT2));
        if (analyzed) {
            int before = idx == 0 ? 0 : g.moves.get(idx - 1).evalCp;
            bestSub.setText("Played " + g.numbered(idx) + " \u00B7 best " + (m.bestSan == null || m.bestSan.isEmpty() ? "-" : m.bestSan) +
                    " \u00B7 " + Game.evalText(before) + " \u2192 " + Game.evalText(m.evalCp) + " \u00B7 lost " + String.format(java.util.Locale.US, "%.1f", m.loss) + " expected-score points");
            evalSub.setText(m.loss < 0.5 ? "Engine evaluation was nearly unchanged; compare candidate lines before judging." :
                    "The engine estimates the best continuation retained " + String.format(java.util.Locale.US, "%.1f", m.loss) + " more expected-score points.");
        } else {
            bestSub.setText("Played " + g.numbered(idx) + " \u00B7 imported notation");
            evalSub.setText(m.comment == null || m.comment.isEmpty() ? "PGN has no engine evaluation for this move." : m.comment);
        }
        if (listCount != n || list.getChildCount() == 0) buildList(g, n);
        for (int i = 0; i < rows.length && i < n; i++) rows[i].setBackgroundColor(i == idx ? 0x2200D99A : 0x00000000);
    }

    private static String percent(double value) { return value < 0 ? "\u2014" : Math.round(value) + "%"; }

    private void buildList(Game g, int n) {
        list.removeAllViews(); listCount = n; rows = new LinearLayout[n];
        for (int i = 0; i < n; i++) {
            final int k = i; Game.Move m = g.moves.get(i); LinearLayout r = Ui.hbox(a); r.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
            TextView t = Ui.text(a, g.numbered(i), 14, Ui.TEXT, true); TextView ev = Ui.text(a, Game.evalText(m.evalCp), 12, Ui.TEXT2, false); ev.setPadding(0, 0, Ui.dp(a, 10), 0);
            r.addView(t, Ui.weight(1)); r.addView(ev); r.addView(Ui.moveChip(a, m.label)); r.setOnClickListener(v -> { idx = k; follow = k == listCount - 1; refresh(); });
            rows[i] = r; list.addView(r);
        }
    }
}

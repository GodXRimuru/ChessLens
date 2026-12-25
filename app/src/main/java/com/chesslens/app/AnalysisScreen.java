package com.chesslens.app;

import com.chesslens.R;
import com.chesslens.core.ChessMetrics;
import com.chesslens.core.Fen;
import com.chesslens.core.Openings;
import com.chesslens.core.Review;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Game review: board, engine lines, per-move ratings, graph, summary and playback. */
final class AnalysisScreen extends Screen {
    private static final String[] LABELS = {"Brilliant", "Great", "Best", "Excellent", "Good", "Book", "Inaccuracy", "Mistake", "Miss", "Tricky", "Blunder"};
    private static final int[] DEPTHS = {10, 12, 14, 16, 18, 20}, TIMES = {500, 1000, 2000, 5000, 0};
    private static final int BLUE = 0xE62F9BF4, ALT = 0x802F9BF4;

    private Game viewGame, shown; private int idx = -1, listCount = -1; private boolean follow = true, flipped, showBest, playing;
    private String renderKey = "", listKey = ""; private int scrolledTo = -2;
    private final Handler main = new Handler(Looper.getMainLooper());
    private View empty, body, controls; private BoardView board; private EvalBar bar; private EvalGraphView graph; private HorizontalScrollView graphScroll;
    private TextView topEval, turnText, analyseButton, depthChip, timeChip, statusText, arrowsChip, bestSwitch, openingText;
    private LinearLayout positionBox, bestBox, qualityBox, summaryBox, list; private IconView playIcon;
    private LinearLayout[] rows = new LinearLayout[0];
    private final Runnable playStep = new Runnable() { @Override public void run() {
        if (!playing || shown == null) return;
        if (idx >= shown.moves.size() - 1) { setPlaying(false); return; }
        go(idx + 1, true); main.postDelayed(this, 1100);
    } };

    AnalysisScreen(MainActivity a) { super(a); }

    /** Called from the Library: review a stored game instead of the live one. */
    void showGame(Game g) { viewGame = g; shown = null; }

    @Override View build() {
        LinearLayout root = Ui.vbox(a);
        topEval = Ui.chip(a, "", 0x00000000, Ui.GOLD); topEval.setBackground(Ui.rounded(a, 0x1AD9B45B, 20, Ui.GOLD)); topEval.setVisibility(View.GONE);
        root.addView(Ui.topBar(a, "ANALYSIS", null, topEval));

        // empty state
        LinearLayout e = Ui.vbox(a); e.setGravity(Gravity.CENTER); e.setPadding(Ui.dp(a, 32), 0, Ui.dp(a, 32), Ui.dp(a, 40));
        ImageView logo = new ImageView(a); logo.setImageResource(R.drawable.logo_mark); logo.setAlpha(0.45f); e.addView(logo, Ui.lp(Ui.dp(a, 96), Ui.dp(a, 96)));
        TextView t = Ui.text(a, "No analysis yet", 18, Ui.TEXT, true); t.setPadding(0, Ui.dp(a, 18), 0, 0); TextView s = Ui.text(a, "Import a PGN or open a game from History to review it move by move.", 13, Ui.TEXT2, false); s.setGravity(Gravity.CENTER); s.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 20));
        e.addView(t); e.addView(s); e.addView(Ui.button(a, "Start analysis", true, v -> a.startAnalysis()), Ui.lp(-2, -2)); empty = e;
        root.addView(e, new LinearLayout.LayoutParams(-1, 0, 1));

        // body: board + cards + move list, scrollable
        LinearLayout c = Ui.vbox(a);
        LinearLayout br = Ui.hbox(a); bar = new EvalBar(a); board = new BoardView(a);
        br.addView(bar, Ui.margins(Ui.lp(Ui.dp(a, 12), -1), a, 0, 0, 8, 0)); br.addView(board, new LinearLayout.LayoutParams(0, -2, 1)); c.addView(br);
        turnText = Ui.text(a, "", 12.5f, Ui.TEXT2, false); turnText.setPadding(0, Ui.dp(a, 8), 0, 0); c.addView(turnText);

        LinearLayout tools = Ui.hbox(a);
        analyseButton = Ui.chip(a, "", Ui.ACCENT, 0xFF06241B); analyseButton.setOnClickListener(v -> toggleReview());
        depthChip = outline(v -> { Prefs.put(a, Prefs.DEPTH, nextOf(DEPTHS, Prefs.depth(a))); render(); });
        timeChip = outline(v -> { Prefs.put(a, Prefs.REVIEW_TIME, nextOf(TIMES, Prefs.reviewTime(a))); render(); });
        arrowsChip = outline(v -> { Prefs.put(a, Prefs.BEST_ARROWS, !Prefs.reviewArrows(a)); render(); });
        tools.addView(analyseButton); tools.addView(depthChip, Ui.margins(Ui.lp(-2, -2), a, 8, 0, 0, 0));
        tools.addView(timeChip, Ui.margins(Ui.lp(-2, -2), a, 8, 0, 0, 0)); tools.addView(arrowsChip, Ui.margins(Ui.lp(-2, -2), a, 8, 0, 0, 0));
        HorizontalScrollView hs = new HorizontalScrollView(a); hs.setHorizontalScrollBarEnabled(false); hs.addView(tools);
        c.addView(hs, Ui.margins(Ui.lp(-1, -2), a, 0, 10, 0, 0));
        statusText = Ui.text(a, "", 12, Ui.GOLD, false); statusText.setPadding(0, Ui.dp(a, 6), 0, 0); c.addView(statusText);

        positionBox = card(c, "CURRENT POSITION");
        bestBox = card(c, "BEST MOVE");
        qualityBox = card(c, "MOVE QUALITY");
        bestSwitch = outline(v -> { showBest = !showBest; render(); });

        LinearLayout graphCard = card(c, "EVALUATION GRAPH \u00B7 WHITE'S VIEW");
        graph = new EvalGraphView(a); graph.setListener(move -> { setPlaying(false); go(move, false); });
        graphScroll = new HorizontalScrollView(a); graphScroll.setFillViewport(true); graphScroll.addView(graph, new FrameLayout.LayoutParams(-2, Ui.dp(a, 112)));
        graphCard.addView(graphScroll, Ui.lp(-1, Ui.dp(a, 112)));

        summaryBox = card(c, "GAME REVIEW");
        LinearLayout opening = card(c, "OPENING"); openingText = Ui.text(a, "", 13.5f, Ui.TEXT, false); opening.addView(openingText);
        list = Ui.group(a); c.addView(list, Ui.margins(Ui.lp(-1, -2), a, 0, 12, 0, 0));
        ScrollView sv = Ui.page(a, c); body = sv; root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        // playback controls
        LinearLayout ct = Ui.hbox(a); ct.setBackgroundColor(Ui.BG2); ct.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
        int[] ic = {IconView.FIRST, IconView.PREV, IconView.PLAY, IconView.NEXT, IconView.LAST, IconView.FLIP};
        for (int i = 0; i < ic.length; i++) { final int k = i; FrameLayout f = new FrameLayout(a); f.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10)); IconView v = new IconView(a, ic[i], Ui.TEXT, 22);
            if (i == 2) playIcon = v;
            f.addView(v, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); f.setOnClickListener(x -> step(k)); ct.addView(f, new LinearLayout.LayoutParams(0, -2, 1)); }
        controls = ct; root.addView(ct, new LinearLayout.LayoutParams(-1, -2));
        renderKey = listKey = "";
        return root;
    }

    private LinearLayout card(LinearLayout parent, String title) {
        LinearLayout card = Ui.card(a); TextView t = Ui.text(a, title, 11, Ui.TEXT2, true); t.setLetterSpacing(0.08f); card.addView(t);
        LinearLayout inner = Ui.vbox(a); inner.setPadding(0, Ui.dp(a, 6), 0, 0); card.addView(inner, Ui.lp(-1, -2));
        parent.addView(card, Ui.margins(Ui.lp(-1, -2), a, 0, 12, 0, 0)); return inner;
    }
    private TextView outline(View.OnClickListener l) {
        TextView t = Ui.chip(a, "", 0, Ui.TEXT); t.setBackground(Ui.rounded(a, 0, 20, 0xFF3B404A)); t.setOnClickListener(l); return t;
    }
    private static int nextOf(int[] options, int current) {
        for (int i = 0; i < options.length; i++) if (options[i] == current) return options[(i + 1) % options.length];
        return options[0];
    }
    private void line(LinearLayout box, String s, float size, int color, boolean bold) {
        if (s == null || s.isEmpty()) return;
        TextView t = Ui.text(a, s, size, color, bold); t.setPadding(0, Ui.dp(a, 3), 0, 0); box.addView(t);
    }

    private void step(int k) {
        if (shown == null || shown.moves.isEmpty()) return; int n = shown.moves.size();
        if (k == 2) { if (!playing && idx >= n - 1) go(-1, false); setPlaying(!playing); return; }
        setPlaying(false);
        if (k == 0) go(-1, false); else if (k == 1) go(idx - 1, false); else if (k == 3) go(idx + 1, true); else if (k == 4) go(n - 1, false);
        else { flipped = !flipped; render(); }
    }

    private void go(int index, boolean animate) {
        if (shown == null) return; int n = shown.moves.size();
        int next = Math.max(-1, Math.min(n - 1, index)); boolean forward = next == idx + 1;
        idx = next; follow = idx == n - 1; showBest = false; render();
        if (animate && forward && idx >= 0) {
            Game.Move m = shown.moves.get(idx);
            if (m.uci != null && m.uci.length() >= 4) board.slide(Fen.sq(m.uci.substring(0, 2)), m.playedTo);
        }
    }

    private void setPlaying(boolean on) {
        playing = on; main.removeCallbacks(playStep);
        if (playIcon != null) playIcon.set(on ? IconView.PAUSE : IconView.PLAY, Ui.TEXT);
        if (on) main.postDelayed(playStep, 700);
    }

    private boolean isLive(Game g) { return Live.running && g == Live.current; }

    private void toggleReview() {
        if (shown == null) return;
        if (ReviewRunner.running == shown) ReviewRunner.cancel();
        else if (Live.running) { statusText.setText("Stop the live scanner first. Reviews are for finished games."); return; }
        else ReviewRunner.start(a, shown);
        render();
    }

    @Override void onHide() { setPlaying(false); }
    @Override void onShow() { renderKey = ""; }

    /** Polled twice a second: only redraws when something actually changed. */
    @Override void refresh() {
        Game g = viewGame != null ? viewGame : Live.current;
        boolean has = g != null && !g.moves.isEmpty(); empty.setVisibility(has ? View.GONE : View.VISIBLE); body.setVisibility(has ? View.VISIBLE : View.GONE); controls.setVisibility(has ? View.VISIBLE : View.GONE); topEval.setVisibility(has ? View.VISIBLE : View.GONE);
        if (!has) return;
        if (g != shown) {
            if (ReviewRunner.running != null && ReviewRunner.running != g) ReviewRunner.cancel();
            setPlaying(false); shown = g; idx = g.moves.size() - 1; follow = true; showBest = false; renderKey = listKey = ""; flipped = !Prefs.whiteBottom(a); scrolledTo = -2;
            OpeningLookup.identify(a, g, main, (info, error) -> { if (info != null) g.opening = info.toString(); });
        }
        int n; synchronized (g) { n = g.moves.size(); } if (follow) idx = n - 1; idx = Math.max(-1, Math.min(idx, n - 1));
        Live.Suggestion liveSuggestion = isLive(g) ? Live.suggestion : null;
        String key = idx + "|" + n + "|" + flipped + "|" + showBest + "|" + Prefs.reviewArrows(a) + "|" + Prefs.depth(a) + "|" + Prefs.reviewTime(a)
                + "|" + ReviewRunner.version + "|" + (ReviewRunner.running == g ? ReviewRunner.done : -1) + "|" + ReviewRunner.error + "|" + Live.running
                + "|" + (liveSuggestion == null ? "" : liveSuggestion.fen + ":" + liveSuggestion.uci + ":" + liveSuggestion.evalCp);
        if (!key.equals(renderKey)) { renderKey = key; draw(g, n); }
    }

    private void render() { renderKey = ""; refresh(); }

    private void draw(Game g, int n) {
        boolean reviewed = g.reviewDepth > 0, rated = "Analysis".equals(g.mode), live = isLive(g);
        Game.Move m = idx < 0 ? null : g.moves.get(idx);
        String startFen = g.startFen;
        String fen = m == null ? startFen : m.fen, fenBefore = idx <= 0 ? startFen : g.moves.get(idx - 1).fen;
        Live.Suggestion liveSuggestion = live ? Live.suggestion : null;
        int eval = liveSuggestion != null ? liveSuggestion.evalCp : m != null ? m.evalCp : g.startCp;
        boolean hasEval = liveSuggestion != null || (m != null ? rated : reviewed);
        List<Review.PvLine> lines = m != null ? m.lines : g.startLines;

        drawBoard(g, m, fen, fenBefore, lines, rated);
        bar.set(hasEval ? eval : 0, flipped); bar.setVisibility(Prefs.evalBar(a) ? View.VISIBLE : View.GONE);
        topEval.setText(hasEval ? "Stockfish " + Game.evalText(eval) : "Replay");
        boolean whiteTurn = Fen.side(fen) == 'w';
        turnText.setText((showBest ? "Showing the position before the move \u00B7 " : "") + (whiteTurn ? "\u25CB White to move" : "\u25CF Black to move")
                + (hasEval && Math.abs(eval) < 9000 ? "   \u00B7   White " + Game.evalText(eval) + " / Black " + Game.evalText(-eval) : ""));

        boolean busy = ReviewRunner.running == g;
        analyseButton.setText(busy ? "CANCEL" : reviewed ? "RE-ANALYSE" : "ANALYSE GAME");
        depthChip.setText("Depth " + Prefs.depth(a));
        timeChip.setText(Prefs.reviewTime(a) == 0 ? "No time limit" : "Max " + (Prefs.reviewTime(a) / 1000.0) + " s");
        arrowsChip.setText(Prefs.reviewArrows(a) ? "Arrows on" : "Arrows off");
        if (busy) statusText.setText("Analysing position " + ReviewRunner.done + " of " + ReviewRunner.total + "\u2026");
        else if (ReviewRunner.error != null && ReviewRunner.errorGame == g) statusText.setText(ReviewRunner.error);
        else statusText.setText(reviewed ? "Reviewed at depth " + g.reviewDepth : "Run a review for engine lines and move ratings");

        positionBox.removeAllViews(); bestBox.removeAllViews(); qualityBox.removeAllViews();
        line(positionBox, hasEval ? "Evaluation " + Game.evalText(eval) : "Not analysed yet", 20, Ui.TEXT, true);
        if (liveSuggestion != null) line(positionBox, "Live suggestion for " + (liveSuggestion.whiteToMove ? "White" : "Black") + " to move.", 12, Ui.ACCENT, false);
        if (!live && lines.size() > 1) line(positionBox, "Best vs second choice: " + String.format(Locale.US, "%.2f", Math.min(2000, Math.abs(lines.get(0).cp - lines.get(1).cp)) / 100.0) + " pawns", 12, Ui.TEXT2, false);
        if (liveSuggestion != null) {
            line(bestBox, liveSuggestion.san + "   " + Game.evalText(liveSuggestion.evalCp), 20, Ui.ACCENT, true);
            line(bestBox, "Recommended move for " + (liveSuggestion.whiteToMove ? "White" : "Black") + " in the current position.", 13, Ui.TEXT2, false);
        } else if (lines.isEmpty()) line(bestBox, live ? "Waiting for a stable position..." : fen.equals(startFen) && !reviewed ? "Analyse the game first." : reviewed ? "No moves: the game is over here." : "Analyse the game first.", 13, Ui.TEXT2, false);
        else {
            Review.PvLine best = lines.get(0);
            line(bestBox, Review.firstMoves(best.san, 1) + "   " + Game.evalText(best.cp), 20, Ui.ACCENT, true);
            line(bestBox, best.san, 13, Ui.TEXT, false);
            line(bestBox, Review.describe(fen, best), 12, Ui.TEXT2, false);
            for (int i = 1; i < lines.size() && i < Prefs.multipv(a); i++) line(bestBox, "Also: " + Game.evalText(lines.get(i).cp) + "  " + lines.get(i).san, 12, Ui.TEXT2, false);
        }

        if (m == null) line(qualityBox, "Start position.", 13, Ui.TEXT2, false);
        else {
            LinearLayout head = Ui.hbox(a); head.addView(Ui.text(a, g.numbered(idx), 18, Ui.TEXT, true), Ui.weight(1));
            head.addView(rated ? Ui.moveChip(a, m.label) : Ui.chip(a, "PGN", 0x223D4655, Ui.TEXT2)); qualityBox.addView(head);
            if (reviewed) {
                line(qualityBox, "Eval " + Game.evalText(m.beforeCp) + " \u2192 " + Game.evalText(m.evalCp) + "  \u00B7  CPL " + m.cpl
                        + "  \u00B7  accuracy " + Math.round(ChessMetrics.accuracyForLoss(m.loss, m.forced)) + "%", 12.5f, Ui.TEXT2, false);
                line(qualityBox, m.explanation, 13, Ui.TEXT, false);
                if (m.bestSan != null && !m.bestSan.isEmpty() && !m.uci.equals(m.best)) line(qualityBox, "Best was " + m.bestSan, 13, Ui.ACCENT, true);
            } else if (rated) line(qualityBox, "Best: " + (m.bestSan == null ? "-" : m.bestSan) + "  \u00B7  analyse for full detail", 12.5f, Ui.TEXT2, false);
            if (m.comment != null && !m.comment.isEmpty()) line(qualityBox, m.comment, 12, Ui.GOLD, false);
            if (rated && !live && m.bestFrom >= 0) {
                if (bestSwitch.getParent() != null) ((LinearLayout) bestSwitch.getParent()).removeView(bestSwitch);
                bestSwitch.setText(showBest ? "Back to played move" : "Show best move on board");
                qualityBox.addView(bestSwitch, Ui.margins(Ui.lp(-2, -2), a, 0, 8, 0, 0));
            }
        }

        graph.setMinWidth(Ui.dp(a, 8) * n); graph.setGame(g, idx, rated); graph.requestLayout();
        if (scrolledTo != idx) graphScroll.post(() -> graphScroll.smoothScrollTo((int) graph.xOf(Math.max(0, idx)) - graphScroll.getWidth() / 2, 0));
        scrolledTo = idx;

        drawOpening(g);
        String lk = n + "|" + ReviewRunner.version + "|" + g.mode;
        if (!lk.equals(listKey)) { listKey = lk; drawSummary(g, rated, reviewed); buildList(g, n, rated); }
        for (int i = 0; i < rows.length && i < n; i++) rows[i].setBackgroundColor(i == idx ? 0x2200D99A : 0x00000000);
    }

    private void drawBoard(Game g, Game.Move m, String fen, String fenBefore, List<Review.PvLine> lines, boolean suggest) {
        List<int[]> arrows = new ArrayList<>();
        int from = -1, to = -1;
        if (m != null && m.uci != null && m.uci.length() >= 4) { from = Fen.sq(m.uci.substring(0, 2)); to = Fen.sq(m.uci.substring(2, 4)); }
        boolean before = showBest && m != null && suggest;
        String position = before ? fenBefore : fen;
        Live.Suggestion liveSuggestion = isLive(g) ? Live.suggestion : null;
        if (liveSuggestion != null) {
            position = liveSuggestion.fen;
            if (Prefs.reviewArrows(a)) addArrow(arrows, position, liveSuggestion.uci, BLUE, true);
        } else if (before) addArrow(arrows, position, m.best, BLUE, true);
        else if (suggest && Prefs.reviewArrows(a))
            for (int i = 0; i < lines.size() && i < Prefs.multipv(a); i++) addArrow(arrows, position, lines.get(i).uci, i == 0 ? BLUE : ALT, i == 0);
        board.set(position, flipped, -1, -1, liveSuggestion != null || before ? -1 : to);
        boolean rated = m != null && "Analysis".equals(g.mode);
        int tint = rated ? (BadgeArt.color(m.label) & 0x00FFFFFF) | 0x80000000 : 0x66F6CD01;
        board.setReview(arrows, liveSuggestion == null ? from : -1, liveSuggestion == null ? to : -1,
                liveSuggestion == null ? tint : 0, liveSuggestion == null && rated && !before ? m.label : null);
    }

    /** Only draws arrows for moves that are legal in the position on the board. */
    private void addArrow(List<int[]> out, String fen, String uci, int color, boolean primary) {
        if (uci == null || uci.length() < 4) return;
        try { if (!new com.chesslens.core.Chess(fen).isLegal(uci)) return; } catch (RuntimeException e) { return; }
        out.add(new int[]{Fen.sq(uci.substring(0, 2)), Fen.sq(uci.substring(2, 4)), color, primary ? 1 : 0});
    }

    private void drawOpening(Game g) {
        List<String> moves = new ArrayList<>(); synchronized (g) { for (Game.Move x : g.moves) moves.add(x.uci == null ? "" : x.uci); }
        final int at = idx;
        OpeningLookup.at(a, moves, at + 1, g.startFen, main, (info, known) -> {
            if (shown != g || idx != at) return;
            String state = known ? "In opening book" : "Out of book";
            if (info == null) openingText.setText("Unclassified \u00B7 " + state);
            else {
                openingText.setText(info.eco + "  " + info.name + (info.variation.isEmpty() ? "" : "\n" + info.variation) + "\n" + info.moves + "\n" + state);
            }
        });
    }

    private void drawSummary(Game g, boolean rated, boolean reviewed) {
        summaryBox.removeAllViews();
        line(summaryBox, g.fullMoves() + " moves (" + g.moves.size() + " plies) \u00B7 " + g.result, 12.5f, Ui.TEXT2, false);
        if (!rated) { line(summaryBox, "Analyse the game to see accuracy and move ratings.", 13, Ui.TEXT, false); return; }
        List<Double> losses = new ArrayList<>(); List<Boolean> movers = new ArrayList<>(), forced = new ArrayList<>(); List<String> fens = new ArrayList<>();
        for (Game.Move x : g.moves) { losses.add(x.loss); movers.add(x.white); forced.add(x.forced); fens.add(x.fen); }
        ChessMetrics.Report r = ChessMetrics.fromMoveLosses(losses, movers, forced, fens);
        line(summaryBox, "White " + percent(r.whiteAccuracy) + "     Black " + percent(r.blackAccuracy), 22, Ui.TEXT, true);
        line(summaryBox, "Overall " + percent(r.overallAccuracy) + " \u00B7 opening " + percent(r.openingAccuracy) + " \u00B7 middlegame " + percent(r.middlegameAccuracy) + " \u00B7 endgame " + percent(r.endgameAccuracy), 12, Ui.TEXT2, false);
        for (String label : LABELS) {
            int w = 0, b = 0; for (Game.Move x : g.moves) if (x.label.equals(label)) { if (x.white) w++; else b++; }
            if (w + b == 0 && (label.equals("Miss") || label.equals("Tricky"))) continue;
            LinearLayout row = Ui.hbox(a); row.setPadding(0, Ui.dp(a, 5), 0, 0);
            row.addView(Ui.text(a, String.valueOf(w), 14, Ui.TEXT, true), Ui.weight(1)); row.addView(Ui.moveChip(a, label));
            TextView bt = Ui.text(a, String.valueOf(b), 14, Ui.TEXT, true); bt.setGravity(Gravity.END); row.addView(bt, Ui.weight(1)); summaryBox.addView(row);
        }
        List<Integer> key = new ArrayList<>();
        for (int i = 0; i < g.moves.size(); i++) { Game.Move x = g.moves.get(i); if (x.loss > 10 || x.label.equals("Brilliant") || x.label.equals("Great")) key.add(i); }
        key.sort((x, y) -> Double.compare(weight(g.moves.get(y)), weight(g.moves.get(x))));
        if (key.size() > 5) key = new ArrayList<>(key.subList(0, 5));
        java.util.Collections.sort(key);
        if (!key.isEmpty()) line(summaryBox, "KEY MOMENTS \u00B7 tap to review", 11, Ui.TEXT2, true);
        for (int i : key) {
            Game.Move x = g.moves.get(i); LinearLayout row = Ui.hbox(a); row.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 4));
            row.addView(Ui.text(a, g.numbered(i), 14, Ui.TEXT, true), Ui.weight(1)); row.addView(Ui.moveChip(a, x.label));
            row.setOnClickListener(v -> { setPlaying(false); go(i, false); ((ScrollView) body).smoothScrollTo(0, 0); }); summaryBox.addView(row);
        }
    }
    private static double weight(Game.Move m) { return m.label.equals("Brilliant") ? 101 : m.label.equals("Great") ? 50 : m.loss; }

    private static String percent(double value) { return value < 0 ? "\u2014" : Math.round(value) + "%"; }

    private void buildList(Game g, int n, boolean rated) {
        list.removeAllViews(); listCount = n; rows = new LinearLayout[n];
        for (int i = 0; i < n; i++) {
            final int k = i; Game.Move m = g.moves.get(i); LinearLayout r = Ui.hbox(a); r.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
            TextView t = Ui.text(a, g.numbered(i), 14, Ui.TEXT, true); TextView ev = Ui.text(a, rated ? Game.evalText(m.evalCp) : "", 12, Ui.TEXT2, false); ev.setPadding(0, 0, Ui.dp(a, 10), 0);
            r.addView(t, Ui.weight(1)); r.addView(ev); if (rated) r.addView(Ui.moveChip(a, m.label)); r.setOnClickListener(v -> { setPlaying(false); go(k, false); ((ScrollView) body).smoothScrollTo(0, 0); });
            rows[i] = r; list.addView(r);
        }
    }
}

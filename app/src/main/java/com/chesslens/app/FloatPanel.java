package com.chesslens.app;

import com.chesslens.R;
import android.content.Context;
import android.graphics.Color;
import android.view.*;
import android.widget.*;

/** The floating evaluator window: collapsed bubble, expanded card or minimal pill. Draggable; owned by ScanService. */
final class FloatPanel extends FrameLayout {
    interface Host { void onClose(); void onTogglePause(); void onToggleArrows(); void onOpenApp(); void onMode(int mode); }

    private final WindowManager wm; private final WindowManager.LayoutParams lp; private final Host host; private final Context ctx;
    private int mode; private float downX, downY; private int startX, startY; private boolean dragging;
    private final int slop; private boolean pendingRefresh, captureHidden; private String chipLabel;

    // views updated by refresh()
    private TextView bubbleEval, pillEval, pillLabel, xTitle, xSub, xEval, xMove, xBest, xAcc, xStatus, xOpening;
    private LinearLayout xChipHolder; private View xBarFill, xBarBox; private IconView pillPause, xPauseIcon, xArrowIcon; private TextView xPauseText, xArrowText;

    FloatPanel(Context c, WindowManager wm, WindowManager.LayoutParams lp, Host host, int mode) {
        super(c); ctx = c; this.wm = wm; this.lp = lp; this.host = host; slop = ViewConfiguration.get(c).getScaledTouchSlop(); setMode(mode, false);
    }

    int mode() { return mode; }
    boolean isDragging() { return dragging; }

    /** Hides the panel for a clean screen-capture frame WITHOUT making it INVISIBLE: an INVISIBLE view drops the touch stream (this froze dragging). */
    void setCaptureHidden(boolean hidden) { captureHidden = hidden; setAlpha(hidden ? 0f : Prefs.opacity(ctx) / 100f); }

    /** Keeps the panel fully on screen (after rotation or a size change). */
    void clampToScreen() {
        android.util.DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int w = getWidth() > 0 ? getWidth() : 1, h = getHeight() > 0 ? getHeight() : 1;
        int nx = Math.max(0, Math.min(lp.x, Math.max(0, dm.widthPixels - w))), ny = Math.max(0, Math.min(lp.y, Math.max(0, dm.heightPixels - h)));
        if (nx != lp.x || ny != lp.y) { lp.x = nx; lp.y = ny; if (isAttachedToWindow()) try { wm.updateViewLayout(this, lp); } catch (Exception ignored) {} }
    }

    void setMode(int m, boolean notify) {
        mode = m; removeAllViews();
        addView(m == Prefs.OV_EXPANDED ? expanded() : m == Prefs.OV_MINIMAL ? minimal() : collapsed());
        if (notify) host.onMode(m);
        refresh();
        if (isAttachedToWindow()) try { wm.updateViewLayout(this, lp); } catch (Exception ignored) {}
    }

    // ---------- collapsed bubble ----------
    private View collapsed() {
        int s = Ui.dp(ctx, 58); FrameLayout f = new FrameLayout(ctx);
        f.setBackground(Ui.rounded(ctx, 0xE6101114, 40, Ui.ACCENT)); ((android.graphics.drawable.GradientDrawable) f.getBackground()).setStroke(Ui.dp(ctx, 2), Ui.ACCENT);
        ImageView logo = new ImageView(ctx); logo.setImageResource(R.drawable.logo_mark); int pad = Ui.dp(ctx, 5); logo.setPadding(pad, pad, pad, pad);
        f.addView(logo, new FrameLayout.LayoutParams(s, s));
        bubbleEval = Ui.text(ctx, "", 10.5f, 0xFF06241B, true); bubbleEval.setBackground(Ui.rounded(ctx, Ui.ACCENT, 10, 0)); bubbleEval.setPadding(Ui.dp(ctx, 5), Ui.dp(ctx, 2), Ui.dp(ctx, 5), Ui.dp(ctx, 2));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END); bl.setMargins(0, -Ui.dp(ctx, 4), -Ui.dp(ctx, 6), 0);
        f.addView(bubbleEval, bl); f.setOnClickListener(v -> setMode(Prefs.OV_EXPANDED, true));
        FrameLayout w = new FrameLayout(ctx); w.setPadding(0, Ui.dp(ctx, 6), Ui.dp(ctx, 8), 0); w.addView(f, new FrameLayout.LayoutParams(s, s)); return w;
    }

    // ---------- minimal pill ----------
    private View minimal() {
        LinearLayout r = Ui.hbox(ctx); r.setBackground(Ui.rounded(ctx, 0xF2101114, 14, Ui.BORDER)); r.setPadding(Ui.dp(ctx, 10), Ui.dp(ctx, 7), Ui.dp(ctx, 8), Ui.dp(ctx, 7));
        ImageView logo = new ImageView(ctx); logo.setImageResource(R.drawable.logo_mark); r.addView(logo, new LinearLayout.LayoutParams(Ui.dp(ctx, 28), Ui.dp(ctx, 28)));
        LinearLayout col = Ui.vbox(ctx); col.setPadding(Ui.dp(ctx, 9), 0, Ui.dp(ctx, 10), 0);
        col.addView(Ui.text(ctx, "Stockfish", 11.5f, Ui.TEXT, true));
        LinearLayout e = Ui.hbox(ctx); pillEval = Ui.text(ctx, "", 12.5f, Ui.ACCENT, true); pillLabel = Ui.text(ctx, "", 10.5f, Ui.TEXT2, false); pillLabel.setPadding(Ui.dp(ctx, 6), 0, 0, 0);
        e.addView(pillEval); e.addView(pillLabel); col.addView(e); r.addView(col);
        pillPause = new IconView(ctx, IconView.PAUSE, Ui.TEXT, 18); pillPause.setPadding(Ui.dp(ctx, 6), 0, Ui.dp(ctx, 6), 0); pillPause.setOnClickListener(v -> host.onTogglePause());
        r.addView(pad(pillPause, 7));
        IconView ex = new IconView(ctx, IconView.COLLAPSE, Ui.TEXT2, 18); ex.setOnClickListener(v -> setMode(Prefs.OV_EXPANDED, true)); r.addView(pad(ex, 7)); return r;
    }
    private View pad(View v, int dp) { FrameLayout f = new FrameLayout(ctx); f.setPadding(Ui.dp(ctx, dp), Ui.dp(ctx, dp), Ui.dp(ctx, dp), Ui.dp(ctx, dp)); f.addView(v); f.setClickable(true);
        f.setOnClickListener(x -> v.performClick()); return f; }

    // ---------- expanded card ----------
    private View expanded() {
        LinearLayout card = Ui.vbox(ctx); card.setBackground(Ui.rounded(ctx, 0xF4161820, 18, Ui.BORDER)); int p = Ui.dp(ctx, 14); card.setPadding(p, p, p, p);
        LinearLayout head = Ui.hbox(ctx); ImageView logo = new ImageView(ctx); logo.setImageResource(R.drawable.logo_mark);
        head.addView(logo, new LinearLayout.LayoutParams(Ui.dp(ctx, 30), Ui.dp(ctx, 30)));
        LinearLayout t = Ui.vbox(ctx); t.setPadding(Ui.dp(ctx, 10), 0, 0, 0); xTitle = Ui.text(ctx, "CHESSLENS ANALYSIS", 12.5f, Ui.TEXT, true); xTitle.setLetterSpacing(0.04f);
        xSub = Ui.text(ctx, "", 11, Ui.TEXT2, false); xSub.setPadding(0, Ui.dp(ctx, 3), 0, 0); t.addView(xTitle); t.addView(xSub); head.addView(t, Ui.weight(1));
        xEval = Ui.text(ctx, "", 18, Ui.ACCENT, true); head.addView(xEval); card.addView(head);

        xBarBox = new FrameLayout(ctx); xBarBox.setBackground(Ui.rounded(ctx, 0xFF2A2D35, 4, 0)); xBarFill = new View(ctx); xBarFill.setBackground(Ui.rounded(ctx, 0xFFF2F3F5, 4, 0));
        ((FrameLayout) xBarBox).addView(xBarFill, new FrameLayout.LayoutParams(0, -1));
        LinearLayout.LayoutParams bp = Ui.lp(-1, Ui.dp(ctx, 7)); bp.topMargin = Ui.dp(ctx, 10); card.addView(xBarBox, bp);
        xOpening = Ui.text(ctx, "Opening \u00B7 waiting for a position", 11.5f, Ui.TEXT2, false);
        xOpening.setPadding(0, Ui.dp(ctx, 8), 0, 0); card.addView(xOpening);

        LinearLayout mv = Ui.vbox(ctx); mv.setBackground(Ui.rounded(ctx, 0xFF1C1F25, 12, Ui.BORDER)); mv.setPadding(p, Ui.dp(ctx, 12), p, Ui.dp(ctx, 12));
        LinearLayout top = Ui.hbox(ctx); xMove = Ui.text(ctx, "Waiting for a move", 19, Ui.TEXT, true); top.addView(xMove, Ui.weight(1)); mv.addView(top);
        LinearLayout mid = Ui.hbox(ctx); mid.setPadding(0, Ui.dp(ctx, 8), 0, 0); xChipHolder = Ui.hbox(ctx); mid.addView(xChipHolder, Ui.weight(1)); xAcc = Ui.text(ctx, "", 11.5f, Ui.TEXT2, false); mid.addView(xAcc); mv.addView(mid);
        xBest = Ui.text(ctx, "", 12, Ui.TEXT2, false); xBest.setPadding(0, Ui.dp(ctx, 8), 0, 0); mv.addView(xBest);
        LinearLayout.LayoutParams mp = Ui.lp(-1, -2); mp.topMargin = Ui.dp(ctx, 10); card.addView(mv, mp);

        LinearLayout btns = Ui.hbox(ctx); btns.setPadding(0, Ui.dp(ctx, 12), 0, 0);
        xPauseIcon = new IconView(ctx, IconView.PAUSE, 0xFF06241B, 20); xPauseText = new TextView(ctx);
        btns.addView(ctlButton(xPauseIcon, "Pause", true, v -> host.onTogglePause(), true), Ui.weight(1));
        xArrowIcon = new IconView(ctx, IconView.EYEOFF, Ui.TEXT, 20); xArrowText = new TextView(ctx);
        btns.addView(ctlButton(xArrowIcon, "Arrows", false, v -> host.onToggleArrows(), false), Ui.weight(1));
        btns.addView(ctlButton(new IconView(ctx, IconView.EXPAND, Ui.TEXT, 20), "Open", false, v -> host.onOpenApp(), false), Ui.weight(1));
        btns.addView(ctlButton(new IconView(ctx, IconView.COLLAPSE, Ui.TEXT, 20), "Minimal", false, v -> setMode(Prefs.OV_MINIMAL, true), false), Ui.weight(1));
        btns.addView(ctlButton(new IconView(ctx, IconView.CLOSE, 0xFFFF7A7A, 20), "Close", false, v -> host.onClose(), false), Ui.weight(1));
        card.addView(btns);
        xStatus = Ui.text(ctx, "", 11.5f, Ui.ACCENT, true); xStatus.setGravity(Gravity.CENTER); xStatus.setBackground(Ui.rounded(ctx, 0x2200D99A, 20, 0)); xStatus.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 6), Ui.dp(ctx, 12), Ui.dp(ctx, 6));
        LinearLayout.LayoutParams sp = Ui.lp(-2, -2); sp.topMargin = Ui.dp(ctx, 12); sp.gravity = Gravity.CENTER_HORIZONTAL; card.addView(xStatus, sp);
        FrameLayout w = new FrameLayout(ctx);
        int available = ctx.getResources().getDisplayMetrics().widthPixels - Ui.dp(ctx, 16);
        int width = Math.min(Ui.dp(ctx, 316), Math.max(Ui.dp(ctx, 200), available));
        w.addView(card, new FrameLayout.LayoutParams(width, -2)); return w;
    }

    private View ctlButton(IconView icon, String label, boolean primary, OnClickListener l, boolean isPause) {
        LinearLayout b = Ui.vbox(ctx); b.setGravity(Gravity.CENTER_HORIZONTAL); LinearLayout box = Ui.hbox(ctx); box.setGravity(Gravity.CENTER); box.setBackground(Ui.rounded(ctx, primary ? Ui.ACCENT : 0xFF262A31, 10, 0));
        box.addView(icon); b.addView(box, Ui.margins(Ui.lp(-1, Ui.dp(ctx, 40)), ctx, 3, 0, 3, 0));
        TextView t = Ui.text(ctx, label, 10.5f, Ui.TEXT2, false); t.setPadding(0, Ui.dp(ctx, 5), 0, 0); b.addView(t); b.setOnClickListener(l);
        if (isPause) xPauseText = t; else if (label.equals("Arrows")) xArrowText = t; return b;
    }

    /** Re-reads Live/Prefs and updates whatever the current mode shows. */
    void refresh() {
        setAlpha(captureHidden ? 0f : Prefs.opacity(ctx) / 100f);
        if (dragging) { pendingRefresh = true; return; }   // never rebuild views under the user's finger
        Game g = Live.current; Game.Move m = g == null || g.moves.isEmpty() ? null : g.moves.get(g.moves.size() - 1);
        Live.Suggestion suggestion = Live.suggestion;
        String ev = suggestion != null ? Game.evalText(suggestion.evalCp) : m == null ? "--" : Game.evalText(m.evalCp);
        if (bubbleEval != null) bubbleEval.setText(ev);
        if (pillEval != null) {
            pillEval.setText(ev);
            pillLabel.setText(suggestion != null ? suggestion.san : m == null ? "scanning" : m.label);
            pillPause.set(Live.paused ? IconView.PLAY : IconView.PAUSE, Ui.TEXT);
        }
        if (xEval != null) {
            xSub.setText("Stockfish \u00B7 Depth " + Prefs.depth(ctx) + " \u00B7 " + Prefs.liveTime(ctx) + " ms"); xEval.setText(ev);
            xOpening.setText(Live.opening.isEmpty() ? "Opening \u00B7 identifying..." : "Opening \u00B7 " + Live.opening);
            int cp = suggestion != null ? suggestion.evalCp : m == null ? 0 : m.evalCp;
            float share = suggestion == null && m == null ? 0.5f : (float) (com.chesslens.core.Rater.wp(Math.max(-1500, Math.min(1500, cp))) / 100.0);
            xBarBox.setVisibility(Prefs.evalBar(ctx) ? VISIBLE : GONE);
            xBarBox.post(() -> { ViewGroup.LayoutParams bl = xBarFill.getLayoutParams(); bl.width = Math.round(xBarBox.getWidth() * share); xBarFill.setLayoutParams(bl); });
            if (m != null) {
                xMove.setText(suggestion == null ? g.numbered(g.moves.size() - 1) : "Best move  " + suggestion.san);
                String label = suggestion == null ? m.label : "Best";
                if (!label.equals(chipLabel) || xChipHolder.getChildCount() == 0) {
                    chipLabel = label; xChipHolder.removeAllViews(); xChipHolder.addView(Ui.moveChip(ctx, label));
                }
                int acc = g.accuracy(); xAcc.setText(acc < 0 ? "" : "Accuracy " + acc + "%");
                xBest.setText(suggestion != null ? (suggestion.whiteToMove ? "White" : "Black") + " to move \u00B7 " + Live.status :
                        m.label.equals("Best") || m.label.equals("Book") || m.loss < 0.3 ? "Played the engine's top choice" : "Best was " + (m.bestSan == null ? m.best : m.bestSan));
            } else {
                chipLabel = suggestion == null ? null : "Best"; xChipHolder.removeAllViews();
                if (suggestion != null) xChipHolder.addView(Ui.moveChip(ctx, "Best"));
                xMove.setText(suggestion == null ? "Waiting for a position" : "Best move  " + suggestion.san);
                xAcc.setText("");
                xBest.setText(suggestion == null ? Live.status : (suggestion.whiteToMove ? "White" : "Black") + " to move");
            }
            xPauseIcon.set(Live.paused ? IconView.PLAY : IconView.PAUSE, 0xFF06241B); xPauseText.setText(Live.paused ? "Resume" : "Pause");
            xArrowIcon.set(Live.arrowsHidden ? IconView.EYE : IconView.EYEOFF, Ui.TEXT); xArrowText.setText(Live.arrowsHidden ? "Show" : "Hide");
            xStatus.setText(Live.paused ? "Analysis paused" : suggestion == null ? "Waiting for a stable board" : "Live position analysis");
            xStatus.setTextColor(Live.paused ? Ui.GOLD : Ui.ACCENT);
        }
    }

    // ---------- dragging ----------
    // One tracker used by BOTH callbacks. onInterceptTouchEvent is not called for MOVE when no child took the DOWN
    // (touch on a non-clickable area), so detecting the drag only there made the panel un-draggable / "frozen".
    private void track(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: downX = e.getRawX(); downY = e.getRawY(); startX = lp.x; startY = lp.y; dragging = false; break;
            case MotionEvent.ACTION_MOVE: if (!dragging && (Math.abs(e.getRawX() - downX) > slop || Math.abs(e.getRawY() - downY) > slop)) dragging = true; break;
            default: break;
        }
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e) { track(e); return dragging; }
    @Override public boolean onTouchEvent(MotionEvent e) {
        track(e);
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_MOVE && dragging) {
            android.util.DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            int maxX = Math.max(0, dm.widthPixels - getWidth()), maxY = Math.max(0, dm.heightPixels - getHeight());
            int nx = Math.max(0, Math.min(maxX, startX + Math.round(e.getRawX() - downX))), ny = Math.max(0, Math.min(maxY, startY + Math.round(e.getRawY() - downY)));
            if (nx != lp.x || ny != lp.y) { lp.x = nx; lp.y = ny; try { wm.updateViewLayout(this, lp); } catch (Exception ignored) {} }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            boolean was = dragging; dragging = false;
            if (was) { Prefs.put(ctx, "ov_x", lp.x); Prefs.put(ctx, "ov_y", lp.y); }
            if (pendingRefresh) { pendingRefresh = false; refresh(); }
        }
        return true;
    }
    @Override protected void onDetachedFromWindow() { dragging = false; super.onDetachedFromWindow(); }
}

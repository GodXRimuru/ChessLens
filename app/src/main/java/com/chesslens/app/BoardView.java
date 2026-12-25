package com.chesslens.app;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import com.chesslens.core.Fen;

/** Draws a position from a FEN with the engine's best-move arrow. Square, fills the available width. */
final class BoardView extends View {
    interface OnSquareTapListener { void onTap(int square); }
    private String fen = Fen.START; private boolean flipped; private int arrowFrom = -1, arrowTo = -1, mark = -1, lastFrom = -1, checkSquare = -1, selected = -1;
    private int[] legalTargets = new int[0]; private boolean coords = true; private OnSquareTapListener tapListener;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final String G = "\u265A\u265B\u265C\u265D\u265E\u265F";   // king..pawn (filled glyphs), shown in text style below

    /** Review overlays: arrows as {from, to, argb, primary}, a tint for the played move and its rating badge. */
    private java.util.List<int[]> arrows = java.util.Collections.emptyList();
    private int tintFrom = -1, tintTo = -1, tint, badgeSquare = -1; private Bitmap badge;
    private int slideFrom = -1, slideTo = -1; private float slide = 1f; private android.animation.ValueAnimator animator;

    void setReview(java.util.List<int[]> arrows, int from, int to, int tint, String label) {
        this.arrows = arrows; tintFrom = from; tintTo = to; this.tint = tint; badgeSquare = label == null ? -1 : to;
        badge = label == null ? null : BadgeArt.make(label, 96); invalidate();
    }
    /** Slides the piece now standing on `to` in from `from`. */
    void slide(int from, int to) {
        if (animator != null) animator.cancel();
        slideFrom = from; slideTo = to; slide = 0f;
        animator = android.animation.ValueAnimator.ofFloat(0f, 1f).setDuration(160);
        animator.addUpdateListener(a -> { slide = (float) a.getAnimatedValue(); invalidate(); });
        animator.start();
    }
    @Override protected void onDetachedFromWindow() { if (animator != null) animator.cancel(); slide = 1f; super.onDetachedFromWindow(); }

    BoardView(Context c) { super(c); tp.setTextAlign(Paint.Align.CENTER); }
    void setCoords(boolean v) { coords = v; }
    void set(String fen, boolean flipped, int from, int to, int mark) {
        this.fen = fen == null ? Fen.START : fen; this.flipped = flipped; arrowFrom = from; arrowTo = to; this.mark = mark;
        lastFrom = -1; checkSquare = selected = -1; legalTargets = new int[0];
        clearReview(); invalidate();
    }
    void setInteractive(String fen, boolean flipped, int selected, int[] legalTargets, int lastFrom, int lastTo, int checkSquare) {
        this.fen = fen == null ? Fen.START : fen; this.flipped = flipped; this.selected = selected; this.legalTargets = legalTargets == null ? new int[0] : legalTargets;
        clearReview(); this.lastFrom = lastFrom; this.mark = lastTo; this.checkSquare = checkSquare; arrowFrom = arrowTo = -1; invalidate();
    }
    private void clearReview() {
        if (animator != null) animator.cancel();
        slide = 1f; arrows = java.util.Collections.emptyList(); tintFrom = tintTo = badgeSquare = -1; badge = null;
    }
    void setOnSquareTapListener(OnSquareTapListener listener) {
        tapListener = listener; setClickable(listener != null);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (tapListener == null) return false;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            float q = getWidth() / 8f; int col = Math.min(7, Math.max(0, (int) (e.getX() / q)));
            int row = Math.min(7, Math.max(0, (int) (e.getY() / q)));
            int file = flipped ? 7 - col : col, rank = flipped ? row : 7 - row;
            tapListener.onTap(file + rank * 8); performClick(); return true;
        }
        return true;
    }
    @Override public boolean performClick() {
        super.performClick();
        return true;
    }
    @Override protected void onMeasure(int w, int h) { int s = MeasureSpec.getSize(w); setMeasuredDimension(s, s); }

    private float cx(int sq, float q) { int f = sq % 8; return ((flipped ? 7 - f : f) + 0.5f) * q; }
    private float cy(int sq, float q) { int r = sq / 8; return ((flipped ? r : 7 - r) + 0.5f) * q; }

    @Override protected void onDraw(Canvas c) {
        float q = getWidth() / 8f; char[] b;
        try { b = Fen.expand(fen); } catch (Exception e) { b = new char[64]; }
        for (int sq = 0; sq < 64; sq++) {
            boolean light = (sq % 8 + sq / 8) % 2 == 1; float x = cx(sq, q) - q / 2, y = cy(sq, q) - q / 2;
            int[] colors = colors(getContext());
            int color = light ? colors[0] : colors[1];
            if (Prefs.lastMove(getContext()) && (sq == mark || sq == lastFrom)) color = light ? colors[2] : colors[3];
            if (sq == selected) color = light ? 0xFFB9E6A1 : 0xFF86B75E;
            if (Prefs.checkMark(getContext()) && sq == checkSquare) color = light ? 0xFFF08080 : 0xFFCB4B4B;
            p.setColor(color); c.drawRect(x, y, x + q, y + q, p);
            if (sq == tintFrom || sq == tintTo) { p.setColor(tint); c.drawRect(x, y, x + q, y + q, p); }
        }
        p.setColor(0xAA14392E);
        if (Prefs.legalHints(getContext())) for (int sq : legalTargets) c.drawCircle(cx(sq, q), cy(sq, q), q * (b[sq] == 0 ? 0.13f : 0.38f), p);
        if (coords && Prefs.coordinates(getContext())) {
            tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextSize(q * 0.2f); tp.setTextAlign(Paint.Align.LEFT);
            for (int i = 0; i < 8; i++) {
                int fsq = flipped ? 7 - i : i, r0 = flipped ? 7 : 0; tp.setColor((fsq + r0) % 2 == 1 ? 0xFF4B505B : 0xFFD3D6DC);
                c.drawText("" + (char) ('a' + fsq), i * q + q * 0.82f - tp.measureText("a") / 2f, getWidth() - q * 0.06f, tp);
                int rk = flipped ? i : 7 - i, f0 = flipped ? 7 : 0; tp.setColor((f0 + rk) % 2 == 1 ? 0xFF4B505B : 0xFFD3D6DC);
                c.drawText("" + (rk + 1), q * 0.05f, i * q + q * 0.24f, tp);
            }
            tp.setTextAlign(Paint.Align.CENTER);
        }
        Typeface pieces = Prefs.pieceSet(getContext()) == 1 ? Typeface.create("serif", Typeface.NORMAL) : Typeface.DEFAULT;
        tp.setTextSize(q * 0.82f); tp.setTypeface(pieces);
        Paint.FontMetrics fm = tp.getFontMetrics(); float off = -(fm.ascent + fm.descent) / 2f;
        for (int sq = 0; sq < 64; sq++) {
            char ch = b[sq]; if (ch == 0) continue; boolean white = Character.isUpperCase(ch);
            int idx = "kqrbnp".indexOf(Character.toLowerCase(ch)); String g = G.charAt(idx) + "\uFE0E";
            float x = cx(sq, q), y = cy(sq, q) + off;
            if (sq == slideTo && slide < 1f && slideFrom >= 0) { x = cx(slideFrom, q) + (x - cx(slideFrom, q)) * slide; y += (cy(slideFrom, q) - cy(sq, q)) * (1f - slide); }
            tp.setStyle(Paint.Style.STROKE); tp.setStrokeWidth(q * 0.06f); tp.setColor(white ? 0xFF15171B : 0xFFE9EAEE); c.drawText(g, x, y, tp);
            tp.setStyle(Paint.Style.FILL); tp.setColor(white ? 0xFFFFFFFF : 0xFF16181D); c.drawText(g, x, y, tp);
        }
        if (arrowFrom >= 0 && arrowTo >= 0 && arrowFrom != arrowTo) {
            float ax = cx(arrowFrom, q), ay = cy(arrowFrom, q), bx = cx(arrowTo, q), by = cy(arrowTo, q);
            double ang = Math.atan2(by - ay, bx - ax); float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
            p.setColor(0xDD00D99A); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(q * 0.16f); p.setStrokeCap(Paint.Cap.BUTT);
            float ex = bx - 0.3f * q * ca, ey = by - 0.3f * q * sa; c.drawLine(ax + 0.2f * q * ca, ay + 0.2f * q * sa, ex, ey, p);
            p.setStyle(Paint.Style.FILL); Path h = new Path(); float hw = 0.26f * q;
            h.moveTo(bx - 0.04f * q * ca, by - 0.04f * q * sa); h.lineTo(ex - hw * sa, ey + hw * ca); h.lineTo(ex + hw * sa, ey - hw * ca); h.close(); c.drawPath(h, p);
        }
        for (int i = arrows.size() - 1; i >= 0; i--) drawArrow(c, q, arrows.get(i));   // primary arrow ends up on top
        if (badge != null && badgeSquare >= 0) {
            float x = Math.min(getWidth() - q * 0.46f, cx(badgeSquare, q) + q * 0.1f), y = Math.max(0, cy(badgeSquare, q) - q * 0.56f);
            c.drawBitmap(badge, null, new RectF(x, y, x + q * 0.46f, y + q * 0.46f), p);
        }
    }

    /** Line from a dot on the origin to a dot on the target, with corner brackets around the target. */
    private void drawArrow(Canvas c, float q, int[] a) {
        float ax = cx(a[0], q), ay = cy(a[0], q), bx = cx(a[1], q), by = cy(a[1], q); boolean primary = a[3] == 1;
        p.setColor(a[2]); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(q * (primary ? 0.11f : 0.065f));
        c.drawLine(ax, ay, bx, by, p);
        p.setStyle(Paint.Style.FILL); c.drawCircle(bx, by, q * (primary ? 0.17f : 0.11f), p); c.drawCircle(ax, ay, q * 0.07f, p);
        if (primary) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(q * 0.05f);
            float h = q * 0.45f, len = q * 0.2f;
            for (int dx = -1; dx <= 1; dx += 2) for (int dy = -1; dy <= 1; dy += 2) {
                c.drawLine(bx + dx * h, by + dy * h, bx + dx * (h - len), by + dy * h, p);
                c.drawLine(bx + dx * h, by + dy * h, bx + dx * h, by + dy * (h - len), p);
            }
        }
        p.setStyle(Paint.Style.FILL); p.setStrokeCap(Paint.Cap.BUTT);
    }

    private static int[] colors(Context context) {
        switch (Prefs.boardTheme(context)) {
            case 1: return new int[]{0xFFF0D9B5, 0xFFB58863, 0xFFEBCB70, 0xFF9C754A};
            case 2: return new int[]{0xFFDCE7F2, 0xFF63829A, 0xFFF3D36B, 0xFFB3943E};
            case 3: return new int[]{0xFFD7E9D1, 0xFF477257, 0xFFE9D46A, 0xFF8F7A36};
            default: return new int[]{0xFFD3D6DC, 0xFF4B505B, 0xFFE6D98A, 0xFFB8A95E};
        }
    }
}

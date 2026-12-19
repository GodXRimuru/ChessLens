package com.chesslens.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import com.chesslens.core.Fen;

/** Draws a position from a FEN with the engine's best-move arrow. Square, fills the available width. */
final class BoardView extends View {
    private String fen = Fen.START; private boolean flipped; private int arrowFrom = -1, arrowTo = -1, mark = -1; private boolean coords = true;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final String G = "\u265A\u265B\u265C\u265D\u265E\u265F";   // king..pawn (filled glyphs), shown in text style below

    BoardView(Context c) { super(c); tp.setTextAlign(Paint.Align.CENTER); }
    void setCoords(boolean v) { coords = v; }
    void set(String fen, boolean flipped, int from, int to, int mark) {
        this.fen = fen == null ? Fen.START : fen; this.flipped = flipped; arrowFrom = from; arrowTo = to; this.mark = mark; invalidate();
    }
    @Override protected void onMeasure(int w, int h) { int s = MeasureSpec.getSize(w); setMeasuredDimension(s, s); }

    private float cx(int sq, float q) { int f = sq % 8; return ((flipped ? 7 - f : f) + 0.5f) * q; }
    private float cy(int sq, float q) { int r = sq / 8; return ((flipped ? r : 7 - r) + 0.5f) * q; }

    @Override protected void onDraw(Canvas c) {
        float q = getWidth() / 8f; char[] b;
        try { b = Fen.expand(fen); } catch (Exception e) { b = new char[64]; }
        for (int sq = 0; sq < 64; sq++) {
            boolean light = (sq % 8 + sq / 8) % 2 == 1; float x = cx(sq, q) - q / 2, y = cy(sq, q) - q / 2;
            p.setColor(sq == mark ? (light ? 0xFF7FD9B4 : 0xFF2FA37A) : light ? 0xFFD3D6DC : 0xFF4B505B); c.drawRect(x, y, x + q, y + q, p);
        }
        if (coords) {
            tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextSize(q * 0.2f); tp.setTextAlign(Paint.Align.LEFT);
            for (int i = 0; i < 8; i++) {
                int fsq = flipped ? 7 - i : i, r0 = flipped ? 7 : 0; tp.setColor((fsq + r0) % 2 == 1 ? 0xFF4B505B : 0xFFD3D6DC);
                c.drawText("" + (char) ('a' + fsq), i * q + q * 0.82f - tp.measureText("a") / 2f, getWidth() - q * 0.06f, tp);
                int rk = flipped ? i : 7 - i, f0 = flipped ? 7 : 0; tp.setColor((f0 + rk) % 2 == 1 ? 0xFF4B505B : 0xFFD3D6DC);
                c.drawText("" + (rk + 1), q * 0.05f, i * q + q * 0.24f, tp);
            }
            tp.setTextAlign(Paint.Align.CENTER);
        }
        tp.setTextSize(q * 0.82f); tp.setTypeface(Typeface.DEFAULT);
        Paint.FontMetrics fm = tp.getFontMetrics(); float off = -(fm.ascent + fm.descent) / 2f;
        for (int sq = 0; sq < 64; sq++) {
            char ch = b[sq]; if (ch == 0) continue; boolean white = Character.isUpperCase(ch);
            int idx = "kqrbnp".indexOf(Character.toLowerCase(ch)); String g = G.charAt(idx) + "\uFE0E";
            float x = cx(sq, q), y = cy(sq, q) + off;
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
    }
}

package com.chesslens.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import com.chesslens.core.BoardReader;

/** Transparent full-screen layer: draws the engine's best-move arrow and the rating badge on the board. */
public class OverlayView extends View {
    public static final class State {
        public BoardReader.Board board; public boolean whiteAtBottom;
        public int bestFrom, bestTo, playedTo; public boolean playedBest; public Bitmap badge;
    }
    private volatile State state; private volatile boolean showArrow = true, showBadge = true;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), shaft = new Paint(Paint.ANTI_ALIAS_FLAG), bmp = new Paint(Paint.FILTER_BITMAP_FLAG);

    public OverlayView(Context c) {
        super(c); shaft.setStyle(Paint.Style.STROKE); shaft.setStrokeCap(Paint.Cap.BUTT);
    }

    public void setOptions(boolean arrow, boolean badge) { if (arrow != showArrow || badge != showBadge) { showArrow = arrow; showBadge = badge; postInvalidate(); } }

    public void setState(State s) { state = s; postInvalidate(); }

    static float[] center(State s, int sq) {
        int file = sq % 8, rank = sq / 8; double q = s.board.sq();
        int col = s.whiteAtBottom ? file : 7 - file, row = s.whiteAtBottom ? 7 - rank : rank;
        return new float[]{(float) (s.board.left + (col + 0.5) * q), (float) (s.board.top + (row + 0.5) * q)};
    }

    @Override protected void onDraw(Canvas c) {
        State s = state; if (s == null || s.board == null) return;
        int[] loc = new int[2]; getLocationOnScreen(loc); c.translate(-loc[0], -loc[1]);   // frame coordinates = screen coordinates
        float q = (float) s.board.sq();
        if (showArrow) drawArrow(c, s, q);
        if (showBadge && s.badge != null) {
            float[] t = center(s, s.playedTo); float bs = 0.56f * q;
            c.drawBitmap(s.badge, null, new RectF(t[0] + 0.5f * q - bs * 0.85f, t[1] - 0.5f * q - bs * 0.15f, t[0] + 0.5f * q + bs * 0.15f, t[1] - 0.5f * q + bs * 0.85f), bmp);
        }
    }

    private void drawArrow(Canvas c, State s, float q) {
        int col = s.playedBest ? Color.argb(215, 80, 170, 40) : Color.argb(215, 255, 150, 0);
        float[] a = center(s, s.bestFrom), b = center(s, s.bestTo);
        double ang = Math.atan2(b[1] - a[1], b[0] - a[0]); float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
        float ex = b[0] - 0.30f * q * ca, ey = b[1] - 0.30f * q * sa;
        shaft.setColor(col); shaft.setStrokeWidth(0.19f * q);
        c.drawLine(a[0] + 0.15f * q * ca, a[1] + 0.15f * q * sa, ex, ey, shaft);
        float hw = 0.30f * q; Path head = new Path();
        head.moveTo(b[0] - 0.05f * q * ca, b[1] - 0.05f * q * sa);
        head.lineTo(ex + hw * (float) Math.cos(ang + Math.PI / 2), ey + hw * (float) Math.sin(ang + Math.PI / 2));
        head.lineTo(ex + hw * (float) Math.cos(ang - Math.PI / 2), ey + hw * (float) Math.sin(ang - Math.PI / 2));
        head.close(); fill.setColor(col); c.drawPath(head, fill);
    }
}

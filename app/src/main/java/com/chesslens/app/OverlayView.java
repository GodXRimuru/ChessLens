package com.chesslens.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import com.chesslens.core.BoardReader;

/** Transparent full-screen layer: draws the engine's best-move arrow and the rating badge on the board. */
public class OverlayView extends View {
    public static final class State {
        public BoardReader.Board board; public boolean whiteAtBottom;
        public int bestFrom = -1, bestTo = -1, playedTo = -1; public Bitmap badge;
    }
    private volatile State state; private volatile boolean showArrow = true, showBadge = true;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), shaft = new Paint(Paint.ANTI_ALIAS_FLAG), bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private static final int BLUE = 0xE62F9BF4;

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
        if (showArrow && s.bestFrom >= 0 && s.bestTo >= 0) {
            drawSquare(c, s, s.bestFrom, q, 0x55319BF4);
            drawSquare(c, s, s.bestTo, q, 0x7743A8FF);
            drawArrow(c, s, q);
        }
        if (showBadge && s.badge != null) {
            float[] t = center(s, s.playedTo); float bs = 0.56f * q;
            c.drawBitmap(s.badge, null, new RectF(t[0] + 0.5f * q - bs * 0.85f, t[1] - 0.5f * q - bs * 0.15f, t[0] + 0.5f * q + bs * 0.15f, t[1] - 0.5f * q + bs * 0.85f), bmp);
        }
    }

    private void drawSquare(Canvas c, State s, int square, float q, int color) {
        float[] p = center(s, square);
        fill.setColor(color);
        c.drawRect(p[0] - q / 2, p[1] - q / 2, p[0] + q / 2, p[1] + q / 2, fill);
    }

    private void drawArrow(Canvas c, State s, float q) {
        float[] a = center(s, s.bestFrom), b = center(s, s.bestTo);
        double ang = Math.atan2(b[1] - a[1], b[0] - a[0]); float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
        float ex = b[0] - 0.25f * q * ca, ey = b[1] - 0.25f * q * sa;
        shaft.setColor(BLUE); shaft.setStrokeWidth(0.14f * q); shaft.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(a[0], a[1], ex, ey, shaft);
        float hw = 0.24f * q; Path head = new Path();
        head.moveTo(b[0] - 0.03f * q * ca, b[1] - 0.03f * q * sa);
        head.lineTo(ex + hw * (float) Math.cos(ang + Math.PI / 2), ey + hw * (float) Math.sin(ang + Math.PI / 2));
        head.lineTo(ex + hw * (float) Math.cos(ang - Math.PI / 2), ey + hw * (float) Math.sin(ang - Math.PI / 2));
        head.close(); fill.setColor(BLUE); c.drawPath(head, fill);
        c.drawCircle(a[0], a[1], q * 0.07f, fill);
        shaft.setStrokeCap(Paint.Cap.BUTT);
    }
}

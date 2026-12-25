package com.chesslens.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Small vector icons drawn with Canvas (no image resources needed). Drawn in a 24x24 design grid. */
final class IconView extends View {
    static final int HOME = 0, CAPTURE = 1, ANALYSIS = 2, LIBRARY = 3, SETTINGS = 4, BACK = 5, CHEVRON = 6, SEARCH = 7, CLOSE = 8, PAUSE = 9, PLAY = 10,
            FIRST = 11, LAST = 12, PREV = 13, NEXT = 14, EYEOFF = 15, EXPAND = 16, FLIP = 17, CHECK = 18, EYE = 19, COLLAPSE = 20;
    static final int STATS = 21, PROFILE = 22;
    private int type, color; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final int px;

    IconView(Context c, int type, int color, int sizeDp) { super(c); this.type = type; this.color = color; px = Ui.dp(c, sizeDp); }
    void set(int type, int color) { this.type = type; this.color = color; invalidate(); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(px, px); }

    private void l(Canvas c, float a, float b, float x, float y) { c.drawLine(a, b, x, y, p); }

    @Override protected void onDraw(Canvas c) {
        float u = px / 24f; c.save(); c.scale(u, u);
        p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        Path t = new Path();
        switch (type) {
            case HOME: t.moveTo(3, 11); t.lineTo(12, 3.5f); t.lineTo(21, 11); c.drawPath(t, p);
                t.reset(); t.moveTo(5.5f, 9.5f); t.lineTo(5.5f, 20.5f); t.lineTo(18.5f, 20.5f); t.lineTo(18.5f, 9.5f); c.drawPath(t, p); break;
            case CAPTURE:
                for (int i = 0; i < 4; i++) { c.save(); c.rotate(90 * i, 12, 12); t.reset(); t.moveTo(4, 9); t.lineTo(4, 4); t.lineTo(9, 4); c.drawPath(t, p); c.restore(); }
                c.drawCircle(12, 12, 3.5f, p); break;
            case ANALYSIS: case SEARCH: c.drawCircle(10.5f, 10.5f, 6.5f, p); l(c, 15.3f, 15.3f, 20.5f, 20.5f); break;
            case LIBRARY: c.drawRect(4, 4, 8.5f, 20, p); c.drawRect(10, 4, 14.5f, 20, p); l(c, 16.3f, 5.5f, 20.3f, 19.5f); break;
            case SETTINGS: c.drawCircle(12, 12, 3, p); c.drawCircle(12, 12, 7f, p);
                for (int i = 0; i < 8; i++) { c.save(); c.rotate(45 * i, 12, 12); l(c, 12, 5f, 12, 2.5f); c.restore(); } break;
            case BACK: l(c, 19, 12, 5, 12); t.moveTo(11, 6); t.lineTo(5, 12); t.lineTo(11, 18); c.drawPath(t, p); break;
            case CHEVRON: t.moveTo(9, 6); t.lineTo(15, 12); t.lineTo(9, 18); c.drawPath(t, p); break;
            case COLLAPSE: t.moveTo(6, 9); t.lineTo(12, 15); t.lineTo(18, 9); c.drawPath(t, p); break;
            case CLOSE: l(c, 6, 6, 18, 18); l(c, 18, 6, 6, 18); break;
            case PAUSE: p.setStyle(Paint.Style.FILL); c.drawRoundRect(6.5f, 5, 10.5f, 19, 1, 1, p); c.drawRoundRect(13.5f, 5, 17.5f, 19, 1, 1, p); break;
            case PLAY: case NEXT: p.setStyle(Paint.Style.FILL); t.moveTo(8, 5); t.lineTo(19, 12); t.lineTo(8, 19); t.close(); c.drawPath(t, p); break;
            case PREV: p.setStyle(Paint.Style.FILL); t.moveTo(16, 5); t.lineTo(5, 12); t.lineTo(16, 19); t.close(); c.drawPath(t, p); break;
            case FIRST: l(c, 5.5f, 5, 5.5f, 19); p.setStyle(Paint.Style.FILL); t.moveTo(19, 5); t.lineTo(8.5f, 12); t.lineTo(19, 19); t.close(); c.drawPath(t, p); break;
            case LAST: l(c, 18.5f, 5, 18.5f, 19); p.setStyle(Paint.Style.FILL); t.moveTo(5, 5); t.lineTo(15.5f, 12); t.lineTo(5, 19); t.close(); c.drawPath(t, p); break;
            case EYE: case EYEOFF: c.drawOval(new RectF(2.5f, 7, 21.5f, 17), p); c.drawCircle(12, 12, 2.5f, p); if (type == EYEOFF) l(c, 4, 20, 20, 4); break;
            case EXPAND: t.moveTo(4, 9); t.lineTo(4, 4); t.lineTo(9, 4); t.moveTo(15, 4); t.lineTo(20, 4); t.lineTo(20, 9);
                t.moveTo(20, 15); t.lineTo(20, 20); t.lineTo(15, 20); t.moveTo(9, 20); t.lineTo(4, 20); t.lineTo(4, 15); c.drawPath(t, p); break;
            case FLIP: l(c, 4, 9, 19, 9); t.moveTo(15, 5); t.lineTo(19, 9); t.lineTo(15, 13); c.drawPath(t, p);
                t.reset(); l(c, 20, 15, 5, 15); t.moveTo(9, 11); t.lineTo(5, 15); t.lineTo(9, 19); c.drawPath(t, p); break;
            case CHECK: t.moveTo(5, 12.5f); t.lineTo(10, 17.5f); t.lineTo(19, 7); c.drawPath(t, p); break;
            case STATS: p.setStyle(Paint.Style.FILL); c.drawRoundRect(4, 13, 7.5f, 20, 1, 1, p); c.drawRoundRect(10.25f, 8, 13.75f, 20, 1, 1, p); c.drawRoundRect(16.5f, 4, 20, 20, 1, 1, p); break;
            case PROFILE:
                c.drawCircle(12, 8, 3.5f, p); t.moveTo(4, 20); t.cubicTo(4.5f, 15.5f, 7.5f, 13.5f, 12, 13.5f);
                t.cubicTo(16.5f, 13.5f, 19.5f, 15.5f, 20, 20); c.drawPath(t, p); break;
        }
        c.restore();
    }
}

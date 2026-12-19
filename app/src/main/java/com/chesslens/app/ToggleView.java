package com.chesslens.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Pill toggle matching the design system (green track when on). */
final class ToggleView extends View {
    interface Listener { void onChange(boolean on); }
    private boolean on; private float pos; private Listener listener; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final int w, h;

    ToggleView(Context c, boolean on, Listener l) {
        super(c); this.on = on; pos = on ? 1 : 0; listener = l; w = Ui.dp(c, 46); h = Ui.dp(c, 26);
        setOnClickListener(v -> setChecked(!this.on, true)); setClickable(true);
    }
    boolean isChecked() { return on; }
    void setChecked(boolean v, boolean notify) {
        if (v == on) return; on = v;
        ValueAnimator a = ValueAnimator.ofFloat(pos, v ? 1 : 0); a.setDuration(140); a.addUpdateListener(x -> { pos = (float) x.getAnimatedValue(); invalidate(); }); a.start();
        if (notify && listener != null) listener.onChange(v);
    }
    @Override protected void onMeasure(int a, int b) { setMeasuredDimension(w, h); }
    @Override protected void onDraw(Canvas c) {
        p.setColor(blend(0xFF3A3E47, Ui.ACCENT, pos)); c.drawRoundRect(0, 0, w, h, h / 2f, h / 2f, p);
        float r = h / 2f - Ui.dp(getContext(), 3), cx = h / 2f + (w - h) * pos;
        p.setColor(on ? 0xFF0B0D10 : 0xFFD7D9DE); c.drawCircle(cx, h / 2f, r, p);
    }
    private static int blend(int a, int b, float t) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t), (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t), (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
}

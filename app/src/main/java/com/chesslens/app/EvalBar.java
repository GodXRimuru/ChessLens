package com.chesslens.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import com.chesslens.core.Rater;

/** Vertical evaluation bar: the white share grows from the bottom (or top when the board is flipped). */
final class EvalBar extends View {
    private int cp; private boolean flipped; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    EvalBar(Context c) { super(c); }
    void set(int cpWhite, boolean flipped) { cp = cpWhite; this.flipped = flipped; invalidate(); }
    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), share = (float) (Rater.wp(Math.max(-1500, Math.min(1500, cp))) / 100.0);
        p.setColor(0xFF2A2D35); c.drawRoundRect(0, 0, w, h, w / 2, w / 2, p);
        c.save(); Path clip = new Path(); clip.addRoundRect(0, 0, w, h, w / 2, w / 2, Path.Direction.CW); c.clipPath(clip);
        p.setColor(0xFFF2F3F5); if (flipped) c.drawRect(0, 0, w, h * share, p); else c.drawRect(0, h * (1 - share), w, h, p);
        p.setColor(Ui.ACCENT); float y = flipped ? h * share : h * (1 - share); c.drawRect(0, y - 1, w, y + 1, p);
        c.restore();
    }
}

package com.chesslens.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Compact, tappable White-perspective evaluation chart. */
final class EvalGraphView extends View {
    interface Listener { void onMove(int index); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] scores = new int[0];
    private int[] swings = new int[0];   // dot colour for notable moves, 0 = none
    private int minWidth;

    /** Lets a long game grow wider than the screen (inside a HorizontalScrollView). */
    void setMinWidth(int px) { minWidth = px; }
    float xOf(int index) { float m = Ui.dp(getContext(), 12); return scores.length < 2 ? m : m + (getWidth() - 2 * m) * index / (scores.length - 1f); }
    private int selected = -1;
    private Listener listener;
    private boolean available;

    EvalGraphView(Context context) {
        super(context);
        setMinimumHeight(Ui.dp(context, 100));
        setClickable(true);
    }

    void setListener(Listener listener) { this.listener = listener; }

    void setGame(Game game, int selectedMove, boolean available) {
        int size = game == null ? 0 : game.moves.size();
        int[] next = new int[size];
        int[] marks = new int[size];
        if (game != null) for (int i = 0; i < size; i++) {
            next[i] = game.moves.get(i).evalCp; String l = game.moves.get(i).label;
            if (l.equals("Brilliant") || l.equals("Great") || l.equals("Mistake") || l.equals("Blunder")) marks[i] = BadgeArt.color(l);
        }
        if (!java.util.Arrays.equals(swings, marks)) { swings = marks; invalidate(); }
        if (scores.length != next.length || !java.util.Arrays.equals(scores, next) || selected != selectedMove || this.available != available) {
            scores = next; selected = selectedMove; this.available = available; invalidate();
        }
    }

    @Override protected void onMeasure(int width, int height) {
        int w = Math.max(minWidth, MeasureSpec.getSize(width));
        int h = MeasureSpec.getMode(height) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(height) : Ui.dp(getContext(), 112);
        setMeasuredDimension(w, h);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            if (listener != null && scores.length > 0) {
                float margin = Ui.dp(getContext(), 12);
                float span = Math.max(1, getWidth() - margin * 2);
                int idx = Math.round((event.getX() - margin) / span * Math.max(0, scores.length - 1));
                listener.onMove(Math.max(0, Math.min(scores.length - 1, idx)));
            }
            performClick(); return true;
        }
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float margin = Ui.dp(getContext(), 12), mid = getHeight() / 2f, half = Math.max(1, mid - Ui.dp(getContext(), 12));
        paint.setStrokeWidth(Ui.dp(getContext(), 1));
        paint.setColor(0xFF41454F); canvas.drawLine(margin, mid, getWidth() - margin, mid, paint);
        paint.setColor(0xFF292D35); canvas.drawLine(margin, mid - half, getWidth() - margin, mid - half, paint);
        canvas.drawLine(margin, mid + half, getWidth() - margin, mid + half, paint);
        if (!available || scores.length == 0) {
            paint.setColor(Ui.TEXT2); paint.setTextSize(Ui.dp(getContext(), 12)); paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Evaluation graph appears after engine analysis", getWidth() / 2f, mid + Ui.dp(getContext(), 4), paint);
            return;
        }
        if (scores.length == 1) {
            drawPoint(canvas, margin, scoreY(scores[0], mid, half), 0);
            return;
        }
        float span = Math.max(1, getWidth() - margin * 2);
        for (int i = 0; i < scores.length; i++) {
            float x = margin + span * i / (scores.length - 1f), y = scoreY(scores[i], mid, half);
            paint.setColor(scores[i] >= 0 ? Ui.ACCENT : Ui.GOLD);
            canvas.drawLine(x, mid, x, y, paint);
            if (i > 0) {
                float previousX = margin + span * (i - 1) / (scores.length - 1f);
                float previousY = scoreY(scores[i - 1], mid, half);
                paint.setStrokeWidth(Ui.dp(getContext(), 2));
                canvas.drawLine(previousX, previousY, x, y, paint);
                paint.setStrokeWidth(Ui.dp(getContext(), 1));
            }
            if (swings.length > i && swings[i] != 0) { paint.setColor(swings[i]); canvas.drawCircle(x, y, Ui.dp(getContext(), 3.5f), paint); }
            if (i == selected) { paint.setColor(0x66FFFFFF); canvas.drawRect(x - 1, 0, x + 1, getHeight(), paint); drawPoint(canvas, x, y, 5); }
        }
    }

    private float scoreY(int cp, float mid, float half) {
        double normalized = Math.max(-800, Math.min(800, cp)) / 800.0;
        return (float) (mid - normalized * half);
    }

    private void drawPoint(Canvas canvas, float x, float y, float radius) {
        paint.setColor(Ui.ACCENT); canvas.drawCircle(x, y, Ui.dp(getContext(), radius), paint);
    }
}

package com.chesslens.app;

import android.graphics.*;

/** Draws the move-rating badges (Chess.com colour scheme). */
final class BadgeArt {
    private BadgeArt() {}

    static int color(String label) {
        switch (label) {
            case "Brilliant": return Color.rgb(2, 179, 173);
            case "Great": return Color.rgb(52, 145, 204);
            case "Best": return Color.rgb(124, 203, 14);
            case "Excellent": return Color.rgb(113, 192, 3);
            case "Good": return Color.rgb(142, 195, 79);
            case "Book": return Color.rgb(178, 134, 82);
            case "Tricky": return Color.rgb(121, 97, 247);
            case "Inaccuracy": return Color.rgb(246, 205, 1);
            case "Mistake": return Color.rgb(241, 140, 0);
            case "Miss": return Color.rgb(252, 88, 53);
            default: return Color.rgb(228, 32, 36);   // Blunder
        }
    }

    private static String text(String l) {
        switch (l) { case "Brilliant": return "!!"; case "Great": return "!"; case "Tricky": return "!?";
            case "Inaccuracy": return "?!"; case "Mistake": return "?"; case "Blunder": return "??"; default: return null; }
    }

    static Bitmap make(String label, int size) {
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int col = color(label); float u = size / 100f, r = size / 2f - size * 0.04f;
        p.setColor(Color.rgb((int) (Color.red(col) * 0.72), (int) (Color.green(col) * 0.72), (int) (Color.blue(col) * 0.72)));
        c.drawCircle(size / 2f, size / 2f + size * 0.02f, r, p);
        p.setColor(col); c.drawCircle(size / 2f, size / 2f, r, p);
        p.setColor(Color.WHITE);
        String t = text(label);
        if (t != null) {
            p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(size * (t.length() == 1 ? 0.62f : 0.50f));
            Paint.FontMetrics fm = p.getFontMetrics();
            c.drawText(t, size / 2f, size * 0.50f - (fm.ascent + fm.descent) / 2f, p);
        } else if (label.equals("Best")) {
            Path path = new Path();
            for (int i = 0; i < 10; i++) {
                double rad = i % 2 == 0 ? 33 : 14, a = i * Math.PI / 5;
                float x = (float) (50 + rad * Math.sin(a)) * u, y = (float) (52 - rad * Math.cos(a)) * u;
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            path.close(); c.drawPath(path, p);
        } else if (label.equals("Excellent")) {
            c.drawRoundRect(20 * u, 46 * u, 33 * u, 76 * u, 2 * u, 2 * u, p);
            int[][] hand = {{37,50},{47,45},{54,25},{61,22},{66,28},{63,43},{79,43},{83,48},{81,54},{84,59},{81,65},{82,70},{78,76},{73,78},{37,78}};
            Path path = new Path();
            for (int i = 0; i < hand.length; i++) { if (i == 0) path.moveTo(hand[i][0] * u, hand[i][1] * u); else path.lineTo(hand[i][0] * u, hand[i][1] * u); }
            path.close(); c.drawPath(path, p);
        } else if (label.equals("Good")) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(11 * u); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            Path path = new Path(); path.moveTo(27 * u, 53 * u); path.lineTo(43 * u, 68 * u); path.lineTo(73 * u, 34 * u); c.drawPath(path, p);
        } else if (label.equals("Book")) {
            Path l = new Path(); l.moveTo(22 * u, 33 * u); l.lineTo(48 * u, 38 * u); l.lineTo(48 * u, 72 * u); l.lineTo(22 * u, 67 * u); l.close();
            Path rr = new Path(); rr.moveTo(52 * u, 38 * u); rr.lineTo(78 * u, 33 * u); rr.lineTo(78 * u, 67 * u); rr.lineTo(52 * u, 72 * u); rr.close();
            c.drawPath(l, p); c.drawPath(rr, p);
        } else if (label.equals("Miss")) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(12 * u); p.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(31 * u, 31 * u, 69 * u, 69 * u, p); c.drawLine(69 * u, 31 * u, 31 * u, 69 * u, p);
        }
        return bm;
    }
}

package com.chesslens.app;

import android.content.Context;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import android.media.AudioManager;
import android.media.ToneGenerator;

/** Design-system helpers: colours, cards, buttons, chips and settings rows shared by every screen. */
final class Ui {
    private Ui() {}
    static final int BG = 0xFF101114, BG2 = 0xFF15171B, CARD = 0xFF1C1F25, ACCENT = 0xFF00D99A, ACCENT_DARK = 0xFF00A877, GOLD = 0xFFD9B45B,
            TEXT = 0xFFFFFFFF, TEXT2 = 0xFF92959E, BORDER = 0xFF292D35, RED = 0xFFE42024;
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL), BOLD = Typeface.create("sans-serif", Typeface.BOLD),
            CONDENSED = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    private static ToneGenerator tone;

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable rounded(Context c, int fill, float radiusDp, int stroke) {
        GradientDrawable d = new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) d.setStroke(Math.max(1, dp(c, 1)), stroke); return d;
    }

    static TextView text(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setTypeface(bold ? BOLD : Typeface.DEFAULT); t.setIncludeFontPadding(false); return t;
    }
    static TextView label(Context c, String s) {
        TextView t = text(c, s.toUpperCase(), 11.5f, TEXT2, true); t.setLetterSpacing(0.08f); t.setPadding(dp(c, 4), dp(c, 18), 0, dp(c, 8)); return t;
    }

    static LinearLayout vbox(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    static LinearLayout hbox(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    static LinearLayout.LayoutParams weight(float w) { return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w); }
    static LinearLayout.LayoutParams margins(LinearLayout.LayoutParams p, Context c, int l, int t, int r, int b) { p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b)); return p; }
    static View space(Context c, int w, int h) { View v = new View(c); v.setLayoutParams(lp(dp(c, w), dp(c, h))); return v; }

    static LinearLayout card(Context c) {
        LinearLayout l = vbox(c); l.setBackground(rounded(c, CARD, 14, BORDER)); int p = dp(c, 14); l.setPadding(p, p, p, p); return l;
    }
    /** Card that groups settings rows (no padding, rows divide themselves). */
    static LinearLayout group(Context c) { LinearLayout l = vbox(c); l.setBackground(rounded(c, CARD, 14, BORDER)); return l; }
    static View divider(Context c) { View v = new View(c); v.setBackgroundColor(BORDER); v.setLayoutParams(margins(lp(ViewGroup.LayoutParams.MATCH_PARENT, 1), c, 14, 0, 0, 0)); return v; }

    static TextView button(Context c, String label, boolean primary, View.OnClickListener l) {
        TextView t = text(c, label.toUpperCase(), 13.5f, primary ? 0xFF06241B : TEXT, true); t.setGravity(Gravity.CENTER); t.setLetterSpacing(0.06f);
        t.setPadding(dp(c, 18), dp(c, 13), dp(c, 18), dp(c, 13));
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, rounded(c, primary ? ACCENT_DARK : 0xFF262A31, 10, primary ? 0 : ACCENT));
        s.addState(new int[]{}, rounded(c, primary ? ACCENT : 0x00000000, 10, primary ? 0 : 0xFF3B404A));
        t.setBackground(s); t.setOnClickListener(l); return t;
    }

    static TextView chip(Context c, String s, int fill, int fg) {
        TextView t = text(c, s, 11.5f, fg, true); t.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5)); t.setBackground(rounded(c, fill, 20, 0)); t.setGravity(Gravity.CENTER); return t;
    }
    static TextView moveChip(Context c, String label) {
        int col = BadgeArt.color(label); boolean light = label.equals("Inaccuracy") || label.equals("Best") || label.equals("Excellent") || label.equals("Good");
        return chip(c, label.toUpperCase(), col, light ? 0xFF14170A : Color.WHITE);
    }
    static TextView filterChip(Context c, String s, boolean sel, View.OnClickListener l) {
        TextView t = text(c, s, 13, sel ? 0xFF06241B : TEXT, true); t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        t.setBackground(rounded(c, sel ? ACCENT : 0x00000000, 20, sel ? 0 : 0xFF3B404A)); t.setOnClickListener(l); return t;
    }

    static ScrollView page(Context c, View content) {
        ScrollView sv = new ScrollView(c); sv.setFillViewport(false); sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        int p = dp(c, 16); content.setPadding(p, dp(c, 4), p, dp(c, 24)); sv.addView(content, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)); return sv;
    }

    /** Top bar: optional back arrow, title, optional right-hand view. */
    static LinearLayout topBar(Context c, String title, Runnable back, View right) {
        LinearLayout bar = hbox(c); bar.setPadding(dp(c, 8), dp(c, 10), dp(c, 16), dp(c, 10));
        if (back != null) {
            FrameLayout f = new FrameLayout(c); f.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
            f.addView(new IconView(c, IconView.BACK, TEXT, 22)); f.setOnClickListener(v -> back.run()); bar.addView(f);
        } else bar.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 10));
        TextView t = text(c, title, 20, TEXT, true); t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END);
        bar.addView(t, weight(1)); if (right != null) bar.addView(right); return bar;
    }

    // ---- settings rows (each row carries its own padding; put them inside group()) ----
    private static LinearLayout row(Context c, String title, String sub) {
        LinearLayout r = hbox(c); r.setPadding(dp(c, 14), dp(c, 13), dp(c, 14), dp(c, 13)); LinearLayout tv = vbox(c);
        tv.addView(text(c, title, 15, TEXT, false));
        if (sub != null) { TextView s = text(c, sub, 12, TEXT2, false); s.setPadding(0, dp(c, 3), 0, 0); tv.addView(s); }
        r.addView(tv, weight(1)); return r;
    }
    static View toggleRow(Context c, String title, String sub, boolean on, ToggleView.Listener l) {
        LinearLayout r = row(c, title, sub); ToggleView t = new ToggleView(c, on, l); r.addView(t); return r;
    }
    static View navRow(Context c, String title, String value, View.OnClickListener l) {
        LinearLayout r = row(c, title, null);
        if (value != null) { TextView v = text(c, value, 14, TEXT2, false); v.setPadding(0, 0, dp(c, 6), 0); r.addView(v); }
        r.addView(new IconView(c, IconView.CHEVRON, TEXT2, 18)); r.setOnClickListener(l); return r;
    }
    interface IntListener { void on(int v); }
    /** Slider row: shows "value suffix" on the right; saves via listener when the finger lifts. */
    static View sliderRow(Context c, String title, String sub, int min, int max, int step, int value, String suffix, IntListener l) {
        LinearLayout r = vbox(c); r.setPadding(dp(c, 14), dp(c, 13), dp(c, 14), dp(c, 6));
        LinearLayout top = hbox(c); top.addView(text(c, title, 15, TEXT, false), weight(1));
        TextView v = text(c, value + suffix, 14, ACCENT, true); top.addView(v); r.addView(top);
        if (sub != null) { TextView s = text(c, sub, 12, TEXT2, false); s.setPadding(0, dp(c, 3), 0, 0); r.addView(s); }
        SeekBar sb = new SeekBar(c); sb.setMax((max - min) / step); sb.setProgress((value - min) / step);
        sb.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT)); sb.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        sb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF3A3E47)); sb.setPadding(dp(c, 6), dp(c, 10), dp(c, 6), dp(c, 6));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { v.setText((min + p * step) + suffix); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) { l.on(min + s.getProgress() * step); }
        });
        r.addView(sb, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)); return r;
    }
    /** Segmented control row; options[i] -> value i. */
    static View segRow(Context c, String title, String[] opts, int sel, IntListener l) {
        LinearLayout r = vbox(c); r.setPadding(dp(c, 14), dp(c, 13), dp(c, 14), dp(c, 14)); r.addView(text(c, title, 15, TEXT, false));
        LinearLayout seg = hbox(c); seg.setBackground(rounded(c, BG2, 10, BORDER)); seg.setPadding(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
        TextView[] tv = new TextView[opts.length];
        for (int i = 0; i < opts.length; i++) {
            final int idx = i; tv[i] = text(c, opts[i], 13, i == sel ? 0xFF06241B : TEXT, true); tv[i].setGravity(Gravity.CENTER); tv[i].setPadding(0, dp(c, 9), 0, dp(c, 9));
            tv[i].setBackground(rounded(c, i == sel ? ACCENT : 0, 8, 0));
            tv[i].setOnClickListener(v -> { for (int j = 0; j < tv.length; j++) { tv[j].setBackground(rounded(c, j == idx ? ACCENT : 0, 8, 0)); tv[j].setTextColor(j == idx ? 0xFF06241B : TEXT); } l.on(idx); });
            seg.addView(tv[i], weight(1));
        }
        LinearLayout.LayoutParams lp = lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.topMargin = dp(c, 10); r.addView(seg, lp); return r;
    }
    static View infoRow(Context c, String title, String value, int valueColor) {
        LinearLayout r = row(c, title, null); TextView v = text(c, value, 14, valueColor, true); r.addView(v); return r;
    }
    static void addRows(LinearLayout group, View... rows) {
        for (int i = 0; i < rows.length; i++) { if (i > 0) group.addView(divider(group.getContext())); group.addView(rows[i]); }
    }

    static void feedback(Context context) {
        if (Prefs.haptics(context) && context instanceof Activity)
            ((Activity) context).getWindow().getDecorView().performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
        if (Prefs.sound(context)) {
            synchronized (Ui.class) {
                if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35);
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 45);
            }
        }
    }
}

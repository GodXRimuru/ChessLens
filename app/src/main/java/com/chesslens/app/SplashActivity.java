package com.chesslens.app;

import com.chesslens.R;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;

import java.io.File;

public class SplashActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private ValueAnimator anim; private boolean left;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(Ui.BG);
        // emerald glow behind the logo
        GradientDrawable glow = new GradientDrawable(); glow.setGradientType(GradientDrawable.RADIAL_GRADIENT); glow.setGradientRadius(Ui.dp(this, 230));
        glow.setColors(new int[]{0x6600D99A, 0x2200D99A, 0x00101114}); glow.setGradientCenter(0.5f, 0.42f);
        View g = new View(this); g.setBackground(glow); root.addView(g, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = Ui.vbox(this); col.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout mark = new FrameLayout(this); mark.setBackground(Ui.rounded(this, 0x331C302A, 36, 0x6600D99A));
        ImageView logo = new ImageView(this); logo.setImageResource(R.drawable.logo_mark); int inset = Ui.dp(this, 22); logo.setPadding(inset, inset, inset, inset);
        mark.addView(logo, new FrameLayout.LayoutParams(-1, -1));
        col.addView(mark, new LinearLayout.LayoutParams(Ui.dp(this, 156), Ui.dp(this, 156)));
        TextView name = Ui.text(this, "CHESSLENS", 30, Ui.TEXT, true); name.setLetterSpacing(0.14f); name.setPadding(0, Ui.dp(this, 24), 0, 0);
        TextView tag = Ui.text(this, "PLAY  \u00B7  REVIEW  \u00B7  IMPROVE", 11.5f, Ui.GOLD, true); tag.setLetterSpacing(0.12f); tag.setPadding(0, Ui.dp(this, 10), 0, 0);
        col.addView(name); col.addView(tag);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER); cp.bottomMargin = Ui.dp(this, 70); root.addView(col, cp);

        LinearLayout foot = Ui.vbox(this); foot.setPadding(Ui.dp(this, 32), 0, Ui.dp(this, 32), Ui.dp(this, 44));
        LinearLayout lab = Ui.hbox(this); TextView l1 = Ui.text(this, "LOADING ENGINE...", 11, Ui.TEXT2, true); l1.setLetterSpacing(0.08f);
        TextView pct = Ui.text(this, "0%", 11, Ui.ACCENT, true); lab.addView(l1, Ui.weight(1)); lab.addView(pct); foot.addView(lab);
        FrameLayout track = new FrameLayout(this); track.setBackground(Ui.rounded(this, 0xFF23262D, 3, 0));
        View fill = new View(this); GradientDrawable fd = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF0B7B5B, Ui.ACCENT}); fd.setCornerRadius(Ui.dp(this, 3)); fill.setBackground(fd);
        track.addView(fill, new FrameLayout.LayoutParams(0, -1)); LinearLayout.LayoutParams tp = Ui.lp(-1, Ui.dp(this, 5)); tp.topMargin = Ui.dp(this, 10); foot.addView(track, tp);
        TextView pw = Ui.text(this, "POWERED BY STOCKFISH", 10, 0xFF5E626B, false); pw.setLetterSpacing(0.1f); pw.setGravity(Gravity.CENTER); pw.setPadding(0, Ui.dp(this, 18), 0, 0); foot.addView(pw, Ui.lp(-1, -2));
        root.addView(foot, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(root);

        // warm up for real: check the engine binary and load the stored games
        boolean engine = new File(getApplicationInfo().nativeLibraryDir, "libstockfish.so").exists();
        GameStore.list(this, h, list -> {});
        anim = ValueAnimator.ofFloat(0f, 1f); anim.setDuration(1500); anim.setInterpolator(new DecelerateInterpolator(1.4f));
        anim.addUpdateListener(v -> { float f = (float) v.getAnimatedValue(); fill.getLayoutParams().width = Math.round(track.getWidth() * f); fill.requestLayout(); pct.setText(Math.round(f * 100) + "%");
            if (f > 0.55f) l1.setText(engine ? "ENGINE READY" : "ENGINE MISSING (ARM64 ONLY)"); });
        anim.start();
        h.postDelayed(() -> { if (left) return; startActivity(new Intent(this, MainActivity.class)); overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); finish(); }, 1750);
    }

    @Override protected void onDestroy() { left = true; h.removeCallbacksAndMessages(null); if (anim != null) anim.cancel(); super.onDestroy(); }
}

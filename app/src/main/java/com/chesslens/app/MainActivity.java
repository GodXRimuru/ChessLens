package com.chesslens.app;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Hosts the primary ChessLens sections and pushed sub-screens; owns the capture start/stop flow. */
public class MainActivity extends Activity {
    private static final int REQ_CAPTURE = 100, REQ_NOTIF = 101, REQ_IMPORT_PGN = 102, REQ_EXPORT_PGN = 103;
    static final int HOME = 0, ANALYSIS = 1, PLAY = 2, TRAINING = 3, OPENINGS = 4, HISTORY = 5, STATISTICS = 6, PROFILE = 7, SETTINGS = 8;
    /** Compatibility names used by existing screens; Capture is a pushed sub-screen. */
    static final int CAPTURE = HOME, LIBRARY = HISTORY;
    private static final int[] NAV_TABS = {HOME, ANALYSIS, PLAY, TRAINING, STATISTICS, PROFILE, SETTINGS};
    private static final String[] NAMES = {"Home", "Analysis", "Play", "Train", "Stats", "Profile", "Settings"};
    private static final int[] ICONS = {IconView.HOME, IconView.ANALYSIS, IconView.PLAY, IconView.CHECK, IconView.STATS, IconView.PROFILE, IconView.SETTINGS};

    private final Handler tick = new Handler(Looper.getMainLooper());
    private final ExecutorService pgnIo = Executors.newSingleThreadExecutor();
    private Game exportGame;
    private FrameLayout content; private LinearLayout nav; private final Screen[] tabs = new Screen[9];
    private final List<Screen> stack = new ArrayList<>(); private int tab = -1;
    private final IconView[] navIcons = new IconView[NAV_TABS.length]; private final TextView[] navText = new TextView[NAV_TABS.length]; private final View[] navBar = new View[NAV_TABS.length];
    private final Runnable poll = new Runnable() { @Override public void run() { Screen s = top(); if (s != null) s.refresh(); tick.postDelayed(this, 500); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout root = Ui.vbox(this); root.setBackgroundColor(Ui.BG);
        content = new FrameLayout(this); root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        nav = Ui.hbox(this); nav.setBackgroundColor(Ui.BG2);
        android.widget.HorizontalScrollView navScroll = new android.widget.HorizontalScrollView(this);
        navScroll.setHorizontalScrollBarEnabled(false); navScroll.setFillViewport(true);
        navScroll.addView(nav, new android.widget.FrameLayout.LayoutParams(-1, Ui.dp(this, 62)));
        root.addView(navScroll, new LinearLayout.LayoutParams(-1, Ui.dp(this, 62)));
        for (int i = 0; i < NAV_TABS.length; i++) {
            final int idx = i; FrameLayout cell = new FrameLayout(this); LinearLayout c = Ui.vbox(this); c.setGravity(Gravity.CENTER);
            navIcons[i] = new IconView(this, ICONS[i], Ui.TEXT2, 22); navText[i] = Ui.text(this, NAMES[i], 10.5f, Ui.TEXT2, false); navText[i].setPadding(0, Ui.dp(this, 4), 0, 0);
            c.addView(navIcons[i]); c.addView(navText[i]); cell.addView(c, new FrameLayout.LayoutParams(-1, -1));
            navBar[i] = new View(this); navBar[i].setBackgroundColor(Ui.ACCENT); navBar[i].setVisibility(View.INVISIBLE); cell.addView(navBar[i], new FrameLayout.LayoutParams(-1, Ui.dp(this, 2), Gravity.TOP));
            cell.setOnClickListener(v -> { stack.clear(); selectTab(NAV_TABS[idx]); }); nav.addView(cell, new LinearLayout.LayoutParams(0, -1, 1));
        }
        setContentView(root);
        selectTab(b == null ? getIntent().getIntExtra("tab", HOME) : HOME);
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); if (i.hasExtra("tab")) { stack.clear(); selectTab(i.getIntExtra("tab", HOME)); } }
    @Override protected void onResume() { super.onResume(); tick.post(poll); Screen s = top(); if (s != null) { s.onShow(); s.refresh(); } }
    @Override protected void onPause() { tick.removeCallbacks(poll); super.onPause(); }
    @Override protected void onDestroy() { tick.removeCallbacksAndMessages(null); ReviewRunner.cancel(); pgnIo.shutdown(); Screen s = top(); if (s != null) s.onHide(); super.onDestroy(); }

    private Screen top() { return stack.isEmpty() ? (tab >= 0 ? tabs[tab] : null) : stack.get(stack.size() - 1); }

    private Screen make(int t) {
        switch (t) { case HOME: return new HomeScreen(this); case ANALYSIS: return new AnalysisScreen(this);
            case PLAY: return new PlayScreen(this); case TRAINING: return new TrainingScreen(this);
            case OPENINGS: return new OpeningsScreen(this); case HISTORY: return new LibraryScreen(this);
            case STATISTICS: return new StatisticsScreen(this); case PROFILE: return new ProfileScreen(this);
            default: return new SettingsScreen(this); }
    }

    void selectTab(int t) {
        Screen old = top(); if (old != null && old != tabs[t]) old.onHide();
        tab = t; if (tabs[t] == null) tabs[t] = make(t);
        for (int i = 0; i < NAV_TABS.length; i++) { boolean on = NAV_TABS[i] == t; navIcons[i].set(ICONS[i], on ? Ui.ACCENT : Ui.TEXT2); navText[i].setTextColor(on ? Ui.ACCENT : Ui.TEXT2); navBar[i].setVisibility(on ? View.VISIBLE : View.INVISIBLE); }
        show(tabs[t], true);
    }
    void push(Screen s) { Screen old = top(); if (old != null) old.onHide(); stack.add(s); show(s, false); }
    void pop() { if (!stack.isEmpty()) { top().onHide(); stack.remove(stack.size() - 1); } show(top(), stack.isEmpty()); }
    private void show(Screen s, boolean showNav) {
        if (s instanceof PlayScreen) ReviewRunner.cancel();   // Play starts its own engine
        content.removeAllViews(); content.addView(s.view(), new FrameLayout.LayoutParams(-1, -1)); nav.setVisibility(showNav ? View.VISIBLE : View.GONE); s.onShow(); s.refresh();
    }
    void openGame(Game g) { ((AnalysisScreen) screen(ANALYSIS)).showGame(g); stack.clear(); selectTab(ANALYSIS); }
    Screen screen(int t) { if (tabs[t] == null) tabs[t] = make(t); return tabs[t]; }

    void choosePgnImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/x-chess-pgn", "application/vnd.chess-pgn", "text/plain"})
                .addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_IMPORT_PGN);
    }

    void choosePgnExport(Game game) {
        exportGame = game;
        String title = game.headers.get("Event");
        if (title == null || title.trim().isEmpty()) title = game.title();
        String filename = title.replaceAll("[^A-Za-z0-9._-]+", "_");
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/x-chess-pgn")
                .putExtra(Intent.EXTRA_TITLE, filename + ".pgn").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_EXPORT_PGN);
    }

    @Override public void onBackPressed() {
        if (!stack.isEmpty()) pop(); else if (tab != HOME) selectTab(HOME); else super.onBackPressed();
    }

    // ---------- analysis start / stop (same permission flow as before) ----------
    boolean hasOverlayPermission() { return Settings.canDrawOverlays(this); }
    boolean hasNotifPermission() { return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED; }
    void openOverlaySettings() { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); }
    void requestNotif() { if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF + 1000); }
    void openNotifSettings() { startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())); }

    void startAnalysis() {
        if (Live.running) return;
        ReviewRunner.cancel();   // never run two engines at once
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow 'Display over other apps', then come back and tap Start", Toast.LENGTH_LONG).show(); openOverlaySettings(); return;
        }
        if (!hasNotifPermission()) { requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF); return; }
        capture();
    }
    void stopAnalysis() { stopService(new Intent(this, ScanService.class)); Live.running = false; Live.status = "Idle"; }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) { if (code == REQ_NOTIF) capture(); }

    private void capture() {
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        startActivityForResult(m.createScreenCaptureIntent(), REQ_CAPTURE);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_IMPORT_PGN && res == RESULT_OK && data != null && data.getData() != null) {
            Screen library = screen(LIBRARY);
            if (library instanceof LibraryScreen) ((LibraryScreen) library).importPgn(data.getData());
            return;
        }
        if (req == REQ_EXPORT_PGN && res == RESULT_OK && data != null && data.getData() != null && exportGame != null) {
            Uri uri = data.getData(); Game game = exportGame; exportGame = null;
            pgnIo.execute(() -> {
                try (OutputStream out = getContentResolver().openOutputStream(uri);
                     Writer writer = out == null ? null : new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
                    if (writer == null) throw new java.io.IOException("Could not open the selected destination.");
                    writer.write(game.toPgn()); writer.flush();
                    tick.post(() -> Toast.makeText(this, "PGN exported", Toast.LENGTH_SHORT).show());
                } catch (Exception e) {
                    tick.post(() -> Toast.makeText(this, "PGN export failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
            return;
        }
        if (req == REQ_EXPORT_PGN && res != RESULT_OK) exportGame = null;
        if (req == REQ_CAPTURE && res == RESULT_OK) {
            Intent i = new Intent(this, ScanService.class); i.putExtra("code", res); i.putExtra("data", data);
            startForegroundService(i); Live.running = true; Live.status = "Starting...";
            Toast.makeText(this, "Started - open your chess game", Toast.LENGTH_LONG).show();
            moveTaskToBack(true);
        }
    }
}

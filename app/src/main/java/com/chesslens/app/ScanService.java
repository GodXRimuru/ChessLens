package com.chesslens.app;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import com.chesslens.core.*;

import java.io.File;
import java.nio.ByteBuffer;

/** Foreground service: captures the screen, reads the board, rates moves with Stockfish and drives the overlay. */
public class ScanService extends Service {
    private static final String TAG = "ChessLens", CH = "chesslens";
    private MediaProjection projection; private VirtualDisplay vd; private ImageReader reader;
    private OverlayView overlay; private WindowManager wm;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean running; private Thread worker;
    private int W, H;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        if (running || i == null) return START_NOT_STICKY;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CH, "ChessLens", NotificationManager.IMPORTANCE_LOW));
        Notification n = note("Scanning for a chess board...");
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION); else startForeground(1, n);

        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        projection = mpm.getMediaProjection(i.getIntExtra("code", 0), (Intent) i.getParcelableExtra("data"));
        projection.registerCallback(new MediaProjection.Callback() { @Override public void onStop() { stopSelf(); } }, main);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        DisplayMetrics dm = new DisplayMetrics(); wm.getDefaultDisplay().getRealMetrics(dm);
        W = dm.widthPixels; H = dm.heightPixels;
        reader = ImageReader.newInstance(W, H, PixelFormat.RGBA_8888, 2);
        vd = projection.createVirtualDisplay("chesslens", W, H, dm.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, null);

        overlay = new OverlayView(this);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        wm.addView(overlay, lp);

        running = true; worker = new Thread(this::loop, "chesslens-worker"); worker.start();
        return START_NOT_STICKY;
    }

    private Notification note(String text) {
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CH).setContentTitle("ChessLens").setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_view).setContentIntent(pi).setOngoing(true).build();
    }
    private void status(String t) { ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, note(t)); }

    private int[] frame;
    private int[] grab() {
        Image img = reader.acquireLatestImage(); if (img == null) return null;
        try {
            Image.Plane pl = img.getPlanes()[0]; ByteBuffer b = pl.getBuffer(); int rs = pl.getRowStride(), ps = pl.getPixelStride();
            if (frame == null) frame = new int[W * H];
            for (int y = 0; y < H; y++) { int row = y * rs, o = y * W;
                for (int x = 0; x < W; x++) { int p = row + x * ps; frame[o + x] = ((b.get(p) & 255) << 16) | ((b.get(p + 1) & 255) << 8) | (b.get(p + 2) & 255); } }
            return frame;
        } finally { img.close(); }
    }

    /** Coarse 8x8 brightness grid of the board, used to notice when a move has been played. */
    private static int[] signature(int[] px, int w, BoardReader.Board b) {
        int[] sig = new int[64]; double q = b.sq();
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) {
            long sum = 0;
            for (int j = 0; j < 6; j++) for (int k = 0; k < 6; k++) {
                int p = px[(int) (b.top + (r + (j + 0.5) / 6) * q) * w + (int) (b.left + (c + (k + 0.5) / 6) * q)];
                sum += (((p >> 16) & 255) + ((p >> 8) & 255) + (p & 255)) / 3;
            }
            sig[r * 8 + c] = (int) (sum / 36);
        }
        return sig;
    }

    private static boolean[] touched(OverlayView.State s) {   // squares the overlay itself paints on (ignored when checking for changes)
        boolean[] t = new boolean[64]; double q = s.board.sq();
        float[] a = OverlayView.center(s, s.bestFrom), b = OverlayView.center(s, s.bestTo), p = OverlayView.center(s, s.playedTo);
        for (int i = 0; i <= 24; i++) mark(t, s, a[0] + (b[0] - a[0]) * i / 24f, a[1] + (b[1] - a[1]) * i / 24f);
        mark(t, s, p[0], p[1]); mark(t, s, p[0] + (float) q * 0.4f, p[1] - (float) q * 0.4f);
        return t;
    }
    private static void mark(boolean[] t, OverlayView.State s, float x, float y) {
        double q = s.board.sq(); int c = (int) ((x - s.board.left) / q), r = (int) ((y - s.board.top) / q);
        if (c >= 0 && c < 8 && r >= 0 && r < 8) t[r * 8 + c] = true;
    }

    private void loop() {
        Engine eng = null;
        try {
            Templates tpl = Templates.load(getAssets().open("templates.txt"));
            Book book = Book.load(getAssets().open("book.txt"));
            File exe = new File(getApplicationInfo().nativeLibraryDir, "libstockfish.so");
            if (!exe.exists()) { status("Stockfish is missing from this build (arm64 phones only)."); return; }
            eng = new Engine(exe.getPath(), 2, 64);
            GameTracker tracker = new GameTracker(eng, book);
            BoardReader.Scan last = null; int[] prevSig = null; boolean[] touch = new boolean[64]; boolean shown = false; long lastFull = 0;
            while (running) {
                Thread.sleep(300);
                int[] px = grab(); if (px == null) continue;
                long now = SystemClock.elapsedRealtime(); boolean changed;
                if (last == null) changed = now - lastFull > 1200;
                else {
                    int[] sig = signature(px, W, last.board); changed = false;
                    for (int i = 0; i < 64 && !changed; i++) if (!touch[i] && Math.abs(sig[i] - prevSig[i]) > 8) changed = true;
                }
                if (!changed) continue;
                if (shown) {   // the overlay is part of the capture, so hide it for one clean frame
                    main.post(() -> overlay.setVisibility(View.INVISIBLE)); Thread.sleep(170);
                    int[] clean = grab(); if (clean != null) px = clean;
                }
                lastFull = SystemClock.elapsedRealtime();
                BoardReader.Scan s = BoardReader.scan(px, W, H, tpl);
                if (s == null) { last = null; shown = false; overlay.setState(null); main.post(() -> overlay.setVisibility(View.VISIBLE)); status("Looking for a chess board..."); continue; }
                last = s; prevSig = signature(px, W, s.board); touch = new boolean[64];
                status("Board found - rating moves...");
                GameTracker.Result r = tracker.onScan(s);
                if (r != null) {
                    OverlayView.State st = new OverlayView.State();
                    st.board = s.board; st.whiteAtBottom = s.whiteAtBottom; st.bestFrom = r.bestFrom; st.bestTo = r.bestTo; st.playedTo = r.playedTo;
                    st.playedBest = r.moveUci.equals(r.rating.best);
                    st.badge = BadgeArt.make(r.rating.label, 160);
                    touch = touched(st); overlay.setState(st); shown = true;
                    status(r.rating.label + " (" + r.moveUci + ")");
                } else { overlay.setState(null); shown = false; }
                main.post(() -> overlay.setVisibility(View.VISIBLE));
            }
        } catch (InterruptedException ignored) {
        } catch (Throwable t) {
            Log.e(TAG, "worker failed", t); status("Stopped: " + t);
        } finally { if (eng != null) eng.close(); }
    }

    @Override public void onDestroy() {
        running = false;
        if (worker != null) worker.interrupt();
        try { if (overlay != null) wm.removeView(overlay); } catch (Exception ignored) {}
        if (vd != null) vd.release();
        if (reader != null) reader.close();
        if (projection != null) projection.stop();
        super.onDestroy();
    }
}

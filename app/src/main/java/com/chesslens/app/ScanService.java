package com.chesslens.app;

import com.chesslens.R;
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
import android.graphics.Rect;
import com.chesslens.core.*;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/** Foreground service: captures the screen, reads the board, rates moves with Stockfish and drives the overlay. */
public class ScanService extends Service {
    private static final String TAG = "ChessLens", CH = "chesslens";
    private MediaProjection projection; private VirtualDisplay vd; private volatile ImageReader reader; private int dpi; private boolean haveFrame;
    private OverlayView overlay; private WindowManager wm;
    private FloatPanel panel; private WindowManager.LayoutParams panelLp; private volatile Game game; private volatile boolean userWhite = true;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean running; private Thread worker;
    private volatile Engine activeEngine;
    private final AtomicInteger analysisGeneration = new AtomicInteger();
    private int W, H;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        if (running || ACTIVE || i == null) { if (i != null && !running && !ACTIVE) stopSelf(); return START_NOT_STICKY; }   // duplicate-start guard (own flag: MainActivity pre-sets Live.running)   // never build a second pipeline / second overlay
        try { return start(i); } catch (Throwable t) { Log.e(TAG, "start failed", t); Live.status = "Could not start: " + t.getMessage(); cleanup(); stopSelf(); return START_NOT_STICKY; }
    }

    private static volatile boolean ACTIVE;

    private int start(Intent i) {
        ACTIVE = true;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CH, "ChessLens", NotificationManager.IMPORTANCE_LOW));
        Notification n = note("Scanning for a chess board...");
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION); else startForeground(1, n);

        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        projection = mpm.getMediaProjection(i.getIntExtra("code", 0), (Intent) i.getParcelableExtra("data"));
        projection.registerCallback(new MediaProjection.Callback() { @Override public void onStop() { stopSelf(); } }, main);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        DisplayMetrics dm = new DisplayMetrics(); wm.getDefaultDisplay().getRealMetrics(dm);
        W = dm.widthPixels; H = dm.heightPixels; dpi = dm.densityDpi;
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
        Live.running = true; Live.paused = false; Live.arrowsHidden = false; Live.engineMissing = false; Live.current = null; Live.suggestion = null; Live.opening = ""; Live.status = "Scanning for a chess board...";
        if (Prefs.floater(this)) addPanel();
        applyPrefs();

        running = true; worker = new Thread(this::loop, "chesslens-worker"); worker.setDaemon(true); worker.start();
        return START_NOT_STICKY;
    }

    private Notification note(String text) {
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CH).setContentTitle("ChessLens").setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_view).setContentIntent(pi).setOngoing(true).build();
    }
    private void status(String t) {
        if (t.equals(Live.status)) return;
        Live.status = t; ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, note(t));
        main.post(() -> { if (panel != null) panel.refresh(); });
    }

    // ---------- floating evaluator window ----------
    private void addPanel() {
        panelLp = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        panelLp.gravity = Gravity.TOP | Gravity.START; panelLp.x = Prefs.num(this, "ov_x", Ui.dp(this, 12)); panelLp.y = Prefs.num(this, "ov_y", Ui.dp(this, 120));
        panel = new FloatPanel(this, wm, panelLp, new FloatPanel.Host() {
            public void onClose() { stopSelf(); }
            public void onTogglePause() {
                Live.paused = !Live.paused;
                if (Live.paused) {
                    analysisGeneration.incrementAndGet();
                    Engine e = activeEngine;
                    if (e != null) e.stopSearch();
                }
                applyPrefs(); if (panel != null) panel.refresh();
            }
            public void onToggleArrows() { Live.arrowsHidden = !Live.arrowsHidden; applyPrefs(); if (panel != null) panel.refresh(); }
            public void onOpenApp() { Intent i = new Intent(ScanService.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("tab", 2); startActivity(i); }
            public void onMode(int m) { Prefs.put(ScanService.this, Prefs.OV_STATE, m); }
        }, Prefs.ovState(this));
        wm.addView(panel, panelLp);
    }

    private void applyPrefs() {
        if (overlay == null) return;
        overlay.setOptions(Prefs.arrow(this) && !Live.arrowsHidden, Prefs.badge(this)); overlay.setAlpha(Prefs.opacity(this) / 100f);
        if (panel != null) panel.refresh();
    }

    /** Board squares covered by the floating panel (they are ignored when looking for changes, and the panel is hidden for clean frames if it sits on the board). */
    private boolean[] panelSquares(BoardReader.Board b) {
        boolean[] t = new boolean[64]; if (panel == null || panelLp == null || panel.getWidth() == 0) return t;
        double q = b.sq(); int l = panelLp.x, tp = panelLp.y, r = l + panel.getWidth(), bt = tp + panel.getHeight();
        for (int row = 0; row < 8; row++) for (int col = 0; col < 8; col++) {
            double x0 = b.left + col * q, y0 = b.top + row * q;
            if (x0 < r && x0 + q > l && y0 < bt && y0 + q > tp) t[row * 8 + col] = true;
        }
        return t;
    }
    private static boolean any(boolean[] a) { for (boolean x : a) if (x) return true; return false; }

    private int[] frame;
    private int[] grab() {
        Image img = reader.acquireLatestImage(); if (img == null) return null;
        try {
            Image.Plane pl = img.getPlanes()[0]; ByteBuffer b = pl.getBuffer(); int rs = pl.getRowStride(), ps = pl.getPixelStride();
            if (frame == null || frame.length != W * H) frame = new int[W * H];
            if (pl.getRowStride() < W * ps) return null;
            for (int y = 0; y < H; y++) { int row = y * rs, o = y * W;
                for (int x = 0; x < W; x++) { int p = row + x * ps; frame[o + x] = ((b.get(p) & 255) << 16) | ((b.get(p + 1) & 255) << 8) | (b.get(p + 2) & 255); } }
            haveFrame = true; return frame;
        } finally { img.close(); }
    }

    /** Throw away a queued frame without converting it (cheap; used while paused). */
    private void drain() { Image img = reader.acquireLatestImage(); if (img != null) img.close(); }

    /** A virtual display only delivers a frame when the screen CONTENT changes, so a static board never produces a second frame.
     *  grab() returning null therefore does not mean 'no board'; the last delivered frame is still the current screen. */
    private int[] latestOrCached() { int[] f = grab(); return f != null ? f : (haveFrame ? frame : null); }

    /** Screen rotated / resolution changed: resize the virtual display and its reader. Returns true if it changed. */
    private boolean checkRotation() {
        DisplayMetrics dm = new DisplayMetrics(); wm.getDefaultDisplay().getRealMetrics(dm);
        if (dm.widthPixels == W && dm.heightPixels == H) return false;
        W = dm.widthPixels; H = dm.heightPixels; dpi = dm.densityDpi; frame = null; haveFrame = false;
        ImageReader nr = ImageReader.newInstance(W, H, PixelFormat.RGBA_8888, 2), old = reader;
        vd.resize(W, H, dpi); vd.setSurface(nr.getSurface()); reader = nr;
        if (old != null) old.close();
        main.post(() -> { if (panel != null) panel.clampToScreen(); });
        return true;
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
        if (s.bestFrom >= 0 && s.bestTo >= 0) {
            float[] a = OverlayView.center(s, s.bestFrom), b = OverlayView.center(s, s.bestTo);
            for (int i = 0; i <= 24; i++) mark(t, s, a[0] + (b[0] - a[0]) * i / 24f, a[1] + (b[1] - a[1]) * i / 24f);
        }
        if (s.playedTo >= 0) {
            float[] p = OverlayView.center(s, s.playedTo);
            mark(t, s, p[0], p[1]); mark(t, s, p[0] + (float) q * 0.4f, p[1] - (float) q * 0.4f);
        }
        return t;
    }
    private static void mark(boolean[] t, OverlayView.State s, float x, float y) {
        double q = s.board.sq(); int c = (int) ((x - s.board.left) / q), r = (int) ((y - s.board.top) / q);
        if (c >= 0 && c < 8 && r >= 0 && r < 8) t[r * 8 + c] = true;
    }

    /** Worker entry: runs the scan loop and, if it dies from a recoverable error, restarts it a few times (fresh engine) instead of leaving a dead service. */
    private void loop() {
        int attempts = 0;
        while (running && attempts < 4) {
            long t0 = SystemClock.elapsedRealtime();
            runOnce();
            if (Live.engineMissing) return;
            if (!running || Thread.currentThread().isInterrupted()) break;
            if (SystemClock.elapsedRealtime() - t0 > 60000) attempts = 0;   // it ran fine for a while: not a crash loop
            attempts++;
            try { Thread.sleep(1500L * attempts); } catch (InterruptedException e) { break; }
        }
        if (running && !Live.engineMissing) { status("Stopped after repeated errors - tap Start again."); main.post(this::stopSelf); }
    }

    private void runOnce() {
        Engine eng = null;
        try {
            Templates tpl = Templates.load(getAssets().open("templates.txt"));
            Book book = Book.load(getAssets().open("book.txt"));
            Openings openings = Openings.load(getAssets().open("openings.txt"));
            File exe = new File(getApplicationInfo().nativeLibraryDir, "libstockfish.so");
            if (!exe.exists()) { Live.engineMissing = true; status("Stockfish is missing from this build (arm64 phones only)."); return; }
            int curThreads = Prefs.threads(this), curHash = Prefs.hash(this);
            eng = new Engine(exe.getPath(), curThreads, curHash);
            activeEngine = eng;
            game = null; Live.current = null; Live.suggestion = null; Live.opening = "";
            GameTracker tracker = new GameTracker(eng, book);
            Map<String, Live.Suggestion> liveCache = new LinkedHashMap<String, Live.Suggestion>(64, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<String, Live.Suggestion> eldest) { return size() > 64; }
            };
            BoardReader.Scan last = null; int[] prevSig = null, candidateSig = null; boolean[] touch = new boolean[64]; boolean shown = false; long lastFull = 0; boolean wasPaused = false; long lastMove = 0; int misses = 0, ticks = 0, stableTicks = 0;
            String lastAnalysisKey = "";
            while (running) {
                Thread.sleep(Math.max(100, 1000 / Math.max(1, Prefs.fps(this))));
                Rater.DEPTH = Prefs.depth(this);
                if (Prefs.threads(this) != curThreads) { curThreads = Prefs.threads(this); eng.option("Threads", curThreads); }
                if (Prefs.hash(this) != curHash) { curHash = Prefs.hash(this); eng.option("Hash", curHash); }
                if (++ticks % 8 == 1) main.post(this::applyPrefs);   // prefs change rarely: don't churn the main thread every tick
                if (checkRotation()) { last = null; prevSig = null; shown = false; overlay.setState(null); }
                if (Live.paused) {
                    if (!wasPaused) { wasPaused = true; main.post(() -> overlay.setAlpha(0f)); status("Analysis paused"); }
                    drain(); continue;
                }
                if (wasPaused) { wasPaused = false; last = null; prevSig = null; shown = false; lastAnalysisKey = ""; overlay.setState(null); main.post(() -> overlay.setAlpha(Prefs.opacity(this) / 100f)); status("Scanning for a chess board..."); }
                int[] px = last == null ? latestOrCached() : grab(); if (px == null) continue;
                long now = SystemClock.elapsedRealtime(); boolean changed;
                if (last == null) changed = now - lastFull > 1200;
                else {
                    int[] sig = signature(px, W, last.board); changed = false;
                    boolean[] pnl = panelSquares(last.board);
                    for (int i = 0; i < 64 && !changed; i++) if (!touch[i] && !pnl[i] && Math.abs(sig[i] - prevSig[i]) > 8) changed = true;
                }
                if (!changed) continue;
                if (last != null) {
                    int[] sig = signature(px, W, last.board);
                    boolean stable = candidateSig != null;
                    if (stable) for (int i = 0; i < 64; i++) if (Math.abs(sig[i] - candidateSig[i]) > 4) { stable = false; break; }
                    if (stable) stableTicks++; else { candidateSig = sig; stableTicks = 1; }
                    if (stableTicks < 2) continue;
                }
                if (panel != null && panel.isDragging()) continue;   // don't scan (or hide the panel) under the user's finger; retried next tick
                // While searching, every 3rd attempt also hides the panel in case it sits on top of the board.
                boolean hidePanel = last != null ? any(panelSquares(last.board)) : (misses % 3 == 2);
                if (shown || hidePanel) {   // the overlay is part of the capture, so hide it for one clean frame (alpha, never INVISIBLE: keeps touch alive)
                    main.post(() -> { overlay.setAlpha(0f); if (hidePanel && panel != null) panel.setCaptureHidden(true); }); Thread.sleep(100);
                    int[] clean = grab(); if (clean != null) px = clean;
                }
                lastFull = SystemClock.elapsedRealtime();
                BoardReader.Scan s = BoardReader.scan(px, W, H, tpl, last == null ? null : last.board);
                main.post(this::showAll);
                candidateSig = null; stableTicks = 0;
                if (s == null) {
                    misses++;
                    if (misses >= 3) { last = null; prevSig = null; shown = false; Live.suggestion = null; lastAnalysisKey = ""; overlay.setState(null); status("Looking for a chess board..."); }
                    continue;
                }
                if (s.confidence < 0.38) {
                    if (++misses >= 3) { last = null; prevSig = null; shown = false; Live.suggestion = null; lastAnalysisKey = ""; overlay.setState(null); }
                    status("Board found - checking piece positions..."); continue;
                }
                misses = 0;
                last = s; prevSig = signature(px, W, s.board); touch = new boolean[64];
                String previousFen = tracker.fen();
                GameTracker.Result r = tracker.onScan(s);
                String positionFen = tracker.fen();
                if (r == null && previousFen != null && positionFen != null
                        && !previousFen.equals(positionFen)) {
                    game = null; Live.current = null; Live.opening = ""; lastMove = 0;
                }
                if (positionFen == null || !s.placement.equals(Fen.placement(positionFen))) {
                    Live.suggestion = null;
                    lastAnalysisKey = "";
                    status("Board changed - confirming the position...");
                } else {
                    int depth = Prefs.depth(this), time = Prefs.liveTime(this), multiPv = Prefs.multipv(this);
                    String key = positionFen + "|" + depth + "|" + time + "|" + multiPv + "|" + curThreads + "|" + curHash;
                    if (!key.equals(lastAnalysisKey)) {
                        lastAnalysisKey = key;
                        try {
                            Live.Suggestion suggestion = liveCache.get(key);
                            if (suggestion == null) {
                                int generation = analysisGeneration.get();
                                status("Analyzing the live position...");
                                suggestion = analyzePosition(eng, positionFen, depth, time, multiPv);
                                if (generation != analysisGeneration.get() || Live.paused || !running) continue;
                                liveCache.put(key, suggestion);
                            }
                            Live.suggestion = suggestion;
                            status(suggestion == null ? "No legal moves in this position" : "Live suggestion: " + suggestion.san);
                        } catch (java.io.IOException e) {
                            Live.suggestion = null;
                            status("Engine analysis failed: " + e.getMessage());
                        }
                    }
                }
                if (r != null) {
                    record(r, s.whiteAtBottom, lastMove, openings); lastMove = System.currentTimeMillis();
                    status(r.rating.label + " (" + r.san + ")");
                }
                OverlayView.State state = updateOverlay(s);
                touch = state == null ? new boolean[64] : touched(state);
                shown = state != null;
                main.post(this::showAll);
                candidateSig = null; stableTicks = 0;
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (Throwable t) {
            Log.e(TAG, "worker failed", t); status("Recovering: " + t.getMessage());
        } finally {
            if (activeEngine == eng) activeEngine = null;
            if (eng != null) eng.close();
            main.post(this::showAll);
        }
    }

    private Live.Suggestion analyzePosition(Engine eng, String fen, int depth, int time, int multiPv) throws java.io.IOException {
        if (Live.paused || !running) return null;
        Chess position = new Chess(fen);
        List<String> legal = position.legalMoves();
        if (legal.isEmpty()) return null;
        Engine.Search search = eng.search(fen, Collections.emptyList(), multiPv,
                "depth " + depth + " movetime " + time);
        if (Live.paused || !running) return null;

        String best = search.best;
        Engine.Line bestLine = null;
        for (Engine.Line line : search.lines) {
            if (line.pv.isEmpty() || !legal.contains(line.pv.get(0))) continue;
            if (best == null) best = line.pv.get(0);
            if (line.pv.get(0).equals(best)) { bestLine = line; break; }
        }
        if (best == null || !legal.contains(best) || bestLine == null)
            throw new java.io.IOException("Stockfish returned no legal move and evaluation");
        int score = bestLine.score();
        int whiteCp = Fen.side(fen) == 'w' ? score : -score;
        return new Live.Suggestion(fen, best, position.san(best), whiteCp);
    }

    private OverlayView.State updateOverlay(BoardReader.Scan scan) {
        OverlayView.State state = new OverlayView.State();
        state.board = scan.board;
        state.whiteAtBottom = scan.whiteAtBottom;
        Live.Suggestion suggestion = Live.suggestion;
        if (suggestion != null && scan.placement.equals(Fen.placement(suggestion.fen))) {
            state.bestFrom = Fen.sq(suggestion.uci.substring(0, 2));
            state.bestTo = Fen.sq(suggestion.uci.substring(2, 4));
        }
        Game current = Live.current;
        if (current != null && !current.moves.isEmpty()) {
            Game.Move move = current.moves.get(current.moves.size() - 1);
            state.playedTo = move.playedTo;
            state.badge = BadgeArt.make(move.label, 160);
        }
        if (state.bestFrom < 0 && state.badge == null) {
            overlay.setState(null);
            return null;
        }
        overlay.setState(state);
        return state;
    }

    private void showAll() { if (overlay != null) overlay.setAlpha(Prefs.opacity(this) / 100f); if (panel != null) { panel.setVisibility(View.VISIBLE); panel.setCaptureHidden(false); } }

    /** Adds a rated move to the current game (a new game starts after a 10 minute gap or when a game gets very long) and saves it. */
    private void record(GameTracker.Result r, boolean whiteAtBottom, long lastMoveTime, Openings openings) {
        long now = System.currentTimeMillis(); Game g = game;
        if (g == null || (lastMoveTime > 0 && now - lastMoveTime > 10 * 60 * 1000L) || g.moves.size() >= GameStore.MAX_MOVES) {
            g = new Game(); g.id = now; g.started = now; g.userWhite = whiteAtBottom; g.mode = "Analysis";
            g.startFen = r.fenBefore == null ? Fen.START : r.fenBefore;
            game = g;
        }
        Game.Move m = new Game.Move(); m.white = r.white; m.san = r.san; m.bestSan = r.bestSan; m.label = r.rating.label; m.best = r.rating.best; m.fen = r.fenAfter;
        m.uci = r.moveUci; m.evalCp = r.evalCp; m.playedTo = r.playedTo; m.bestFrom = r.bestFrom; m.bestTo = r.bestTo; m.loss = r.rating.loss;
        synchronized (g) { g.moves.add(m); List<String> moves = new java.util.ArrayList<>(); for (Game.Move move : g.moves) moves.add(move.uci); Openings.Info info = openings.identify(moves); g.opening = info == null ? "" : info.toString(); }
        g.updated = now; Live.opening = g.opening;
        GameStore.save(this, g); Live.current = g;
        main.post(() -> { if (panel != null) panel.refresh(); });
    }

    private void cleanup() {
        running = false; ACTIVE = false; Live.running = false; Live.paused = false; Live.suggestion = null; Live.status = "Idle";
        analysisGeneration.incrementAndGet();
        Engine e = activeEngine; if (e != null) e.stopSearch();
        if (worker != null) { worker.interrupt(); worker = null; }
        try { if (overlay != null && wm != null) wm.removeView(overlay); } catch (Exception ignored) {} overlay = null;
        try { if (panel != null && wm != null) wm.removeView(panel); } catch (Exception ignored) {} panel = null;
        main.removeCallbacksAndMessages(null);
        if (vd != null) { try { vd.release(); } catch (Exception ignored) {} vd = null; }
        if (reader != null) { try { reader.close(); } catch (Exception ignored) {} reader = null; }
        if (projection != null) { try { projection.stop(); } catch (Exception ignored) {} projection = null; }
        frame = null;
    }

    @Override public void onDestroy() { cleanup(); super.onDestroy(); }
}

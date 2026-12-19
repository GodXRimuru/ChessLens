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
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQ_CAPTURE = 100, REQ_NOTIF = 101;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER); root.setPadding(48, 48, 48, 48);
        TextView t = new TextView(this); t.setTextSize(16);
        t.setText("ChessLens rates the moves on your screen (Chess.com app, green board, default pieces).\n\n"
                + "1. Tap Start and allow the permissions.\n2. Open the Chess.com game review or a bot game.\n"
                + "3. Each move gets a badge, and an arrow shows the engine's best move.\n\nUse it for reviewing games, not during live rated games.");
        Button start = new Button(this); start.setText("Start"); start.setOnClickListener(v -> begin());
        Button stop = new Button(this); stop.setText("Stop"); stop.setOnClickListener(v -> stopService(new Intent(this, ScanService.class)));
        root.addView(t); root.addView(start); root.addView(stop); setContentView(root);
    }

    private void begin() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow 'Display over other apps', then come back and tap Start", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); return;
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF); return;
        }
        capture();
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) { if (code == REQ_NOTIF) capture(); }

    private void capture() {
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        startActivityForResult(m.createScreenCaptureIntent(), REQ_CAPTURE);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_CAPTURE && res == RESULT_OK) {
            Intent i = new Intent(this, ScanService.class); i.putExtra("code", res); i.putExtra("data", data);
            startForegroundService(i);
            Toast.makeText(this, "Started - open your chess game", Toast.LENGTH_LONG).show();
            moveTaskToBack(true);
        }
    }
}

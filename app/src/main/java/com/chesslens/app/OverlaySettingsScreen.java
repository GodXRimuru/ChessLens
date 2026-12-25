package com.chesslens.app;

import android.view.View;
import android.widget.*;

final class OverlaySettingsScreen extends Screen {
    OverlaySettingsScreen(MainActivity a) { super(a); }

    @Override View build() {
        LinearLayout root = Ui.vbox(a); root.addView(Ui.topBar(a, "Overlay Settings", a::pop, null));
        LinearLayout c = Ui.vbox(a);
        c.addView(Ui.label(a, "Floating evaluator"));
        LinearLayout g = Ui.group(a);
        Ui.addRows(g, Ui.toggleRow(a, "Floating evaluator", "Shows the panel while analysing (applies on next start)", Prefs.floater(a), on -> Prefs.put(a, Prefs.FLOATER, on)),
                Ui.segRow(a, "Starting size", new String[]{"Collapsed", "Expanded", "Minimal"}, Prefs.ovState(a), i -> Prefs.put(a, Prefs.OV_STATE, i)),
                Ui.sliderRow(a, "Opacity", "Applies immediately", 30, 100, 5, Prefs.opacity(a), "%", v -> Prefs.put(a, Prefs.OPACITY, v)),
                Ui.toggleRow(a, "Show evaluation bar", "In the expanded panel and the Analysis tab", Prefs.evalBar(a), on -> Prefs.put(a, Prefs.EVALBAR, on))); c.addView(g);
        c.addView(Ui.label(a, "On the board"));
        LinearLayout b = Ui.group(a);
        Ui.addRows(b, Ui.toggleRow(a, "Best-move arrow", "Blue live recommendation with highlighted origin and destination squares", Prefs.arrow(a), on -> Prefs.put(a, Prefs.ARROW, on)),
                Ui.toggleRow(a, "Move badges", "Rating badge on the square a piece moved to", Prefs.badge(a), on -> Prefs.put(a, Prefs.BADGE, on))); c.addView(b);
        TextView n = Ui.text(a, "Live suggestions update when a stable board position changes. Drag the panel by its edge or body to move it. Keep it off the board: ChessLens cannot read squares the panel covers. Panel buttons: pause, hide arrows, open app, minimal view, close.", 12, Ui.TEXT2, false);
        n.setPadding(Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 4), 0); c.addView(n);
        c.addView(Ui.button(a, "Reset panel position", false, v -> { Prefs.sp(a).edit().remove("ov_x").remove("ov_y").apply(); Toast.makeText(a, "Panel position reset", Toast.LENGTH_SHORT).show(); }), Ui.margins(Ui.lp(-1, -2), a, 0, 18, 0, 0));
        root.addView(Ui.page(a, c), new LinearLayout.LayoutParams(-1, 0, 1)); return root;
    }
}

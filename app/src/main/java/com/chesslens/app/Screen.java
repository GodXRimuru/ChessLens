package com.chesslens.app;

import android.view.View;

/** One screen of the app. build() creates its views once; refresh() is called ~2x per second while visible. */
abstract class Screen {
    protected final MainActivity a;
    private View root; private boolean dirty;
    Screen(MainActivity a) { this.a = a; }
    abstract View build();
    View view() { if (root == null || dirty) { root = build(); dirty = false; } return root; }
    /** Rebuild the views next time the screen is shown (used when values shown on it may have changed). */
    void markDirty() { dirty = true; }
    void onShow() {}
    void onHide() {}
    void refresh() {}
}

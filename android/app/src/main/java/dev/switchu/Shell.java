package dev.switchu;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * SwitchUNative's layer over Peanuts' Home (dev.nxnative.android.MainActivity, hooks marked SWITCHU): the backdrop under everything, our Home in place of
 * Peanuts' while Peanuts' Home is the page, and our pages (store, Studio, art) above it. Peanuts' own pages (Settings, a game's settings, Builds, the
 * first-run setup) show as they are, over the backdrop; Back from them returns here.
 */
public final class Shell {
    private Shell() {}

    private static WeakReference<Activity> act = new WeakReference<>(null);
    private static FrameLayout layer, frame;
    private static View bananas;
    private static Halo halo;
    private static Backdrop back;
    private static Home home;
    private static final ArrayList<Kit.Page> pages = new ArrayList<>();
    private static boolean homeShown, watching;
    static Runnable settings;

    static Activity activity() { return act.get(); }

    /** MainActivity.onCreate: its frame goes into ours, over the backdrop and under our layer */
    public static View wrap(Activity a, FrameLayout peanutsFrame, View bananas) {
        act = new WeakReference<>(a);
        Su.Pal.load(a);
        Su.loadFonts(a);
        if (!Su.prefs(a).contains("theme_key")) Backdrop.apply(a, Backdrop.THEMES[0]);
        else if (!Su.prefs(a).getBoolean("bg_v2", false) && "cloud".equals(Su.prefs(a).getString("theme_key", ""))) Backdrop.apply(a, Backdrop.THEMES[0]);   // the old default theme: the new one, once
        // SWITCHU: Cubes became the default theme (2026-12-11): a player still on the old default, Glow, gets it once; any other choice stays
        if (!Su.prefs(a).getBoolean("bg_v3", false) && "glow".equals(Su.prefs(a).getString("theme_key", ""))) Backdrop.apply(a, Backdrop.THEMES[0]);
        Su.prefs(a).edit().putBoolean("bg_v2", true).putBoolean("bg_v3", true).apply();
        pages.clear();
        home = null;
        homeShown = false;
        FrameLayout root = new FrameLayout(a);
        back = new Backdrop(a);
        root.addView(back, match());
        frame = peanutsFrame;
        Shell.bananas = bananas;
        root.addView(peanutsFrame, match());
        layer = new FrameLayout(a);
        layer.setClipChildren(false);
        layer.setVisibility(View.GONE);
        layer.setOnApplyWindowInsetsListener((v, in) -> {
            Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(s.left, s.top, s.right, s.bottom);
            return in;
        });
        root.addView(layer, match());
        Glass.Look.load(a);
        Glass.preload();   // the glass shader parsed now, before the first panel wants it
        Su.moveToShared(a);
        try { java.util.List<String> ids = new java.util.ArrayList<>(); for (String l : dev.nxnative.android.BuildConfig.NX_PROFILES.split("\n")) { String[] col = l.split("\t"); if (col.length > 0 && col[0].length() == 16) ids.add(col[0]); } Art.warm(a, ids); } catch (Throwable ignored) {}
        halo = new Halo(a);
        root.addView(halo, match());   // over SwitchU's layer and Peanuts' pages alike
        halo.watch(root);
        warmGlass(a, root);
        Intro.show(root);   // the reveal over everything, once per start
        fullScreen(a);
        watch(a);
        return root;
    }

    /**
     * A panel of glass drawn once under the backdrop (hidden by it) as the app starts: the GPU builds the glass's pipeline then, not on the first page the
     * player opens (the first glass of a quick walk through the menus came a few frames late). Gone after a moment
     */
    private static void warmGlass(Activity a, FrameLayout root) {
        if (!"full".equals(Glass.mode(a))) return;
        Glass g = new Glass(a);
        g.radius(20);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Su.dp(a, 160), Su.dp(a, 72));
        root.addView(g, 0, lp);
        Glass r = new Glass(a).reading();
        root.addView(r, 0, new FrameLayout.LayoutParams(Su.dp(a, 120), Su.dp(a, 48)));
        root.postDelayed(() -> { root.removeView(g); root.removeView(r); }, 2500);
    }

    /** Back from another app (a picker): the window is drawn anew. Without this it kept its last frame until the next touch or key (seen on Android 15) */
    static void redraw(Activity a) {
        View d = a.getWindow().getDecorView();
        Runnable r = () -> { d.requestLayout(); d.invalidate(); if (layer != null) layer.invalidate(); };
        d.postDelayed(r, 250);
        d.postDelayed(r, 900);
    }

    /** The whole screen: no status bar or navigation bar (a swipe from an edge shows them for a moment) */
    static void fullScreen(Activity a) {
        if (!Su.prefs(a).getBoolean("full_screen", true)) return;
        try {
            android.view.Window w = a.getWindow();
            w.setDecorFitsSystemWindows(false);
            w.getAttributes().layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            android.view.WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                c.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(WindowInsets.Type.systemBars());
            }
        } catch (Throwable ignored) {}
    }

    private static FrameLayout.LayoutParams match() { return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT); }

    private static void watch(Activity a) {
        if (watching) return;
        watching = true;
        a.getApplication().registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityResumed(Activity x) { if (x == act.get()) { fullScreen(x); if (back != null && !backHeld) back.resume(); if (home != null && homeShown) home.resumed(); redraw(x); } }
            @Override public void onActivityPaused(Activity x) { if (x == act.get()) { if (back != null) back.pause(); if (home != null) home.paused(); } }
            @Override public void onActivityCreated(Activity x, Bundle b) {}
            @Override public void onActivityStarted(Activity x) {}
            @Override public void onActivityStopped(Activity x) {}
            @Override public void onActivitySaveInstanceState(Activity x, Bundle b) {}
            @Override public void onActivityDestroyed(Activity x) { if (x == act.get()) { pages.clear(); home = null; } }
        });
    }

    /** MainActivity.build() ended: whether Peanuts' Home is the page (ours shows then, unless the first-run setup has to), and its Settings */
    public static void built(Activity a, FrameLayout peanutsFrame, boolean peanutsHome, Runnable openSettings) {
        if (a != act.get() || layer == null) return;
        settings = openSettings;
        boolean ours = peanutsHome && !dev.peanuts.ui.Library.suSetup(a);
        homeShown = ours;
        if (back != null) back.soft(!ours);
        if (ours) {
            if (home == null) { home = new Home(a); layer.addView(home, 0, match()); }
            layer.setVisibility(View.VISIBLE);
            peanutsFrame.setVisibility(View.GONE);
            peanutsFrame.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            home.shown();
            if (!pages.isEmpty()) focusPage(top());
        } else {
            layer.setVisibility(View.GONE);
            Notify.clearHint();
            peanutsFrame.setVisibility(View.VISIBLE);   // Peanuts' own page, on its own background (its colours are made for it)
            peanutsFrame.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
            Skin.install(peanutsFrame, bananas);   // Peanuts' page in SwitchU's colours, over SwitchU's backdrop
            if (home != null) home.paused();
        }
    }

    static Home home() { return home; }
    static void openSettings() { if (settings != null) settings.run(); }

    /** Theme, background or colours changed: everything drawn again in them */
    static void restyle() {
        Activity a = act.get();
        if (a == null) return;
        Su.Pal.load(a);
        Su.loadFonts(a);
        Glass.Look.load(a);
        if (back != null) back.reload();
        Skin.restyle(a);
        if (halo != null) halo.restyle();
        if (home != null) home.restyle();
        for (Kit.Page p : new ArrayList<>(pages)) if (p instanceof Restylable) ((Restylable) p).restyle();
    }

    interface Restylable { void restyle(); }

    // ---- Pages ----

    static Kit.Page top() { return pages.isEmpty() ? null : pages.get(pages.size() - 1); }

    private static boolean backHeld;

    /** The moving background stops while a page covers Home (Home.covered), and starts again after */
    static void backdropPaused(boolean on) {
        backHeld = on;
        if (back == null) return;
        if (on) back.pause(); else { Activity x = act.get(); if (x != null && !x.isFinishing()) back.resume(); }
    }

    static void push(Kit.Page p) {
        if (layer == null) return;
        if (home != null) home.covered(true);   // first: its still is taken of the screen before the page is on it
        pages.add(p);
        layer.addView(p, match());
        if (halo != null) halo.bringToFront();   // the highlight stays over every page
        p.enter();
        focusPage(p);
    }

    private static void focusPage(Kit.Page p) {
        p.post(() -> {
            View f = p.first();
            if (f != null && !p.isInTouchMode()) f.requestFocus();
        });
    }

    static void pop() {
        Kit.Page p = top();
        if (p == null) return;
        pages.remove(p);
        p.closed();
        p.exit(() -> Kit.remove(p));
        Kit.Page under = top();
        if (under != null) focusPage(under);
        else if (home != null) home.covered(false);
    }

    static void popAll() { while (!pages.isEmpty()) { Kit.Page p = pages.remove(pages.size() - 1); p.closed(); Kit.remove(p); } if (home != null) home.covered(false); }

    // ---- Keys and Back (MainActivity.dispatchKeyEvent and onBackPressed, first) ----

    public static boolean key(Activity a, KeyEvent e) {
        if (a != act.get() || !homeShown) return false;
        int k = e.getKeyCode();
        Kit.Page p = top();
        if (p != null) {
            if (p.key(e)) return true;
            if (k == KeyEvent.KEYCODE_BUTTON_B || k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE) {
                if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) pop();
                return true;
            }
            if (k == KeyEvent.KEYCODE_BUTTON_A) {   // A presses the focused control
                if (e.getAction() == KeyEvent.ACTION_UP) {
                    View f = a.getCurrentFocus();
                    if (f == null || !isIn(f, p)) { View first = p.first(); if (first != null) first.requestFocus(); }
                    else f.performClick();
                }
                return true;
            }
            if (k == KeyEvent.KEYCODE_BUTTON_X || k == KeyEvent.KEYCODE_BUTTON_Y || k == KeyEvent.KEYCODE_BUTTON_START) return true;   // not Peanuts' shortcuts under a page
            if (a.getCurrentFocus() == null || !isIn(a.getCurrentFocus(), p)) {   // the first press of the pad lands on the page
                if (e.getAction() == KeyEvent.ACTION_DOWN && isMove(k)) { View first = p.first(); if (first != null) { first.requestFocus(); return true; } }
            }
            return false;
        }
        return home != null && home.key(e);
    }

    static boolean isMove(int k) { return k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT; }

    private static boolean isIn(View v, View root) { for (Object x = v; x instanceof View; x = ((View) x).getParent()) if (x == root) return true; return false; }

    public static boolean back(Activity a) {
        if (a != act.get() || !homeShown || pages.isEmpty()) return false;
        pop();
        return true;
    }

    // ---- Pickers (MainActivity.onActivityResult, first) ----

    static final int PICK = 7781, PICK_TREE = 7782;
    private static java.util.function.Consumer<String> pickedTree;

    /** A folder: its /storage path, or null when the picker gave one off a local volume */
    static void pickFolder(java.util.function.Consumer<String> done) {
        Activity a = act.get();
        if (a == null) return;
        pickedTree = done;
        try { a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), PICK_TREE); }
        catch (Throwable t) { Notify.show(a, "No folder picker", "This device has no app to pick folders with", 0); }
    }
    private static Consumer<List<Uri>> picked;

    static void pick(String mime, boolean many, Consumer<List<Uri>> done) {
        Activity a = act.get();
        if (a == null) return;
        picked = done;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime);
        if (mime.contains(",")) { i.setType("*/*"); i.putExtra(Intent.EXTRA_MIME_TYPES, mime.split(",")); }
        if (many) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try { a.startActivityForResult(i, PICK); } catch (Throwable t) { Notify.show(a, "No file picker", "This device has no app to pick files with", 0); }
    }

    public static boolean result(Activity a, int request, int result, Intent data) {
        if (request == PICK_TREE) {
            java.util.function.Consumer<String> d = pickedTree;
            pickedTree = null;
            if (d != null && result == Activity.RESULT_OK && data != null && data.getData() != null) d.accept(dev.peanuts.ui.Library.suTreePath(data.getData()));
            return true;
        }
        if (request != PICK) return false;
        Consumer<List<Uri>> d = picked;
        picked = null;
        if (d == null || result != Activity.RESULT_OK || data == null) return true;
        List<Uri> out = new ArrayList<>();
        if (data.getClipData() != null) for (int i = 0; i < data.getClipData().getItemCount(); i++) out.add(data.getClipData().getItemAt(i).getUri());
        else if (data.getData() != null) out.add(data.getData());
        if (!out.isEmpty()) d.accept(out);
        redraw(a);
        return true;
    }
}

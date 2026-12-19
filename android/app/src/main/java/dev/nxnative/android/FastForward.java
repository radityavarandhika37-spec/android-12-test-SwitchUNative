package dev.nxnative.android;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * SWITCHU: fast forward. While it is on, the host runs the game's clocks, waits, vsync event, frame pacing and sound at the chosen speed (Native.speedSet,
 * hle_fpslock.c nxhost_speed_set), shows at most about 30 of its frames a second (vka_present.c), and mutes the sound. The speed is the most it runs at: the host
 * holds it to what the game's frames keep up with (ff_tick), and the badge shows the speed it runs at. Three switches free time for the game's own frames while it
 * lasts: a lower resolution (DM_FF_RES, the host's own: the game does not know), a 30 fps cap for a game whose cap or frame limit keeps its speed at 30, and, off by
 * default, Handheld mode for a game that is docked (many games pause when they are undocked). Everything goes back when it ends; nothing is saved for the game.
 * Turned on and off by the player's own button (Settings › Controls › Fast forward button: a press toggles, or held while "Hold to fast forward" is on), the game
 * menu's Fast forward row and the quick menu's Performance tab.
 */
public final class FastForward {
    private FastForward() {}

    /** The speeds offered, in percent of real time */
    public static final int[] SPEEDS = {200, 300, 400, 600, 800, 1600};

    private static final String K_SPEED = "ff_speed", K_KEY = "ff_key", K_HOLD = "ff_hold", K_RES = "ff_res", K_CAP = "ff_cap30", K_HANDHELD = "ff_handheld";   // (ff_light, until 2026-12-15: Handheld mode and the cap in one switch, on)

    public static int speed(Context c) { int v = Prefs.of(c).getInt(K_SPEED, 300); for (int s : SPEEDS) if (s == v) return v; return 300; }
    public static void speed(Context c, int pct) { Prefs.of(c).edit().putInt(K_SPEED, pct).apply(); }
    public static int key(Context c) { return Prefs.of(c).getInt(K_KEY, 0); }
    public static void key(Context c, int keyCode) { Prefs.of(c).edit().putInt(K_KEY, keyCode).apply(); }
    public static boolean hold(Context c) { return Prefs.of(c).getBoolean(K_HOLD, false); }
    public static void hold(Context c, boolean on) { Prefs.of(c).edit().putBoolean(K_HOLD, on).apply(); }
    /** The host draws the game at half its resolution while it lasts */
    public static boolean lowRes(Context c) { return Prefs.of(c).getBoolean(K_RES, true); }
    public static void lowRes(Context c, boolean on) { Prefs.of(c).edit().putBoolean(K_RES, on).apply(); }
    /** 30 fps while it lasts, for a game that keeps its speed at 30 */
    public static boolean cap30(Context c) { return Prefs.of(c).getBoolean(K_CAP, true); }
    public static void cap30(Context c, boolean on) { Prefs.of(c).edit().putBoolean(K_CAP, on).apply(); }
    /** A docked game goes to Handheld mode while it lasts: many games pause or open a notice then, so it is the player's to turn on */
    public static boolean handheld(Context c) { return Prefs.of(c).getBoolean(K_HANDHELD, false); }
    public static void handheld(Context c, boolean on) { Prefs.of(c).edit().putBoolean(K_HANDHELD, on).apply(); }

    /** The host's line at a game's start: its scale while fast forward lasts. Not for a game drawn at another scale already, nor for one the scale does not suit (ResScale) */
    static void env(Context c, String id, java.util.List<String> env) { if (lowRes(c) && ResScale.plain(c, id)) env.add("DM_FF_RES=0.5"); }

    /** "3x", "2.5x" */
    public static String label(int pct) { return pct % 100 == 0 ? pct / 100 + "x" : String.format(java.util.Locale.ROOT, "%.1fx", pct / 100.0); }

    // ---- the running game (its process only)
    private static boolean on;
    private static int running = 100;              // the speed the host runs at now
    private static int undoMode = -1;              // the operation mode to go back to (1 docked), -1 none changed
    private static int undoCap = Integer.MIN_VALUE, undoLimit = Integer.MIN_VALUE, undoModeTarget = Integer.MIN_VALUE;
    private static TextView badge;
    private static Runnable changed;               // the open menu's row, refreshed when the state changes

    public static boolean on() { return on; }
    static void onChange(Runnable r) { changed = r; }

    public static void toggle(Activity a) { set(a, !on); }

    /** On or off; false when this host cannot fast-forward (a note says so) */
    public static boolean set(Activity a, boolean want) {
        if (!(a instanceof GameActivity) || want == on) return want == on;
        GameActivity g = (GameActivity) a;
        if (want) {
            int pct = speed(a);
            if (!Native.speedSet(pct)) { Native.note("Fast forward: this host cannot do it"); return false; }
            on = true; running = pct;
            boolean low = lowRes(a) && Native.ffResSet(true);
            lighten(g, handheld(a), cap30(a));
            Native.note("fast forward on: up to " + label(pct) + (low ? ", lower resolution" : "") + (handheld(a) ? ", Handheld mode" : "") + (cap30(a) ? ", 30 fps where it keeps the speed" : ""));
        } else {
            Native.speedSet(100);
            on = false; running = 100;
            Native.ffResSet(false);
            restore(g);
            Native.note("fast forward off");
        }
        showBadge(a);
        if (changed != null) changed.run();
        return true;
    }

    /** A new speed picked while fast forward is on applies at once */
    static void speedChanged(Activity a) {
        if (!on) return;
        int pct = speed(a);
        if (pct != running && Native.speedSet(pct)) running = pct;
        showBadge(a);
    }

    // Handheld mode for a docked game, and 30 fps where the game keeps its speed at 30 (its frame rate cap, or the frame limit of a game whose speed follows its rate)
    private static void lighten(GameActivity g, boolean handheld, boolean cap30) {
        String id = g.getIntent().getStringExtra("title_id");
        if (id == null) return;
        if (handheld && ScreenMode.fixed(id) == null && ScreenMode.mode(g, id) == 0 && Native.graphicsModeSet(-1, 0)) undoMode = 1;
        if (!cap30) return;
        Profile own = Profile.of(id);
        if (own != null && own.elapsedFrameStep) return;   // it steps by the time between its frames: fewer of them would only make it slower (hle_fpslock.c ff_tick)
        try {
            if (Prefs.limited(id)) {
                int stored = Prefs.paceCap(g, id), hz = Prefs.displayMaxHz(g.getDisplay());
                if (stored != FrameRateCaps.GAME_OWNED && !g.gameOwnedAtStart() && !g.fpsRestartRequired(stored)) {
                    int lim = FrameRateCaps.limitRate(stored, hz);
                    if (lim > 30) {
                        Native.fpsLimitSet(30); undoLimit = lim;
                        Profile p = Profile.of(id);
                        if (p != null && p.usesFpsModeTarget()) { Native.fpsCapSet(p.fpsModeTarget(30)); undoModeTarget = p.fpsModeTarget(FrameRateCaps.onScreen(stored, hz)); }
                    }
                }
            } else if (!Prefs.ownRate(g, id)) {
                int live = Integer.parseInt(Native.fpsCapStatus().split(" ")[0]);
                int cur = live >= 0 ? live : Prefs.fpsCap(g, id);
                if ((cur <= 0 || cur > 30) && FrameRateCaps.contains(Prefs.offeredCaps(g, id, GameActivity.liveRates()), 30)) { Native.fpsCapSet(30); undoCap = Math.max(cur, 0); }
            }
        } catch (RuntimeException e) { Native.note("fast forward: the frame rate cap stays (" + e + ")"); }
    }

    private static void restore(GameActivity g) {
        if (undoMode >= 0) { Native.graphicsModeSet(-1, undoMode); undoMode = -1; }
        if (undoLimit != Integer.MIN_VALUE) { Native.fpsLimitSet(undoLimit); undoLimit = Integer.MIN_VALUE; }
        if (undoModeTarget != Integer.MIN_VALUE) { Native.fpsCapSet(undoModeTarget); undoModeTarget = Integer.MIN_VALUE; }
        if (undoCap != Integer.MIN_VALUE) { Native.fpsCapSet(undoCap); undoCap = Integer.MIN_VALUE; }
    }

    // ---- the badge at the top of the picture while it is on
    private static void showBadge(Activity a) {
        if (!on) { if (badge != null) { badge.setVisibility(View.GONE); badge.removeCallbacks(poll); } return; }
        if (badge == null) {
            badge = new TextView(a);
            badge.setTextColor(Color.WHITE);
            badge.setTextSize(15);
            badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            float d = a.getResources().getDisplayMetrics().density;
            badge.setPadding((int) (14 * d), (int) (5 * d), (int) (14 * d), (int) (5 * d));
            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { 0x8C1A1A22, 0xA60E0E12 });
            bg.setCornerRadius(16 * d); bg.setStroke(Math.max(1, Math.round(1.2f * d)), 0xCCFFFFFF);   // SWITCHU: a white outline round a smoked pill
            badge.setBackground(bg);
            android.graphics.drawable.Drawable icon = a.getDrawable(R.drawable.su_ff);   // SWITCHU: the outlined arrows, not the emoji
            if (icon != null) { icon.setBounds(0, 0, Math.round(18 * d), Math.round(18 * d)); badge.setCompoundDrawablesRelative(icon, null, null, null); badge.setCompoundDrawablePadding(Math.round(6 * d)); }
            badge.setGravity(Gravity.CENTER_VERTICAL);
            // top left, under the build tag: the top centre is where many games keep their own HUD (DREDGE's clock). SWITCHU: top right when the stats
            // block is at the top left (MangoHUD's place, the default)
            boolean right = dev.peanuts.overlay.Hud.topLeft(a);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | (right ? Gravity.END : Gravity.START));
            lp.topMargin = (int) ((right ? 14 : 34) * d); if (right) lp.rightMargin = (int) (14 * d); else lp.leftMargin = (int) (6 * d);
            a.addContentView(badge, lp);
            badge.setFocusable(false); badge.setClickable(false);
        }
        badge.setVisibility(View.VISIBLE);
        badge.bringToFront();
        badge.removeCallbacks(poll); poll.run();
    }

    // The speed it runs at, read twice a second: under the speed asked for while the game's frames do not keep up with more
    private static final Runnable poll = new Runnable() {
        @Override public void run() {
            if (!on || badge == null) return;
            int now = Native.speedNow();
            String t = now <= 100 || now * 100 >= running * 93 ? label(running) : String.format(java.util.Locale.ROOT, "%.1fx", now / 100.0);
            if (!t.contentEquals(badge.getText())) badge.setText(t);
            badge.postDelayed(this, 500);
        }
    };

    // ---- the player's button (GameActivity.dispatchKeyEvent, before the menus)
    private static int keyCode = -1;
    private static boolean holdMode;

    /** True when e was the fast forward button's: a press toggles, or with Hold on, down starts and up ends it. Inside an open menu a button the menus move
     *  with keeps that job there */
    static boolean key(Activity a, KeyEvent e, boolean menuOpen) {
        if (keyCode < 0) { keyCode = key(a); holdMode = hold(a); }
        if (keyCode == 0 || e.getKeyCode() != keyCode || !dev.peanuts.ui.QuickButton.fromController(e)) return false;
        if (menuOpen && dev.peanuts.ui.QuickButton.moves(keyCode)) return false;
        if (e.getRepeatCount() > 0) return true;
        if (holdMode) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) set(a, true);
            else if (e.getAction() == KeyEvent.ACTION_UP) set(a, false);
        } else if (e.getAction() == KeyEvent.ACTION_DOWN) toggle(a);
        return true;
    }

    /** The settings changed in this process (the quick menu): read again */
    static void reload() { keyCode = -1; }
}

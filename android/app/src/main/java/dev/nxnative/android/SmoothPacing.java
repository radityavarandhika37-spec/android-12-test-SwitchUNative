package dev.nxnative.android;

import android.content.Context;

/**
 * SWITCHU: Smooth frame pacing, one setting for every game (Settings › Graphics › Speed, the in-game panel's Performance tab). On, the host holds the frame limit at the
 * highest rate the game keeps up with that the display shows evenly (120, 60, 40 or 30 on a 120 Hz panel), so frames do not alternate between one and two refreshes; it
 * tries the higher rate again now and then, and at once when the game clearly has room for it (hle_fpslock.c smooth_tick, fps_smooth.h). DM_FPS_SMOOTH at start, Native.fpsSmoothSet while the game runs. On by default
 */
public final class SmoothPacing {
    private SmoothPacing() {}
    private static final String KEY = "smooth_pacing";
    public static boolean on(Context c) { return Prefs.of(c).getBoolean(KEY, true); }
    public static void on(Context c, boolean on) { Prefs.of(c).edit().putBoolean(KEY, on).apply(); }
    /** Changed while a game runs: the host takes it at once */
    static void live(boolean on) { try { Native.fpsSmoothSet(on); } catch (UnsatisfiedLinkError ignored) {} }
}

package dev.peanuts.ingame;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import java.util.HashMap;
import java.util.Map;

/**
 * The in-game menus' look: upstream's grey panel, the banana-yellow focus, the peanut browns,
 * and the solid icons (res drawable/pis_*.xml from design/peanuts-native/icons, colours per state from res values/peanuts_ingame.xml). Also their motion.
 */
public final class Look {
    private Look() {}

    // The panel (SidePanel, ModsTab): the sheet, a row, a chip, text, quiet text, the yellow and the text on it
    public static final int SHEET = 0xF5202124, ROW = 0x2EFFFFFF, CHIP = 0x3DFFFFFF, TEXT = 0xFFE8EAED, QUIET = 0xFFB0B3B8;
    // SWITCHU: the highlight is SwitchUNative's accent (its two colours, a gradient where it fills), not banana yellow: YELLOW keeps its name for the code
    // that used it. Read from the launcher's palette (Studio › Colours) by accent()
    public static int YELLOW = 0xFF7C7CFF, YELLOW2 = 0xFFFF7CC8, ON_YELLOW = 0xFFFFFFFF;
    // The rail: its ground, its edge, the selected block (peanut brown); a section head (peanut tan); a line that went wrong; the scrim over the game
    public static final int RAIL = 0x40000000, RAIL_EDGE = 0x24FFFFFF, BAD = 0xFFFF9670, SCRIM = 0x52000000, HAIRLINE = 0x30FFFFFF;
    public static int PEANUT = 0xFF3A2F6E, TAN = 0xFFC9C2FF;

    /** SWITCHU: the accent of the launcher's theme (the "switchu" preferences, Studio › Colours), read once per process and again when asked */
    public static void accent(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences("switchu", Context.MODE_PRIVATE);
        YELLOW = p.getInt("acc1", 0xFF7C7CFF);
        YELLOW2 = p.getInt("acc2", 0xFFFF7CC8);
        float l = (0.2126f * android.graphics.Color.red(YELLOW) + 0.7152f * android.graphics.Color.green(YELLOW) + 0.0722f * android.graphics.Color.blue(YELLOW)) / 255f;
        ON_YELLOW = l > 0.62f ? 0xFF15161C : 0xFFFFFFFF;
        PEANUT = mix(YELLOW, 0xFF101018, 0.55f);
        TAN = mix(YELLOW, 0xFFFFFFFF, 0.55f);
    }

    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = (a >>> 24), br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = (b >>> 24);
        return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }

    public static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    /** The accent as a fill: its two colours across, rounded */
    public static GradientDrawable gradient(float radiusPx) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { YELLOW, YELLOW2 });
        d.setCornerRadius(radiusPx);
        return d;
    }

    /** The accent's ring: a faint tint of it inside, its gradient round the edge */
    public static Drawable ring(Context c, float radiusDp, float strokeDp, int tintAlpha) {
        final float d = c.getResources().getDisplayMetrics().density, r = radiusDp * d, sw = strokeDp * d;
        return new Drawable() {
            final android.graphics.Paint f = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG), s = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            final android.graphics.RectF box = new android.graphics.RectF();
            @Override public void draw(android.graphics.Canvas cv) {
                android.graphics.Rect b = getBounds();
                if (b.isEmpty()) return;
                android.graphics.LinearGradient g = new android.graphics.LinearGradient(b.left, b.top, b.right, b.bottom, YELLOW, YELLOW2, android.graphics.Shader.TileMode.CLAMP);
                box.set(b.left + sw / 2, b.top + sw / 2, b.right - sw / 2, b.bottom - sw / 2);
                f.setShader(g); f.setAlpha(tintAlpha); cv.drawRoundRect(box, r, r, f);
                s.setShader(g); s.setStyle(android.graphics.Paint.Style.STROKE); s.setStrokeWidth(sw); cv.drawRoundRect(box, r, r, s);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(android.graphics.ColorFilter cf) {}
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    /** The solid icons' colours: REST (the rail, not selected), SELECTED (the selected tab), MENU (the game menu's rows, the back button) */
    public enum Ink {
        REST("PeanutsSolidRest"), SELECTED("PeanutsSolidSelected"), MENU("PeanutsSolidMenu");
        final String style;
        Ink(String style) { this.style = style; }
    }

    private static final Map<String, Integer> IDS = new HashMap<>();
    private static final Map<Ink, Resources.Theme> THEMES = new HashMap<>();

    private static int id(Context c, String name, String type) {
        String key = type + "/" + name;
        Integer v = IDS.get(key);
        if (v == null) { v = c.getResources().getIdentifier(name, type, c.getPackageName()); IDS.put(key, v); }
        return v;
    }

    /** The solid icon named (bolt, cheats, ...: pis_<name>) in these colours, at its own 24 dp; null when this build has none */
    public static Drawable icon(Context c, String name, Ink ink) {
        int d = id(c, "pis_" + name.replace('-', '_'), "drawable");
        if (d == 0) return null;
        Resources.Theme t = THEMES.get(ink);
        if (t == null) {
            int s = id(c, ink.style, "style");
            if (s == 0) return null;
            t = c.getResources().newTheme();
            t.setTo(c.getTheme());
            t.applyStyle(s, true);
            THEMES.put(ink, t);
        }
        try { return c.getResources().getDrawable(d, t).mutate(); } catch (Resources.NotFoundException e) { return null; }
    }

    public static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    public static GradientDrawable round(int fill, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        return d;
    }

    /** The controller's focus: the panel's own frame (SidePanel.focusMoved), a yellow ring with a light yellow tint, here with the row's corners */
    public static Drawable focus(Context c, float radiusDp) { return ring(c, radiusDp, 2.5f, 0x2E); }

    // ---- Motion: calm, no overshoot. In with a long deceleration, out a little quicker, accelerating ----
    public static final int OPEN_MS = 240, CLOSE_MS = 180, TAB_OUT_MS = 60, TAB_IN_MS = 100, BLOCK_MS = 160;
    /** The bottom screen's menu: up from the bottom edge, back down */
    public static final int UP_MS = 280, DOWN_MS = 220;
    public static final Interpolator OUT = new PathInterpolator(0.2f, 0f, 0f, 1f), IN = new PathInterpolator(0.3f, 0f, 1f, 1f);

    /**
     * A global focus listener that stays with v from window to window. One added while v has no window is kept by the first window it joins only: the bottom
     * screen's menu goes into a new window (BottomScreen) at each opening, and from the second opening its focus frame, the rail's tab switching and the
     * focus ticks were gone. Here it is taken off the window v leaves and put on each window v joins
     */
    public static void focusListener(android.view.View v, android.view.ViewTreeObserver.OnGlobalFocusChangeListener l) {
        v.getViewTreeObserver().addOnGlobalFocusChangeListener(l);
        v.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(android.view.View x) {
                android.view.ViewTreeObserver o = x.getViewTreeObserver();
                o.removeOnGlobalFocusChangeListener(l);   // the first window has it already (merged from the detached view's own)
                o.addOnGlobalFocusChangeListener(l);
            }

            @Override public void onViewDetachedFromWindow(android.view.View x) { x.getViewTreeObserver().removeOnGlobalFocusChangeListener(l); }
        });
    }
}

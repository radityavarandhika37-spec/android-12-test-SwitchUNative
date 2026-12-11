package dev.switchu;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.VectorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import dev.nxnative.android.R;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Peanuts Native's own pages (Settings, a game's settings, Builds, the first-run setup) in SwitchUNative's look, without changing their code: each of
 * Peanuts' fifteen colours (bn_*) maps to SwitchU's palette wherever it shows (a background's fill, a text, an icon's tint). Cards become frosted glass over
 * SwitchU's backdrop, banana yellow the accent gradient, its icons the theme's ink. The pass runs again whenever Peanuts lays its page out anew.
 */
final class Skin {
    private Skin() {}

    private enum Role { PAGE, CARD, RIM, TINT, WARN_TINT, BAD_TINT, ACCENT_FILL, ON_ACCENT, TEXT, SUB, ACCENT, GOOD, ON_GOOD, BAD }

    private static final Map<Integer, Role> FILL = new HashMap<>(), INK = new HashMap<>();
    private static final WeakHashMap<Drawable, Boolean> done = new WeakHashMap<>();
    private static boolean on;

    private static void table(Context c) {
        FILL.clear(); INK.clear();
        Object[][] t = {
            { R.color.bn_bg, Role.PAGE, Role.TEXT }, { R.color.bn_card, Role.CARD, Role.TEXT }, { R.color.bn_card_stroke, Role.RIM, Role.SUB },
            { R.color.bn_tint, Role.TINT, Role.ACCENT }, { R.color.bn_warn_tint, Role.WARN_TINT, Role.TEXT }, { R.color.bn_danger_tint, Role.BAD_TINT, Role.BAD },
            { R.color.bn_banana, Role.ACCENT_FILL, Role.ACCENT }, { R.color.bn_banana_deep, Role.ACCENT_FILL, Role.ACCENT }, { R.color.bn_on_banana, Role.ON_ACCENT, Role.ON_ACCENT },
            { R.color.bn_text, Role.TEXT, Role.TEXT }, { R.color.bn_text_2, Role.SUB, Role.SUB }, { R.color.bn_accent, Role.ACCENT, Role.ACCENT },
            { R.color.bn_leaf, Role.GOOD, Role.GOOD }, { R.color.bn_on_leaf, Role.ON_GOOD, Role.ON_GOOD }, { R.color.bn_danger, Role.BAD, Role.BAD },
        };
        for (Object[] r : t) {
            int col = c.getColor((Integer) r[0]);
            FILL.putIfAbsent(col, (Role) r[1]);
            INK.putIfAbsent(col, (Role) r[2]);
        }
    }

    private static int fill(Role r) {
        switch (r) {
            case PAGE: return Su.alpha(Su.Pal.BG, 0x55);
            case CARD: return Su.Pal.light ? 0xB8FFFFFF : 0xB0242733;
            case RIM: return Su.Pal.light ? 0x66FFFFFF : 0x26FFFFFF;
            case TINT: return Su.alpha(Su.Pal.ACC1, 0x2A);
            case WARN_TINT: return Su.alpha(Su.Pal.WARN, 0x33);
            case BAD_TINT: return Su.alpha(Su.Pal.BAD, 0x2A);
            case GOOD: return Su.Pal.GOOD;
            case BAD: return Su.Pal.BAD;
            default: return ink(r);
        }
    }

    private static int ink(Role r) {
        switch (r) {
            case TEXT: return Su.Pal.TEXT;
            case SUB: return Su.Pal.SUB;
            case ACCENT: return Su.Pal.light ? Su.mix(Su.Pal.ACC1, 0xFF000000, 0.15f) : Su.Pal.ACC1;
            case ON_ACCENT: return Su.Pal.onAccent();
            case GOOD: return Su.Pal.GOOD;
            case ON_GOOD: return 0xFFFFFFFF;
            case BAD: return Su.Pal.BAD;
            default: return Su.Pal.TEXT;
        }
    }

    /** Peanuts' frame shows a page: skin it now and whenever it is laid out again */
    static void install(View frame, View bananas) {
        Context c = frame.getContext();
        on = Su.prefs(c).getBoolean("skin_peanuts", true);
        if (!on) { if (bananas != null) bananas.setVisibility(View.VISIBLE); return; }
        table(c);
        done.clear();
        if (bananas != null) bananas.setVisibility(View.GONE);   // SwitchU's backdrop behind Peanuts' pages
        if (frame.getTag(R.id.su_skin) == null) {
            Runnable pass = () -> { if (on && frame.isShown()) walk(frame, false); };
            ViewTreeObserver.OnGlobalLayoutListener l = () -> { frame.removeCallbacks(pass); frame.post(pass); };
            frame.getViewTreeObserver().addOnGlobalLayoutListener(l);
            frame.getViewTreeObserver().addOnGlobalFocusChangeListener((o, n) -> { frame.removeCallbacks(pass); frame.post(pass); });
            frame.setTag(R.id.su_skin, l);
        }
        walk(frame, false);
    }

    /** Studio changed the palette: everything is mapped anew from Peanuts' own colours (the views keep theirs until Peanuts draws its page again) */
    static void restyle(Context c) { table(c); done.clear(); }

    private static void walk(View v, boolean onAccent) {
        if (v.isFocusable() && !(v instanceof android.widget.EditText)) v.setTag(R.id.su_target, Boolean.TRUE);   // one highlight for Peanuts' controls too (Halo; PadFocus skips them)
        boolean acc = skinBackground(v) || onAccent;
        if (v instanceof TextView) text((TextView) v, acc);
        if (v instanceof ImageView) image((ImageView) v, acc);
        if (v instanceof CompoundButton) {
            ((CompoundButton) v).setButtonTintList(ColorStateList.valueOf(Su.Pal.ACC1));
        }
        if (v instanceof android.widget.Switch) {
            android.widget.Switch s = (android.widget.Switch) v;
            s.setThumbTintList(new ColorStateList(new int[][] { { android.R.attr.state_checked }, {} }, new int[] { Su.Pal.ACC1, 0xFFFFFFFF }));
            s.setTrackTintList(new ColorStateList(new int[][] { { android.R.attr.state_checked }, {} }, new int[] { Su.alpha(Su.Pal.ACC1, 0x88), Su.Pal.light ? 0xFFC9CBD8 : 0xFF3A3E4C }));
        }
        if (v instanceof ProgressBar) {
            ProgressBar p = (ProgressBar) v;
            p.setProgressTintList(ColorStateList.valueOf(Su.Pal.ACC1));
            p.setIndeterminateTintList(ColorStateList.valueOf(Su.Pal.ACC1));
        }
        Drawable fg = v.getForeground();
        if (fg != null && !done.containsKey(fg) && isIcon(fg)) { fg.mutate().setTint(acc ? Su.Pal.onAccent() : Su.Pal.TEXT); done.put(fg, true); }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), acc);
        }
    }

    private static boolean isIcon(Drawable d) {
        while (d instanceof DrawableWrapper) d = ((DrawableWrapper) d).getDrawable();
        return d instanceof VectorDrawable;
    }

    /** The view's background in SwitchU's colours; true when it is the accent (text on it then reads in the accent's ink) */
    private static boolean skinBackground(View v) {
        Drawable d = v.getBackground();
        if (d == null || d instanceof GlassDrawable) return false;
        if (glassCard(v, d)) return false;
        Role r = skin(d, v);
        return r == Role.ACCENT_FILL || r == Role.GOOD;
    }

    /** A card of Peanuts' (bn_card, plain or under a ripple) becomes liquid glass; true when it did */
    private static boolean glassCard(View v, Drawable d) {
        Drawable shape = d instanceof RippleDrawable && ((RippleDrawable) d).getNumberOfLayers() > 0 ? ((RippleDrawable) d).getDrawable(0) : d;
        if (!(shape instanceof GradientDrawable)) return false;
        GradientDrawable g = (GradientDrawable) shape;
        ColorStateList cs = g.getColor();
        if (cs == null || FILL.get(cs.getDefaultColor()) != Role.CARD) return false;
        float[] radii = null;
        try { radii = g.getCornerRadii(); } catch (Throwable ignored) {}
        if (radii == null) radii = GlassDrawable.radii(g.getCornerRadius());
        GlassDrawable glass = new GlassDrawable(v, radii);
        if (d instanceof RippleDrawable) {
            GradientDrawable mask = new GradientDrawable();
            mask.setColor(0xFF000000);
            mask.setCornerRadii(radii);
            v.setBackground(new RippleDrawable(ColorStateList.valueOf(Su.alpha(Su.Pal.ACC1, 0x40)), glass, mask));
        } else v.setBackground(glass);
        return true;
    }

    private static Role skin(Drawable d, View v) {
        if (d instanceof GlassDrawable) return null;
        if (d instanceof RippleDrawable) {
            RippleDrawable rd = (RippleDrawable) d;
            if (!done.containsKey(rd)) { rd.setColor(ColorStateList.valueOf(Su.alpha(Su.Pal.ACC1, 0x40))); done.put(rd, true); }
            Role best = null;
            for (int i = 0; i < rd.getNumberOfLayers(); i++) { Role r = skin(rd.getDrawable(i), v); if (r != null) best = r; }
            return best;
        }
        if (d instanceof LayerDrawable) {
            LayerDrawable ld = (LayerDrawable) d;
            Role best = null;
            for (int i = 0; i < ld.getNumberOfLayers(); i++) { Role r = skin(ld.getDrawable(i), v); if (r != null) best = r; }
            return best;
        }
        if (d instanceof DrawableWrapper) return skin(((DrawableWrapper) d).getDrawable(), v);
        if (d instanceof android.graphics.drawable.StateListDrawable) return d.getCurrent() == null ? null : skin(d.getCurrent(), v);
        if (d instanceof ColorDrawable) {
            ColorDrawable cd = (ColorDrawable) d;
            Role r = FILL.get(cd.getColor());
            if (r != null && !done.containsKey(cd)) { cd.mutate(); cd.setColor(fill(r)); done.put(cd, true); }
            return r;
        }
        if (d instanceof GradientDrawable) {
            GradientDrawable gd = (GradientDrawable) d;
            Object mark = done.get(gd);
            if (mark instanceof Boolean) {
                int[] gc = gd.getColors();
                if (gc != null && gc.length == 2 && gc[0] == Su.Pal.ACC1 && gc[1] == Su.Pal.ACC2) return Role.ACCENT_FILL;
                return gd.getColor() != null && gd.getColor().getDefaultColor() == Su.Pal.ACC1 ? Role.ACCENT_FILL : null;
            }
            ColorStateList cs = gd.getColor();
            if (cs == null) return null;
            Role r = FILL.get(cs.getDefaultColor());
            if (r == null) return null;
            gd.mutate();
            if (r == Role.ACCENT_FILL) {
                gd.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);   // the accent's gradient where Peanuts had banana yellow
                gd.setColors(new int[] { Su.Pal.ACC1, Su.Pal.ACC2 });
            } else {
                gd.setColor(fill(r));
                if (r == Role.CARD) gd.setStroke(Su.dp(v.getContext(), 1), fill(Role.RIM));
            }
            done.put(gd, true);
            return r;
        }
        return null;
    }

    private static void text(TextView t, boolean onAccent) {
        Role r = INK.get(t.getCurrentTextColor());
        if (r != null) t.setTextColor(onAccent && (r == Role.TEXT || r == Role.ACCENT || r == Role.ON_ACCENT) ? Su.Pal.onAccent() : ink(r));
        if (r == Role.SUB && !onAccent && t.isAllCaps() && t.getLetterSpacing() >= 0.07f) {   // a section's heading (PUi.section): small, so a little brighter,
            int c = Su.mix(ink(Role.SUB), ink(Role.TEXT), 0.45f);                                // with a soft shadow, to read where a bright wave passes behind it
            t.setTextColor(c);
            t.setShadowLayer(Su.dp(t.getContext(), 5), 0, 0, Su.luma(c) > 0.5f ? 0x8C000000 : 0x8CFFFFFF);
        }
        ColorStateList h = t.getHintTextColors();
        Role hr = h == null ? null : INK.get(h.getDefaultColor());
        if (hr != null) t.setHintTextColor(ink(Role.SUB));
        Role lr = INK.get(t.getLinkTextColors() == null ? 0 : t.getLinkTextColors().getDefaultColor());
        if (lr != null) t.setLinkTextColor(ink(Role.ACCENT));
        for (Drawable d : t.getCompoundDrawablesRelative()) if (d != null && !done.containsKey(d) && isIcon(d)) { d.mutate().setTint(onAccent ? Su.Pal.onAccent() : Su.Pal.TEXT); done.put(d, true); }
    }

    private static void image(ImageView iv, boolean onAccent) {
        ColorStateList tl = iv.getImageTintList();
        if (tl != null) {
            Role r = INK.get(tl.getDefaultColor());
            if (r != null) iv.setImageTintList(ColorStateList.valueOf(onAccent ? Su.Pal.onAccent() : ink(r)));
            return;
        }
        Drawable d = iv.getDrawable();
        if (d != null && !done.containsKey(d) && isIcon(d)) {   // Peanuts' two-ink icons (pi_*): one ink, the theme's
            iv.setImageTintList(ColorStateList.valueOf(onAccent ? Su.Pal.onAccent() : Su.Pal.TEXT));
            done.put(d, true);
        }
    }
}

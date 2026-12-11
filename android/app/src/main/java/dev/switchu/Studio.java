package dev.switchu;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import dev.nxnative.android.R;
import dev.peanuts.ui.Library;

import java.io.File;
import java.util.List;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Studio: how SwitchU looks and behaves. Themes, the background, colours and font, Home, glass, notifications, the art sources, and About */
final class Studio extends Kit.Page implements Shell.Restylable {
    static final String PEANUTS_URL = "https://github.com/igawa6/peanuts-native";
    static final String REPO_URL = "https://github.com/aidencantcode/SwitchUNative";
    private final Activity a;
    private String section;
    private LinearLayout side, content;
    private ScrollView scroll;
    private View firstView;

    static void open(Activity a) { open(a, "themes"); }
    static void open(Activity a, String section) { Shell.push(new Studio(a, section)); }

    private Studio(Activity a, String section) { super(a); this.a = a; this.section = section; build(); }

    private SharedPreferences sp() { return Su.prefs(a); }
    @Override View first() { return firstView; }
    @Override public void restyle() { int y = scroll != null ? scroll.getScrollY() : 0; build(); scroll.post(() -> scroll.scrollTo(0, y)); }

    private static final String[][] SECTIONS = { { "themes", "Themes" }, { "background", "Background" }, { "colors", "Colours" }, { "home", "Home" }, { "glass", "Glass" },
            { "notify", "Notifications" }, { "library", "Games and saves" }, { "art", "Art sources" }, { "about", "About" } };
    private static final int[] ICONS = { R.drawable.su_palette, R.drawable.pi_picture, R.drawable.pi_prism, R.drawable.pi_view_carousel, R.drawable.pi_layers,
            R.drawable.pi_sound, R.drawable.pi_folder_games, R.drawable.pi_download, R.drawable.pi_info };

    private void build() {
        removeAllViews();
        Context c = a;
        setBackgroundColor(Su.alpha(Su.Pal.BG, 0xB8));
        LinearLayout row = Su.row(c);
        row.setGravity(Gravity.TOP);
        Glass sg = new Glass(c).reading();
        sg.radius(30);
        sg.setOrientation(LinearLayout.VERTICAL);
        sg.setPadding(Su.dp(c, 10), Su.dp(c, 18), Su.dp(c, 10), Su.dp(c, 18));
        TextView brand = Su.text(c, "Studio", 26, Su.Pal.ACC1, Su.TITLE);
        brand.setPadding(Su.dp(c, 12), 0, 0, Su.dp(c, 14));
        sg.addView(brand);
        ScrollView ss = new ScrollView(c);
        ss.setVerticalScrollBarEnabled(false);
        side = Su.col(c);
        ss.addView(side);
        sg.addView(ss, Su.ll(Su.MATCH, 0, 1));
        LinearLayout.LayoutParams sl = Su.ll(Su.dp(c, 210), Su.MATCH);
        sl.setMargins(Su.dp(c, 14), Su.dp(c, 14), 0, Su.dp(c, 14));
        row.addView(sg, sl);
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        content = Su.col(c);
        content.setPadding(Su.dp(c, 24), Su.dp(c, 18), Su.dp(c, 24), Su.dp(c, 60));
        content.setClipChildren(false);
        scroll.addView(content);
        row.addView(scroll, Su.ll(0, Su.MATCH, 1));
        addView(row, Su.fl(Su.MATCH, Su.MATCH, Gravity.TOP));
        FrameLayout.LayoutParams hl = Su.fl(Su.WRAP, Su.WRAP, Gravity.BOTTOM | Gravity.END);
        hl.setMargins(0, 0, Su.dp(c, 18), Su.dp(c, 14));
        addView(Kit.hints(c, "B", "Back", (Runnable) Shell::pop), hl);
        sideItems();
        fill();
    }

    private void sideItems() {
        side.removeAllViews();
        for (int i = 0; i < SECTIONS.length; i++) {
            String key = SECTIONS[i][0];
            boolean on = key.equals(section);
            LinearLayout r = Su.row(a);
            r.setPadding(Su.dp(a, 12), Su.dp(a, 11), Su.dp(a, 12), Su.dp(a, 11));
            r.setBackground(on ? Su.tonal(Su.dp(a, 18)) : Su.round(0, Su.dp(a, 18)));
            r.addView(Su.icon(a, ICONS[i], on ? Su.Pal.accentInk() : Su.Pal.TEXT, 21));
            TextView t = Su.text(a, SECTIONS[i][1], 14.5f, on ? Su.Pal.accentInk() : Su.Pal.TEXT, Su.BOLD);
            t.setPadding(Su.dp(a, 12), 0, 0, 0);
            r.addView(t);
            r.setOnClickListener(v -> { if (!key.equals(section)) { section = key; Su.tick(v); sideItems(); fill(); scroll.scrollTo(0, 0); } });
            Kit.focusable(r);
            Su.pressable(r);
            LinearLayout.LayoutParams lp = Su.ll(Su.MATCH, Su.WRAP);
            lp.bottomMargin = Su.dp(a, 5);
            side.addView(r, lp);
            if (on) firstView = r;
        }
    }

    private void head(String title, String sub) {
        content.addView(Su.title(a, title, 26));
        if (sub != null) { TextView t = Su.body(a, sub, 13.5f); t.setPadding(0, Su.dp(a, 6), 0, Su.dp(a, 4)); content.addView(t); }
    }

    private Glass card() {
        Glass g = Kit.card(a);
        g.setPadding(Su.dp(a, 8), Su.dp(a, 8), Su.dp(a, 8), Su.dp(a, 8));
        LinearLayout.LayoutParams lp = Su.ll(Su.MATCH, Su.WRAP);
        lp.topMargin = Su.dp(a, 6);
        content.addView(g, lp);
        return g;
    }

    /** A row of choices; the chosen one in the accent */
    private View choices(String[] keys, String[] names, String now, java.util.function.Consumer<String> pick) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        LinearLayout r = Su.row(a);
        r.setPadding(Su.dp(a, 10), Su.dp(a, 6), Su.dp(a, 10), Su.dp(a, 10));
        for (int i = 0; i < keys.length; i++) {
            String k = keys[i];
            TextView t = Kit.chip(a, names[i], k.equals(now), () -> pick.accept(k));
            LinearLayout.LayoutParams lp = Su.ll(Su.WRAP, Su.WRAP); lp.rightMargin = Su.dp(a, 8);
            r.addView(t, lp);
        }
        hs.addView(r);
        return hs;
    }

    private TextView label(String s) { TextView t = Su.text(a, s, 14.5f, Su.Pal.TEXT, Su.BOLD); t.setPadding(Su.dp(a, 12), Su.dp(a, 10), 0, Su.dp(a, 2)); return t; }

    private void set(String k, String v) { sp().edit().putString(k, v).apply(); Shell.restyle(); }
    private void set(String k, boolean v) { sp().edit().putBoolean(k, v).apply(); Shell.restyle(); }
    private void set(String k, int v) { sp().edit().putInt(k, v).apply(); }

    private void fill() {
        content.removeAllViews();
        switch (section) {
            case "themes": themes(); break;
            case "background": background(); break;
            case "colors": colors(); break;
            case "home": home(); break;
            case "glass": glass(); break;
            case "notify": notifications(); break;
            case "art": art(); break;
            case "library": library(); break;
            default: about();
        }
        for (int i = 0; i < content.getChildCount(); i++) Su.popIn(content.getChildAt(i), Math.min(i, 8) * 35L);
    }

    // ---- Themes ----

    private void themes() {
        head("Themes", "A background, its colours and the accent together. Change any part of it after.");
        String now = sp().getString("theme_key", "cloud");
        LinearLayout row = null;
        int per = Math.max(2, (getResources().getDisplayMetrics().widthPixels - Su.dp(a, 300)) / Su.dp(a, 196));
        for (Backdrop.Theme t : Backdrop.THEMES) {
            if (row == null || row.getChildCount() >= per) { row = Su.row(a); row.setClipChildren(false); row.setPadding(0, Su.dp(a, 8), 0, Su.dp(a, 4)); content.addView(row); }
            LinearLayout one = Su.col(a);
            FrameLayout sw = new FrameLayout(a);
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { t.base, Su.mix(t.base, t.c2, 0.55f), Su.mix(t.base, t.c3, 0.7f) });
            g.setCornerRadius(Su.dp(a, 20));
            if (t.key.equals(now)) g.setStroke(Su.dp(a, 3), t.acc1);
            sw.setBackground(g);
            sw.setElevation(Su.dp(a, 4));
            LinearLayout dots = Su.row(a);
            for (int col : new int[] { t.acc1, t.acc2, t.c1 }) { View d = new View(a); d.setBackground(Su.round(col, Su.dp(a, 9), 0xFFFFFFFF, Su.dp(a, 2))); LinearLayout.LayoutParams lp = Su.ll(Su.dp(a, 18), Su.dp(a, 18)); lp.rightMargin = Su.dp(a, 5); dots.addView(d, lp); }
            FrameLayout.LayoutParams dl = Su.fl(Su.WRAP, Su.WRAP, Gravity.BOTTOM | Gravity.START);
            dl.setMargins(Su.dp(a, 12), 0, 0, Su.dp(a, 12));
            sw.addView(dots, dl);
            TextView mode = Su.text(a, t.light ? "Light" : "Dark", 11, t.light ? 0xFF22232B : 0xFFF1F2F7, Su.BOLD);
            FrameLayout.LayoutParams ml = Su.fl(Su.WRAP, Su.WRAP, Gravity.TOP | Gravity.END);
            ml.setMargins(0, Su.dp(a, 10), Su.dp(a, 12), 0);
            sw.addView(mode, ml);
            one.addView(sw, Su.ll(Su.dp(a, 180), Su.dp(a, 104)));
            TextView n = Su.text(a, t.label, 14, Su.Pal.TEXT, Su.BOLD);
            n.setPadding(Su.dp(a, 4), Su.dp(a, 8), 0, 0);
            one.addView(n);
            sw.setOnClickListener(v -> { Backdrop.apply(a, t); Shell.restyle(); Notify.show(a, t.label + " theme", "Your background, colours and glass changed with it", R.drawable.su_palette); });
            Su.pressable(sw);
            Kit.focusable(sw);
            LinearLayout.LayoutParams lp = Su.ll(Su.WRAP, Su.WRAP);
            lp.rightMargin = Su.dp(a, 16);
            row.addView(one, lp);
        }
    }

    // ---- Background ----

    private void background() {
        head("Background", "Behind Home, the Store, Studio and Settings. Your own picture, GIF or video stays in the app (a copy), so the original can go.");
        String type = sp().getString("bg_type", "anim");
        Glass k = card();
        k.addView(label("Kind"));
        k.addView(choices(new String[] { "anim", "image", "gif", "video" }, new String[] { "Animated", "Picture", "GIF", "Video" }, type, v -> {
            if ("anim".equals(v)) { BgAccent.restore(a); set("bg_type", "anim"); }
            else pickBackground(v);
        }));
        if (!"anim".equals(type)) {
            k.addView(Kit.line(a, R.drawable.pi_picture, "Choose another", new File(sp().getString("bg_path", "")).getName(), null, () -> pickBackground(type)));
            k.addView(Kit.slider(a, "Dim", 0, 80, sp().getInt("bg_dim", 30), v -> v + "%", v -> { set("bg_dim", v); later(); }));
            k.addView(Kit.toggleLine(a, R.drawable.pi_prism, "Accent from the background", "Buttons, rings and glows take its colours. Off: your own accent", BgAccent.on(a), v -> {
                sp().edit().putBoolean(BgAccent.PREF, v).apply();
                if (v) BgAccent.apply(a); else { BgAccent.restore(a); Shell.restyle(); }
            }));
        } else {
            k.addView(label("Style"));
            k.addView(choices(Backdrop.STYLES, Backdrop.STYLE_NAMES, sp().getString("bg_style", "dots"), v -> set("bg_style", v)));
            k.addView(Kit.slider(a, "Speed", 10, 300, sp().getInt("bg_speed", 100), v -> v + "%", v -> { set("bg_speed", v); later(); }));
            k.addView(Kit.toggleLine(a, R.drawable.pi_motion, "Moving", "Off: a still picture of it (saves a little battery)", sp().getBoolean("bg_anim", true), v -> set("bg_anim", v)));
            k.addView(Kit.toggleLine(a, R.drawable.pi_prism, "Colours from the accent", "The background's colours follow Colours › Accent", sp().getBoolean("bg_link", false), v -> set("bg_link", v)));
        }
        k.addView(Kit.toggleLine(a, R.drawable.pi_motion, "Fireflies", "Tiny shiny lights in the accent's colours, drifting over the background", sp().getBoolean("fireflies", true), v -> set("fireflies", v)));
        k.addView(Kit.toggleLine(a, R.drawable.pi_prism, "Glow", "A soft glow of the accent breathing over the background", sp().getBoolean("bg_glow", true), v -> set("bg_glow", v)));
        k.addView(Kit.toggleLine(a, R.drawable.pi_motion, "Intro when the app starts", "Glass and colour, then the app; a tap skips it", sp().getBoolean("intro", true), v -> set("intro", v)));
        k.addView(Kit.toggleLine(a, R.drawable.pi_gauge, "Smoother, 60 updates a second", "Off: 30, lighter on the battery", sp().getBoolean("bg_60", false), v -> set("bg_60", v)));
        k.addView(Kit.line(a, R.drawable.pi_motion, "Preview the shader screen", "The glass cubes a game shows while its shaders are prepared", null, () -> previewPrepare(a)));
    }

    /** The shader preparation's screen (dev.peanuts.ui.PrepareCover) over the app, its count running up in 12 s; Close or Play anyway ends it */
    static void previewPrepare(android.app.Activity a) {
        android.view.ViewGroup root = (android.view.ViewGroup) a.getWindow().getDecorView();
        final android.view.View[] cover = new android.view.View[1];
        final boolean[] over = new boolean[1];
        Runnable end = () -> { if (over[0]) return; over[0] = true; cover[0].animate().alpha(0f).setDuration(300).withEndAction(() -> root.removeView(cover[0])).start(); };
        dev.peanuts.ui.PrepareCover pc = new dev.peanuts.ui.PrepareCover(a, null, "Preview", null, end, end);
        cover[0] = pc;
        root.addView(pc, new android.widget.FrameLayout.LayoutParams(-1, -1));
        final int total = 2400;
        final long start = android.os.SystemClock.uptimeMillis();
        pc.post(new Runnable() {
            @Override public void run() {
                if (over[0]) return;
                long ms = android.os.SystemClock.uptimeMillis() - start;
                pc.set((int) Math.min(total, total * ms / 12000), total);
                if (ms < 13500) pc.postDelayed(this, 150); else end.run();
            }
        });
    }

    private Runnable restyleLater;
    private void later() { if (restyleLater != null) Su.UI.removeCallbacks(restyleLater); restyleLater = Shell::restyle; Su.UI.postDelayed(restyleLater, 350); }

    private void pickBackground(String kind) {
        String mime = "video".equals(kind) ? "video/*" : "gif".equals(kind) ? "image/gif" : "image/*";
        Shell.pick(mime, false, uris -> {
            Notify.show(a, "Setting your background", "Copying it into the app", R.drawable.pi_picture);
            Su.IO.execute(() -> {
                File out = new File(Su.dir(a), "background-" + System.currentTimeMillis() + ("video".equals(kind) ? ".mp4" : "gif".equals(kind) ? ".gif" : ".img"));
                boolean ok = copy(uris.get(0), out);
                Su.UI.post(() -> {
                    if (!ok) { Notify.show(a, "That file could not be read", null, R.drawable.pi_warning); return; }
                    String old = sp().getString("bg_path", "");
                    sp().edit().putString("bg_type", kind).putString("bg_path", out.getPath()).apply();
                    if (!old.isEmpty() && !old.equals(out.getPath())) new File(old).delete();
                    Shell.restyle();
                    if (BgAccent.on(a)) BgAccent.apply(a);
                    Notify.show(a, "New background", out.getName().endsWith(".mp4") ? "Your video plays muted, on a loop" : "Dim it in Studio › Background", R.drawable.pi_picture);
                });
            });
        });
    }

    private boolean copy(Uri u, File out) {
        try (InputStream in = a.getContentResolver().openInputStream(u); OutputStream o = new FileOutputStream(out)) {
            if (in == null) return false;
            byte[] b = new byte[1 << 16];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return true;
        } catch (Exception e) { out.delete(); return false; }
    }

    // ---- Colours ----

    private static final int[] SWATCHES = { 0xFF8B7CFF, 0xFF7C7CFF, 0xFF5BC8FF, 0xFF35B6FF, 0xFF2CC79A, 0xFF48D17A, 0xFFFFD166, 0xFFFFB443, 0xFFFF7A45, 0xFFFF5C6C,
            0xFFFF7CC8, 0xFFF15BB5, 0xFFB57CFF, 0xFF00F5D4, 0xFFFFFFFF, 0xFF22232B };

    private void colors() {
        head("Colours", "The accent lights what is selected: the ring round a tile, buttons, the glow of notifications.");
        Glass k = card();
        k.addView(label("Mode"));
        k.addView(choices(new String[] { "light", "dark" }, new String[] { "Light", "Dark" }, sp().getString("theme", "light"), v -> {
            sp().edit().putString("theme", v).putString("theme_key", "custom").apply();
            if (!sp().contains("bg_base") || true) sp().edit().putInt("bg_base", "dark".equals(v) ? 0xFF101219 : 0xFFF1F2F7).apply();
            Shell.restyle();
        }));
        for (int which = 1; which <= 2; which++) {
            String key = "acc" + which;
            k.addView(label(which == 1 ? "Accent" : "Second accent (gradients)"));
            HorizontalScrollView hs = new HorizontalScrollView(a);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout r = Su.row(a);
            r.setPadding(Su.dp(a, 10), Su.dp(a, 6), Su.dp(a, 10), Su.dp(a, 10));
            int now = sp().getInt(key, which == 1 ? Su.Pal.ACC1 : Su.Pal.ACC2);
            for (int col : SWATCHES) {
                View d = new View(a);
                d.setBackground(Su.round(col, Su.dp(a, 17), col == now ? Su.Pal.TEXT : Su.Pal.DIV, Su.dp(a, col == now ? 3 : 1)));
                d.setOnClickListener(v -> { BgAccent.chosen(sp().edit().putInt(key, col).putString("theme_key", "custom")).apply(); Shell.restyle(); });
                Su.pressable(d);
                Kit.focusable(d);
                LinearLayout.LayoutParams lp = Su.ll(Su.dp(a, 34), Su.dp(a, 34)); lp.rightMargin = Su.dp(a, 10);
                r.addView(d, lp);
            }
            TextView more = Kit.chip(a, "Custom…", false, () -> Shell.push(new Wheel(a, key, now)));
            r.addView(more);
            hs.addView(r);
            k.addView(hs);
        }

        // the controller's highlight: its own colour (or the accent's, a turning gradient, the rainbow), thickness and glow
        Glass h = card();
        h.addView(Kit.section(a, "Selection highlight"));
        h.addView(label("Colour"));
        h.addView(Kit.toggleLine(a, R.drawable.pi_prism, "Glass highlight", "A ring of glass in the colour below; off, a plain line", sp().getBoolean("hl_glass", true), v -> set("hl_glass", v)));
        String mode = sp().getString("hl_mode", "gradient");
        h.addView(choices(new String[] { "accent", "gradient", "rainbow", "custom" }, new String[] { "Accent", "Gradient", "Rainbow", "Your colour" }, mode, v -> {
            sp().edit().putString("hl_mode", v).apply();
            if ("custom".equals(v) && !sp().contains("hl_color")) sp().edit().putInt("hl_color", Su.Pal.ACC1).apply();
            Shell.restyle();
        }));
        if ("custom".equals(mode)) {
            HorizontalScrollView hs = new HorizontalScrollView(a);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout r = Su.row(a);
            r.setPadding(Su.dp(a, 10), Su.dp(a, 6), Su.dp(a, 10), Su.dp(a, 10));
            int now = sp().getInt("hl_color", Su.Pal.ACC1);
            for (int col : SWATCHES) {
                View d = new View(a);
                d.setBackground(Su.round(col, Su.dp(a, 17), col == now ? Su.Pal.TEXT : Su.Pal.DIV, Su.dp(a, col == now ? 3 : 1)));
                d.setOnClickListener(v -> { sp().edit().putInt("hl_color", col).apply(); Shell.restyle(); });
                Su.pressable(d);
                Kit.focusable(d);
                LinearLayout.LayoutParams lp = Su.ll(Su.dp(a, 34), Su.dp(a, 34)); lp.rightMargin = Su.dp(a, 10);
                r.addView(d, lp);
            }
            r.addView(Kit.chip(a, "Custom…", false, () -> Shell.push(new Wheel(a, "hl_color", now))));
            hs.addView(r);
            h.addView(hs);
        }
        h.addView(label("Thickness"));
        h.addView(choices(new String[] { "2", "3", "5", "7" }, new String[] { "Thin", "Normal", "Thick", "Extra" }, String.valueOf(sp().getInt("hl_width", 3)), v -> {
            sp().edit().putInt("hl_width", Integer.parseInt(v)).apply(); Shell.restyle();
        }));
        h.addView(label("Glow"));
        h.addView(choices(new String[] { "0", "1", "2" }, new String[] { "Off", "Soft", "Strong" }, String.valueOf(sp().getInt("hl_glow", 1)), v -> {
            sp().edit().putInt("hl_glow", Integer.parseInt(v)).apply(); Shell.restyle();
        }));
        Glass f = card();
        boolean hasFont = new File(Su.dir(a), "font.ttf").isFile();
        f.addView(Kit.line(a, R.drawable.pi_labels, "Font", hasFont ? "Your font (a .ttf or .otf)" : "The system's. Pick a .ttf or .otf file of your own", null, () -> Shell.pick("font/ttf,font/otf,application/x-font-ttf,application/octet-stream", false, uris -> Su.IO.execute(() -> {
            boolean ok = copy(uris.get(0), new File(Su.dir(a), "font.ttf"));
            Su.UI.post(() -> { Shell.restyle(); Notify.show(a, ok ? "Font changed" : "That font could not be read", null, R.drawable.pi_labels); });
        }))));
        if (hasFont) f.addView(Kit.line(a, R.drawable.pi_undo, "Back to the system font", null, null, () -> { new File(Su.dir(a), "font.ttf").delete(); Shell.restyle(); }));
    }

    /** A colour wheel: hue round, saturation out, a slider for brightness */
    final class Wheel extends Kit.Page {
        private float h, s, v;
        Wheel(Activity act, String key, int start) {
            super(act);
            float[] hsv = new float[3];
            Color.colorToHSV(start, hsv);
            h = hsv[0]; s = hsv[1]; v = hsv[2];
            setBackgroundColor(0x88000000);
            setOnClickListener(x -> Shell.pop());
            Glass g = Kit.card(act);
            g.setClickable(true);
            g.setGravity(Gravity.CENTER_HORIZONTAL);
            g.addView(Su.title(act, "Pick a colour", 20));
            View preview = new View(act);
            WheelView w = new WheelView(act);
            wheel = w;
            Runnable upd = () -> preview.setBackground(Su.round(Color.HSVToColor(new float[] { h, s, v }), Su.dp(act, 14)));
            update = upd;
            w.onPick = (hh, ss) -> { h = hh; s = ss; upd.run(); };
            w.h = h; w.s = s;
            LinearLayout.LayoutParams wl = Su.ll(Su.dp(act, 220), Su.dp(act, 220)); wl.topMargin = Su.dp(act, 12);
            g.addView(w, wl);
            g.addView(Kit.slider(act, "Brightness", 10, 100, (int) (v * 100), x -> x + "%", x -> { v = x / 100f; upd.run(); }), Su.ll(Su.dp(act, 300), Su.WRAP));
            upd.run();
            LinearLayout r = Su.row(act);
            r.addView(preview, Su.ll(Su.dp(act, 48), Su.dp(act, 48)));
            r.addView(Su.space(act, 14, 1));
            View use = Kit.pill(act, "Use it", R.drawable.pi_check, true, () -> { BgAccent.chosen(sp().edit().putInt(key, Color.HSVToColor(new float[] { h, s, v })).putString("theme_key", "custom")).apply(); Shell.pop(); Shell.restyle(); });
            r.addView(use);
            g.addView(r);
            g.addView(Kit.hints(act, "\u2190\u2192", "Hue", null, "\u2191\u2193", "Colour", null, "L R", "Brightness", null, "A", "Use it", null), Su.ll(Su.WRAP, Su.WRAP));
            addView(g, Su.fl(Su.WRAP, Su.WRAP, Gravity.CENTER));
            first = use;
        }

        private WheelView wheel;
        private Runnable update;
        private View first;

        @Override View first() { return first; }

        /** A controller turns the wheel: left and right the hue, up and down how much colour, L and R the brightness; A uses it */
        @Override boolean key(android.view.KeyEvent e) {
            int k = e.getKeyCode();
            boolean down = e.getAction() == android.view.KeyEvent.ACTION_DOWN;
            float step = e.getRepeatCount() > 4 ? 3f : 1f;
            switch (k) {
                case android.view.KeyEvent.KEYCODE_DPAD_LEFT: if (down) h = (h + 360 - 4 * step) % 360; break;
                case android.view.KeyEvent.KEYCODE_DPAD_RIGHT: if (down) h = (h + 4 * step) % 360; break;
                case android.view.KeyEvent.KEYCODE_DPAD_UP: if (down) s = Math.min(1f, s + 0.03f * step); break;
                case android.view.KeyEvent.KEYCODE_DPAD_DOWN: if (down) s = Math.max(0f, s - 0.03f * step); break;
                case android.view.KeyEvent.KEYCODE_BUTTON_L1: if (down) v = Math.max(0.1f, v - 0.05f); break;
                case android.view.KeyEvent.KEYCODE_BUTTON_R1: if (down) v = Math.min(1f, v + 0.05f); break;
                default: return false;
            }
            if (wheel != null) { wheel.h = h; wheel.s = s; wheel.invalidate(); }
            if (update != null) update.run();
            return true;
        }
    }

    static final class WheelView extends View {
        float h, s;
        interface Pick { void pick(float h, float s); }
        Pick onPick;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        WheelView(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int hh, int ow, int oh) {
            float cx = w / 2f, cy = hh / 2f, r = Math.min(w, hh) / 2f;
            Shader hue = new SweepGradient(cx, cy, new int[] { 0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000 }, null);
            Shader sat = new RadialGradient(cx, cy, r, 0xFFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP);
            p.setShader(new ComposeShader(hue, sat, PorterDuff.Mode.SRC_OVER));
        }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy);
            c.drawCircle(cx, cy, r, p);
            double ang = Math.toRadians(h);
            float x = cx + (float) Math.cos(ang) * s * r, y = cy + (float) Math.sin(ang) * s * r;
            dot.setStyle(Paint.Style.STROKE); dot.setStrokeWidth(Su.dp(getContext(), 3)); dot.setColor(0xFFFFFFFF);
            dot.setShadowLayer(Su.dp(getContext(), 3), 0, 0, 0x80000000);
            c.drawCircle(x, y, Su.dp(getContext(), 10), dot);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy), dx = e.getX() - cx, dy = e.getY() - cy;
            h = (float) ((Math.toDegrees(Math.atan2(dy, dx)) + 360) % 360);
            s = Math.min(1f, (float) Math.hypot(dx, dy) / r);
            if (onPick != null) onPick.pick(h, s);
            invalidate();
            return true;
        }
    }

    // ---- Home ----

    private void home() {
        head("Home", null);
        Glass k = card();
        k.addView(label("Layout"));
        k.addView(choices(new String[] { "carousel", "shelf" }, new String[] { "Carousel: one row, large tiles", "Shelf: two rows" }, sp().getString("home_layout", "carousel"), v -> set("home_layout", v)));
        k.addView(Kit.slider(a, "Tile size", 70, 130, sp().getInt("tile_scale", 100), v -> v + "%", v -> { set("tile_scale", v); later(); }));
        k.addView(label("Order"));
        k.addView(choices(new String[] { "recent", "az" }, new String[] { "Last played first", "A to Z" }, sp().getString("home_sort", "recent"), v -> set("home_sort", v)));
        k.addView(Kit.toggleLine(a, R.drawable.pi_picture, "Hero art", "The selected game's art across the top", sp().getBoolean("home_hero", true), v -> set("home_hero", v)));
        k.addView(Kit.toggleLine(a, R.drawable.pi_motion, "Less motion", "No turning rings, drifting art or moving backgrounds; quick moves", sp().getBoolean("calm", false), v -> set("calm", v)));
    }

    private void glass() {
        head("Glass", "Every panel, bar and card of SwitchU, and Peanuts' pages in its look. Glass bends what is behind its edges (Android 13 and newer); Tint is a light frosted colour, cheaper; Solid, plain cards in your colours.");
        Glass k = card();
        k.addView(label("Material"));
        k.addView(choices(new String[] { "full", "lite", "off" }, new String[] { "Glass", "Tint", "Solid colour" }, Glass.mode(a), v -> set("glass", v)));
        if ("full".equals(Glass.mode(a))) {
            k.addView(Kit.slider(a, "Roughness", 0, 100, sp().getInt("glass_rough", 0), v -> v == 0 ? "Clear" : v < 35 ? v + "  ·  light frost" : v < 70 ? v + "  ·  frosted" : v + "  ·  matte", v -> { set("glass_rough", v); Glass.Look.load(a); }));
            k.addView(Kit.slider(a, "Refraction", 0, 100, sp().getInt("glass_refr", 60), v -> v == 0 ? "Flat" : String.valueOf(v), v -> { set("glass_refr", v); Glass.Look.load(a); }));
            k.addView(Kit.slider(a, "Edge light", 0, 100, sp().getInt("glass_edge", 30), v -> v == 0 ? "Off" : v < 30 ? v + "  ·  faint" : v < 65 ? v + "  ·  bright" : v + "  ·  glowing", v -> { set("glass_edge", v); Glass.Look.load(a); }));
            k.addView(Kit.slider(a, "Rainbow edges", 0, 100, sp().getInt("glass_chroma", 40), v -> v == 0 ? "Off" : v + "  ·  red and blue split at the rim, as a lens does", v -> { set("glass_chroma", v); Glass.Look.load(a); }));
        }
    }

    private void notifications() {
        head("Notifications", "A game that finished building, art that arrived, a theme that changed: a glass card at the edge of the screen.");
        Glass k = card();
        k.addView(Kit.toggleLine(a, R.drawable.pi_sound, "Show notifications", null, sp().getBoolean("notify_on", true), v -> set("notify_on", v)));
        k.addView(label("Where"));
        k.addView(choices(new String[] { "top", "bottom" }, new String[] { "Top", "Bottom" }, sp().getString("notify_pos", "top"), v -> set("notify_pos", v)));
        k.addView(label("Edge glow"));
        k.addView(choices(new String[] { "accent", "rainbow", "off" }, new String[] { "Accent", "Rainbow", "Off" }, sp().getString("notify_glow", "accent"), v -> set("notify_glow", v)));
        k.addView(label("Glass"));
        k.addView(choices(new String[] { "same", "full", "lite", "off" }, new String[] { "As the app", "Liquid", "Lite", "Off" }, sp().getString("notify_glass", "same"), v -> set("notify_glass", v)));
        k.addView(Kit.slider(a, "How long", 2, 10, sp().getInt("notify_secs", 4), v -> v + " s", v -> set("notify_secs", v)));
        k.addView(Kit.line(a, R.drawable.pi_play, "Show one now", null, null, () -> Notify.show(a, "Looking good", "This is how notifications look now", R.drawable.su_palette)));
    }

    private void art() {
        head("Art sources", "Store text, screenshots and the official pictures come from Nlib (TitleDB), by title ID, with no account. Icons, heroes and logos come from SteamGridDB with your own free API key.");
        Glass cc = card();
        long mb = Su.cacheBytes(a) >> 20;
        cc.addView(Kit.line(a, R.drawable.pi_folder, "Saved store pictures", "SwitchUNative/Cache: " + mb + " MB, so the Store opens without the network. Game info and your art picks are in SwitchUNative/Data", null,
                () -> Su.IO.execute(() -> { Su.clearCache(a); Su.UI.post(() -> { Notify.show(a, "Store pictures cleared", "They download again as the Store needs them", R.drawable.pi_folder); fill(); }); })));
        Glass k = card();
        EditText key = new EditText(a);
        key.setSingleLine(true);
        key.setHint("SteamGridDB API key");
        key.setText(Art.key(a));
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        key.setTextColor(Su.Pal.TEXT);
        key.setHintTextColor(Su.Pal.SUB);
        key.setTextSize(14);
        key.setBackground(Su.round(Su.Pal.light ? 0xE6FFFFFF : 0x33FFFFFF, Su.dp(a, 16), Su.Pal.DIV, Su.dp(a, 1)));
        key.setPadding(Su.dp(a, 14), Su.dp(a, 10), Su.dp(a, 14), Su.dp(a, 10));
        LinearLayout kr = Su.row(a);
        kr.setPadding(Su.dp(a, 10), Su.dp(a, 8), Su.dp(a, 10), Su.dp(a, 8));
        kr.addView(key, Su.ll(0, Su.WRAP, 1));
        kr.addView(Su.space(a, 10, 1));
        kr.addView(Kit.pill(a, "Save", R.drawable.pi_check, true, () -> {
            sp().edit().putString("sgdb_key", key.getText().toString().trim()).apply();
            refreshAll();
            Notify.show(a, "SteamGridDB key saved", "Fetching heroes, logos and icons for your games", R.drawable.pi_key);
        }));
        k.addView(kr);
        k.addView(Kit.line(a, R.drawable.pi_link, "Get a free key", "steamgriddb.com › Preferences › API (a free account)", null, () -> link("https://www.steamgriddb.com/profile/preferences/api")));
        k.addView(keyRow("TheGamesDB API key", Art.tgdbKey(a), v -> {
            sp().edit().putString("tgdb_key", v).apply();
            refreshAll();
            Notify.show(a, "TheGamesDB key saved", "Descriptions, screenshots and fan art for games Nlib does not know", R.drawable.pi_key);
        }));
        k.addView(Kit.line(a, R.drawable.pi_link, "TheGamesDB keys", "Asked only for games Nlib does not know, once a month: its keys allow few requests", null, () -> link("https://api.thegamesdb.net/key.php")));
        k.addView(Kit.toggleLine(a, R.drawable.pi_download, "Fetch art and info by itself", "For each game, when it first shows and every two weeks", sp().getBoolean("art_auto", true), v -> sp().edit().putBoolean("art_auto", v).apply()));
        k.addView(Kit.line(a, R.drawable.pi_update, "Fetch everything again", "Every game in your library", null, () -> { refreshAll(); Notify.show(a, "Refreshing your library's art", null, R.drawable.pi_update); }));
        k.addView(Kit.line(a, R.drawable.pi_trash, "Clear the picture cache", "Pictures download again when they show", null, () -> {
            File[] f = new File(a.getCacheDir(), "switchu-img").listFiles();
            if (f != null) for (File x : f) x.delete();
            Notify.show(a, "Picture cache cleared", null, R.drawable.pi_trash);
        }));
    }

    private LinearLayout keyRow(String hint, String value, java.util.function.Consumer<String> save) {
        EditText key = new EditText(a);
        key.setSingleLine(true);
        key.setHint(hint);
        key.setText(value);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        key.setTextColor(Su.Pal.TEXT);
        key.setHintTextColor(Su.Pal.SUB);
        key.setTextSize(14);
        key.setBackground(Su.round(Su.Pal.light ? 0xE6FFFFFF : 0x33FFFFFF, Su.dp(a, 16), Su.Pal.DIV, Su.dp(a, 1)));
        key.setPadding(Su.dp(a, 14), Su.dp(a, 10), Su.dp(a, 14), Su.dp(a, 10));
        LinearLayout kr = Su.row(a);
        kr.setPadding(Su.dp(a, 10), Su.dp(a, 8), Su.dp(a, 10), Su.dp(a, 8));
        kr.addView(key, Su.ll(0, Su.WRAP, 1));
        kr.addView(Su.space(a, 10, 1));
        kr.addView(Kit.pill(a, "Save", R.drawable.pi_check, true, () -> save.accept(key.getText().toString().trim())));
        return kr;
    }

    // ---- Games and saves ----

    private void library() {
        head("Games and saves", "Where your built games and your saves live, on this device's storage. Each in a folder named after its game.");
        Glass k = card();
        k.addView(Kit.line(a, R.drawable.pi_folder_games, "Games folder", Folders.games(a).getPath(), null, () -> Shell.pickFolder(p -> {
            if (p == null) { Notify.show(a, "Pick a folder on this device's storage", null, R.drawable.pi_warning); return; }
            Folders.useGames(a, new java.io.File(p));
            Notify.show(a, "New games folder", "Games you add now are built there", R.drawable.pi_folder_games);
            fill();
        })));
        k.addView(Kit.line(a, R.drawable.pi_pack_in, "Move my games into it", "Each game's folder that is somewhere else moves in, with everything in it", null, () -> work("Moving your games", () -> {
            List<String> moved = Folders.gather(a, Library.suGames(a));
            Su.UI.post(() -> { Library.suRescan(a); Notify.show(a, moved.isEmpty() ? "Every game is in the games folder already" : "Moved " + String.join(", ", moved), null, R.drawable.pi_folder_games); fill(); });
        })));
        Glass s = card();
        s.addView(Kit.line(a, R.drawable.pi_saves, "Saves folder", Folders.saves(a).getPath(), null, () -> Shell.pickFolder(p -> {
            if (p == null) { Notify.show(a, "Pick a folder on this device's storage", null, R.drawable.pi_warning); return; }
            moveSaves(new java.io.File(p));
        })));
        s.addView(Kit.line(a, R.drawable.pi_save_up, "Move my saves into it", "Each game's save is copied, checked, then the old copy goes. Never while a game runs", null, () -> moveSaves(Folders.saves(a))));
        s.addView(Kit.toggleLine(a, R.drawable.pi_saves, "New games save there", "A game added from now on keeps its save in the saves folder, under its name", sp().getBoolean("saves_named", true), v -> sp().edit().putBoolean("saves_named", v).apply()));
        List<String> h = Folders.history(a);
        if (!h.isEmpty()) {
            content.addView(Kit.section(a, "What moved"));
            Glass hg = card();
            for (int i = 0; i < Math.min(12, h.size()); i++) { TextView t = Su.body(a, h.get(i), 12.5f); t.setPadding(Su.dp(a, 12), Su.dp(a, 6), Su.dp(a, 12), Su.dp(a, 6)); hg.addView(t); }
        }
        content.addView(Kit.section(a, "Screen"));
        Glass sc = card();
        sc.addView(Kit.toggleLine(a, R.drawable.pi_display, "Full screen", "No status bar or navigation bar; swipe from an edge to see them", sp().getBoolean("full_screen", true), v -> { sp().edit().putBoolean("full_screen", v).apply(); Notify.show(a, "Full screen " + (v ? "on" : "off"), "Fully applies the next time the app opens", R.drawable.pi_display); }));
        sc.addView(Kit.toggleLine(a, R.drawable.pi_settings, "Settings in SwitchU's look", "Peanuts Native's own pages (Settings, a game's settings, Builds) in liquid glass and your colours", sp().getBoolean("skin_peanuts", true), v -> sp().edit().putBoolean("skin_peanuts", v).apply()));
    }

    private void moveSaves(java.io.File to) {
        work("Moving your saves", () -> {
            List<String> moved = Folders.moveSaves(a, to, Library.suGames(a));
            Su.UI.post(() -> { Notify.show(a, moved.isEmpty() ? "Saves folder set" : "Moved the saves of " + String.join(", ", moved), to.getPath(), R.drawable.pi_saves); fill(); });
        });
    }

    interface Job { void run() throws Exception; }

    /** A move off the main thread; its failure in a notification (nothing is removed before its copy is checked) */
    private void work(String what, Job j) {
        Notify.show(a, what, "One moment", R.drawable.pi_hourglass);
        Su.IO.execute(() -> {
            try { j.run(); }
            catch (Exception e) { Su.UI.post(() -> Notify.show(a, "Nothing was lost", e.getMessage(), R.drawable.pi_warning)); }
        });
    }

    private void refreshAll() { for (Library.SuGame g : Library.suGames(a)) Art.fetch(a, g.titleId, g.name, true); }

    private void about() {
        head("SwitchUNative", "Version " + dev.nxnative.android.BuildConfig.VERSION_NAME);
        Glass k = card();
        TextView t = Su.text(a, "SwitchUNative is a personal build of Peanuts Native with its own look: this Home, the Store, Studio and its notifications. "
                + "Games run through Peanuts Native's engine; the games, keys and firmware are always your own.", 14, Su.Pal.TEXT, Su.BODY);
        t.setLineSpacing(0, 1.3f);
        t.setPadding(Su.dp(a, 12), Su.dp(a, 10), Su.dp(a, 12), Su.dp(a, 10));
        k.addView(t);
        k.addView(Kit.line(a, R.drawable.pi_link, "Peanuts Native", "Who made what, every game's patches and status: " + PEANUTS_URL, null, () -> link(PEANUTS_URL)));
        k.addView(Kit.line(a, R.drawable.pi_link, "SwitchUNative on GitHub", REPO_URL, null, () -> link(REPO_URL)));
        Glass cr = card();
        TextView c2 = Su.body(a, "Thanks: Peanuts Native and Banana Native (the engine and every game profile), Nlib and TitleDB (store info), SteamGridDB (community art). "
                + "The look takes ideas from iiSU and Cocoon and its glass from DrasticRA; SwitchUNative is not affiliated with any of them.", 13);
        c2.setPadding(Su.dp(a, 12), Su.dp(a, 10), Su.dp(a, 12), Su.dp(a, 10));
        cr.addView(c2);
    }

    private void link(String url) { try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Throwable ignored) {} }

    @Override boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BUTTON_L1 || k == KeyEvent.KEYCODE_BUTTON_R1) {
            if (e.getAction() == KeyEvent.ACTION_UP) {
                int i = 0;
                for (int j = 0; j < SECTIONS.length; j++) if (SECTIONS[j][0].equals(section)) i = j;
                i += k == KeyEvent.KEYCODE_BUTTON_L1 ? -1 : 1;
                if (i >= 0 && i < SECTIONS.length) { section = SECTIONS[i][0]; sideItems(); fill(); scroll.scrollTo(0, 0); Su.tick(this); }
            }
            return true;
        }
        return false;
    }
}

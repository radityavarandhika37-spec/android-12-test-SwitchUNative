package dev.switchu;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.media.MediaPlayer;
import android.os.SystemClock;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.io.File;
import java.util.HashMap;
import java.util.Random;

/**
 * The background behind every SwitchU screen (and Peanuts' pages under them): an animated preset, or the player's own picture, GIF or video with a dim over
 * it. It drives the glass: each tick it records itself for every glass panel (Glass.Back). Ported from DrasticRA's Bg.kt.
 */
public final class Backdrop extends FrameLayout {

    /** A theme: its background style and colours, light or dark, and its accent */
    public static final class Theme {
        public final String key, label, style; public final boolean light; public final int base, c1, c2, c3, acc1, acc2;
        Theme(String key, String label, String style, boolean light, long base, long c1, long c2, long c3, long acc1, long acc2) {
            this.key = key; this.label = label; this.style = style; this.light = light;
            this.base = (int) base; this.c1 = (int) c1; this.c2 = (int) c2; this.c3 = (int) c3; this.acc1 = (int) acc1; this.acc2 = (int) acc2;
        }
    }

    public static final Theme[] THEMES = {
        // SWITCHU: the default (owner, 2026-12-11): the shader screen's glass cubes and rings of lights over the Glow waves (CubeScene)
        new Theme("cubes", "Cubes", "cubes", false, 0xFF0A0916L, 0xFF7C7CFFL, 0xFFFF7CC8L, 0xFF5BC8FFL, 0xFF7C7CFFL, 0xFFFF7CC8L),
        new Theme("glow", "Glow", "glow", false, 0xFF0A0916L, 0xFF7C7CFFL, 0xFFFF7CC8L, 0xFF5BC8FFL, 0xFF7C7CFFL, 0xFFFF7CC8L),
        new Theme("dawn", "Dawn", "glow", true, 0xFFF6F3FCL, 0xFF9C8CFFL, 0xFFFF9CD6L, 0xFF8FD8FFL, 0xFF7C7CFFL, 0xFFFF7CC8L),
        new Theme("cloud", "Cloud", "dots", true, 0xFFF1F2F7L, 0xFFA9ADC4L, 0xFFCDBBFFL, 0xFFFFC4DCL, 0xFF8B7CFFL, 0xFFFF7CC8L),
        new Theme("mint", "Mint", "dots", true, 0xFFEAF7F2L, 0xFF8FD3B8L, 0xFFB8F0DCL, 0xFFBFE6FFL, 0xFF2CC79AL, 0xFF35B6FFL),
        new Theme("aurora", "Aurora", "aurora", true, 0xFFEDEEF5L, 0xFF7C7CFFL, 0xFFB57CFFL, 0xFF5BC8FFL, 0xFF7C7CFFL, 0xFFB57CFFL),
        new Theme("aero", "Aero", "vista", true, 0xFFD8F1FFL, 0xFF2E8BFFL, 0xFF62D8FFL, 0xFF8EE05AL, 0xFF2E9BFFL, 0xFF48D17AL),
        new Theme("midnight", "Midnight", "dots", false, 0xFF101219L, 0xFF5A6280L, 0xFF5B4BB0L, 0xFF2B6CB0L, 0xFF8B7CFFL, 0xFF5BC8FFL),
        new Theme("ocean", "Ocean", "waves", false, 0xFF06182EL, 0xFF1E88E5L, 0xFF00C6FFL, 0xFF7B61FFL, 0xFF00C6FFL, 0xFF4F7CFFL),
        new Theme("ribbons", "Ribbons", "ribbons", false, 0xFF05060AL, 0xFFBFD0FFL, 0xFF7A8CFFL, 0xFFFFFFFFL, 0xFF9FB4FFL, 0xFFE8EEFFL),
        new Theme("bubbles", "Bubblegum", "bubbles", false, 0xFF0B1020L, 0xFFFF7CC8L, 0xFF7C9CFFL, 0xFF5BE0C8L, 0xFFFF7CC8L, 0xFF7C9CFFL),
        new Theme("sunset", "Sunset", "flow", false, 0xFF12081CL, 0xFFFF6A3DL, 0xFF7A3CFFL, 0xFF2F8BFFL, 0xFFFF7A45L, 0xFFB04BFFL),
        new Theme("neon", "Neon", "flow", false, 0xFF07070CL, 0xFF00F5D4L, 0xFFF15BB5L, 0xFF9B5DE5L, 0xFF00F5D4L, 0xFFF15BB5L),
    };

    public static final String[] STYLES = { "cubes", "glow", "dots", "aurora", "waves", "ribbons", "bubbles", "vista", "flow", "plain" };
    public static final String[] STYLE_NAMES = { "Cubes", "Glow", "Dots", "Aurora", "Waves", "Ribbons", "Bubbles", "Aero", "Flow", "Plain" };

    public static void apply(Context c, Theme t) {
        Su.prefs(c).edit().putString("theme_key", t.key).putString("bg_type", "anim").putString("bg_style", t.style).putInt("bg_base", t.base)
                .putInt("bgc1", t.c1).putInt("bgc2", t.c2).putInt("bgc3", t.c3).putString("theme", t.light ? "light" : "dark")
                .putInt("acc1", t.acc1).putInt("acc2", t.acc2).putBoolean(BgAccent.PREF, false).remove("acc_own1").remove("acc_own2").apply();
        Su.Pal.load(c);
    }

    // ---- The host ----

    private Anim anim;
    private CubeScene cubes;   // SWITCHU: style "cubes"
    private View cubeVeil;     // over the cubes while a page is open, so its words read clearly over them
    private boolean soft;

    /** A page shows over the backdrop (Settings, the Store's pages): the cubes step back under a veil; Home: they shine again */
    void soft(boolean on) {
        soft = on;
        if (cubeVeil == null) return;
        cubeVeil.animate().cancel();
        cubeVeil.animate().alpha(on ? 1f : 0f).setDuration(320).setUpdateListener(x -> Glass.Back.tick()).start();
    }
    private Fireflies flies;
    private Video video;
    private boolean gif, running;
    private long delayMs = 33;
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (anim != null) anim.invalidate();
            if (cubes != null) cubes.invalidate();
            if (flies != null) flies.invalidate();
            Glass.Back.tick();
            postDelayed(this, delayMs);
        }
    };

    public Backdrop(Context c) { super(c); reload(); }

    private static LayoutParams full() { return new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT); }

    public void reload() {
        removeCallbacks(ticker);
        removeAllViews();
        anim = null; cubes = null; cubeVeil = null; video = null; gif = false; flies = null;
        SharedPreferences sp = Su.prefs(getContext());
        String type = sp.getString("bg_type", "anim");
        File f = new File(sp.getString("bg_path", ""));
        boolean custom = false;
        if (("image".equals(type) || "gif".equals(type)) && f.isFile()) custom = addImage(f);
        else if ("video".equals(type) && f.isFile()) { video = new Video(getContext(), f); addView(video, full()); custom = true; }
        if (!custom && "cubes".equals(sp.getString("bg_style", "dots"))) {   // SWITCHU: the theme's colours, speed and calm as the other styles take them (Anim.configure)
            Anim cfg = new Anim(getContext()); cfg.configure(sp);
            cubes = new CubeScene(getContext(), cfg.base, cfg.c1, cfg.c2, cfg.c3);
            cubes.moving = cfg.animate; cubes.speed = cfg.speed;
            addView(cubes, full());
            cubeVeil = new View(getContext());
            cubeVeil.setBackgroundColor(Su.alpha(cfg.base, 150));
            cubeVeil.setAlpha(soft ? 1f : 0f);
            addView(cubeVeil, full());
        } else if (!custom) { anim = new Anim(getContext()); anim.configure(sp); addView(anim, full()); }
        else {
            View scrim = new View(getContext());
            scrim.setBackgroundColor(Su.alpha(Su.Pal.light ? Color.WHITE : Color.BLACK, sp.getInt("bg_dim", 30) * 255 / 100));
            addView(scrim, full());
        }
        boolean calm = sp.getBoolean("calm", false);
        Fireflies ff = new Fireflies(getContext());
        ff.flies = sp.getBoolean("fireflies", true) && !calm;
        ff.glow = sp.getBoolean("bg_glow", true) && !calm;
        ff.speed = sp.getInt("bg_speed", 100) / 100f;
        if (ff.flies || ff.glow) { flies = ff; addView(ff, full()); }
        delayMs = sp.getBoolean("bg_60", false) ? 16 : 33;
        Glass.Back.source = this;
        if (running) startTicker();
        post(Glass.Back::tick);
    }

    private boolean needsTicker() { return anim != null && anim.animate || cubes != null && cubes.moving || video != null || gif || flies != null; }

    private void startTicker() { removeCallbacks(ticker); if (needsTicker()) postDelayed(ticker, delayMs); else post(Glass.Back::tick); }

    private boolean addImage(File f) {
        ImageView iv = new ImageView(getContext());
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        try {
            Drawable d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(f), (dec, info, src) -> {
                int s = Math.max(1, info.getSize().getWidth() / 1920);
                if (s > 1) dec.setTargetSampleSize(s);
            });
            iv.setImageDrawable(d);
            if (d instanceof AnimatedImageDrawable) { ((AnimatedImageDrawable) d).setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE); ((AnimatedImageDrawable) d).start(); gif = true; }
        } catch (Throwable t) { return false; }
        addView(iv, full());
        return true;
    }

    public void pause() { running = false; removeCallbacks(ticker); if (video != null) video.pausePlayer(); }

    public void resume() { running = true; if (video != null) video.resumePlayer(); startTicker(); }

    // ---- A video, muted and looping, cropped to fill ----

    static final class Video extends TextureView implements TextureView.SurfaceTextureListener {
        private final File file;
        private MediaPlayer mp;
        private int vw, vh;

        Video(Context c, File f) { super(c); file = f; setSurfaceTextureListener(this); }

        private void fit() {
            if (vw == 0 || vh == 0 || getWidth() == 0 || getHeight() == 0) return;
            float s = Math.max(getWidth() / (float) vw, getHeight() / (float) vh);
            Matrix m = new Matrix();
            m.setScale(vw * s / getWidth(), vh * s / getHeight(), getWidth() / 2f, getHeight() / 2f);
            setTransform(m);
        }

        @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
            try {
                MediaPlayer m = new MediaPlayer();
                m.setDataSource(file.getPath());
                m.setSurface(new Surface(st));
                m.setLooping(true);
                m.setVolume(0f, 0f);
                m.setOnVideoSizeChangedListener((x, a, b) -> { vw = a; vh = b; fit(); });
                m.setOnPreparedListener(MediaPlayer::start);
                m.prepareAsync();
                mp = m;
            } catch (Throwable ignored) {}
        }
        @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { fit(); }
        @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { try { if (mp != null) mp.release(); } catch (Throwable ignored) {} mp = null; return true; }
        @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {}
        void pausePlayer() { try { if (mp != null) mp.pause(); } catch (Throwable ignored) {} }
        void resumePlayer() { try { if (mp != null) mp.start(); } catch (Throwable ignored) {} }
    }

    // ---- The animated presets (DrasticRA's AnimBg; the host's ticker redraws it) ----

    static final class Anim extends View {
        String style = "dots";
        float speed = 1f;
        boolean animate = true;
        int base, c1, c2, c3;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        private long last = SystemClock.uptimeMillis();
        private float time;
        private final HashMap<Long, RadialGradient> blobs = new HashMap<>();
        private final Path path = new Path(), ray = new Path();
        private LinearGradient[] waveSh, ribbonSh;
        private LinearGradient sky;
        private final float[] bx = new float[26], by = new float[26], br = new float[26], bs = new float[26], bp = new float[26];
        private final float[][] dotPts = new float[4][5000];
        private final int[] dotCnt = new int[4];

        Anim(Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            Random r = new Random(11);
            for (int i = 0; i < 26; i++) { bx[i] = r.nextFloat(); by[i] = r.nextFloat(); br[i] = 0.2f + r.nextFloat() * 0.8f; bs[i] = 0.4f + r.nextFloat(); bp[i] = r.nextFloat() * 6.28f; }
        }

        void configure(SharedPreferences sp) {
            style = sp.getString("bg_style", "dots");
            speed = sp.getInt("bg_speed", 100) / 100f;
            animate = sp.getBoolean("bg_anim", true) && !sp.getBoolean("calm", false);
            base = sp.getInt("bg_base", Su.Pal.BG);
            if (sp.getBoolean("bg_link", false)) { c1 = Su.Pal.ACC1; c2 = Su.Pal.ACC2; c3 = Su.mix(Su.Pal.ACC1, Su.Pal.ACC2, 0.5f); }
            else { c1 = sp.getInt("bgc1", 0xFFA9ADC4); c2 = sp.getInt("bgc2", 0xFFCDBBFF); c3 = sp.getInt("bgc3", 0xFFFFC4DC); }
            blobs.clear(); waveSh = null; ribbonSh = null; sky = null;
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); blobs.clear(); waveSh = null; ribbonSh = null; sky = null; }

        private int pick(int i) { return i % 3 == 0 ? c1 : i % 3 == 1 ? c2 : c3; }

        private void blob(Canvas c, float cx, float cy, float r, int color) {
            long key = (color & 0xFFFFFFFFL) * 100003L + (long) r;
            RadialGradient sh = blobs.get(key);
            if (sh == null) { sh = new RadialGradient(0, 0, r, color, Su.alpha(color, 0), Shader.TileMode.CLAMP); blobs.put(key, sh); }
            p.setShader(sh);
            c.save(); c.translate(cx, cy); c.drawCircle(0, 0, r, p); c.restore();
            p.setShader(null);
        }

        @Override protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            if (animate) time += Math.min(100, now - last) / 1000f * speed;
            last = now;
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            switch (style) {
                case "glow": glow(c, w, h); break;
                case "waves": waves(c, w, h); break;
                case "bubbles": bubbles(c, w, h); break;
                case "ribbons": ribbons(c, w, h); break;
                case "vista": vista(c, w, h); break;
                case "flow": flow(c, w, h); break;
                case "aurora": aurora(c, w, h); break;
                case "plain": c.drawColor(base); break;
                default: dots(c, w, h);
            }
        }

        private float sin(double x) { return (float) Math.sin(x); }
        private float cos(double x) { return (float) Math.cos(x); }

        /** Glow: glowing waves of colour over a moving mesh of the theme's colours (an AGSL shader, Fireflies.GLOW_AGSL); Aurora before Android 13 */
        private void glow(Canvas c, float w, float h) {
            android.graphics.RuntimeShader s = Fireflies.glowShader();
            if (s == null || !c.isHardwareAccelerated()) { aurora(c, w, h); return; }
            s.setFloatUniform("res", w, h);
            s.setFloatUniform("t", time);
            Fireflies.rgb(s, "base", base);
            Fireflies.rgb(s, "c1", c1);
            Fireflies.rgb(s, "c2", c2);
            Fireflies.rgb(s, "c3", c3);
            s.setFloatUniform("light", Su.luma(base) > 0.5f ? 1f : 0f);
            p.setShader(s);
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
        }

        private void aurora(Canvas c, float w, float h) {
            c.drawColor(base);
            float t = time, r = Math.max(w, h) * 0.6f; int a = Su.Pal.light ? 0x70 : 0x58;
            blob(c, w * (0.22f + 0.14f * sin(t * 0.25f)), h * (0.22f + 0.14f * cos(t * 0.21f)), r, Su.alpha(c1, a));
            blob(c, w * (0.78f + 0.14f * cos(t * 0.19f)), h * (0.35f + 0.18f * sin(t * 0.23f)), r, Su.alpha(c2, a));
            blob(c, w * (0.5f + 0.2f * sin(t * 0.17f)), h * (0.88f + 0.08f * cos(t * 0.27f)), r, Su.alpha(c3, a));
        }

        private void flow(Canvas c, float w, float h) {
            c.drawColor(base);
            float t = time, r = Math.max(w, h) * 0.62f;
            boolean dark = Color.red(base) + Color.green(base) + Color.blue(base) < 300;
            if (dark) p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
            for (int i = 0; i < 6; i++) {
                float ang = t * 0.22f + i * 1.047f;
                blob(c, w * (0.5f + 0.38f * cos(ang + i)), h * (0.5f + 0.34f * sin(ang * 1.27f + i * 0.6f)), r, Su.alpha(pick(i), dark ? 0xB0 : 0x90));
            }
            p.setXfermode(null);
        }

        private void waves(Canvas c, float w, float h) {
            c.drawColor(base);
            float t = time;
            blob(c, w * 0.85f, -h * 0.05f, Math.max(w, h) * 0.7f, Su.alpha(c1, 0x66));
            if (waveSh == null) {
                waveSh = new LinearGradient[4];
                for (int i = 0; i < 4; i++) { float y = h * (0.52f + 0.1f * i); waveSh[i] = new LinearGradient(0, y - h * 0.06f, 0, h, Su.alpha(pick(i), 0x90 - i * 0x14), Su.alpha(pick(i), 0x14), Shader.TileMode.CLAMP); }
            }
            for (int i = 0; i < 4; i++) {
                float baseY = h * (0.52f + 0.1f * i), amp = h * (0.05f + 0.012f * i), f = (float) (2 * Math.PI) / (w * (0.9f - 0.12f * i));
                path.reset(); path.moveTo(0, h);
                for (float x = 0; x <= w + 12; x += 12) path.lineTo(x, baseY + amp * sin(x * f + t * (0.6f + 0.25f * i) + i * 1.7f) + amp * 0.45f * sin(x * f * 2.1f - t * (0.4f + 0.2f * i)));
                path.lineTo(w + 12, h); path.close();
                p.setShader(waveSh[i]); c.drawPath(path, p);
            }
            p.setShader(null);
        }

        private void bubbles(Canvas c, float w, float h) {
            c.drawColor(base);
            float t = time;
            blob(c, w * 0.2f, h * 0.15f, Math.max(w, h) * 0.5f, Su.alpha(c1, 0x30));
            blob(c, w * 0.85f, h * 0.9f, Math.max(w, h) * 0.5f, Su.alpha(c2, 0x30));
            for (int i = 0; i < 26; i++) {
                float r = (5 + br[i] * 38) * d, prog = (by[i] + t * bs[i] * 0.02f) % 1f, y = h * (1.12f - prog * 1.3f), x = bx[i] * w + sin(t * 0.3f + bp[i]) * 18 * d;
                blob(c, x, y, r * 2.2f, Su.alpha(pick(i), 0x70));
                p.setColor(Su.alpha(pick(i), 0xB0)); c.drawCircle(x, y, r * 0.5f, p);
            }
        }

        private void ribbons(Canvas c, float w, float h) {
            c.drawColor(base);
            float t = time;
            blob(c, w * 0.5f, h * 0.58f, Math.max(w, h) * 0.7f, Su.alpha(c2, 0x26));
            if (ribbonSh == null) {
                ribbonSh = new LinearGradient[4];
                for (int i = 0; i < 4; i++) ribbonSh[i] = new LinearGradient(0, 0, w, 0, new int[] { Su.alpha(pick(i), 0), Su.alpha(pick(i), 0x66), Su.alpha(pick(i), 0x2A), Su.alpha(pick(i), 0) }, new float[] { 0, 0.25f, 0.7f, 1 }, Shader.TileMode.CLAMP);
            }
            for (int i = 0; i < 4; i++) {
                float y0 = h * (0.46f + 0.05f * i), amp = h * (0.07f + 0.015f * i), th = h * (0.05f + 0.02f * i), f = (float) (2 * Math.PI) / (w * (1.1f + 0.2f * i));
                path.reset(); path.moveTo(0, y0);
                for (float x = 0; x <= w + 16; x += 16) path.lineTo(x, y0 + amp * sin(x * f + t * (0.45f + 0.12f * i) + i) + amp * 0.4f * sin(x * f * 2.3f - t * 0.3f));
                for (float x = w + 16; x >= 0; x -= 16) {
                    float yy = y0 + amp * sin(x * f + t * (0.45f + 0.12f * i) + i) + amp * 0.4f * sin(x * f * 2.3f - t * 0.3f);
                    path.lineTo(x, yy + th * (0.5f + 0.5f * sin(x / w * 6 + t * 0.5f + i)));
                }
                path.close();
                p.setShader(ribbonSh[i]); c.drawPath(path, p);
            }
            p.setShader(null);
            for (int i = 0; i < 26; i++) {
                p.setColor(Su.alpha(c3, (int) (50 + 110 * (0.5f + 0.5f * sin(t * 1.3f + i * 2.1f)))));
                c.drawCircle(bx[i] * w + sin(t * 0.2f + i) * 6 * d, by[i] * h + cos(t * 0.17f + i) * 4 * d, 1.4f * d, p);
            }
        }

        private void dots(Canvas c, float w, float h) {
            c.drawColor(base);
            float t = time;
            blob(c, w * (0.12f + 0.04f * sin(t * 0.2f)), h * 0.2f, Math.max(w, h) * 0.5f, Su.alpha(c2, 0x70));
            blob(c, w * (0.9f + 0.03f * cos(t * 0.17f)), h * 0.85f, Math.max(w, h) * 0.5f, Su.alpha(c3, 0x70));
            float step = 22 * d;
            for (int k = 0; k < 4; k++) dotCnt[k] = 0;
            for (float y = step / 2; y < h; y += step)
                for (float x = step / 2; x < w; x += step) {
                    float a = 0.5f + 0.5f * sin(x * 0.012f + y * 0.008f - t * 0.9f);
                    int lv = Math.min(3, (int) (a * 3.99f)), n = dotCnt[lv];
                    if (n < 2498) { dotPts[lv][n * 2] = x; dotPts[lv][n * 2 + 1] = y; dotCnt[lv] = n + 1; }
                }
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(2.6f * d);
            int[] al = { 0x22, 0x44, 0x6A, 0x90 };
            for (int k = 0; k < 4; k++) { p.setColor(Su.alpha(c1, al[k])); c.drawPoints(dotPts[k], 0, dotCnt[k] * 2, p); }
            p.setStrokeCap(Paint.Cap.BUTT);
            p.setStrokeWidth(0);
        }

        private void vista(Canvas c, float w, float h) {
            float t = time;
            if (sky == null) sky = new LinearGradient(0, 0, 0, h, new int[] { c1, c2, c3 }, new float[] { 0, 0.55f, 1 }, Shader.TileMode.CLAMP);
            p.setShader(sky); c.drawRect(0, 0, w, h, p); p.setShader(null);
            p.setColor(0x22FFFFFF);
            float reach = Math.max(w, h) * 2;
            for (int i = 0; i < 6; i++) {
                double a0 = Math.toRadians(18 + i * 15 + 5 * Math.sin(t * 0.12 + i)), a1 = a0 + Math.toRadians(5.5);
                ray.reset(); ray.moveTo(w * 0.12f, -h * 0.1f);
                ray.lineTo(w * 0.12f + (float) (Math.cos(a0) * reach), -h * 0.1f + (float) (Math.sin(a0) * reach));
                ray.lineTo(w * 0.12f + (float) (Math.cos(a1) * reach), -h * 0.1f + (float) (Math.sin(a1) * reach));
                ray.close(); c.drawPath(ray, p);
            }
            p.setColor(Su.alpha(c3, 0x66));
            c.drawOval(-w * 0.25f, h * 0.9f, w * 1.25f, h * 1.5f, p);
            for (int i = 0; i < 10; i++) {
                float r = (14 + br[i] * 40) * d, prog = (by[i] + t * bs[i] * 0.015f) % 1f, y = h * (1.1f - prog * 1.25f), x = bx[i] * w + sin(t * 0.25f + bp[i]) * 14 * d;
                p.setStyle(Paint.Style.FILL); p.setColor(0x1EFFFFFF); c.drawCircle(x, y, r, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f * d); p.setColor(0x90FFFFFF); c.drawCircle(x, y, r, p);
                p.setStyle(Paint.Style.FILL); p.setColor(0xB0FFFFFF); c.drawOval(x - r * 0.55f, y - r * 0.62f, x - r * 0.1f, y - r * 0.3f, p);
            }
            p.setStrokeWidth(0);
        }
    }
}

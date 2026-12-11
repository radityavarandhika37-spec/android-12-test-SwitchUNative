package dev.switchu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;
import android.widget.LinearLayout;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;

/**
 * Glass panels. Three materials (Studio › Glass, the "glass" pref):
 *  - "full", Glass: a slab of clear glass over the background (liquidglass's shader, below). One recording of the background per tick (Back), which every
 *    panel draws a piece of; roughness frosts it (a blur under the refraction), from clear to matte. AGSL, Android 13 and newer.
 *  - "lite", Tint: a light frosted tint, no recording (cheap).
 *  - "off", Solid: a plain card in the background's colour, tinted by the accent.
 * "none" (a mode a view asks for itself) draws nothing: the contents alone.
 */
public class Glass extends LinearLayout {
    /**
     * The slab: ybouane/liquidglass's glass shader (MIT, https://github.com/ybouane/liquidglass, src/shaders.ts FS_GLASS), ported to AGSL. A rounded-rect
     * distance field and a half-circle bevel give the surface's height and normal; light refracts at both faces of a biconvex slab (index 1.5), so the
     * rim pulls the picture from further in and the middle magnifies a little; red and blue split along the normal (chromatic aberration), more at the
     * edge; a Fresnel sheen, a top-weighted inner stroke and a faint cool tint finish it. Their drop shadow and two-texture blur mix are left out: the
     * roughness blur runs first, over the whole recording. Lengths in their CSS pixels are dp here. Coordinates are the recording's (a pad all round)
     */
    static final String AGSL =
            "uniform shader content; uniform float2 size; uniform float2 full; uniform float pad; uniform float radius; uniform float zr;\n" +
            "uniform float refr; uniform float chroma; uniform float edgehl; uniform float fresnel; uniform float tint; uniform float dp;\n" +
            "float rr(float2 p, float2 b, float r) { float2 q = abs(p) - b + float2(r); return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r; }\n" +
            "float bh(float d, float z) { if (d <= 0.0) return 0.0; if (d >= z) return z; return sqrt(d * (2.0 * z - d)); }\n" +
            "float3 samp(float2 p) { return float3(content.eval(clamp(p, float2(0.5), full - float2(0.5))).rgb); }\n" +
            "half4 main(float2 fc) {\n" +
            "  float2 h = size * 0.5; float2 lp = fc - float2(pad) - h; float r = min(radius, min(h.x, h.y));\n" +
            "  float sdf = rr(lp, h, r); float maxD = min(h.x, h.y); float inside = -sdf;\n" +
            "  float edge = smoothstep(maxD * 0.35, 0.0, inside);\n" +
            "  float e = 2.0 * dp;\n" +
            "  float hR = bh(-rr(lp + float2(e, 0.0), h, r), zr); float hL = bh(-rr(lp - float2(e, 0.0), h, r), zr);\n" +
            "  float hU = bh(-rr(lp + float2(0.0, e), h, r), zr); float hD = bh(-rr(lp - float2(0.0, e), h, r), zr);\n" +
            "  float hC = bh(inside, zr);\n" +
            "  float2 g = float2(hR - hL, hU - hD) / (2.0 * e); float3 N = normalize(float3(-g, 1.0));\n" +
            "  float depth = smoothstep(0.0, zr, inside);\n" +
            "  float rp = 1.0 - 1.0 / 1.5; float tn = hC * 2.0 / max(zr * 2.0, 1.0);\n" +
            "  float2 off = (g * rp * 2.0 + g * rp * tn * 0.5) * refr * 30.0 * dp;\n" +
            "  off += (-lp / max(h, float2(1.0))) * refr * 4.0 * dp * depth;\n" +
            "  float2 cd = N.xy * chroma * 18.0 * (edge * 0.7 + 0.3) * 2.0 * dp;\n" +
            "  float2 base = fc + off;\n" +
            "  float3 col = float3(samp(base + cd).r, samp(base).g, samp(base - cd).b);\n" +
            "  col = mix(col, col * float3(0.92, 0.95, 1.05), tint); col *= 1.0 + 0.06 * depth;\n" +
            "  float fres = pow(1.0 - abs(N.z), 4.0) * fresnel;\n" +
            "  float bw = 1.5 * dp; float st = smoothstep(-bw - dp, -bw, sdf) * (1.0 - smoothstep(-dp, 0.0, sdf));\n" +
            "  st *= 0.4 + 0.6 * (0.5 + 0.5 * (-lp.y / h.y));\n" +
            "  float rim = edge * edgehl * 0.22; float glow = smoothstep(5.0 * dp, 0.0, -sdf) * edgehl * 0.15;\n" +
            "  float env = (N.y * 0.5 + 0.5) * fres * 0.08;\n" +
            "  float3 fin = col + float3(rim + glow + st * edgehl * 0.55 + env);\n" +
            "  fin = mix(fin, float3(1.0), fres * 0.2);\n" +
            "  return half4(half3(fin), 1.0);\n" +
            "}\n";

    private static RuntimeShader shared;
    private static boolean sharedFailed;

    /**
     * The slab's shader, parsed once for the whole app (a panel made its own before: SkSL parsed and compiled again for each new panel, a hitch each time a
     * page of panels opened, and the first frames of a fast walk through the menus drew the plain frost in place of the glass). An effect made from it keeps
     * the uniforms it had then, so one shader serves every panel. Shell.wrap makes it before any panel shows (preload).
     */
    static synchronized RuntimeShader shader() {
        if (shared == null && !sharedFailed && Build.VERSION.SDK_INT >= 33) {
            try { shared = new RuntimeShader(AGSL); } catch (Throwable t) { sharedFailed = true; android.util.Log.w("switchu", "glass shader: " + t); }
        }
        return shared;
    }

    /** Made ahead, off the main thread: the shader parsed before the first panel needs it */
    static void preload() { Su.IO.execute(Glass::shader); }

    /** The effects made so far, by everything they depend on: a panel of a size seen before (a page opened again, the focus ring at a row) reuses its own */
    private static final android.util.LruCache<String, RenderEffect> EFFECTS = new android.util.LruCache<>(96);

    static RenderEffect cachedEffect(Context c, int w, int h, float pad, float r, boolean reading, float zr, float blurPx) {
        String k = Look.gen + "|" + w + "x" + h + "|" + Math.round(pad) + "|" + Math.round(r * 4) + "|" + reading + "|" + Math.round(zr * 4) + "|" + Math.round(blurPx * 4);
        RenderEffect e = EFFECTS.get(k);
        if (e != null) return e;
        RuntimeShader s = shader();
        if (s == null) return null;
        synchronized (Glass.class) { e = Look.effect(c, s, w, h, pad, r, reading, zr, blurPx); }
        EFFECTS.put(k, e);
        return e;
    }

    /** Studio › Glass's settings, as every panel draws them; a change makes each panel build its effect again (gen) */
    static final class Look {
        static int gen;
        static float rough = 0f, refract = 0.6f, chroma = 0.4f, edge = 0.3f;
        static void load(Context c) {
            android.content.SharedPreferences p = Su.prefs(c);
            rough = p.getInt("glass_rough", 0) / 100f;
            refract = p.getInt("glass_refr", 60) / 100f;
            chroma = p.getInt("glass_chroma", 40) / 100f;
            edge = p.getInt("glass_edge", 30) / 100f;
            gen++;
            Back.tick();   // every panel draws again with the new settings
        }
        /** The blur under the refraction: roughness 0 is clear glass (liquidglass's default), 100 a matte frost; a panel of words gets a little */
        static float blur(Context c, boolean reading) { return Su.dp(c, rough * 26f + (reading ? 2.5f : 0f)); }
        static float pad(Context c) { return Su.dp(c, 10) + Su.dp(c, rough * 26f); }

        /** The slab's effect for a w × h panel of corner radius r, its recording padded by pad */
        static RenderEffect effect(Context c, RuntimeShader agsl, int w, int h, float pad, float r, boolean reading) { return effect(c, agsl, w, h, pad, r, reading, -1); }

        /** zr: the bevel's depth in px (a glass ring's thickness), -1 for a panel's (liquidglass's 40, at most half the panel) */
        static RenderEffect effect(Context c, RuntimeShader agsl, int w, int h, float pad, float r, boolean reading, float zr) { return effect(c, agsl, w, h, pad, r, reading, zr, -1); }

        /** blurPx: the frost's blur in px, -1 for Studio's roughness */
        static RenderEffect effect(Context c, RuntimeShader agsl, int w, int h, float pad, float r, boolean reading, float zr, float blurPx) {
            float md = Math.min(w, h), bl = blurPx >= 0 ? blurPx : blur(c, reading), dp = c.getResources().getDisplayMetrics().density;
            RenderEffect blur = bl >= 0.5f ? RenderEffect.createBlurEffect(bl, bl, Shader.TileMode.CLAMP) : null;
            agsl.setFloatUniform("size", w, h);
            agsl.setFloatUniform("full", w + 2 * pad, h + 2 * pad);
            agsl.setFloatUniform("pad", pad);
            agsl.setFloatUniform("radius", r);
            agsl.setFloatUniform("zr", zr > 0 ? zr : Math.max(1f, Math.min(40 * dp, md * 0.5f)));   // liquidglass's zRadius 40, at most a pill's half height
            agsl.setFloatUniform("refr", refract * 1.15f);                          // slider 60 ≈ their default 0.69
            agsl.setFloatUniform("chroma", chroma * 0.6f);                              // slider 40 = 0.24: a fringe that shows (theirs 0.05 hardly does on a phone)
            agsl.setFloatUniform("edgehl", edge * 1.2f);                                // Edge light: the rim's white line and its glow
            agsl.setFloatUniform("fresnel", 0.15f + edge * 1.2f);                       // and the white the rim takes at grazing angles
            agsl.setFloatUniform("tint", 0.15f);
            agsl.setFloatUniform("dp", dp);
            RenderEffect slab = RenderEffect.createRuntimeShaderEffect(agsl, "content");
            return blur == null ? slab : RenderEffect.createChainEffect(slab, blur);   // the blur first, then the slab bends it
        }
    }

    /** The background every panel samples (Backdrop records it each tick), with the layers drawn over it that glass should see too (Home's hero art) */
    static final class Back {
        static View source;
        private static RenderNode node;
        private static final ArrayList<WeakReference<View>> views = new ArrayList<>(), layers = new ArrayList<>();

        /** A view that draws glass (a Glass panel, or a view with a GlassDrawable): drawn again at each tick while it shows */
        static void register(View v) {
            for (WeakReference<View> r : views) if (r.get() == v) return;
            views.add(new WeakReference<>(v));
        }

        static void unregister(View v) {
            for (Iterator<WeakReference<View>> it = views.iterator(); it.hasNext(); ) { View g = it.next().get(); if (g == null || g == v) it.remove(); }
        }

        /** A view (no glass in it) recorded over the background, where it is in the window: glass over it bends it too */
        static void layer(View v) {
            for (WeakReference<View> r : layers) if (r.get() == v) return;
            layers.add(new WeakReference<>(v));
        }

        private static final android.graphics.Rect SEEN = new android.graphics.Rect();

        /** A view whose glass stays as it is (Home under an open page: it is blurred behind the page, and a redraw there would blur the whole
         *  screen again each frame); null: none */
        static View frozen;

        private static boolean inside(View v, View root) {
            for (android.view.ViewParent p = v.getParent(); p instanceof View; p = p.getParent()) if (p == root) return true;
            return v == root;
        }

        static boolean ready() { return node != null && source != null; }

        /** Recorded now if it never was (a panel that shows before the backdrop's first tick draws glass, not the frost, from its first frame) */
        static void prime() { if (node == null) record(); }

        static void record() {
            View s = source;
            if (s == null || s.getWidth() <= 0 || s.getHeight() <= 0) return;
            if (node == null) node = new RenderNode("switchu-backdrop");
            node.setPosition(0, 0, s.getWidth(), s.getHeight());
            Canvas c = node.beginRecording(s.getWidth(), s.getHeight());
            try {
                s.draw(c);
                int[] a = new int[2], b = new int[2];
                s.getLocationInWindow(b);
                for (Iterator<WeakReference<View>> it = layers.iterator(); it.hasNext(); ) {
                    View l = it.next().get();
                    if (l == null) { it.remove(); continue; }
                    if (!l.isShown() || l.getWidth() == 0) continue;
                    l.getLocationInWindow(a);
                    int sc = c.save();
                    c.translate(a[0] - b[0], a[1] - b[1]);
                    c.concat(l.getMatrix());
                    l.draw(c);
                    c.restoreToCount(sc);
                }
            } catch (Throwable ignored) {} finally { node.endRecording(); }
        }

        static void tick() {
            if (views.isEmpty()) { prime(); return; }
            record();
            for (Iterator<WeakReference<View>> it = views.iterator(); it.hasNext(); ) {
                View g = it.next().get();
                if (g == null) it.remove();
                else if (g.isShown() && g.getGlobalVisibleRect(SEEN) && (frozen == null || !inside(g, frozen))) g.invalidate();   // scrolled away or under a page: not drawn again
            }
        }

        /** The recording, placed so that its piece under v lands at (pad, pad) */
        static void draw(Canvas c, View v, float pad) {
            RenderNode n = node; View s = source;
            if (n == null || s == null) return;
            int[] a = new int[2], b = new int[2];
            v.getLocationInWindow(a);
            s.getLocationInWindow(b);
            c.translate(b[0] - a[0] + pad, b[1] - a[1] + pad);
            c.drawRenderNode(n);
        }

        static void draw(Canvas c, View v) { draw(c, v, 0); }
    }

    public static String mode(Context c) { return Su.prefs(c).getString("glass", "full"); }

    private final String mode;
    private float radiusDp = 26;
    private boolean reading;
    public int tintTop, tintBottom;
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), q = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RenderNode node;
    private boolean failed;
    private int effW, effH, effGen = -1;
    private float effR, rpx, pad;
    private final float strokeW;
    private LinearGradient tint, glare, rim, frost, inner;

    public Glass(Context c) { this(c, null); }

    public Glass(Context c, String modeOverride) {
        super(c);
        mode = modeOverride != null ? modeOverride : mode(c);
        strokeW = Su.dp(c, 1);
        setWillNotDraw(false);
    }

    public Glass radius(float dp) { radiusDp = dp; rebuild(); invalidate(); return this; }

    /** A panel with words to read: a deeper tint and a little more frost, so a busy background (a GIF, a video, hero art) stays behind the words */
    public Glass reading() {
        reading = true;
        tintTop = Su.Pal.light ? 0x66FFFFFF : 0x38101219;
        tintBottom = Su.Pal.light ? 0x4DFFFFFF : 0x2A101219;
        rebuild();
        invalidate();
        return this;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); rebuild(); }

    private void rebuild() {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        rect.set(0, 0, w, h);
        rpx = Math.min(Su.dp(getContext(), radiusDp), Math.min(w, h) / 2f);
        path.reset();
        path.addRoundRect(rect, rpx, rpx, Path.Direction.CW);
        boolean own = tintTop != 0 || tintBottom != 0;
        int haze = (int) (Look.rough * 0x30);   // roughness also whitens the glass a little, as frosted glass scatters light
        int tt = own ? tintTop : Su.Pal.light ? 0x1AFFFFFF : 0x00FFFFFF, tb = own ? tintBottom : Su.Pal.light ? 0x0DFFFFFF : 0x00FFFFFF;
        tint = new LinearGradient(0, 0, 0, h, tt, tb, Shader.TileMode.CLAMP);
        glare = new LinearGradient(0, 0, 0, h * 0.5f, ((Su.Pal.light ? 0x40 : 0x1C) + haze) << 24 | 0xFFFFFF, haze << 24 | 0xFFFFFF, Shader.TileMode.CLAMP);
        // the rim: bright where the light comes from (top left), faint round the far side
        rim = new LinearGradient(0, 0, w, h, new int[] { 0xE6FFFFFF, 0x40FFFFFF, 0x14FFFFFF, 0x59FFFFFF }, new float[] { 0, 0.3f, 0.7f, 1 }, Shader.TileMode.CLAMP);
        inner = new LinearGradient(0, 0, 0, h, 0x00000000, Su.Pal.light ? 0x14000000 : 0x26000000, Shader.TileMode.CLAMP);   // the slab's lower half a shade darker
        frost = "off".equals(mode)
                ? new LinearGradient(0, 0, 0, h, Su.mix(Su.Pal.BG, Su.Pal.ACC1, Su.Pal.light ? 0.08f : 0.14f), Su.mix(Su.Pal.BG, Su.Pal.ACC1, Su.Pal.light ? 0.04f : 0.08f), Shader.TileMode.CLAMP)
                : new LinearGradient(0, 0, 0, h, Su.Pal.CARD_T, Su.Pal.CARD_B, Shader.TileMode.CLAMP);
    }

    public void refreshColors() { rebuild(); invalidate(); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if ("full".equals(mode)) { Back.register(this); Back.prime(); getViewTreeObserver().addOnPreDrawListener(moved); }
    }

    @Override protected void onDetachedFromWindow() {
        Back.unregister(this);
        getViewTreeObserver().removeOnPreDrawListener(moved);
        super.onDetachedFromWindow();
    }

    // The backdrop under the glass is recorded where the panel is when it draws. A panel that only moves (a sheet that slides in, its translation or a
    // parent's) keeps that recording, which then sits off by the distance moved: the Home game menu rose 60 dp into place and its lower edge showed the
    // dark beyond the backdrop until something drew it again. Before each frame, a panel that is not where its backdrop was recorded draws again
    private final int[] drawnAt = { Integer.MIN_VALUE, Integer.MIN_VALUE }, nowAt = new int[2];
    private final android.view.ViewTreeObserver.OnPreDrawListener moved = () -> {
        if (drawnAt[0] != Integer.MIN_VALUE && isShown()) {
            getLocationInWindow(nowAt);
            if (nowAt[0] != drawnAt[0] || nowAt[1] != drawnAt[1]) invalidate();
        }
        return true;
    };

    @Override protected void dispatchDraw(Canvas c) {
        if (getWidth() > 0 && getHeight() > 0 && !path.isEmpty()) drawGlass(c);
        super.dispatchDraw(c);
    }

    private void drawGlass(Canvas c) {
        if ("none".equals(mode)) return;
        if ("off".equals(mode)) {   // Solid: the background's colour with a touch of the accent, a hairline round it
            p.setShader(frost);
            c.drawPath(path, p);
            p.setShader(null);
            q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(strokeW); q.setShader(null); q.setColor(Su.Pal.DIV);
            c.drawPath(path, q);
            return;
        }
        boolean refract = "full".equals(mode) && Build.VERSION.SDK_INT >= 33 && c.isHardwareAccelerated() && Back.ready();
        c.save();
        c.clipPath(path);
        boolean drew = refract && drawSlab(c);
        if (!drew) { p.setShader(frost); c.drawRect(rect, p); }
        p.setShader(tint); c.drawRect(rect, p);
        if (!drew) { p.setShader(glare); c.drawRect(rect, p); }
        p.setShader(null);
        c.restore();
        if (drew) return;   // the shader drew the rim and its light
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeWidth(strokeW);
        q.setShader(rim);
        c.drawPath(path, q);
        q.setShader(null);
    }

    private boolean drawSlab(Canvas c) {
        try {
            int w = getWidth(), h = getHeight();
            if (effGen != Look.gen) { pad = Look.pad(getContext()); rebuild(); }
            int pw = (int) Math.ceil(w + 2 * pad), ph = (int) Math.ceil(h + 2 * pad);
            if (node == null) node = new RenderNode("switchu-glass");
            node.setPosition(0, 0, pw, ph);
            Canvas rc = node.beginRecording(pw, ph);
            try { Back.draw(rc, this, pad); } finally { node.endRecording(); }
            getLocationInWindow(drawnAt);   // where this backdrop was recorded (moved)
            if (effGen != Look.gen || effW != w || effH != h || effR != rpx) {
                RenderEffect effect = null;
                if (!failed) {
                    try { effect = cachedEffect(getContext(), w, h, pad, rpx, reading, -1, -1); }
                    catch (Throwable t) { failed = true; android.util.Log.w("switchu", "glass shader: " + t); }
                }
                if (effect == null) { float bl = Math.max(1f, Look.blur(getContext(), reading)); effect = RenderEffect.createBlurEffect(bl, bl, Shader.TileMode.CLAMP); }
                node.setRenderEffect(effect);
                effGen = Look.gen; effW = w; effH = h; effR = rpx;
            }
            c.save();
            c.translate(-pad, -pad);
            c.drawRenderNode(node);
            c.restore();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}

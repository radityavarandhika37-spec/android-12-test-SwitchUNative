package dev.switchu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/**
 * Over the backdrop (every kind: a preset, a picture, a video): a slow ambient glow of the accent, and tiny shiny fireflies in the accent's gradient that
 * drift, wander and twinkle. Both are in Backdrop's recording, so glass over them bends them too. Studio's Calm, or "fireflies" off, leaves them out.
 * Also the "Glow" style's shader (Backdrop.Anim): glowing waves of colour over a moving mesh of the theme's colours.
 */
final class Fireflies extends View {
    static final int N = 34;
    private final float[] fx = new float[N], fy = new float[N], fs = new float[N], fp = new float[N], fr = new float[N], fc = new float[N];
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), core = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RadialGradient[] halo;
    private RadialGradient glowA, glowB;
    private int haloFor, glowW, glowH;
    private float time;
    private long last = SystemClock.uptimeMillis();
    boolean flies = true, glow = true;
    float speed = 1f;

    Fireflies(Context c) {
        super(c);
        Random r = new Random(23);
        for (int i = 0; i < N; i++) { fx[i] = r.nextFloat(); fy[i] = r.nextFloat(); fs[i] = 0.5f + r.nextFloat(); fp[i] = r.nextFloat() * 6.283f; fr[i] = 0.6f + r.nextFloat() * 0.8f; fc[i] = r.nextFloat(); }
        setWillNotDraw(false);
    }

    private static float sin(double x) { return (float) Math.sin(x); }
    private static float cos(double x) { return (float) Math.cos(x); }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        time += Math.min(100, now - last) / 1000f * speed;
        last = now;
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density, t = time;
        if (w <= 0 || h <= 0) return;
        boolean light = Su.Pal.light;
        int a1 = Su.Pal.ACC1, a2 = Su.Pal.ACC2;
        if (glow) {
            if (glowA == null || glowW != (int) w || glowH != (int) h) {
                float r = Math.max(w, h) * 0.55f;
                glowA = new RadialGradient(0, 0, r, new int[] { Su.alpha(a1, light ? 0x50 : 0x46), Su.alpha(a1, light ? 0x1C : 0x16), 0 }, new float[] { 0, 0.5f, 1 }, Shader.TileMode.CLAMP);
                glowB = new RadialGradient(0, 0, r, new int[] { Su.alpha(a2, light ? 0x48 : 0x40), Su.alpha(a2, light ? 0x18 : 0x14), 0 }, new float[] { 0, 0.5f, 1 }, Shader.TileMode.CLAMP);
                glowW = (int) w; glowH = (int) h;
            }
            if (!light) p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
            float breathe = 0.85f + 0.15f * sin(t * 0.5f);
            p.setShader(glowA);
            c.save(); c.translate(w * (0.15f + 0.08f * sin(t * 0.13f)), h * (0.1f + 0.08f * cos(t * 0.11f))); c.scale(breathe, breathe); c.drawCircle(0, 0, Math.max(w, h) * 0.55f, p); c.restore();
            p.setShader(glowB);
            c.save(); c.translate(w * (0.88f + 0.07f * cos(t * 0.12f)), h * (0.92f + 0.06f * sin(t * 0.15f))); c.scale(2 - breathe, 2 - breathe); c.drawCircle(0, 0, Math.max(w, h) * 0.55f, p); c.restore();
            p.setShader(null);
            p.setXfermode(null);
        }
        if (!flies) return;
        int key = a1 * 31 + a2 + (light ? 1 : 0);
        if (halo == null || haloFor != key) {
            halo = new RadialGradient[6];
            for (int k = 0; k < 6; k++) {
                int col = Su.mix(a1, a2, k / 5f);
                if (!light) col = Su.mix(col, Color.WHITE, 0.25f);
                halo[k] = new RadialGradient(0, 0, 12 * d, new int[] { Su.alpha(Su.mix(col, Color.WHITE, 0.6f), 0xFF), Su.alpha(col, 0xB0), Su.alpha(col, 0x30), 0 }, new float[] { 0, 0.12f, 0.4f, 1 }, Shader.TileMode.CLAMP);
            }
            haloFor = key;
        }
        if (!light) p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        for (int i = 0; i < N; i++) {
            float s = fs[i], ph = fp[i];
            // wandering: a slow loop, a quicker wobble, and a drift upward that wraps round
            float y = ((fy[i] - t * 0.012f * s) % 1f + 1f) % 1f;
            float x = fx[i] * w + sin(t * 0.21f * s + ph) * 46 * d + sin(t * 0.67f * s + ph * 2.3f) * 12 * d;
            float yy = y * (h + 40 * d) - 20 * d + cos(t * 0.17f * s + ph) * 30 * d;
            float tw = 0.5f + 0.5f * sin(t * (1.1f + 0.9f * s) + ph * 3);
            float a = 0.25f + 0.75f * tw * tw;
            float edge = Math.min(1f, Math.min(y, 1 - y) * 8);   // fade in and out at the wrap
            float sc = fr[i] * (0.75f + 0.35f * tw);
            p.setShader(halo[Math.min(5, (int) (fc[i] * 6))]);
            p.setAlpha((int) (255 * a * edge * (light ? 0.85f : 1f)));
            c.save(); c.translate(x, yy); c.scale(sc, sc); c.drawCircle(0, 0, 12 * d, p); c.restore();
        }
        p.setShader(null);
        p.setAlpha(255);
        p.setXfermode(null);
    }

    void reset() { halo = null; glowA = null; }

    // ---- The "Glow" style ----

    static final String GLOW_AGSL =
            "uniform float2 res; uniform float t; uniform float3 base; uniform float3 c1; uniform float3 c2; uniform float3 c3; uniform float light;\n" +
            "float3 blobc(float2 uv, float2 at, float r) { float2 d = uv - at; return float3(exp(-dot(d, d) / (r * r))); }\n" +
            "half4 main(float2 p) {\n" +
            "  float k = res.x / res.y; float2 uv = p / res; float2 q = float2(uv.x * k, uv.y);\n" +
            "  float2 wq = q + 0.08 * float2(sin(q.y * 3.0 + t * 0.31), cos(q.x * 2.4 - t * 0.27));\n" +
            // a moving mesh of the three colours
            "  float w1 = blobc(wq, float2(k * (0.2 + 0.12 * sin(t * 0.17)), 0.25 + 0.15 * cos(t * 0.13)), 0.55).x;\n" +
            "  float w2 = blobc(wq, float2(k * (0.82 + 0.1 * cos(t * 0.15)), 0.35 + 0.18 * sin(t * 0.19)), 0.6).x;\n" +
            "  float w3 = blobc(wq, float2(k * (0.5 + 0.2 * sin(t * 0.11)), 0.95 + 0.08 * cos(t * 0.23)), 0.55).x;\n" +
            "  float3 mesh = (c1 * w1 + c2 * w2 + c3 * w3) / max(w1 + w2 + w3, 0.001);\n" +
            "  float amt = clamp((w1 + w2 + w3) * (light > 0.5 ? 0.55 : 0.7), 0.0, 1.0);\n" +
            "  float3 col = mix(base, mix(base, mesh, light > 0.5 ? 0.55 : 0.6), amt);\n" +
            // waves of light: soft wide glows with a bright thin core, crossing the lower middle
            "  for (int i = 0; i < 4; i++) {\n" +
            "    float fi = float(i);\n" +
            "    float y0 = 0.50 + 0.10 * fi + 0.07 * sin(q.x * (1.6 + 0.4 * fi) + t * (0.35 + 0.12 * fi) + fi * 1.9) + 0.025 * sin(q.x * 5.0 - t * 0.6 + fi);\n" +
            "    float d = uv.y - y0;\n" +
            "    float3 wc = fi == 0.0 ? c1 : fi == 1.0 ? c2 : fi == 2.0 ? c3 : mix(c1, c2, 0.5);\n" +
            "    float wide = exp(-d * d / (0.006 + 0.002 * fi)); float thin = exp(-d * d / 0.00004);\n" +
            "    float fade = 0.55 + 0.45 * sin(q.x * 1.3 + t * 0.4 + fi * 2.0);\n" +
            "    if (light > 0.5) { col = mix(col, mix(wc, float3(1.0), 0.25), wide * 0.35 * fade); col += float3(thin * 0.35 * fade); }\n" +
            "    else { col += wc * wide * 0.32 * fade; col += mix(wc, float3(1.0), 0.6) * thin * 0.5 * fade; }\n" +
            "  }\n" +
            // a filmic touch: a vignette in the dark, a lift in the light
            "  float v = length((uv - 0.5) * float2(1.0, 0.8));\n" +
            "  col *= light > 0.5 ? 1.0 : 1.0 - 0.45 * v * v;\n" +
            "  col += (fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;\n" +
            "  return half4(half3(clamp(col, 0.0, 1.0)), 1.0);\n" +
            "}\n";

    private static RuntimeShader glowShader;
    private static boolean glowFailed;

    static RuntimeShader glowShader() {
        if (glowShader == null && !glowFailed && Build.VERSION.SDK_INT >= 33) {
            try { glowShader = new RuntimeShader(GLOW_AGSL); } catch (Throwable t) { glowFailed = true; android.util.Log.w("switchu", "glow shader: " + t); }
        }
        return glowShader;
    }

    static void rgb(RuntimeShader s, String name, int c) { s.setFloatUniform(name, Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f); }
}

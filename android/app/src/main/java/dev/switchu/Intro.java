package dev.switchu;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import dev.nxnative.android.R;

/**
 * The reveal when the app starts (once a process, Shell.wrap): the accent fading to white with waves of colour moving through it, slabs of liquid glass
 * rising into it (they bend the waves behind them), and the app's tile in the middle, solid at first, turning to glass, then fading out; the whole veil
 * fades last and the app is under it. One AGSL shader draws all of it (Android 13 and newer; older ones get a short fade of the colours). A tap, a key or a
 * button skips to the fade. Reduced motion (Studio's Calm) skips it.
 */
final class Intro extends View {
    private static final String AGSL =
            "uniform float2 res; uniform float t; uniform float dp; uniform float3 a1; uniform float3 a2;\n" +
            "uniform shader logo; uniform float bsz; uniform float tile; uniform float solid; uniform float lalpha; uniform float lscale; uniform float shine;\n" +
            "uniform float rin; uniform float rout; uniform float bgin;\n" +
            "float rr(float2 p, float2 b, float r) { float2 q = abs(p) - b + float2(r); return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r; }\n" +
            "float bh(float d, float z) { if (d <= 0.0) return 0.0; if (d >= z) return z; return sqrt(d * (2.0 * z - d)); }\n" +
            // the background: the accent across, white rising from below, soft bands of colour moving through
            "float3 bg(float2 p) {\n" +
            "  float2 uv = p / res; float k = res.x / res.y;\n" +
            "  float3 a3 = mix(a1, a2, 0.5) + float3(0.08, 0.02, 0.10);\n" +
            "  float sweep = clamp(uv.x * 0.85 + 0.25 * sin(t * 0.55 + uv.y * 3.1), 0.0, 1.0);\n" +
            "  float3 g = mix(a1, a2, sweep);\n" +
            "  float w = smoothstep(0.15, 1.05, uv.y + 0.08 * sin(uv.x * 4.0 * k + t * 0.8));\n" +
            "  float3 col = mix(g, float3(1.0), w * 0.92);\n" +
            "  for (int i = 0; i < 4; i++) {\n" +
            "    float fi = float(i);\n" +
            "    float y0 = 0.30 + 0.15 * fi + 0.06 * sin(uv.x * (2.2 + fi * 0.7) * k + t * (0.7 + 0.25 * fi) + fi * 1.7) + 0.03 * sin(uv.x * 9.0 + t * 1.3 + fi);\n" +
            "    float d = uv.y - y0; float band = exp(-d * d / (0.0016 + 0.0012 * fi));\n" +
            "    float3 bc = fi == 0.0 ? a1 : fi == 1.0 ? a2 : fi == 2.0 ? a3 : mix(a2, float3(1.0), 0.35);\n" +
            "    col = mix(col, bc * 1.08, band * (0.55 - 0.08 * fi));\n" +
            "    col += float3(1.0) * exp(-d * d / 0.00012) * 0.18;\n" +
            "  }\n" +
            "  float2 c = float2(0.5, 0.46); float glow = exp(-length((uv - c) * float2(k, 1.0)) * 3.2);\n" +
            "  col += mix(a1, a2, 0.5) * glow * 0.25;\n" +
            "  return mix(float3(1.0), clamp(col, 0.0, 1.0), bgin);\n" +
            "}\n" +
            // a slab of glass over the background: its height from a half-round bevel, the light bent by its slope, a rim of light
            "float4 slab(float2 p, float2 ctr, float2 hs, float r, float a, float3 under) {\n" +
            "  float2 lp = p - ctr; float sdf = rr(lp, hs, r);\n" +
            "  if (sdf > 2.0 * dp || a <= 0.0) return float4(under, 0.0);\n" +
            "  float zr = min(34.0 * dp, min(hs.x, hs.y)); float e = 2.0 * dp;\n" +
            "  float hR = bh(-rr(lp + float2(e, 0.0), hs, r), zr); float hL = bh(-rr(lp - float2(e, 0.0), hs, r), zr);\n" +
            "  float hU = bh(-rr(lp + float2(0.0, e), hs, r), zr); float hD = bh(-rr(lp - float2(0.0, e), hs, r), zr);\n" +
            "  float2 g = float2(hR - hL, hU - hD) / (2.0 * e); float3 N = normalize(float3(-g, 1.0));\n" +
            "  float depth = smoothstep(0.0, zr, -sdf);\n" +
            "  float2 off = g * 26.0 * dp + (-lp / max(hs, float2(1.0))) * 6.0 * dp * depth;\n" +
            "  float2 cd = N.xy * 5.0 * dp;\n" +
            "  float3 col = float3(bg(p + off + cd).r, bg(p + off).g, bg(p + off - cd).b);\n" +
            "  col = mix(col, float3(1.0), 0.10 + 0.06 * depth);\n" +
            "  float fres = pow(1.0 - abs(N.z), 3.0);\n" +
            "  float rim = smoothstep(-2.5 * dp, -0.5 * dp, sdf) * (1.0 - smoothstep(-0.5 * dp, 0.8 * dp, sdf));\n" +
            "  rim *= 0.45 + 0.55 * (0.5 + 0.5 * (-lp.y / hs.y));\n" +
            "  col += float3(fres * 0.35 + rim * 0.65);\n" +
            "  float cover = 1.0 - smoothstep(-0.8 * dp, 0.8 * dp, sdf);\n" +
            "  return float4(mix(under, clamp(col, 0.0, 1.0), cover * a), cover * a);\n" +
            "}\n" +
            "float ease(float x) { x = clamp(x, 0.0, 1.0); return 1.0 - pow(1.0 - x, 3.0); }\n" +
            "half4 main(float2 p) {\n" +
            "  float3 col = bg(p);\n" +
            "  float m = min(res.x, res.y);\n" +
            // five slabs, each rising in a little after the last and drifting; out, they float up and clear
            "  for (int i = 0; i < 5; i++) {\n" +
            "    float fi = float(i);\n" +
            "    float2 at = fi == 0.0 ? float2(0.18, 0.30) : fi == 1.0 ? float2(0.80, 0.26) : fi == 2.0 ? float2(0.27, 0.74) : fi == 3.0 ? float2(0.76, 0.72) : float2(0.52, 0.12);\n" +
            "    float2 sz = fi == 0.0 ? float2(0.20, 0.16) : fi == 1.0 ? float2(0.15, 0.22) : fi == 2.0 ? float2(0.24, 0.12) : fi == 3.0 ? float2(0.17, 0.17) : float2(0.12, 0.08);\n" +
            "    float inT = ease((rin - fi * 0.09) / 0.55); float outT = ease((rout - fi * 0.05) / 0.6);\n" +
            "    float2 ctr = at * res + float2(sin(t * 0.7 + fi * 2.0) * 10.0, cos(t * 0.6 + fi * 1.3) * 8.0) * dp;\n" +
            "    ctr.y += (1.0 - inT) * res.y * 0.55 - outT * res.y * 0.35;\n" +
            "    float2 hs = sz * m * (0.75 + 0.25 * inT);\n" +
            "    float4 s = slab(p, ctr, hs, min(26.0 * dp, min(hs.x, hs.y) * 0.6), inT * (1.0 - outT), col);\n" +
            "    col = s.rgb;\n" +
            "  }\n" +
            // the app's tile: the accent gradient with the white U, solid; then a lens of glass with the U frosted in it; then gone
            "  if (lalpha > 0.0) {\n" +
            "    float2 ctr = res * float2(0.5, 0.46); float hs = tile * 0.5 * lscale;\n" +
            "    float2 lp = p - ctr; float sdf = rr(lp, float2(hs), hs * 0.30);\n" +
            "    if (sdf < 3.0 * dp) {\n" +
            "      float2 lq = lp / lscale + float2(bsz * 0.5);\n" +
            "      float e = 1.5 * dp;\n" +
            "      float la = logo.eval(lq).a;\n" +
            "      float gx = logo.eval(lq + float2(e, 0.0)).a - logo.eval(lq - float2(e, 0.0)).a;\n" +
            "      float gy = logo.eval(lq + float2(0.0, e)).a - logo.eval(lq - float2(0.0, e)).a;\n" +
            "      float2 dg = (lp + float2(hs)) / (2.0 * hs);\n" +
            "      float3 fill = mix(mix(float3(0.435, 0.486, 1.0), float3(0.655, 0.486, 1.0), clamp(dg.x + dg.y, 0.0, 1.0)), float3(1.0, 0.486, 0.784), clamp((dg.x + dg.y) - 1.0, 0.0, 1.0));\n" +
            "      float3 solidc = mix(fill, float3(1.0), la);\n" +
            "      float4 lens = slab(p, ctr, float2(hs), hs * 0.30, 1.0, col);\n" +
            "      float2 gn = float2(gx, gy);\n" +
            "      float3 under = bg(p - gn * 14.0 * dp);\n" +
            "      float3 glyph = mix(under, float3(1.0), 0.55) + float3(length(gn) * 0.6);\n" +
            "      float3 glassc = mix(lens.rgb, clamp(glyph, 0.0, 1.0), la * 0.9);\n" +
            "      float sv = (lp.x + lp.y * 0.6) / (hs * 2.0) - (shine * 2.4 - 1.2); float sweep = exp(-sv * sv / 0.012);\n" +
            "      glassc += float3(sweep * 0.45 * smoothstep(0.5 * dp, -2.0 * dp, sdf));\n" +
            "      float cover = 1.0 - smoothstep(-0.8 * dp, 0.8 * dp, sdf);\n" +
            "      float3 tilec = mix(glassc, solidc, solid);\n" +
            "      col = mix(col, tilec, cover * lalpha);\n" +
            "    }\n" +
            "  }\n" +
            "  return half4(half3(col), 1.0);\n" +
            "}\n";

    // The timeline (ms): the background in; the slabs rise; the tile pops in solid, turns to glass, a gleam crosses it, it fades; the veil fades last
    private static final float BG_IN = 500, RECTS_AT = 120, RECTS_MS = 1100, LOGO_AT = 380, LOGO_IN = 520, GLASS_AT = 1250, GLASS_MS = 620,
            SHINE_AT = 1750, SHINE_MS = 650, LOGO_OUT_AT = 2350, LOGO_OUT_MS = 520, RECTS_OUT_AT = 2300, VEIL_AT = 2650, VEIL_MS = 650;

    private final RuntimeShader shader;
    private final Paint paint = new Paint(), word = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap logoBmp;
    private long start;
    private float skipFrom = -1;   // the time a skip began at, the veil fading from there
    private final Runnable done;
    private boolean finished;

    private Intro(Context c, Runnable done) {
        super(c);
        this.done = done;
        RuntimeShader s = null;
        if (Build.VERSION.SDK_INT >= 33) { try { s = new RuntimeShader(AGSL); } catch (Throwable t) { android.util.Log.w("switchu", "intro shader: " + t); } }
        shader = s;
        word.setColor(Color.WHITE);
        word.setTextAlign(Paint.Align.CENTER);
        word.setTypeface(Su.TITLE);
        setClickable(true);
        setFocusable(true);
        setOnClickListener(v -> skip());
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    /** Shown over root once per process (cold start), unless Calm is on; root gets it as its top child, gone when it ends */
    static void show(ViewGroup root) {
        Context c = root.getContext();
        if (shown || Su.prefs(c).getBoolean("calm", false) || !Su.prefs(c).getBoolean("intro", true)) return;
        shown = true;
        Intro v = new Intro(c, null);
        root.addView(v, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        v.requestFocus();
    }
    private static boolean shown;

    void skip() { if (skipFrom < 0) skipFrom = now(); }

    private float now() { return start == 0 ? 0 : SystemClock.uptimeMillis() - start; }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) { if (e.getAction() == android.view.KeyEvent.ACTION_UP) skip(); return true; }
    @Override public boolean onGenericMotionEvent(MotionEvent e) { return true; }

    private Bitmap logo(int size) {
        if (logoBmp != null && logoBmp.getWidth() == size) return logoBmp;
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Drawable d = getContext().getDrawable(R.drawable.su_launcher_fg);
        if (d != null) { d.setBounds(0, 0, size, size); d.draw(new Canvas(b)); }
        logoBmp = b;
        return b;
    }

    private static float clamp(float x) { return x < 0 ? 0 : x > 1 ? 1 : x; }
    private static float easeOut(float x) { x = clamp(x); return 1 - (1 - x) * (1 - x) * (1 - x); }
    /** In with a small overshoot (a spring's first swing) */
    private static float back(float x) { x = clamp(x); float s = 1.6f; x -= 1; return x * x * ((s + 1) * x + s) + 1; }

    @Override protected void onDraw(Canvas c) {
        if (start == 0) start = SystemClock.uptimeMillis();
        float ms = now();
        float veilAt = skipFrom >= 0 ? Math.min(VEIL_AT, skipFrom) : VEIL_AT, veilMs = skipFrom >= 0 ? 320 : VEIL_MS;
        float veil = clamp((ms - veilAt) / veilMs);
        if (veil >= 1) { finish(); return; }
        setAlpha(1 - easeOut(veil));
        int w = getWidth(), h = getHeight();
        float dp = getResources().getDisplayMetrics().density;
        float tile = Math.min(w, h) * 0.22f;
        float logoOut = clamp((ms - LOGO_OUT_AT) / LOGO_OUT_MS);
        float lscale = back((ms - LOGO_AT) / LOGO_IN) * (1 + 0.14f * easeOut(logoOut));
        float lalpha = clamp((ms - LOGO_AT) / 160f) * (1 - easeOut(logoOut));
        if (shader == null) {   // before Android 13: the accent, a fade
            c.drawColor(Su.mix(Su.Pal.ACC1, Color.WHITE, 0.35f));
        } else {
            int bsz = Math.max(8, Math.round(tile * 108f / 72f));
            Bitmap lb = logo(bsz);
            shader.setFloatUniform("res", w, h);
            shader.setFloatUniform("t", ms / 1000f);
            shader.setFloatUniform("dp", dp);
            shader.setFloatUniform("a1", Color.red(Su.Pal.ACC1) / 255f, Color.green(Su.Pal.ACC1) / 255f, Color.blue(Su.Pal.ACC1) / 255f);
            shader.setFloatUniform("a2", Color.red(Su.Pal.ACC2) / 255f, Color.green(Su.Pal.ACC2) / 255f, Color.blue(Su.Pal.ACC2) / 255f);
            shader.setInputShader("logo", new BitmapShader(lb, Shader.TileMode.DECAL, Shader.TileMode.DECAL));
            shader.setFloatUniform("bsz", bsz);
            shader.setFloatUniform("tile", tile);
            shader.setFloatUniform("solid", 1 - easeOut((ms - GLASS_AT) / GLASS_MS));
            shader.setFloatUniform("lalpha", lalpha);
            shader.setFloatUniform("lscale", Math.max(0.01f, lscale));
            shader.setFloatUniform("shine", clamp((ms - SHINE_AT) / SHINE_MS));
            shader.setFloatUniform("rin", clamp((ms - RECTS_AT) / RECTS_MS) * 1.4f);
            shader.setFloatUniform("rout", clamp((ms - RECTS_OUT_AT) / 700f) * 1.3f);
            shader.setFloatUniform("bgin", easeOut(ms / BG_IN));
            paint.setShader(shader);
            c.drawRect(0, 0, w, h, paint);
        }
        // the name under the tile, in with it and out with it
        float nameA = clamp((ms - LOGO_AT - 260) / 300f) * (1 - easeOut(logoOut));
        if (nameA > 0) {
            word.setTextSize(Math.max(18 * dp, tile * 0.20f));
            word.setLetterSpacing(0.04f);
            word.setShadowLayer(14 * dp, 0, 0, Su.alpha(Su.Pal.ACC1, (int) (200 * nameA)));
            word.setAlpha((int) (255 * nameA));
            float y = h * 0.46f + tile * 0.5f * Math.max(1f, lscale) + 36 * dp + (1 - nameA) * 10 * dp;
            word.setColor(Su.mix(Su.Pal.ACC1, 0xFF1B1530, 0.55f));
            word.setAlpha((int) (255 * nameA));
            c.drawText("SwitchUNative", w / 2f, y, word);
        }
        postInvalidateOnAnimation();
    }

    private void finish() {
        if (finished) return;
        finished = true;
        post(() -> {
            if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
            if (logoBmp != null) { logoBmp.recycle(); logoBmp = null; }
            if (done != null) done.run();
        });
    }
}

package dev.switchu;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Arrays;

/**
 * SWITCHU: the scene behind the shader preparation (dev.peanuts.ui.PrepareCover): a small cluster of glass cubes floating and turning in 3D in the accent
 * gradient, and two rings of shining dots orbiting them, over the Glow waves. The larger ring fills with light as the shaders are prepared (progress), so
 * the count can be read from the scene too. Drawn on the canvas with a simple perspective (no GL): the faces are sorted far to near and see-through, the back
 * ones dimmer, so the cubes read as glass. Still (one frame) when the system's animations are off.
 */
public final class CubeScene extends View {
    // the cubes: centre (x, y, z), half size, spin speeds about x and y, phase
    private static final float[][] CUBES = {
            {0f, 0f, 0f, 0.5f, 0.31f, 0.47f, 0f},
            {-1.8f, 0.55f, 0.45f, 0.34f, -0.52f, 0.33f, 1.1f},
            {1.75f, -0.45f, -0.35f, 0.4f, 0.41f, -0.38f, 2.3f},
            {0.55f, 1.45f, -0.95f, 0.26f, -0.36f, 0.58f, 3.7f},
            {-0.7f, -1.4f, 0.8f, 0.28f, 0.55f, 0.29f, 4.4f},
            {1.35f, 1.15f, 1.05f, 0.19f, -0.62f, -0.45f, 5.2f},
            {-1.5f, -0.85f, -1.2f, 0.21f, 0.48f, 0.61f, 0.6f},
    };
    private static final int[][] FACES = {{0, 1, 2, 3}, {4, 7, 6, 5}, {0, 4, 5, 1}, {1, 5, 6, 2}, {2, 6, 7, 3}, {3, 7, 4, 0}};
    private static final float[][] NORMALS = {{0, 0, -1}, {0, 0, 1}, {0, -1, 0}, {1, 0, 0}, {0, 1, 0}, {-1, 0, 0}};
    private static final float[][] CORNERS = {{-1, -1, -1}, {1, -1, -1}, {1, 1, -1}, {-1, 1, -1}, {-1, -1, 1}, {1, -1, 1}, {1, 1, 1}, {-1, 1, 1}};
    private static final int RING = 60, RING2 = 34, TINTS = 8;
    private static final float CAM = 6.5f;

    private final int acc1, acc2;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.FILTER_BITMAP_FLAG), bg = new Paint();
    private final Path[] paths = new Path[CUBES.length * 6];
    private final float[] depth = new float[CUBES.length * 6], facing = new float[CUBES.length * 6], spec = new float[CUBES.length * 6];
    private final float[][] pts = new float[CUBES.length * 6][8];
    private final Integer[] order = new Integer[CUBES.length * 6];
    private final float[] dx = new float[RING + RING2], dy = new float[RING + RING2], dz = new float[RING + RING2];
    private final Bitmap[] glow = new Bitmap[TINTS];
    private final android.graphics.RectF box = new android.graphics.RectF();
    private final float dp;
    private float progress = -1, shown;   // -1: no count yet (the ring shimmers along); else 0..1, eased
    private float t;
    private long last;
    private ValueAnimator anim;

    // SWITCHU: the Home background (Backdrop style "cubes"): the same scene, larger and centred, over the theme's own colours, with no count; the backdrop's
    // ticker draws it (paused with it while a game runs), its speed and the calm setting as the other styles
    private final boolean backdrop;
    private int base = 0xFF0D0C16, b1, b2, b3;
    boolean moving = true;
    float speed = 1f;
    private long lastDraw;

    /** The Home background: the scene with the theme's background colours (base and three), driven by Backdrop's ticker */
    CubeScene(Context c, int base, int c1, int c2, int c3) {
        this(c, true);
        this.base = base; b1 = c1; b2 = c2; b3 = c3;
    }

    public CubeScene(Context c) { this(c, false); }

    private CubeScene(Context c, boolean backdrop) {
        super(c);
        dev.peanuts.ingame.Look.accent(c);   // the "switchu" prefs' accent, in the game's process too
        acc1 = dev.peanuts.ingame.Look.YELLOW;
        acc2 = dev.peanuts.ingame.Look.YELLOW2;
        this.backdrop = backdrop;
        b1 = acc1; b2 = acc2; b3 = mix(acc1, 0xFF3A7BFF, 0.5f);
        dp = c.getResources().getDisplayMetrics().density;
        for (int i = 0; i < paths.length; i++) { paths[i] = new Path(); order[i] = i; }
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeJoin(Paint.Join.ROUND);
        int gs = Math.max(8, Math.round(28 * dp));
        for (int k = 0; k < TINTS; k++) {   // a soft round light in a colour along the gradient, white at its heart
            int tint = mix(mix(acc1, acc2, k / (TINTS - 1f)), 0xFFFFFFFF, 0.35f);
            Bitmap b = Bitmap.createBitmap(gs, gs, Bitmap.Config.ARGB_8888);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new RadialGradient(gs / 2f, gs / 2f, gs / 2f, new int[] {0xFFFFFFFF, tint, Color.argb(90, Color.red(tint), Color.green(tint), Color.blue(tint)), 0},
                    new float[] {0f, 0.16f, 0.4f, 1f}, Shader.TileMode.CLAMP));
            new Canvas(b).drawCircle(gs / 2f, gs / 2f, gs / 2f, p);
            glow[k] = b;
        }
    }

    /** The share of the shaders prepared, 0 to 1 (PrepareCover.set) */
    public void progress(float p) { progress = Math.max(0f, Math.min(1f, p)); if (anim == null) { shown = progress; invalidate(); } }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (backdrop) return;   // the backdrop's ticker draws it
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1000);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        last = 0;
        anim.addUpdateListener(v -> {
            long now = System.nanoTime();
            if (last != 0) t += Math.min(0.05f, (now - last) / 1e9f);
            last = now;
            if (progress >= 0) shown += (progress - shown) * 0.08f;
            invalidate();
        });
        anim.start();
    }

    @Override protected void onDetachedFromWindow() { if (anim != null) { anim.cancel(); anim = null; } super.onDetachedFromWindow(); }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        background(c, w, h);

        if (backdrop) {   // its own clock, from frame to frame, as Backdrop.Anim's
            long now = android.os.SystemClock.uptimeMillis();
            if (moving && lastDraw != 0) t += Math.min(100, now - lastDraw) / 1000f * speed;
            lastDraw = now;
        }
        float cx = w / 2f, cy = h * (h > w ? 0.34f : 0.33f), unit = Math.min(w, h) * (h > w ? 0.15f : 0.122f);   // above the words under it
        if (backdrop) { cx = w * (h > w ? 0.5f : 0.62f); cy = h * (h > w ? 0.75f : 0.46f); unit = Math.min(w, h) * (h > w ? 0.16f : 0.16f); }   // Home: larger; landscape right of centre, where the hero's words leave room; portrait in the room under the shelf
        // the soft light the cluster sits in
        bg.setShader(new RadialGradient(cx, cy, unit * 3.2f, new int[] {alpha(mix(acc1, acc2, 0.5f), 120), alpha(acc1, 40), 0}, new float[] {0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, unit * 3.2f, bg);
        bg.setShader(null);

        float ay = t * 0.22f, ax = -0.38f + 0.06f * (float) Math.sin(t * 0.31f);   // the cluster turns slowly, nodding a little
        float cay = (float) Math.cos(ay), say = (float) Math.sin(ay), cax = (float) Math.cos(ax), sax = (float) Math.sin(ax);

        // the rings first into their arrays: the half behind the cluster is drawn before the cubes, the half in front after them
        ring(0, RING, 2.75f, 0.36f, t * 0.55f, cay, say, cax, sax);
        ring(RING, RING2, 2.25f, -0.62f, -t * 0.8f + 1.3f, cay, say, cax, sax);
        dots(c, cx, cy, unit, true);

        // the cubes: every face of every cube, projected, then sorted far to near
        float[] v = new float[24], n = new float[18];
        int f = 0;
        for (int k = 0; k < CUBES.length; k++) {
            float[] q = CUBES[k];
            float rx = t * q[4] + q[6], ry = t * q[5] + q[6] * 0.7f, bob = 0.08f * (float) Math.sin(t * 0.9f + q[6] * 1.7f);
            float crx = (float) Math.cos(rx), srx = (float) Math.sin(rx), cry = (float) Math.cos(ry), sry = (float) Math.sin(ry);
            for (int i = 0; i < 8; i++) {
                float x = CORNERS[i][0] * q[3], y = CORNERS[i][1] * q[3], z = CORNERS[i][2] * q[3];
                float[] r = turn(x, y, z, crx, srx, cry, sry);
                r = world(r[0] + q[0], r[1] + q[1] + bob, r[2] + q[2], cay, say, cax, sax);
                v[i * 3] = r[0]; v[i * 3 + 1] = r[1]; v[i * 3 + 2] = r[2];
            }
            for (int i = 0; i < 6; i++) {
                float[] r = turn(NORMALS[i][0], NORMALS[i][1], NORMALS[i][2], crx, srx, cry, sry);
                r = world(r[0], r[1], r[2], cay, say, cax, sax);
                n[i * 3] = r[0]; n[i * 3 + 1] = r[1]; n[i * 3 + 2] = r[2];
            }
            for (int i = 0; i < 6; i++, f++) {
                Path p = paths[f];
                p.rewind();
                float dz = 0;
                for (int j = 0; j < 4; j++) {
                    int vi = FACES[i][j];
                    float z = v[vi * 3 + 2], s = CAM / (CAM + z);
                    float px = cx + v[vi * 3] * unit * s, py = cy + v[vi * 3 + 1] * unit * s;
                    pts[f][j * 2] = px; pts[f][j * 2 + 1] = py;
                    if (j == 0) p.moveTo(px, py); else p.lineTo(px, py);
                    dz += z;
                }
                p.close();
                depth[f] = dz / 4;
                float nz = n[i * 3 + 2];
                facing[f] = -nz;   // towards the eye: the camera looks along +z
                // a light from the upper left, in front: the sheen on the faces turned to it
                float lx = -0.45f, ly = -0.6f, lz = -0.66f;
                float hx = lx, hy = ly, hz = lz - 1f, hl = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
                float d = (n[i * 3] * hx + n[i * 3 + 1] * hy + nz * hz) / hl;
                spec[f] = (float) Math.pow(Math.max(0, d), 10);
            }
        }
        Arrays.sort(order, (a, b) -> Float.compare(depth[b], depth[a]));
        edge.setStrokeWidth(1.4f * dp);
        for (int idx : order) {
            float[] q = pts[idx];
            boolean front = facing[idx] > 0;
            float lit = Math.max(0, facing[idx]);
            // glass: the gradient across the face, faint from behind, fuller from the front
            int a1 = front ? Math.round(70 + 80 * lit) : 34, a2 = front ? Math.round(50 + 70 * lit) : 24;
            fill.setShader(new LinearGradient(q[0], q[1], q[4], q[5], alpha(mix(acc1, 0xFFFFFFFF, 0.12f), a1), alpha(acc2, a2), Shader.TileMode.CLAMP));
            c.drawPath(paths[idx], fill);
            if (front && spec[idx] > 0.01f) {   // the sheen, from the face's upper corner
                fill.setShader(new LinearGradient(q[0], q[1], (q[0] + q[4]) / 2, (q[1] + q[5]) / 2, Color.argb(Math.round(190 * spec[idx]), 255, 255, 255), 0, Shader.TileMode.CLAMP));
                c.drawPath(paths[idx], fill);
            }
            edge.setShader(new LinearGradient(q[0], q[1], q[4], q[5], alpha(mix(acc1, 0xFFFFFFFF, 0.6f), front ? 230 : 70), alpha(mix(acc2, 0xFFFFFFFF, 0.5f), front ? 160 : 50), Shader.TileMode.CLAMP));
            c.drawPath(paths[idx], edge);
        }
        fill.setShader(null);
        edge.setShader(null);

        dots(c, cx, cy, unit, false);
    }

    /** n dots on a ring of radius rad about the cluster, its plane tilted by tilt, turned to angle spin; into dx, dy, dz from index at */
    private void ring(int at, int n, float rad, float tilt, float spin, float cay, float say, float cax, float sax) {
        float ct = (float) Math.cos(tilt), st = (float) Math.sin(tilt);
        for (int i = 0; i < n; i++) {
            double an = spin + i * 2 * Math.PI / n;
            float x = (float) Math.cos(an) * rad, z = (float) Math.sin(an) * rad, y = 0;
            float y2 = y * ct - z * st, z2 = y * st + z * ct;   // the ring's own tilt
            float[] r = world(x, y2, z2, cay, say, cax, sax);
            dx[at + i] = r[0]; dy[at + i] = r[1]; dz[at + i] = r[2];
        }
    }

    private void dots(Canvas c, float cx, float cy, float unit, boolean behind) {
        int lit = progress < 0 ? -1 : Math.round(shown * RING);
        for (int i = 0; i < RING + RING2; i++) {
            if ((dz[i] > 0) != behind) continue;
            boolean big = i < RING;
            float s = CAM / (CAM + dz[i]);
            float px = cx + dx[i] * unit * s, py = cy + dy[i] * unit * s;
            float tw = 0.75f + 0.25f * (float) Math.sin(t * 3.1f + i * 1.9f);   // a twinkle each
            float on;
            if (!big) on = 0.55f;
            else if (lit < 0) on = 0.35f + 0.65f * Math.max(0, (float) Math.cos((i / (float) RING) * 2 * Math.PI - t * 1.4f)) ;   // no count yet: a light running round
            else on = i < lit ? 1f : 0.22f;
            float depthFade = 0.55f + 0.45f * Math.max(0, Math.min(1, (1.8f - dz[i]) / 3.6f));
            float u = (big ? i : i - RING) / (float) (big ? RING : RING2);
            int k = Math.round((1 - Math.abs(2 * u - 1)) * (TINTS - 1));   // along the gradient and back round the ring
            float size = (big ? 15f : 9f) * dp * s * (0.7f + 0.3f * on);
            dot.setAlpha(Math.round(255 * Math.min(1f, on * tw * depthFade)));
            box.set(px - size, py - size, px + size, py + size);
            c.drawBitmap(glow[k], null, box, dot);
        }
    }

    private void background(Canvas c, int w, int h) {
        android.graphics.RuntimeShader s = c.isHardwareAccelerated() ? Fireflies.glowShader() : null;
        if (s != null) {
            s.setFloatUniform("res", w, h);
            s.setFloatUniform("t", t);
            Fireflies.rgb(s, "base", base);
            Fireflies.rgb(s, "c1", b1);
            Fireflies.rgb(s, "c2", b2);
            Fireflies.rgb(s, "c3", b3);
            s.setFloatUniform("light", dev.switchu.Su.luma(base) > 0.5f ? 1f : 0f);
            bg.setShader(s);
        } else bg.setShader(new LinearGradient(0, 0, w, h, mix(base, b1, 0.3f), mix(base, b2, 0.25f), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, bg);
        bg.setShader(null);
    }

    /** about the cube's own centre: x then y */
    private static float[] turn(float x, float y, float z, float crx, float srx, float cry, float sry) {
        float y1 = y * crx - z * srx, z1 = y * srx + z * crx;
        float x2 = x * cry + z1 * sry, z2 = -x * sry + z1 * cry;
        return new float[] {x2, y1, z2};
    }

    /** the whole cluster's turn: y, then the nod about x */
    private static float[] world(float x, float y, float z, float cay, float say, float cax, float sax) {
        float x1 = x * cay + z * say, z1 = -x * say + z * cay;
        float y2 = y * cax - z1 * sax, z2 = y * sax + z1 * cax;
        return new float[] {x1, y2, z2};
    }

    private static int mix(int a, int b, float k) { return dev.peanuts.ingame.Look.mix(a, b, k); }
    private static int alpha(int c, int a) { return dev.peanuts.ingame.Look.alpha(c, Math.max(0, Math.min(255, a))); }
}

package dev.switchu;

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

/**
 * The selection highlight as a ring of glass: the background under the ring, bent by the glass slab (Glass.AGSL, its bevel as deep as the ring is
 * thick), tinted with the highlight's colours (Halo.Look: the accent, the turning gradient, the rainbow or the player's own), lit along its outer
 * edge and glowing under. One per view that draws a highlight (the Halo, each Home tile); Tint and Solid glass draw the tinted ring alone.
 */
final class GlassRing {
    private final View host;
    private RenderNode node;
    private RuntimeShader agsl;
    private boolean failed;
    private final Path outer = new Path(), inner = new Path(), ring = new Path();
    private final RectF in = new RectF();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int effW = -1, effH = -1, effGen = -1;
    private float effR = -1, effT = -1;

    GlassRing(View host) {
        this.host = host;
        glow.setStyle(Paint.Style.STROKE);
        rim.setStyle(Paint.Style.STROKE);
        edge.setStyle(Paint.Style.STROKE);
    }

    /** The ring round r (in the host's coordinates), its corners radius, alpha 0 to 1 */
    void draw(Canvas c, RectF r, float radius, float alpha) {
        if (alpha <= 0.01f || r.isEmpty()) return;
        float d = host.getResources().getDisplayMetrics().density;
        Halo.Look l = Halo.Look.now;
        float t = Math.max(l.width * 2.4f, 7f) * d;   // the ring's thickness: a little slab of glass, not a line
        outer.reset();
        outer.addRoundRect(r, radius, radius, Path.Direction.CW);
        in.set(r.left + t, r.top + t, r.right - t, r.bottom - t);
        float ir = Math.max(0f, radius - t);
        inner.reset();
        inner.addRoundRect(in, ir, ir, Path.Direction.CW);
        ring.reset();
        ring.op(outer, inner, Path.Op.DIFFERENCE);

        // the glow under it, in the highlight's colours
        Paint dummy = fill;
        l.paint(dummy, glow, r.centerX(), r.centerY(), d, alpha);
        if (glow.getAlpha() > 0) { glow.setStrokeWidth(t + 6 * d); c.drawRoundRect(r, radius, radius, glow); }

        // the glass: the background under the ring, bent
        boolean full = "full".equals(Glass.mode(host.getContext())) && Build.VERSION.SDK_INT >= 33 && c.isHardwareAccelerated() && Glass.Back.ready();
        if (full) slab(c, r, radius, t, d, alpha);

        // its tint: the highlight's colour or gradient, see-through
        l.paint(fill, glow, r.centerX(), r.centerY(), d, alpha);
        fill.setStyle(Paint.Style.FILL);
        fill.setMaskFilter(null);
        fill.setAlpha((int) (255 * alpha * (full ? 0.5f : 0.85f)));
        c.drawPath(ring, fill);

        // the light: bright along the outer edge's top, a faint line round the inner edge
        rim.setStrokeWidth(Math.max(1f, 1.3f * d));
        rim.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xF2FFFFFF, 0x40FFFFFF, Shader.TileMode.CLAMP));
        rim.setAlpha((int) (255 * alpha * Math.min(1f, 0.2f + Glass.Look.edge * 1.6f)));   // Studio › Glass › Edge light
        c.drawPath(outer, rim);
        edge.setStrokeWidth(Math.max(1f, d));
        edge.setColor(0x59FFFFFF);
        edge.setAlpha((int) (0x59 * alpha));
        c.drawPath(inner, edge);
    }

    private void slab(Canvas c, RectF r, float radius, float t, float d, float alpha) {
        try {
            int w = (int) Math.ceil(r.width()), h = (int) Math.ceil(r.height());
            float pad = 10 * d;
            int pw = (int) Math.ceil(w + 2 * pad), ph = (int) Math.ceil(h + 2 * pad);
            if (node == null) node = new RenderNode("switchu-glass-ring");
            node.setPosition(0, 0, pw, ph);
            Canvas rc = node.beginRecording(pw, ph);
            try { rc.translate(-r.left, -r.top); Glass.Back.draw(rc, host, pad); } finally { node.endRecording(); }
            if (effGen != Glass.Look.gen || effW != w || effH != h || effR != radius || effT != t) {
                RenderEffect e = null;
                if (!failed) {
                    try { e = Glass.cachedEffect(host.getContext(), w, h, pad, radius, false, t, -1); }
                    catch (Throwable x) { failed = true; android.util.Log.w("switchu", "glass ring shader: " + x); }
                }
                node.setRenderEffect(e);
                effGen = Glass.Look.gen; effW = w; effH = h; effR = radius; effT = t;
            }
            node.setAlpha(alpha);
            c.save();
            c.clipPath(ring);
            c.translate(r.left - pad, r.top - pad);
            c.drawRenderNode(node);
            c.restore();
        } catch (Throwable ignored) {}
    }
}

package dev.switchu;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * Liquid glass as a background drawable, for views SwitchUNative does not make (Peanuts' Settings cards, through Skin): the same blurred and refracted
 * backdrop as a Glass panel, under the same frost, glare and rim. The view it is on is registered with the backdrop's tick, so it follows a moving background.
 */
final class GlassDrawable extends Drawable {
    private final View host;
    private final float[] radii;   // 8 values, as GradientDrawable's corner radii
    private final boolean full;
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), q = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RenderNode node;
    private boolean failed;
    private int effW, effH, effGen = -1;
    private float pad;
    private LinearGradient tint, glare, rim, frost;
    private final float strokeW;
    private float blurPx = -1;           // the frost's blur, -1: Studio's roughness
    private int tintTop, tintBottom;     // 0, 0: the reading tint of the theme
    private boolean dark;                // the game's menus: dark smoked glass whatever the theme

    GlassDrawable(View host, float[] radii) { this(host, radii, "full".equals(Glass.mode(host.getContext()))); }

    GlassDrawable(View host, float[] radii, boolean full) {
        this.host = host;
        this.radii = radii;
        this.full = full;
        strokeW = Su.dp(host.getContext(), 1);
        Glass.Back.register(host);
        Glass.Back.prime();
    }

    /** Frosted smoked glass over a game: its own blur (px) and tint, dark in a light theme too (the words on it are light) */
    GlassDrawable smoked(float blurPx, int tintTop, int tintBottom) {
        this.blurPx = blurPx; this.tintTop = tintTop; this.tintBottom = tintBottom; dark = true;
        if (!getBounds().isEmpty()) onBoundsChange(getBounds());
        return this;
    }

    static float[] radii(float r) { return new float[] { r, r, r, r, r, r, r, r }; }

    @Override protected void onBoundsChange(Rect b) {
        super.onBoundsChange(b);
        float w = b.width(), h = b.height();
        rect.set(b);
        path.reset();
        path.addRoundRect(rect, radii, Path.Direction.CW);
        // a page of settings: a reading frost, so the words stay clear over a busy background
        boolean lt = Su.Pal.light && !dark;
        tint = new LinearGradient(0, b.top, 0, b.bottom, tintTop != 0 ? tintTop : lt ? 0x66FFFFFF : 0x38101219, tintBottom != 0 ? tintBottom : lt ? 0x4DFFFFFF : 0x2A101219, Shader.TileMode.CLAMP);
        glare = new LinearGradient(0, b.top, 0, b.top + h * 0.5f, lt ? 0x55FFFFFF : 0x24FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP);
        rim = new LinearGradient(b.left, b.top, b.right, b.bottom, new int[] { 0xCCFFFFFF, 0x33FFFFFF, 0x10FFFFFF, 0x55FFFFFF }, new float[] { 0, 0.35f, 0.7f, 1 }, Shader.TileMode.CLAMP);
        frost = dark ? new LinearGradient(0, b.top, 0, b.bottom, 0xE0202228, 0xE8141518, Shader.TileMode.CLAMP)
                : new LinearGradient(0, b.top, 0, b.bottom, Su.Pal.CARD_T, Su.Pal.CARD_B, Shader.TileMode.CLAMP);
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        c.save();
        c.clipPath(path);
        boolean drew = full && c.isHardwareAccelerated() && Glass.Back.ready() && refracted(c, b);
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

    private boolean refracted(Canvas c, Rect b) {
        try {
            int w = b.width(), h = b.height();
            if (effGen != Glass.Look.gen) pad = blurPx >= 0 ? Su.dp(host.getContext(), 10) + blurPx : Glass.Look.pad(host.getContext());
            int pw = (int) Math.ceil(w + 2 * pad), ph = (int) Math.ceil(h + 2 * pad);
            if (node == null) node = new RenderNode("switchu-glass-drawable");
            node.setPosition(0, 0, pw, ph);
            Canvas rc = node.beginRecording(pw, ph);
            try { rc.translate(-b.left, -b.top); Glass.Back.draw(rc, host, pad); } finally { node.endRecording(); }
            if (effGen != Glass.Look.gen || effW != w || effH != h) {
                RenderEffect effect = null;
                if (!failed) {
                    try { effect = Glass.cachedEffect(host.getContext(), w, h, pad, Math.min(radii[0], Math.min(w, h) / 2f), true, -1, blurPx); }
                    catch (Throwable t) { failed = true; android.util.Log.w("switchu", "glass shader: " + t); }
                }
                if (effect == null) { float bl = Math.max(1f, Glass.Look.blur(host.getContext(), true)); effect = RenderEffect.createBlurEffect(bl, bl, Shader.TileMode.CLAMP); }
                node.setRenderEffect(effect);
                effGen = Glass.Look.gen; effW = w; effH = h;
            }
            c.save();
            c.translate(b.left - pad, b.top - pad);
            c.drawRenderNode(node);
            c.restore();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}

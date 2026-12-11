package dev.switchu;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * About's carousel: every game this build has a profile for (BuildConfig.NX_PROFILES), their icons as rounded squares in two rows gliding past in opposite
 * directions, fading at the ends, a glass sheen over each. Icons come from the art the launcher keeps (Art: nlib's icon, fetched when the player allows it);
 * a game without one gets a tile of the accent with its initials. Still under Calm.
 */
public final class GameCarousel extends View {
    private static final class Item { String tid, name, initials; Bitmap icon; BitmapShader shader; int bw; }

    private final List<Item> items = new ArrayList<>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), txt = new Paint(Paint.ANTI_ALIAS_FLAG), fade = new Paint();
    private final RectF r = new RectF();
    private final Matrix m = new Matrix();
    private final float d;
    private float time;
    private long last;
    private final boolean still;

    public GameCarousel(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        still = Su.prefs(c).getBoolean("calm", false);
        txt.setColor(0xFFFFFFFF);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(Su.TITLE);
        setLayerType(LAYER_TYPE_HARDWARE, null);   // the ends fade out (DST_IN over the layer)
        List<String> ids = new ArrayList<>();
        try {
            for (String l : dev.nxnative.android.BuildConfig.NX_PROFILES.split("\n")) {
                String[] col = l.split("\t");
                if (col.length < 2 || col[0].length() != 16) continue;
                Item it = new Item();
                it.tid = col[0].toUpperCase(java.util.Locale.ROOT);
                it.name = col[1].trim();
                StringBuilder ini = new StringBuilder();
                for (String w : it.name.split("[\\s:\\-]+")) if (!w.isEmpty() && Character.isLetterOrDigit(w.charAt(0)) && ini.length() < 2) ini.append(Character.toUpperCase(w.charAt(0)));
                it.initials = ini.toString();
                items.add(it);
                ids.add(it.tid);
            }
        } catch (Throwable ignored) {}
        Collections.shuffle(items, new Random(7));
        setContentDescription(items.size() + " supported games");
        int px = Math.round(96 * d);
        for (Item it : items) {
            Art.Meta meta = Art.meta(c, it.tid, it.name);
            String src = meta != null ? meta.nlibIcon : null;
            if (src == null || src.isEmpty()) continue;
            Su.image(c, Art.https(src), px, b -> { if (b != null) { it.icon = b; it.shader = null; invalidate(); } });
        }
    }

    /** How many games it shows */
    public int count() { return items.size(); }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), Math.round(2 * 84 * d + 12 * d + 16 * d));
    }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        if (last != 0 && !still) time += Math.min(100, now - last) / 1000f;
        last = now;
        if (items.isEmpty()) return;
        float w = getWidth(), tile = 84 * d, gap = 12 * d, step = tile + gap, top = 8 * d;
        int half = (items.size() + 1) / 2;
        for (int row = 0; row < 2; row++) {
            int start = row == 0 ? 0 : half, n = row == 0 ? half : items.size() - half;
            if (n <= 0) continue;
            float span = n * step, speed = (row == 0 ? 26 : -22) * d;
            float off = ((time * speed) % span + span) % span;
            float y = top + row * (tile + gap);
            float bob = (float) Math.sin(time * 0.9 + row) * 2 * d;
            for (float x0 = -span + off - (row == 1 ? step / 2 : 0); x0 < w + step; x0 += span) {
                for (int i = 0; i < n; i++) {
                    float x = x0 + i * step;
                    if (x + tile < 0 || x > w) continue;
                    draw(c, items.get(start + i), x, y + bob * ((i & 1) == 0 ? 1 : -1), tile);
                }
            }
        }
        // the ends fade out
        float e = Math.min(w * 0.12f, 64 * d);
        fade.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
        fade.setShader(new LinearGradient(0, 0, w, 0, new int[] { 0, 0xFF000000, 0xFF000000, 0 }, new float[] { 0, e / w, 1 - e / w, 1 }, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, getHeight(), fade);
        if (!still && isAttachedToWindow()) postInvalidateOnAnimation();
    }

    private void draw(Canvas c, Item it, float x, float y, float tile) {
        float rad = tile * 0.24f;
        r.set(x, y, x + tile, y + tile);
        p.setColor(0xFFFFFFFF);   // opaque: the last tile's rim left its 35 % white in the paint, and the shader is drawn at the paint's alpha
        if (it.icon != null) {
            if (it.shader == null) { it.shader = new BitmapShader(it.icon, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); it.bw = Math.max(1, Math.min(it.icon.getWidth(), it.icon.getHeight())); }
            float s = tile / it.bw;
            m.setScale(s, s);
            m.postTranslate(x - (it.icon.getWidth() * s - tile) / 2, y - (it.icon.getHeight() * s - tile) / 2);
            it.shader.setLocalMatrix(m);
            p.setShader(it.shader);
            c.drawRoundRect(r, rad, rad, p);
        } else {
            int h = it.tid.hashCode();
            float t = ((h >>> 3) % 100) / 100f;
            p.setShader(new LinearGradient(x, y, x + tile, y + tile, Su.mix(Su.Pal.ACC1, Su.Pal.ACC2, t * 0.5f), Su.mix(Su.Pal.ACC2, Su.Pal.ACC1, t * 0.5f), Shader.TileMode.CLAMP));
            c.drawRoundRect(r, rad, rad, p);
            txt.setTextSize(tile * 0.34f);
            c.drawText(it.initials, x + tile / 2, y + tile / 2 - (txt.descent() + txt.ascent()) / 2, txt);
        }
        // the glass over it: a sheen across the top, a light rim
        p.setShader(new LinearGradient(0, y, 0, y + tile * 0.55f, 0x40FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, rad, rad, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, d));
        p.setColor(0x59FFFFFF);
        c.drawRoundRect(r, rad, rad, p);
        p.setStyle(Paint.Style.FILL);
    }
}

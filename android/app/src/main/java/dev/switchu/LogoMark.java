package dev.switchu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

import dev.nxnative.android.R;

/**
 * SwitchUNative's mark where Peanuts had its peanut (the first-run setup, its "Setting up" cover): the app's tile (the accent gradient, the white U and
 * spark, a glass sheen) with a ring round it that fills as the setup's steps are done, a soft glow under it that swells at the end. {@link #paint} draws it
 * anywhere (SetupPeanut draws it in place of the peanut); as a view of its own it turns a short arc round the ring, a "working" mark.
 */
public final class LogoMark extends View {
    private static final Paint FILL = new Paint(Paint.ANTI_ALIAS_FLAG), RING = new Paint(Paint.ANTI_ALIAS_FLAG), GLOW = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF BOX = new RectF();
    private static final Matrix M = new Matrix();
    private static Drawable fg;

    private final boolean still;

    public LogoMark(Context c) { this(c, false); }

    /** still: a badge (the ring full, nothing turning; the sheen still crosses it now and then) */
    public LogoMark(Context c, boolean still) { super(c); this.still = still; setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }

    @Override protected void onDraw(Canvas c) {
        float t = (SystemClock.uptimeMillis() % 100000L) / 1000f;
        paint(c, getContext(), getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()), still ? 1 : -1, 0, t);
        if (still) postInvalidateDelayed(50); else postInvalidateOnAnimation();
    }

    /**
     * The mark at (cx, cy), size px across (the ring's outside). progress: how much of the ring is lit (0 to 1), -1 for a turning arc; pop: the end (0 to 1),
     * the tile a little larger and the glow fuller; t: seconds, for the sheen and the arc
     */
    public static void paint(Canvas c, Context ctx, float cx, float cy, float size, float progress, float pop, float t) {
        float d = ctx.getResources().getDisplayMetrics().density;
        int a1 = Su.Pal.ACC1, a2 = Su.Pal.ACC2;
        float ringR = size * 0.44f, tile = size * 0.52f * (1 + 0.10f * pop), rad = tile * 0.30f;
        // the glow
        float gr = size * (0.46f + 0.10f * pop);
        GLOW.setShader(new RadialGradient(cx, cy, gr, new int[] { Su.alpha(Su.mix(a1, a2, 0.5f), (int) (110 + 90 * pop)), Su.alpha(a1, 40), 0 }, new float[] { 0, 0.6f, 1 }, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, gr, GLOW);
        // the ring: its track, the part lit
        float sw = Math.max(2.5f * d, size * 0.022f);
        RING.setStyle(Paint.Style.STROKE);
        RING.setStrokeCap(Paint.Cap.ROUND);
        RING.setStrokeWidth(sw);
        RING.setShader(null);
        RING.setColor(Su.alpha(Su.mix(a1, 0xFFFFFFFF, 0.4f), 0x40));
        BOX.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR);
        c.drawOval(BOX, RING);
        SweepGradient sg = new SweepGradient(cx, cy, new int[] { a1, a2, Su.mix(a2, 0xFFFFFFFF, 0.3f), a1 }, new float[] { 0, 0.45f, 0.75f, 1 });
        float startDeg = progress < 0 ? (t * 260f) % 360f : -90f;
        M.setRotate(startDeg, cx, cy);
        sg.setLocalMatrix(M);
        RING.setShader(sg);
        if (progress < 0) c.drawArc(BOX, startDeg, 110, false, RING);
        else if (progress > 0.001f) c.drawArc(BOX, -90, 360 * Math.min(1f, progress), false, RING);
        RING.setShader(null);
        // the tile: the accent gradient, a sheen of glass over its top, a fine light rim
        BOX.set(cx - tile / 2, cy - tile / 2, cx + tile / 2, cy + tile / 2);
        FILL.setShader(new LinearGradient(BOX.left, BOX.top, BOX.right, BOX.bottom, new int[] { a1, Su.mix(a1, a2, 0.5f), a2 }, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(BOX, rad, rad, FILL);
        float sweep = (t * 0.35f) % 1f;   // a gleam crossing it now and then
        FILL.setShader(new LinearGradient(BOX.left + (sweep * 3 - 1) * tile, BOX.top, BOX.left + (sweep * 3 - 1) * tile + tile * 0.6f, BOX.bottom,
                new int[] { 0x00FFFFFF, 0x38FFFFFF, 0x00FFFFFF }, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(BOX, rad, rad, FILL);
        FILL.setShader(new LinearGradient(0, BOX.top, 0, BOX.top + tile * 0.5f, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(BOX, rad, rad, FILL);
        FILL.setShader(null);
        RING.setStrokeWidth(Math.max(1f, d));
        RING.setShader(new LinearGradient(0, BOX.top, 0, BOX.bottom, 0xCCFFFFFF, 0x33FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(BOX, rad, rad, RING);
        RING.setShader(null);
        // the U and the spark
        if (fg == null) fg = ctx.getDrawable(R_FG);
        if (fg != null) {
            float full = tile * 108f / 72f;
            fg.setBounds(Math.round(cx - full / 2), Math.round(cy - full / 2), Math.round(cx + full / 2), Math.round(cy + full / 2));
            fg.draw(c);
        }
    }

    private static final int R_FG = R.drawable.su_launcher_fg;
}

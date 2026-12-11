package dev.switchu;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;

/**
 * The game's menus (the quick menu's rail and rows, the game menu) as frosted liquid glass over the running game. The game draws into a SurfaceView, which
 * views cannot sample, so while a menu shows the game's last frame is copied (PixelCopy, at a third of the size: the frost hides it) a few times a second into
 * a view of the window's size that Glass.Back records in this process, the way Backdrop is recorded in the launcher's; the sheets are GlassDrawables over it,
 * smoked dark, blurred and bent at their edges. Before Android 13, or with no game surface, a smoked gradient with a light rim.
 */
public final class GameGlass {
    private GameGlass() {}

    private static WeakReference<SurfaceView> surface = new WeakReference<>(null);
    private static Snap snap;
    private static final ArrayList<WeakReference<View>> hosts = new ArrayList<>();
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static boolean looping, copying;
    private static Bitmap[] bufs = new Bitmap[2];
    private static int buf;

    /** The view Glass.Back records: the last copied frame, stretched over the window */
    static final class Snap extends View {
        Bitmap bmp;
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        Snap(android.content.Context c) { super(c); }
        @Override public void draw(Canvas c) {
            if (bmp == null || bmp.isRecycled()) { c.drawColor(0xFF101014); return; }
            c.save();
            c.scale(getWidth() / (float) bmp.getWidth(), getHeight() / (float) bmp.getHeight());
            c.drawBitmap(bmp, 0, 0, p);
            c.restore();
        }
    }

    /** GameActivity, once its views are in: the game's surface, and the view the glass samples (under everything, never drawn by its parent) */
    public static void attach(Activity a, SurfaceView sv, ViewGroup root) {
        surface = new WeakReference<>(sv);
        if (Build.VERSION.SDK_INT < 33 || snap != null && snap.getContext() == a) return;
        snap = new Snap(a);
        snap.setVisibility(View.INVISIBLE);
        root.addView(snap, 0, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Glass.Look.load(a);
        Glass.preload();
    }

    /**
     * A sheet's background: frosted smoked glass when the game can be sampled, else the smoked gradient. radiusDp rounds the corners on the side the sheet
     * opens from (left: a sheet on the right of the screen)
     */
    public static Drawable sheet(View host, float radiusDp, boolean roundLeft) {
        float r = radiusDp * host.getResources().getDisplayMetrics().density;
        float[] radii = roundLeft ? new float[] { r, r, 0, 0, 0, 0, r, r } : new float[] { 0, 0, r, r, r, r, 0, 0 };
        if (snap == null || Build.VERSION.SDK_INT < 33) return smoked(radii);
        Glass.Back.source = snap;
        Su.Pal.load(host.getContext());
        GlassDrawable g = new GlassDrawable(host, radii, true).smoked(Su.dp(host.getContext(), 24), 0x9E121218, 0xB80C0C10);
        hosts.add(new WeakReference<>(host));
        kick();
        return g;
    }

    private static Drawable smoked(float[] radii) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { 0xEE22222A, 0xF2141418 });
        d.setCornerRadii(radii);
        d.setStroke(1, 0x40FFFFFF);
        return d;
    }

    /** A menu opened: the frame copied now and a few times a second while one shows */
    public static void kick() {
        if (looping) return;
        looping = true;
        H.post(LOOP);
    }

    private static boolean anyShown() {
        for (Iterator<WeakReference<View>> it = hosts.iterator(); it.hasNext(); ) {
            View v = it.next().get();
            if (v == null || !v.isAttachedToWindow() && v.getParent() == null) { it.remove(); continue; }
            if (v.isShown()) return true;
        }
        return false;
    }

    private static final Runnable LOOP = new Runnable() {
        @Override public void run() {
            if (!anyShown()) { looping = false; return; }
            copy();
            H.postDelayed(this, 140);
        }
    };

    private static void copy() {
        SurfaceView sv = surface.get();
        if (sv == null || snap == null || copying || !sv.getHolder().getSurface().isValid() || sv.getWidth() <= 0) return;
        int w = Math.max(16, sv.getWidth() / 3), h = Math.max(16, sv.getHeight() / 3);
        Bitmap b = bufs[buf];
        if (b == null || b.getWidth() != w || b.getHeight() != h) { b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); bufs[buf] = b; }
        final Bitmap dst = b;
        copying = true;
        try {
            PixelCopy.request(sv, dst, result -> {
                copying = false;
                if (result != PixelCopy.SUCCESS || snap == null) return;
                snap.bmp = dst;
                buf ^= 1;
                Glass.Back.source = snap;
                Glass.Back.tick();
            }, H);
        } catch (Throwable t) { copying = false; }
    }
}

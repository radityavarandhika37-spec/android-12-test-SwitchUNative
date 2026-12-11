package dev.peanuts.ui;

import dev.nxnative.android.R;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.util.Locale;

/**
 * The screen over the game while its shaders are prepared before it starts (GameActivity.prewarmTick: the startup prewarm's pipelines, then the shader
 * parts of the game's programs, vka_pso.c pp_prepare; minutes for a large game, once per GPU driver). SWITCHU: floating glass cubes with a ring of lights
 * that fills as the count goes up (dev.switchu.CubeScene), then the game's cover and name, the progress strip with the count, and a line saying it happens once.
 */
public final class PrepareCover extends FrameLayout {
    private final ProgressBar bar;
    private final TextView count;
    private final dev.switchu.CubeScene back;   // SWITCHU: the cubes, the ring and the waves (was the home screen's background and a cracking peanut)

    private boolean skipped, closed;
    // SWITCHU: the whole job across starts. The host counts only what is left (what earlier starts prepared stays in the cache and is not counted again),
    // so the screen keeps the largest count it saw for this game and driver and shows the work done of that: a stop with Play anyway or Close does not
    // look like starting over
    private final android.content.SharedPreferences prepPrefs;
    private final String prepKey;

    /** driver: the GPU driver's name as the settings show it, null for the system's; playAnyway: the step stops and the game starts; close: the game is left */
    public PrepareCover(Activity a, String titleId, String name, String driver, Runnable playAnyway, Runnable close) {
        super(a);
        prepPrefs = a.getSharedPreferences("switchu_prepare", Context.MODE_PRIVATE);   // SWITCHU
        prepKey = "full_" + titleId + "_" + (driver == null ? "" : driver.replaceAll("[^A-Za-z0-9._-]", "_"));
        setClickable(true);   // nothing under it takes a touch
        setBackgroundColor(0xFF0D0C16);
        back = new dev.switchu.CubeScene(a);
        addView(back, new LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = PUi.dp(a, 24);
        col.setPadding(pad, pad, pad, pad);

        // SWITCHU: the game's cover, small, beside its name, under the cubes
        Bitmap icon = cover(a, titleId);
        LinearLayout who = new LinearLayout(a);
        who.setOrientation(LinearLayout.HORIZONTAL);
        who.setGravity(Gravity.CENTER_VERTICAL);
        if (icon != null) {
            ImageView img = new ImageView(a);
            img.setImageBitmap(icon);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            final float r = PUi.dp(a, 12);
            img.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); } });
            img.setClipToOutline(true);
            img.setElevation(PUi.dp(a, 6));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(PUi.dp(a, 56), PUi.dp(a, 56));
            ip.rightMargin = PUi.dp(a, 14);
            who.addView(img, ip);
        }
        if (name != null && !name.isEmpty() && !"null".equals(name)) {
            TextView title = PUi.text(a, name, 22, R.color.bn_text, 700);
            title.setTextColor(0xFFFFFFFF);
            title.setShadowLayer(PUi.dp(a, 8), 0, 0, 0x99000000);
            title.setMaxLines(2);
            title.setMaxWidth(PUi.dp(a, 420));
            who.addView(title, new LinearLayout.LayoutParams(-2, -2));
        }
        if (who.getChildCount() > 0) col.addView(who, new LinearLayout.LayoutParams(-2, -2));
        bar = Strip.of(a, PUi.col(a, R.color.bn_card_stroke), false);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(PUi.dp(a, 340), -2);
        bp.topMargin = PUi.dp(a, 16);
        col.addView(bar, bp);
        count = PUi.text(a, "Preparing shaders", 15, R.color.bn_text, 500);
        count.setTextColor(0xFFFFFFFF);
        count.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.topMargin = PUi.dp(a, 10);
        col.addView(count, cp);
        TextView drv = PUi.text(a, driver == null ? "For the system's graphics driver" : "For the graphics driver " + driver, 14, R.color.bn_text_2, 500);
        drv.setTextColor(0xC8FFFFFF);
        drv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-2, -2);
        dp.topMargin = PUi.dp(a, 6);
        col.addView(drv, dp);
        TextView once = PUi.small(a, "This happens once for each graphics driver. After that the game starts right away.");
        once.setTextColor(0x9EFFFFFF);
        once.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-2, -2);
        op.topMargin = PUi.dp(a, 14);
        col.addView(once, op);

        LayoutParams colp = new LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);   // under the cubes
        colp.bottomMargin = PUi.dp(a, 4);
        addView(col, colp);

        // Top right, as Home's header: Play anyway (what is prepared so far is kept, the rest at the next start) and Close
        LinearLayout actions = new LinearLayout(a);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        final View[] play = new View[1];
        play[0] = Library.headerAction(a, R.drawable.ic_play, "Play anyway", "Play anyway: start the game now and prepare the rest next time", null, v -> {
            if (skipped) return;
            skipped = true;
            play[0].setAlpha(0.4f);
            count.setText("Finishing the shader in progress, then the game starts");   // (a large one can take most of a minute)
            playAnyway.run();
        });
        actions.addView(play[0], PUi.wrap());
        View shut = Library.headerAction(a, R.drawable.ic_close, "Close", "Close: leave the game. Shaders prepared up to the last half minute are kept", null, v -> { if (closed) return; closed = true; close.run(); });
        LinearLayout.LayoutParams sp = PUi.wrap();
        sp.leftMargin = PUi.dp(a, 14);
        actions.addView(shut, sp);
        LayoutParams ap = new LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        ap.topMargin = PUi.dp(a, 16); ap.rightMargin = PUi.dp(a, 20);
        addView(actions, ap);
    }

    /** done of total, from the host (Native.prewarmProgress) */
    public void set(int done, int total) {
        if (total <= 0 || skipped) return;
        if (done > total) done = total;
        int full = prepPrefs.getInt(prepKey, 0);   // SWITCHU: the whole job, from the first start that counted it
        if (total > full) { full = total; prepPrefs.edit().putInt(prepKey, full).apply(); }
        int all = full - total + done;   // prepared before this start, and in it
        bar.setMax(full);
        bar.setProgress(all);
        count.setText(PUi.joined("Preparing shaders", String.format(Locale.US, "%,d of %,d", all, full), (int) (100L * all / full) + "%"));
        back.progress(all / (float) full);
    }

    private static Bitmap cover(Context c, String titleId) {
        if (titleId == null || titleId.isEmpty() || "null".equals(titleId)) return null;
        File f = new File(c.getFilesDir(), "icons/" + titleId + ".png");
        if (!f.isFile()) return null;
        // about twice the 176 dp it is shown at: a full-size icon is not decoded whole
        int target = Math.round(352 * c.getResources().getDisplayMetrics().density);
        BitmapFactory.Options b = new BitmapFactory.Options(); b.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), b);
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 1;
        while (o.inSampleSize < 16 && b.outWidth / (o.inSampleSize * 2) >= target && b.outHeight / (o.inSampleSize * 2) >= target) o.inSampleSize *= 2;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }
}

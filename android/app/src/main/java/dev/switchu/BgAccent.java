package dev.switchu;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;

import dev.nxnative.android.R;

import java.io.File;

/**
 * The accent taken from your own background (Studio › Background › "Accent from the background"):
 * the two most colourful hues of the picture, the GIF's first frame or the video's first frame.
 * Your own accent is kept aside while it is on and comes back when it is turned off.
 */
final class BgAccent {
    private BgAccent() {}

    static final String PREF = "bg_accent";
    private static final String OWN1 = "acc_own1", OWN2 = "acc_own2";

    static boolean on(Context c) { return Su.prefs(c).getBoolean(PREF, false); }

    /** Reads the background and lights the app in its colours; nothing changes for a grey or unreadable one */
    static void apply(Activity a) {
        Context app = a.getApplicationContext();
        SharedPreferences p = Su.prefs(app);
        String type = p.getString("bg_type", "anim"), path = p.getString("bg_path", "");
        if ("anim".equals(type) || path.isEmpty()) return;
        Su.IO.execute(() -> {
            int[] two = pick(frame(new File(path), type));
            Su.UI.post(() -> {
                if (!on(app)) return;
                if (two == null) { Notify.show(a, "No colour to take", "This background is mostly grey, so your own accent stays", R.drawable.pi_prism); return; }
                SharedPreferences.Editor e = p.edit();
                if (!p.contains(OWN1)) e.putInt(OWN1, p.getInt("acc1", Su.Pal.ACC1)).putInt(OWN2, p.getInt("acc2", Su.Pal.ACC2));
                e.putInt("acc1", two[0]).putInt("acc2", two[1]).apply();
                Su.Pal.load(app);
                Shell.restyle();
            });
        });
    }

    /** Your own accent back */
    static void restore(Context c) {
        SharedPreferences p = Su.prefs(c);
        if (!p.contains(OWN1)) return;
        p.edit().putInt("acc1", p.getInt(OWN1, Su.Pal.ACC1)).putInt("acc2", p.getInt(OWN2, Su.Pal.ACC2)).remove(OWN1).remove(OWN2).apply();
        Su.Pal.load(c);
    }

    /** You chose an accent yourself: it is yours now, and the background no longer sets it */
    static SharedPreferences.Editor chosen(SharedPreferences.Editor e) { return e.putBoolean(PREF, false).remove(OWN1).remove(OWN2); }

    private static Bitmap frame(File f, String type) {
        if (!f.isFile()) return null;
        try {
            if ("video".equals(type)) {
                MediaMetadataRetriever r = new MediaMetadataRetriever();
                try {
                    r.setDataSource(f.getPath());
                    Bitmap b = r.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                    return b == null ? null : small(b);
                } finally { try { r.release(); } catch (Exception ignored) {} }
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int s = 1;
            while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= 96) s *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = s;
            Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
            return b == null ? null : small(b);
        } catch (Throwable t) { return null; }
    }

    private static Bitmap small(Bitmap b) {
        if (Math.max(b.getWidth(), b.getHeight()) <= 96) return b;
        float k = 96f / Math.max(b.getWidth(), b.getHeight());
        Bitmap s = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
        if (s != b) b.recycle();
        return s;
    }

    /** 36 hue bins, each pixel weighted by how colourful and bright it is; the strongest bin, then the strongest one 40° or more from it */
    static int[] pick(Bitmap b) {
        if (b == null) return null;
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        b.recycle();
        float[] weight = new float[36], sumS = new float[36], sumV = new float[36], hx = new float[36], hy = new float[36];
        float[] hsv = new float[3];
        float total = 0;
        for (int c : px) {
            if (Color.alpha(c) < 128) continue;
            Color.colorToHSV(c, hsv);
            if (hsv[1] < 0.2f || hsv[2] < 0.18f) continue;
            float wt = hsv[1] * hsv[2];
            int bin = Math.min(35, (int) (hsv[0] / 10f));
            weight[bin] += wt; sumS[bin] += hsv[1] * wt; sumV[bin] += hsv[2] * wt;
            double r = Math.toRadians(hsv[0]);
            hx[bin] += (float) Math.cos(r) * wt; hy[bin] += (float) Math.sin(r) * wt;
            total += wt;
        }
        if (total < px.length * 0.02f) return null;
        // a bin's strength counts its neighbours a little, so one hue split over two bins still wins
        float[] score = new float[36];
        for (int i = 0; i < 36; i++) score[i] = weight[i] + 0.5f * (weight[(i + 35) % 36] + weight[(i + 1) % 36]);
        int first = 0;
        for (int i = 1; i < 36; i++) if (score[i] > score[first]) first = i;
        int second = -1;
        for (int i = 0; i < 36; i++) {
            int d = Math.abs(i - first); d = Math.min(d, 36 - d);
            if (d < 4 || weight[i] < total * 0.04f) continue;
            if (second < 0 || score[i] > score[second]) second = i;
        }
        int one = vivid(hx, hy, sumS, sumV, weight, first);
        int two;
        if (second >= 0) two = vivid(hx, hy, sumS, sumV, weight, second);
        else {
            float[] c = new float[3];
            Color.colorToHSV(one, c);
            c[0] = (c[0] + 40f) % 360f;
            two = Color.HSVToColor(c);
        }
        return new int[] { one, two };
    }

    /** The bin's mean hue, made bright and colourful enough to light buttons and rings */
    private static int vivid(float[] hx, float[] hy, float[] sumS, float[] sumV, float[] weight, int bin) {
        float hue = (float) Math.toDegrees(Math.atan2(hy[bin], hx[bin]));
        if (hue < 0) hue += 360f;
        float s = sumS[bin] / weight[bin], v = sumV[bin] / weight[bin];
        return Color.HSVToColor(new float[] { hue, Math.max(0.55f, Math.min(0.9f, s)), Math.max(0.85f, v) });
    }
}

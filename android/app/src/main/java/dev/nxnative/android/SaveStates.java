package dev.nxnative.android;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

import dev.peanuts.ingame.Look;

/**
 * SWITCHU: save states (the host's hle_savestate.c): the whole game as it stands, in a file, and back. The sheet, opened from the game menu's and the quick menu's
 * Save states row, has four places, each with a picture, its time and size, and Save, Load and Delete; while one is written or read a bar shows how far it is. A state
 * is tied to the version of the app that made it, so it is no replacement for the game's own save; the sheet says so.
 */
public final class SaveStates {
    private SaveStates() {}

    private static final int SLOTS = 4;
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static Dialog dialog;
    private static boolean busy;

    /** A game's states: filesDir/states/<title id>, inside the app: a state is of one installed version and can be over a gigabyte */
    private static File dir(Context c, String id) { return new File(c.getFilesDir(), "states/" + id.replaceAll("[^0-9A-Za-z_-]", "")); }

    static boolean isOpen() { return dialog != null; }

    static void open(Activity a, SurfaceView game) {
        if (dialog != null || a.isFinishing()) return;
        String id = String.valueOf(a.getIntent().getStringExtra("title_id"));
        new Sheet(a, game, dir(a, id)).show();
    }

    private static final class Sheet {
        final Activity a;
        final SurfaceView game;
        final File dir;
        final LinearLayout cards, work;
        final TextView note, doing, pct;
        final ProgressBar bar;
        final View[] first = new View[SLOTS];
        Dialog d;

        Sheet(Activity a, SurfaceView game, File dir) {
            this.a = a; this.game = game; this.dir = dir;
            Look.accent(a);
            d = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen) {
                @Override public boolean dispatchKeyEvent(KeyEvent e) {
                    int k = e.getKeyCode();
                    if (busy) return true;   // the game is being written or read: nothing else now
                    if (k == KeyEvent.KEYCODE_BUTTON_B || k == KeyEvent.KEYCODE_BUTTON_MODE) { if (e.getAction() == KeyEvent.ACTION_UP) { dev.peanuts.ui.MenuFeel.back(cards); dismiss(); } return true; }
                    if (k == KeyEvent.KEYCODE_BUTTON_A) return super.dispatchKeyEvent(new KeyEvent(e.getDownTime(), e.getEventTime(), e.getAction(), KeyEvent.KEYCODE_DPAD_CENTER, e.getRepeatCount()));
                    return super.dispatchKeyEvent(e);
                }
                @Override public void onBackPressed() { if (!busy) super.onBackPressed(); }
            };
            FrameLayout root = new FrameLayout(a);
            root.setBackgroundColor(0x66000000);
            root.setOnClickListener(v -> { if (!busy) d.dismiss(); });

            LinearLayout sheet = new LinearLayout(a);
            sheet.setOrientation(LinearLayout.VERTICAL);
            int p = Look.dp(a, 20);
            sheet.setPadding(p, Look.dp(a, 16), p, Look.dp(a, 16));
            sheet.setClickable(true);

            LinearLayout head = new LinearLayout(a);
            head.setGravity(Gravity.CENTER_VERTICAL);
            ImageView ic = new ImageView(a);
            ic.setImageDrawable(Look.icon(a, "save-state", Look.Ink.MENU));
            head.addView(ic, new LinearLayout.LayoutParams(Look.dp(a, 24), Look.dp(a, 24)));
            TextView title = text("Save states", 20, Look.TEXT, true);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
            tl.leftMargin = Look.dp(a, 10);
            head.addView(title, tl);
            TextView close = button("Close", false);
            close.setOnClickListener(v -> { if (!busy) d.dismiss(); });
            head.addView(close, new LinearLayout.LayoutParams(Look.dp(a, 84), Look.dp(a, 36)));
            sheet.addView(head);

            cards = new LinearLayout(a);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
            cl.topMargin = Look.dp(a, 12);
            sheet.addView(cards, cl);

            work = new LinearLayout(a);
            work.setOrientation(LinearLayout.VERTICAL);
            work.setGravity(Gravity.CENTER);
            doing = text("", 18, Look.TEXT, true);
            doing.setGravity(Gravity.CENTER);
            work.addView(doing);
            bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(1000);
            LayerDrawable track = new LayerDrawable(new android.graphics.drawable.Drawable[] { Look.round(0x2EFFFFFF, Look.dp(a, 5)), new ClipDrawable(Look.gradient(Look.dp(a, 5)), Gravity.LEFT, ClipDrawable.HORIZONTAL) });
            track.setId(0, android.R.id.background);
            track.setId(1, android.R.id.progress);
            bar.setProgressDrawable(track);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Look.dp(a, 420), Look.dp(a, 10));
            bl.topMargin = Look.dp(a, 18);
            work.addView(bar, bl);
            pct = text("", 13, Look.QUIET, false);
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
            pl.topMargin = Look.dp(a, 10);
            work.addView(pct, pl);
            work.setVisibility(View.GONE);
            sheet.addView(work, new LinearLayout.LayoutParams(-1, Look.dp(a, 190)));

            note = text("", 12.5f, Look.QUIET, false);
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
            nl.topMargin = Look.dp(a, 12);
            sheet.addView(note, nl);

            sheet.setBackground(Look.round(Look.SHEET, Look.dp(a, 22)));
            int sw = a.getResources().getDisplayMetrics().widthPixels;
            root.addView(sheet, new FrameLayout.LayoutParams(Math.min(sw - Look.dp(a, 32), Look.dp(a, 900)), -2, Gravity.CENTER));
            d.setContentView(root);
            Window w = d.getWindow();
            if (w != null) {
                w.setLayout(-1, -1);
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
                w.getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
                w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
            }
            d.setOnDismissListener(x -> { if (dialog == d) dialog = null; });
            sheet.setAlpha(0f);
            sheet.setScaleX(0.97f); sheet.setScaleY(0.97f);
            sheet.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Look.OPEN_MS).setInterpolator(Look.OUT).start();
        }

        void show() {
            fill(null, false);
            dialog = d;
            d.show();
            dev.peanuts.ui.MenuFeel.open(cards);
            focus(0);
        }

        private void focus(int slot) { View v = first[slot]; if (v != null) v.post(v::requestFocus); }

        private TextView text(String s, float sp, int color, boolean bold) {
            TextView t = new TextView(a);
            t.setText(s);
            t.setTextSize(sp);
            t.setTextColor(color);
            t.setTypeface(bold ? dev.switchu.Su.TITLE : dev.switchu.Su.BODY);
            return t;
        }

        /** strong: filled with the accent; the controller's focus rings it */
        private TextView button(String s, boolean strong) {
            TextView b = text(s, 13.5f, strong ? Look.ON_YELLOW : Look.TEXT, true);
            b.setGravity(Gravity.CENTER);
            b.setSingleLine();
            float r = Look.dp(a, 12);
            android.graphics.drawable.Drawable plain = strong ? Look.gradient(r) : Look.round(Look.CHIP, r);
            StateListDrawable sl = new StateListDrawable();
            sl.addState(new int[] { android.R.attr.state_focused }, new LayerDrawable(new android.graphics.drawable.Drawable[] { strong ? Look.gradient(r) : Look.round(0x55FFFFFF, r), strong ? ring() : Look.focus(a, 12) }));
            sl.addState(new int[] { android.R.attr.state_pressed }, Look.round(0x66FFFFFF, r));
            sl.addState(new int[0], plain);
            b.setBackground(sl);
            b.setFocusable(true);
            b.setClickable(true);
            b.setDefaultFocusHighlightEnabled(false);
            b.setOnFocusChangeListener((v, on) -> { if (on && !v.isInTouchMode()) dev.peanuts.ui.MenuFeel.move(v); });
            return b;
        }
        private android.graphics.drawable.Drawable ring() { android.graphics.drawable.GradientDrawable g = Look.round(0, Look.dp(a, 12)); g.setStroke(Look.dp(a, 2.5f), 0xFFFFFFFF); return g; }

        private File state(int i) { return new File(dir, "slot" + (i + 1) + ".state"); }
        private File picture(int i) { return new File(dir, "slot" + (i + 1) + ".jpg"); }
        private File about(int i) { return new File(dir, "slot" + (i + 1) + ".json"); }

        private long version() { try { return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).getLongVersionCode(); } catch (Exception e) { return 0; } }

        void fill(String message, boolean bad) {
            work.setVisibility(View.GONE);
            cards.setVisibility(View.VISIBLE);
            cards.removeAllViews();
            for (int i = 0; i < SLOTS; i++) {
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1);
                if (i > 0) l.leftMargin = Look.dp(a, 10);
                cards.addView(card(i), l);
            }
            note.setText(message != null ? message : "A state loads only in the app version that made it, so keep saving in the game too.");
            note.setTextColor(bad ? Look.BAD : Look.QUIET);
        }

        /** Why a state loads only while this game keeps running (the file's header: hle_savestate.c hdr_t.bound); empty: it loads after a restart too */
        private String once(int i) {
            byte[] h = new byte[208];
            try (java.io.RandomAccessFile r = new java.io.RandomAccessFile(state(i), "r")) { r.readFully(h); } catch (Exception e) { return ""; }
            int n = 112;
            while (n < h.length && h[n] != 0) n++;
            return new String(h, 112, n - 112, StandardCharsets.UTF_8);
        }
        /** This run of the app's game process */
        private static long run() { return android.os.Process.getStartElapsedRealtime() ^ (long) android.os.Process.myPid() << 40; }

        private View card(int i) {
            File f = state(i);
            boolean there = f.isFile(), over = false;
            long ver = version(), made = ver;
            String once = there ? once(i) : "";
            if (there) try {
                JSONObject o = new JSONObject(new String(Files.readAllBytes(about(i).toPath()), StandardCharsets.UTF_8));
                made = o.optLong("app", ver);
                over = !once.isEmpty() && o.optLong("run") != run();
            } catch (Exception ignored) {}
            LinearLayout c = new LinearLayout(a);
            c.setOrientation(LinearLayout.VERTICAL);
            int p = Look.dp(a, 8);
            c.setPadding(p, p, p, p);
            c.setBackground(Look.round(0x1FFFFFFF, Look.dp(a, 16)));
            ImageView pic = new ImageView(a) {
                @Override protected void onMeasure(int w, int h) { int x = MeasureSpec.getSize(w); setMeasuredDimension(x, x * 9 / 16); }
            };
            pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
            pic.setBackground(Look.round(0x33000000, Look.dp(a, 10)));
            pic.setClipToOutline(true);
            Bitmap b = there ? BitmapFactory.decodeFile(picture(i).getPath()) : null;
            if (b != null) pic.setImageBitmap(b);
            c.addView(pic, new LinearLayout.LayoutParams(-1, -2));
            TextView name = text("Slot " + (i + 1), 14, Look.TEXT, true);
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
            nl.topMargin = Look.dp(a, 6);
            c.addView(name, nl);
            String when = !there ? "Empty" : made != ver ? "From another app version" : over ? "Was only good until the game closed" : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(f.lastModified())) + "\n" + (once.isEmpty() ? size(f.length()) : "Until you close the game");
            TextView sub = text(when, 12, there && (made != ver || over) ? Look.BAD : Look.QUIET, false);
            sub.setLines(2);
            c.addView(sub);
            boolean can = there && made == ver && !over;
            TextView save = button("Save", !there), load = button("Load", true), del = button("Delete", false);
            LinearLayout row = new LinearLayout(a);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, Look.dp(a, 36));
            rl.topMargin = Look.dp(a, 8);
            if (can) { row.addView(load, new LinearLayout.LayoutParams(0, -1, 1)); LinearLayout.LayoutParams g = new LinearLayout.LayoutParams(0, -1, 1); g.leftMargin = Look.dp(a, 6); row.addView(save, g); }
            else row.addView(save, new LinearLayout.LayoutParams(0, -1, 1));
            c.addView(row, rl);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, Look.dp(a, 30));
            dl.topMargin = Look.dp(a, 6);
            c.addView(del, dl);
            del.setTextSize(12);
            if (!there) del.setVisibility(View.INVISIBLE);
            first[i] = can ? load : save;
            load.setOnClickListener(v -> run(i, false));
            save.setOnClickListener(v -> { if (!there || sure(save, "Replace?", "Save")) run(i, true); });
            del.setOnClickListener(v -> { if (sure(del, "Delete it?", "Delete")) { f.delete(); picture(i).delete(); about(i).delete(); dev.peanuts.ui.MenuFeel.select(del); fill("Slot " + (i + 1) + " is empty.", false); focus(i); } });
            return c;
        }

        /** The first press asks, a second within four seconds does it */
        private boolean sure(TextView b, String ask, String label) {
            if (ask.contentEquals(b.getText())) return true;
            b.setText(ask);
            UI.postDelayed(() -> b.setText(label), 4000);
            return false;
        }

        private String size(long n) { return n >= 1L << 30 ? String.format(Locale.getDefault(), "%.1f GB", n / (double) (1L << 30)) : Math.max(1, n >> 20) + " MB"; }

        private void run(int i, boolean save) {
            if (busy) return;
            busy = true;
            dev.peanuts.ui.MenuFeel.select(cards);
            work.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(cards.getHeight(), Look.dp(a, 160))));
            cards.setVisibility(View.GONE);
            work.setVisibility(View.VISIBLE);
            doing.setText(save ? "Saving to slot " + (i + 1) + "…" : "Loading slot " + (i + 1) + "…");
            note.setText("The game stands still for a moment. Keep it open until this is done.");
            note.setTextColor(Look.QUIET);
            bar.setProgress(0);
            pct.setText("0%");
            UI.post(new Runnable() {
                @Override public void run() {
                    if (!busy) return;
                    int p = Native.stateProgress();
                    if (p >= 0) { bar.setProgress(p * 10, true); pct.setText(p + "%"); }
                    UI.postDelayed(this, 60);
                }
            });
            if (!save) { go(i, false, null); return; }
            Bitmap shot = game != null && game.getWidth() > 0 ? Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888) : null;
            if (shot == null) { go(i, true, null); return; }
            try { PixelCopy.request(game, shot, r -> go(i, true, r == PixelCopy.SUCCESS ? shot : null), UI); } catch (Throwable t) { go(i, true, null); }
        }

        private void go(int i, boolean save, Bitmap shot) {
            new Thread(() -> {
                String[] why = { "" };
                boolean ok;
                if (save) {
                    dir.mkdirs();
                    ok = Native.stateSave(state(i).getPath(), why);
                    if (ok) try {
                        Files.write(about(i).toPath(), new JSONObject().put("app", version()).put("run", run()).toString().getBytes(StandardCharsets.UTF_8));
                        if (shot != null) try (FileOutputStream o = new FileOutputStream(picture(i))) { shot.compress(Bitmap.CompressFormat.JPEG, 88, o); } else picture(i).delete();
                    } catch (Exception ignored) {}
                } else ok = Native.stateLoad(state(i).getPath(), why);
                UI.post(() -> done(i, save, ok, why[0]));
            }, "switchu-state").start();
        }

        private void done(int i, boolean save, boolean ok, String why) {
            busy = false;
            if (dialog != d || a.isFinishing() || a.isDestroyed()) return;
            if (ok && !save) { bar.setProgress(1000); UI.postDelayed(d::dismiss, 120); return; }   // the game goes on from there
            String w = why == null || why.isEmpty() ? "" : ": " + why;
            boolean once = ok && !once(i).isEmpty();
            fill(once ? "Saved to slot " + (i + 1) + ", but it loads only until you close the game, because a movie or a sound was open. Save again a little later for one that stays."
                    : ok ? "Saved to slot " + (i + 1) + ". Keep saving in the game too: a state loads only in the app version that made it." : (save ? "Not saved" : "Not loaded") + w + ".", !ok);
            focus(i);
        }
    }
}

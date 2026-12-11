package dev.switchu;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.OverScroller;
import android.widget.TextView;

import dev.nxnative.android.R;
import dev.peanuts.ui.Library;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * SwitchUNative's Home (iiSU-inspired): the selected game's hero art across the top with its logo, the shelf of tiles (one row, or two), the status pills, the
 * dock and the pad's hints. A controller moves along the shelf and down to the dock; A plays (or opens what the game needs), X opens its store page, Y its
 * menu, Start Settings, Select Studio. The games, their states and what their tap runs are Peanuts' library's (Library.suGames).
 */
final class Home extends FrameLayout {
    final Activity a;
    private List<Library.SuGame> games = new ArrayList<>();
    private final Map<String, String> states = new HashMap<>();
    private static final String KNOWN = "known_games";   // the title IDs the library has ever listed (refresh): "Added to your library" is for the others only
    private final java.util.Set<String> known;
    private final boolean seeded;   // false on the first start with the list: every game then is put in it without a notification
    private boolean loadedOnce, isPaused = true, isCovered;
    private int zone;   // 0 the shelf, 1 the dock
    private String selId;

    private Hero hero;
    private Shelf shelf;
    private TextView name, count;
    private LinearLayout tags;
    private Dock dock;
    private Status status;
    private LinearLayout column;
    private View empty, access;
    private final Runnable artChanged = this::artChanged, libChanged = this::refresh;
    private final Runnable poll = () -> { if (!isPaused) refresh(); };

    Home(Activity a) {
        super(a);
        this.a = a;
        known = new java.util.HashSet<>(Su.prefs(a).getStringSet(KNOWN, java.util.Collections.emptySet()));
        seeded = Su.prefs(a).contains(KNOWN);
        setClipChildren(false);
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);   // Home moves its own selection (key): no view of it takes the focus frame
        build();
    }

    private int tileDp() {
        android.content.res.Configuration cf = getResources().getConfiguration();
        boolean two = "shelf".equals(Su.prefs(a).getString("home_layout", "carousel"));
        float h = cf.screenHeightDp, w = cf.screenWidthDp;
        float t = h > w ? Math.min(h * (two ? 0.13f : 0.18f), w * (two ? 0.24f : 0.3f))   // portrait: tiles by the width, three across and the next peeking in
                : Math.min(h * (two ? 0.2f : 0.27f), w * (two ? 0.12f : 0.16f));
        int scale = Su.prefs(a).getInt("tile_scale", 100);
        return (int) Math.max(two ? 72 : 88, Math.min(two ? 120 : 160, t) * scale / 100f);
    }

    private void build() {
        removeAllViews();
        builtFor = getResources().getConfiguration().orientation;
        Context c = a;
        hero = new Hero(c);
        boolean showHero = Su.prefs(c).getBoolean("home_hero", true);
        android.content.res.Configuration cf = getResources().getConfiguration();
        boolean port = cf.screenHeightDp > cf.screenWidthDp;   // portrait: a shorter hero, the shelf higher, the hints above the dock (not over it)
        addView(hero, Su.fl(Su.MATCH, Su.dp(c, cf.screenHeightDp * (port ? 0.46f : 0.64f)), Gravity.TOP));
        hero.setVisibility(showHero ? VISIBLE : GONE);

        Glass.Back.layer(hero);   // the glass on Home bends the hero art as well as the background

        column = Su.col(c);
        column.setClipChildren(false);
        addView(column, Su.fl(Su.MATCH, Su.MATCH, Gravity.TOP));

        // the top: who and how many on the left, the device on the right
        FrameLayout top = new FrameLayout(c);
        top.setPadding(Su.dp(c, 18), Su.dp(c, 12), Su.dp(c, 18), 0);
        Glass me = new Glass(c);   // clear, as the notifications' glass
        me.radius(26);
        me.setOrientation(LinearLayout.HORIZONTAL);
        me.setGravity(Gravity.CENTER_VERTICAL);
        me.setPadding(Su.dp(c, 7), Su.dp(c, 7), Su.dp(c, 18), Su.dp(c, 7));
        TextView mark = Su.text(c, "SU", 13, Su.Pal.onAccent(), Su.TITLE);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(Su.round(Su.Pal.ACC1, Su.dp(c, 19), 0xCCFFFFFF, Su.dp(c, 2)));
        me.addView(mark, Su.ll(Su.dp(c, 38), Su.dp(c, 38)));
        LinearLayout who = Su.col(c);
        who.setPadding(Su.dp(c, 12), 0, 0, 0);
        who.addView(Su.text(c, "SwitchU", 15, Su.Pal.TEXT, Su.TITLE));
        count = Su.text(c, "", 12, Su.Pal.SUB, Su.BOLD);
        who.addView(count);
        me.addView(who);
        me.setOnClickListener(v -> { Su.press(v); hello(v); });
        Su.pressable(me);
        top.addView(me, Su.fl(Su.WRAP, Su.WRAP, Gravity.START | Gravity.TOP));
        status = new Status(c);
        top.addView(status, Su.fl(Su.WRAP, Su.WRAP, Gravity.END | Gravity.TOP));
        column.addView(top, Su.ll(Su.MATCH, Su.WRAP));

        access = Kit.pill(c, "Allow file access", R.drawable.pi_folder, true, () -> {
            try { a.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, android.net.Uri.parse("package:" + a.getPackageName()))); }
            catch (Throwable t) { a.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); }
        });
        LinearLayout.LayoutParams alp = Su.ll(Su.WRAP, Su.WRAP);
        alp.gravity = Gravity.CENTER_HORIZONTAL;
        alp.topMargin = Su.dp(c, 8);
        access.setVisibility(Environment.isExternalStorageManager() ? GONE : VISIBLE);
        column.addView(access, alp);

        column.addView(new View(c), Su.ll(Su.MATCH, 0, 1));

        LinearLayout info = Su.col(c);
        info.setPadding(Su.dp(c, 30), 0, Su.dp(c, 30), Su.dp(c, 2));
        name = Su.title(c, "", 26);
        name.setTextColor(0xFFFFFFFF);   // over the hero art
        name.setShadowLayer(Su.dp(c, 10), 0, Su.dp(c, 1), 0xB0000000);
        Kit.ellipsize(name, 1);
        info.addView(name);
        tags = Su.row(c);
        tags.setPadding(0, Su.dp(c, 6), 0, 0);
        info.addView(tags);
        column.addView(info, Su.ll(Su.MATCH, Su.WRAP));

        shelf = new Shelf(c);
        column.addView(shelf, Su.ll(Su.MATCH, Su.WRAP));

        empty = emptyCard();
        empty.setVisibility(GONE);
        LinearLayout.LayoutParams elp = Su.ll(Su.WRAP, Su.WRAP);
        elp.gravity = Gravity.CENTER_HORIZONTAL;
        column.addView(empty, elp);
        if (port) column.addView(new View(c), Su.ll(Su.MATCH, 0, 0.6f));   // the room below the shelf as well as above

        FrameLayout bottom = new FrameLayout(c);
        bottom.setClipChildren(false);
        bottom.setPadding(Su.dp(c, 16), Su.dp(c, 10), Su.dp(c, 16), Su.dp(c, 12));
        dock = new Dock(c);
        FrameLayout hints = port ? new FrameLayout(c) : bottom;
        hints.setClipChildren(false);
        hints.addView(Kit.hints(c, "X", "Details", (Runnable) this::details), Su.fl(Su.WRAP, Su.WRAP, Gravity.START | Gravity.BOTTOM));
        hints.addView(Kit.hints(c, "A", "Play", (Runnable) this::activate, "Y", "Menu", (Runnable) this::menu), Su.fl(Su.WRAP, Su.WRAP, Gravity.END | Gravity.BOTTOM));
        if (port) {
            hints.setPadding(Su.dp(c, 16), 0, Su.dp(c, 16), 0);
            column.addView(hints, Su.ll(Su.MATCH, Su.WRAP));
        }
        bottom.addView(dock, Su.fl(Su.WRAP, Su.WRAP, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM));
        column.addView(bottom, Su.ll(Su.MATCH, Su.WRAP));
    }

    /** SwitchU's chip, tapped: the version, a chime and the rainbow round the screen */
    private void hello(View from) {
        Notify.celebrate(a, "SwitchUNative " + dev.nxnative.android.BuildConfig.VERSION_NAME, "Built on Peanuts Native", R.drawable.su_palette);
        from.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).withEndAction(() -> from.animate().scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(Su.BOUNCE).start()).start();
    }

    private View emptyCard() {
        Context c = a;
        Glass g = Kit.card(c);
        g.setGravity(Gravity.CENTER_HORIZONTAL);
        g.setPadding(Su.dp(c, 28), Su.dp(c, 22), Su.dp(c, 28), Su.dp(c, 22));
        TextView t = Su.title(c, "Your library is empty", 20);
        t.setGravity(Gravity.CENTER);
        g.addView(t);
        TextView b = Su.body(c, "Pick the folder with your games in Settings › Library. Games this app supports get a build, then they play from here.", 13.5f);
        b.setGravity(Gravity.CENTER);
        b.setMaxWidth(Su.dp(c, 420));
        b.setPadding(0, Su.dp(c, 8), 0, Su.dp(c, 16));
        g.addView(b);
        LinearLayout r = Su.row(c);
        r.addView(Kit.pill(c, "Add a game", R.drawable.su_add, true, () -> Installer.open(a)));
        r.addView(Su.space(c, 10, 1));
        r.addView(Kit.pill(c, "Supported games", R.drawable.su_store, false, () -> StoreFront.open(a)));
        g.addView(r);
        return g;
    }

    // ---- Life ----

    void shown() {
        Library.suChanged = libChanged;
        Art.listen(artChanged);
        access.setVisibility(Environment.isExternalStorageManager() ? GONE : VISIBLE);
        refresh();
        resumed();
    }

    void resumed() {
        isPaused = false;
        status.start();
        hero.motion(!isCovered);
        access.setVisibility(Environment.isExternalStorageManager() ? GONE : VISIBLE);
        removeCallbacks(poll);
        postDelayed(poll, 400);
    }

    void paused() { isPaused = true; status.stop(); hero.motion(false); removeCallbacks(poll); }

    /**
     * A page over Home: Home goes soft behind it. One picture of the screen is taken, made small and soft, and shown in Home's place; Home's own
     * views and the moving background stop. A live blur of Home redrew every glass panel and blurred the whole screen again each frame (16 to 30
     * fps in the Store on an Odin 3); the still costs nothing while the page is open.
     */
    void covered(boolean on) {
        if (on == isCovered && (on ? still != null || shooting : still == null)) return;
        isCovered = on;
        Glass.Back.frozen = on ? this : null;   // under a page Home's glass holds still
        hero.motion(!on && !isPaused);
        if (on) {
            if (Su.calm(a) || getWidth() == 0) { Shell.backdropPaused(true); return; }
            shooting = true;
            setRenderEffect(RenderEffect.createBlurEffect(Su.dp(a, 18), Su.dp(a, 18), Shader.TileMode.CLAMP));   // until the still is ready (a frame)
            android.graphics.Bitmap shot = android.graphics.Bitmap.createBitmap(getWidth(), getHeight(), android.graphics.Bitmap.Config.ARGB_8888);
            int[] at = new int[2];
            getLocationInWindow(at);
            try {
                android.view.PixelCopy.request(a.getWindow(), new android.graphics.Rect(at[0], at[1], at[0] + getWidth(), at[1] + getHeight()), shot, r -> {
                    shooting = false;
                    if (r != android.view.PixelCopy.SUCCESS || !isCovered) { shot.recycle(); return; }
                    showStill(soft(shot));
                }, Su.UI);
            } catch (Throwable t) { shooting = false; }
        } else {
            setRenderEffect(null);
            if (still != null) { Kit.remove(still); still = null; }
            for (View v : hidden) v.setVisibility(VISIBLE);
            hidden.clear();
            Shell.backdropPaused(false);
        }
    }

    private ImageView still;
    private boolean shooting;
    private final List<View> hidden = new ArrayList<>();

    private void showStill(android.graphics.Bitmap b) {
        still = new ImageView(a);
        still.setScaleType(ImageView.ScaleType.FIT_XY);
        still.setImageBitmap(b);
        hidden.clear();
        for (int i = 0; i < getChildCount(); i++) { View v = getChildAt(i); if (v.getVisibility() == VISIBLE) { hidden.add(v); v.setVisibility(INVISIBLE); } }
        addView(still, Su.fl(Su.MATCH, Su.MATCH, Gravity.CENTER));
        setRenderEffect(null);
        Shell.backdropPaused(true);   // the page shows over a still: the background need not move
    }

    /** The screen's picture, small and soft: a sixth of its size, three box blurs each way (cheap on a picture that small) */
    private static android.graphics.Bitmap soft(android.graphics.Bitmap big) {
        int w = Math.max(8, big.getWidth() / 6), h = Math.max(8, big.getHeight() / 6);
        android.graphics.Bitmap s = android.graphics.Bitmap.createScaledBitmap(big, w, h, true);
        big.recycle();
        int[] px = new int[w * h], tmp = new int[w * h];
        s.getPixels(px, 0, w, 0, 0, w, h);
        for (int pass = 0; pass < 3; pass++) { box(px, tmp, w, h, 3, true); box(tmp, px, w, h, 3, false); }
        if (!s.isMutable()) s = s.copy(android.graphics.Bitmap.Config.ARGB_8888, true);
        s.setPixels(px, 0, w, 0, 0, w, h);
        return s;
    }

    private static void box(int[] in, int[] out, int w, int h, int r, boolean across) {
        int n = across ? w : h, lines = across ? h : w;
        for (int l = 0; l < lines; l++) {
            int ar = 0, ag = 0, ab = 0, cnt = 0;
            for (int i = -r; i <= r; i++) { int k = Math.max(0, Math.min(n - 1, i)); int p = in[across ? l * w + k : k * w + l]; ar += p >> 16 & 255; ag += p >> 8 & 255; ab += p & 255; cnt++; }
            for (int i = 0; i < n; i++) {
                out[across ? l * w + i : i * w + l] = 0xFF000000 | (ar / cnt) << 16 | (ag / cnt) << 8 | (ab / cnt);
                int o = Math.max(0, Math.min(n - 1, i - r)), q = Math.max(0, Math.min(n - 1, i + r + 1));
                int po = in[across ? l * w + o : o * w + l], pq = in[across ? l * w + q : q * w + l];
                ar += (pq >> 16 & 255) - (po >> 16 & 255); ag += (pq >> 8 & 255) - (po >> 8 & 255); ab += (pq & 255) - (po & 255);
            }
        }
    }

    // SWITCHU: Home is built for one shape of the window (the hero's height, the tiles, where the hints go): a turn between portrait and landscape builds it again
    private int builtFor = -1;
    @Override protected void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        if (builtFor != -1 && nc.orientation != builtFor) post(this::restyle);
    }

    void restyle() {
        String keep = selId;
        build();   // every view new: the still a page showed over went with them
        selId = keep; loadedOnce = false; games = new ArrayList<>(); refresh(); if (!isPaused) status.start();
        if (isCovered) {   // still under a page (Studio): blurred live until it closes, as before the still was taken
            still = null; hidden.clear(); shooting = false;
            hero.motion(false);
            setRenderEffect(RenderEffect.createBlurEffect(Su.dp(a, 18), Su.dp(a, 18), Shader.TileMode.CLAMP));
        }
    }

    // ---- The games ----

    private static String sig(List<Library.SuGame> l) { StringBuilder b = new StringBuilder(); for (Library.SuGame g : l) b.append(g.titleId).append(g.state).append('|'); return b.toString(); }

    void refresh() {
        List<Library.SuGame> now = Library.suGames(a);
        List<String> ids = new ArrayList<>();
        for (Library.SuGame g : now) ids.add(g.titleId);
        Art.owned(ids);
        Folders.placeNewSaves(a, now);   // a new game keeps its save in the saves folder, under its name
        sort(now);
        boolean same = sig(now).equals(sig(games));
        boolean structure = now.size() != games.size();
        if (!structure) for (int i = 0; i < now.size(); i++) if (!now.get(i).titleId.equals(games.get(i).titleId)) { structure = true; break; }
        // what changed in front of the player: a build that ended, a game that came
        for (Library.SuGame g : now) {
            String was = states.get(g.titleId);
            if (loadedOnce && was != null && !was.equals(g.state) && g.ready && !was.startsWith("Ready")) {
                Notify.celebrate(a, g.name + " is installed", "Ready to play. Press A to start.", iconSrc(g));
                shelf.finished(g.titleId);
            }
            else if (loadedOnce && was == null && !states.isEmpty() && seeded && !known.contains(g.titleId)) Notify.show(a, "Added to your library", g.name, iconSrc(g));
            states.put(g.titleId, g.state);
        }
        // the games the library has ever listed, kept across starts: a game the scan lists late (a slow folder, an unbuilt game on the SD card) is not new each time
        // the app opens. The first start with this list fills it without a word
        boolean grew = false;
        for (Library.SuGame g : now) grew |= known.add(g.titleId);
        if (grew) Su.prefs(a).edit().putStringSet(KNOWN, new java.util.HashSet<>(known)).apply();
        loadedOnce = true;
        games = now;
        count.setText(now.isEmpty() ? "No games yet" : now.size() == 1 ? "1 game" : now.size() + " games");   // beside the mark, top left
        empty.setVisibility(now.isEmpty() ? VISIBLE : GONE);
        shelf.setVisibility(now.isEmpty() ? GONE : VISIBLE);
        if (structure) shelf.setGames(now, selId);
        else if (!same) shelf.restate(now);
        Library.SuGame s = selected();
        info(s, !same || structure);
        boolean building = false;
        for (Library.SuGame g : now) building |= g.building;
        removeCallbacks(poll);
        if (building && !isPaused) postDelayed(poll, 1500);
    }

    private void sort(List<Library.SuGame> l) {
        boolean az = "az".equals(Su.prefs(a).getString("home_sort", "recent"));
        Collections.sort(l, (x, y) -> {
            int rx = rank(x), ry = rank(y);
            if (rx != ry) return rx - ry;
            if (!az && x.used != y.used) return Long.compare(y.used, x.used);
            return x.name.compareToIgnoreCase(y.name);
        });
    }

    private static int rank(Library.SuGame g) { return g.building ? 0 : g.ready ? 1 : g.buildNeeded ? 2 : 3; }

    Library.SuGame selected() { int i = shelf.sel; return i >= 0 && i < games.size() ? games.get(i) : null; }

    String iconSrc(Library.SuGame g) {
        Art.Meta m = Art.meta(a, g.titleId, g.name);
        File own = Library.suIconFile(a, g.titleId);
        String s = Art.icon(a, m, own != null);
        return s != null ? s : own != null ? own.getPath() : null;
    }

    private void artChanged() { shelf.reloadArt(); Library.SuGame s = selected(); if (s != null) info(s, true); }

    private void info(Library.SuGame g, boolean force) {
        if (g == null) { name.setText(""); tags.removeAllViews(); hero.set(null, null, null, null); return; }
        if (!force && g.titleId.equals(selId)) return;
        boolean moved = !g.titleId.equals(selId);
        selId = g.titleId;
        name.setText(g.name);
        if (moved) { name.setAlpha(0f); name.setTranslationX(Su.dp(a, -10)); name.animate().alpha(1f).translationX(0).setDuration(380).setInterpolator(Su.SPRING).start(); }
        tags.removeAllViews();
        // one line of plain words: the state in its colour, then when it was played and who made it, quieter
        int col = g.ready ? 0xFF6EE7A0 : g.building ? 0xFFFFFFFF : g.buildNeeded ? 0xFFFFC56B : 0xCCFFFFFF;
        Art.Meta m = Art.meta(a, g.titleId, g.name);
        StringBuilder rest = new StringBuilder();
        if (g.used > 0) rest.append("   \u00b7   Played ").append(DateUtils.getRelativeTimeSpanString(g.used, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
        if (m.publisher != null && !m.publisher.isEmpty()) rest.append("   \u00b7   ").append(m.publisher);
        android.text.SpannableStringBuilder line = new android.text.SpannableStringBuilder(g.state);
        line.setSpan(new android.text.style.ForegroundColorSpan(col), 0, line.length(), 0);
        int at = line.length();
        line.append(rest);
        line.setSpan(new android.text.style.ForegroundColorSpan(0xE6FFFFFF), at, line.length(), 0);
        TextView words = Su.text(a, "", 15, 0xFFFFFFFF, Su.BOLD);
        words.setText(line);
        words.setShadowLayer(Su.dp(a, 8), 0, Su.dp(a, 1), 0xC0000000);
        tags.addView(Kit.ellipsize(words, 1));
        String id = g.titleId;
        removeCallbacks(heroLater);
        heroLater = () -> { if (id.equals(selId)) hero.set(Art.hero(a, m), Art.logo(a, m), iconSrc(g), g.name); };
        hero.saturate(colour(g), moved);
        postDelayed(heroLater, moved ? 110 : 0);
    }
    private Runnable heroLater = () -> {};

    /** How much colour a game's art shows: none until it is installed, rising with its build's progress, full once it is ready */
    static float colour(Library.SuGame g) {
        if (g == null || g.ready) return 1f;
        if (g.building) return Math.max(0, g.percent) / 100f;
        return 0f;
    }

    /** A filter that leaves this much of the picture's colour (0 grey, 1 as it is) */
    static android.graphics.ColorFilter saturation(float s) {
        if (s >= 0.995f) return null;
        android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
        cm.setSaturation(Math.max(0f, s));
        return new android.graphics.ColorMatrixColorFilter(cm);
    }

    /** The game's name over the hero, unless its logo shows there */
    private void nameShown(boolean on) {
        if (name == null || (name.getVisibility() == VISIBLE) == on) return;
        name.setVisibility(on ? VISIBLE : GONE);
    }

    // ---- What a key or a tap does ----

    void activate() {
        if (zone == 1) { dock.run(); return; }
        Library.SuGame g = selected();
        if (g == null) return;
        Su.press(shelf);
        shelf.dip();
        g.tap.run();
    }

    void details() { Library.SuGame g = selected(); if (g != null) StorePage.open(a, g.titleId, g.name); }

    void menu() { Library.SuGame g = selected(); if (g != null) GameMenu.open(a, g); }

    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT: {
                if (!down) return true;
                int d = k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
                if (zone == 0) shelf.step(d, 0); else dock.step(d);
                return true;
            }
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_DPAD_DOWN: {
                if (!down) return true;
                int d = k == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1;
                if (zone == 0) { if (!shelf.step(0, d) && d > 0) setZone(1); }
                else if (d < 0) setZone(0);
                return true;
            }
            case KeyEvent.KEYCODE_BUTTON_L1: case KeyEvent.KEYCODE_BUTTON_R1:
                if (down && zone == 0) shelf.step(k == KeyEvent.KEYCODE_BUTTON_L1 ? -5 : 5, 0);
                return true;
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER:
                if (!down && !e.isCanceled()) activate();
                return true;
            case KeyEvent.KEYCODE_BUTTON_X: if (!down) details(); return true;
            case KeyEvent.KEYCODE_BUTTON_Y: if (!down) menu(); return true;
            case KeyEvent.KEYCODE_BUTTON_START: if (!down) Shell.openSettings(); return true;
            case KeyEvent.KEYCODE_BUTTON_SELECT: if (!down) Studio.open(a); return true;
            case KeyEvent.KEYCODE_BUTTON_B: return true;   // Home is the top: B does not leave the app
            default: return false;
        }
    }

    private void setZone(int z) {
        if (zone == z) return;
        zone = z;
        shelf.setActive(z == 0);
        dock.setActive(z == 1);
        Su.tick(this);
    }

    // ---- The hero: the selected game's art, its logo or name ----

    final class Hero extends FrameLayout {
        private final ImageView[] art = new ImageView[2];
        private int front;
        private final ImageView logo;
        private final TextView title;
        private String heroNow, logoNow;
        private ValueAnimator drift;
        private float sat = 1f;
        private ValueAnimator satAnim;

        /** The art's colour (colour()), eased there; jump: a new game's art takes it at once */
        void saturate(float to, boolean jump) {
            if (satAnim != null) satAnim.cancel();
            if (jump || Math.abs(to - sat) < 0.01f) { applySat(to); return; }
            satAnim = ValueAnimator.ofFloat(sat, to);
            satAnim.setDuration(1200);
            satAnim.setInterpolator(Su.SOFT);
            satAnim.addUpdateListener(x -> applySat((float) x.getAnimatedValue()));
            satAnim.start();
        }

        private void applySat(float v) {
            sat = v;
            android.graphics.ColorFilter f = saturation(v);
            for (ImageView i : art) i.setColorFilter(f);
            logo.setColorFilter(f);
        }

        Hero(Context c) {
            super(c);
            for (int i = 0; i < 2; i++) { art[i] = new ImageView(c); art[i].setScaleType(ImageView.ScaleType.CENTER_CROP); addView(art[i], Su.fl(Su.MATCH, Su.MATCH, Gravity.CENTER)); }
            mask.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
            logo = new ImageView(c);
            logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            logo.setAdjustViewBounds(true);
            FrameLayout.LayoutParams lp = Su.fl(Su.MATCH, Su.MATCH, Gravity.CENTER);
            addView(logo, lp);
            title = Su.title(c, "", 40);
            title.setGravity(Gravity.CENTER);
            title.setTextColor(0xFFFFFFFF);
            title.setShadowLayer(Su.dp(c, 14), 0, Su.dp(c, 2), 0xAA000000);
            title.setMaxLines(2);
            addView(title, Su.fl(Su.MATCH, Su.WRAP, Gravity.CENTER));
            title.setVisibility(GONE);
        }

        private final Paint mask = new Paint();

        /** The art fades into the backdrop (an alpha mask, so the background's own colours and motion show through); the logo is drawn over it, whole */
        @Override protected void dispatchDraw(Canvas c) {
            long t = getDrawingTime();
            int sc = c.saveLayer(0, 0, getWidth(), getHeight(), null);
            drawChild(c, art[1 - front], t);
            drawChild(c, art[front], t);
            c.drawRect(0, 0, getWidth(), getHeight(), mask);
            c.restoreToCount(sc);
            drawChild(c, logo, t);
            drawChild(c, title, t);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            Shader fade = new LinearGradient(0, 0, 0, h, new int[] { 0xFF000000, 0xFF000000, 0x99000000, 0x00000000 }, new float[] { 0f, 0.42f, 0.72f, 1f }, Shader.TileMode.CLAMP);
            android.content.SharedPreferences p = Su.prefs(getContext());
            if ("anim".equals(p.getString("bg_type", "anim")) && "cubes".equals(p.getString("bg_style", ""))) {
                // the Cubes background: a soft window in the art where the cubes turn (CubeScene's backdrop layout), so they glow through it
                View home = (View) getParent();
                int H = home != null && home.getHeight() > 0 ? home.getHeight() : Math.round(h / 0.64f);
                boolean port = H > w;
                float cx = w * (port ? 0.5f : 0.62f), cy = H * (port ? 0.75f : 0.46f), r = Math.min(w, H) * 0.16f * 3.4f;
                Shader hole = new android.graphics.RadialGradient(cx, cy, r, new int[] { 0x30000000, 0x70000000, 0xFF000000 }, new float[] { 0f, 0.55f, 1f }, Shader.TileMode.CLAMP);
                fade = new android.graphics.ComposeShader(fade, hole, android.graphics.PorterDuff.Mode.DST_IN);
            }
            mask.setShader(fade);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) logo.getLayoutParams();
            int side = (int) (w * 0.27f), vert = (int) (h * 0.2f);
            lp.setMargins(side, vert, side, (int) (h * 0.36f));
            logo.setLayoutParams(lp);
            FrameLayout.LayoutParams tp = (FrameLayout.LayoutParams) title.getLayoutParams();
            tp.setMargins(side / 2, 0, side / 2, (int) (h * 0.16f));
            title.setLayoutParams(tp);
        }

        void set(String heroSrc, String logoSrc, String iconSrc, String name) {
            boolean blurred = heroSrc == null;
            String src = blurred ? iconSrc : heroSrc;
            String key = (blurred ? "blur:" : "") + src;
            if (!key.equals(heroNow)) {
                heroNow = key;
                if (src == null) show(new GradientDrawable(GradientDrawable.Orientation.TL_BR, Su.Pal.grad()), blurred);
                else Su.image(a, src, blurred ? 256 : 1600, b -> {
                    if (!key.equals(heroNow)) return;   // moved on before it came: the newer picture shows instead
                    show(b == null ? new GradientDrawable(GradientDrawable.Orientation.TL_BR, Su.Pal.grad()) : new android.graphics.drawable.BitmapDrawable(getResources(), b), blurred);
                });
            }
            String lk = logoSrc + "|" + name;
            if (!lk.equals(logoNow)) {
                logoNow = lk;
                logo.animate().cancel();
                logo.setAlpha(0f);
                title.setVisibility(GONE);
                if (logoSrc != null) Su.image(a, logoSrc, 900, b -> {
                    if (!lk.equals(logoNow)) return;
                    if (b == null) { showTitle(name, blurred); nameShown(true); return; }
                    logo.setImageBitmap(b); nameShown(false);   // the logo names the game: the line under it keeps only the tags
                    logo.setScaleX(0.9f); logo.setScaleY(0.9f);
                    logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(520).setInterpolator(Su.SPRING).start();
                });
                else { logo.setImageDrawable(null); showTitle(name, blurred); nameShown(true); }
            }
        }

        private void showTitle(String name, boolean blurred) {
            if (true) { title.setVisibility(GONE); return; }   // the name is in the info line under the hero: never twice
            title.setText(name);
            title.setVisibility(VISIBLE);
            title.setAlpha(0f);
            title.animate().alpha(1f).setDuration(420).start();
        }

        /**
         * The picture into the layer behind, which then fades in over the other. The layers are chosen now, when the picture is here (not when the move
         * started), and a fade's end clears the old layer only while it is still the one behind: moving faster than a fade never wipes the picture in front
         */
        private void show(android.graphics.drawable.Drawable d, boolean blurred) {
            ImageView next = art[1 - front], prev = art[front];
            next.animate().cancel();
            prev.animate().cancel();
            prev.setAlpha(1f);
            next.setRenderEffect(blurred ? RenderEffect.createBlurEffect(Su.dp(a, 40), Su.dp(a, 40), Shader.TileMode.CLAMP) : null);
            next.setImageDrawable(d);
            front = 1 - front;   // dispatchDraw draws art[1 - front] (the old) under art[front] (this one)
            next.setAlpha(0f);
            next.setScaleX(1.12f); next.setScaleY(1.12f);
            next.animate().alpha(1f).scaleX(1.07f).scaleY(1.07f).setDuration(Su.calm(a) ? 160 : 520).setInterpolator(Su.SOFT)
                    .withEndAction(() -> { if (art[front] == next) prev.setImageDrawable(null); }).start();
        }

        void motion(boolean on) {
            if (drift != null) { drift.cancel(); drift = null; }
            if (!on || Su.calm(a)) return;
            drift = ValueAnimator.ofFloat(0f, 1f);
            drift.setDuration(18000);
            drift.setRepeatMode(ValueAnimator.REVERSE);
            drift.setRepeatCount(ValueAnimator.INFINITE);
            drift.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
            drift.addUpdateListener(x -> { float t = (float) x.getAnimatedValue(); float dx = getWidth() * (-0.025f + 0.05f * t); art[0].setTranslationX(dx); art[1].setTranslationX(dx); });   // inside the art's own zoom: no edge shows
            drift.start();
        }
    }

    // ---- The shelf: tiles that spring under the focus ----

    final class Shelf extends ViewGroup {
        final List<Tile> tiles = new ArrayList<>();
        int sel, rows = 1, tile, gap, padX, padY;
        float scroll;
        private ValueAnimator anim;
        private final OverScroller fling;
        private final GestureDetector touch;
        private boolean active = true;

        Shelf(Context c) {
            super(c);
            setClipChildren(false);
            setClipToPadding(false);
            fling = new OverScroller(c);
            touch = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onDown(MotionEvent e) { if (anim != null) anim.cancel(); fling.forceFinished(true); return true; }
                @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) { scrollTo(scroll + dx); return true; }
                @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                    fling.fling((int) scroll, 0, (int) -vx, 0, 0, maxScroll(), 0, 0);
                    postInvalidateOnAnimation();
                    return true;
                }
                @Override public boolean onSingleTapUp(MotionEvent e) {
                    int i = at(e.getX() + scroll, e.getY());
                    if (i < 0) return false;
                    setZone(0);
                    if (i == sel) activate(); else { select(i, false); Su.tick(Shelf.this); }
                    return true;
                }
                @Override public void onLongPress(MotionEvent e) {
                    int i = at(e.getX() + scroll, e.getY());
                    if (i < 0) return;
                    select(i, false);
                    Su.press(Shelf.this);
                    menu();
                }
            });
            measureTiles();
        }

        void measureTiles() {
            rows = "shelf".equals(Su.prefs(a).getString("home_layout", "carousel")) ? 2 : 1;
            tile = Su.dp(a, tileDp());
            gap = Su.dp(a, rows == 2 ? 16 : 22);
            padX = Su.dp(a, 34);
            padY = (int) (tile * 0.16f);
        }

        @Override public boolean onTouchEvent(MotionEvent e) { return touch.onTouchEvent(e) || super.onTouchEvent(e); }

        @Override public void computeScroll() {
            if (fling.computeScrollOffset()) { scroll = fling.getCurrX(); applyScroll(); postInvalidateOnAnimation(); }
        }

        int cols() { return (tiles.size() + rows - 1) / rows; }
        int contentW() { return padX * 2 + cols() * (tile + gap) - gap; }
        int maxScroll() { return Math.max(0, contentW() - getWidth()); }

        private int at(float x, float y) {
            for (int i = 0; i < tiles.size(); i++) { Tile t = tiles.get(i); if (x >= t.getLeft() && x < t.getRight() && y >= t.getTop() && y < t.getBottom()) return i; }
            return -1;
        }

        @Override protected void onMeasure(int ws, int hs) {
            int spec = MeasureSpec.makeMeasureSpec(tile, MeasureSpec.EXACTLY);
            for (Tile t : tiles) t.measure(spec, spec);
            setMeasuredDimension(MeasureSpec.getSize(ws), rows * tile + (rows - 1) * gap + padY * 2);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            for (int i = 0; i < tiles.size(); i++) {
                int col = i / rows, row = i % rows, x = padX + col * (tile + gap), y = padY + row * (tile + gap);
                tiles.get(i).layout(x, y, x + tile, y + tile);
            }
            if (changed) { scroll = target(); applyScroll(); }
        }

        private float target() {
            int col = sel / rows;
            float cx = padX + col * (tile + gap) + tile / 2f;
            return Math.max(0, Math.min(maxScroll(), cx - getWidth() / 2f));
        }

        private void scrollTo(float s) { scroll = Math.max(0, Math.min(maxScroll(), s)); applyScroll(); }
        private void applyScroll() { setScrollX(Math.round(scroll)); }

        private void glide() {
            if (anim != null) anim.cancel();
            fling.forceFinished(true);
            float from = scroll, to = target();
            if (Math.abs(to - from) < 1) return;
            anim = ValueAnimator.ofFloat(from, to);
            anim.setDuration(Su.calm(a) ? 160 : 520);
            anim.setInterpolator(Su.SOFT);
            anim.addUpdateListener(x -> { scroll = (float) x.getAnimatedValue(); applyScroll(); });
            anim.start();
        }

        void setGames(List<Library.SuGame> list, String keepId) {
            for (Tile t : tiles) removeView(t);
            tiles.clear();
            measureTiles();
            int keep = 0;
            for (int i = 0; i < list.size(); i++) {
                Library.SuGame g = list.get(i);
                Tile t = new Tile(a, g);
                tiles.add(t);
                addView(t);
                if (g.titleId.equals(keepId)) keep = i;
                if (!Su.calm(a)) Su.popIn(t, Math.min(i, 10) * 40L);
            }
            sel = Math.min(keep, Math.max(0, list.size() - 1));
            for (int i = 0; i < tiles.size(); i++) tiles.get(i).focus(i == sel && active, false);
            requestLayout();
        }

        void finished(String titleId) { for (Tile t : tiles) if (t.g.titleId.equals(titleId)) t.finished(); }

        void restate(List<Library.SuGame> list) { for (int i = 0; i < tiles.size() && i < list.size(); i++) tiles.get(i).state(list.get(i)); }

        void reloadArt() { for (Tile t : tiles) t.art(); }

        void setActive(boolean on) { active = on; if (sel < tiles.size()) tiles.get(sel).focus(on, true); }

        /** Move the selection; false when it cannot go that way */
        boolean step(int dx, int dy) {
            if (tiles.isEmpty()) return false;
            int n = tiles.size(), i = sel;
            if (dy != 0) {
                if (rows == 1) return false;
                int row = i % rows, nr = row + dy;
                if (nr < 0 || nr >= rows || i + dy >= n) return false;
                i += dy;
            } else {
                i += dx * rows;
                if (i < 0) i = dx < -1 ? 0 : -1;
                if (i >= n) i = dx > 1 ? n - 1 : -1;
                if (i < 0) { shake(dx); return false; }
            }
            select(i, true);
            return true;
        }

        void select(int i, boolean tickIt) {
            if (i == sel || i < 0 || i >= tiles.size()) return;
            tiles.get(sel).focus(false, true);
            sel = i;
            tiles.get(sel).focus(active, true);
            if (tickIt) Su.tick(this);
            glide();
            info(selected(), false);
        }

        private void shake(int dir) {
            if (sel >= tiles.size()) return;
            Tile t = tiles.get(sel);
            t.animate().translationX(Su.dp(a, 6) * Math.signum(dir)).setDuration(70).withEndAction(() -> t.animate().translationX(0).setDuration(380).setInterpolator(Su.BOUNCE).start()).start();
        }

        void dip() {
            if (sel >= tiles.size()) return;
            Tile t = tiles.get(sel);
            t.animate().scaleX(1.0f).scaleY(1.0f).setDuration(90).withEndAction(() -> t.animate().scaleX(1.13f).scaleY(1.13f).setDuration(420).setInterpolator(Su.BOUNCE).start()).start();
        }
    }

    /** One game's tile: its picture in a rounded frame, a mark for its state, and the accent ring that turns while it is selected */
    final class Tile extends FrameLayout {
        Library.SuGame g;
        private final ImageView pic;
        private final TextView letter, mark;
        private float f;
        private ValueAnimator fa;
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG), prog = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Matrix m = new Matrix();
        private SweepGradient sweep, rainbow;
        private final long born = SystemClock.uptimeMillis();
        private final android.graphics.Path border = new android.graphics.Path(), done = new android.graphics.Path();
        private final android.graphics.PathMeasure pm = new android.graphics.PathMeasure();
        private final Matrix spin = new Matrix();
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float shown = -1f, sat = -1f, flash;   // the ring's drawn share (eased to the build's), the art's colour, the finished flash (1 → 0)
        private ValueAnimator shownAnim, satAnim, flashAnim;
        private GlassRing glassRing;

        Tile(Context c, Library.SuGame g) {
            super(c);
            this.g = g;
            setWillNotDraw(false);
            setClipChildren(false);
            int frame = Su.dp(c, 6);   // a frame of glass round the art, as the dark frame was
            setPadding(frame, frame, frame, frame);
            setBackground(new GlassDrawable(this, GlassDrawable.radii(Su.dp(c, 26))));
            setElevation(Su.dp(c, 6));
            setOutlineAmbientShadowColor(Su.Pal.SHADOW);
            setOutlineSpotShadowColor(Su.Pal.SHADOW);
            letter = Su.text(c, g.name.isEmpty() ? "?" : g.name.substring(0, 1).toUpperCase(Locale.ROOT), 34, 0xFFFFFFFF, Su.TITLE);
            letter.setGravity(Gravity.CENTER);
            letter.setBackground(Su.accent(Su.dp(c, 20)));
            addView(letter, Su.fl(Su.MATCH, Su.MATCH, Gravity.CENTER));
            pic = new ImageView(c);
            pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
            addView(pic, Su.fl(Su.MATCH, Su.MATCH, Gravity.CENTER));
            pic.post(() -> Su.clipRound(pic, Su.dp(c, 20)));
            mark = Su.text(c, "", 10, 0xFFFFFFFF, Su.BOLD);
            mark.setGravity(Gravity.CENTER);
            mark.setPadding(Su.dp(c, 7), Su.dp(c, 3), Su.dp(c, 7), Su.dp(c, 3));
            FrameLayout.LayoutParams mp = Su.fl(Su.WRAP, Su.WRAP, Gravity.TOP | Gravity.END);
            mp.setMargins(0, -Su.dp(c, 9), -Su.dp(c, 9), 0);
            addView(mark, mp);
            mark.setElevation(Su.dp(c, 4));
            ring.setStyle(Paint.Style.STROKE);
            glow.setStyle(Paint.Style.STROKE);
            prog.setStyle(Paint.Style.STROKE);
            prog.setStrokeCap(Paint.Cap.ROUND);
            setContentDescription(g.name);
            art();
            state(g);
        }

        void art() {
            String src = iconSrc(g);
            if (src == null) { pic.setImageDrawable(null); letter.setVisibility(VISIBLE); return; }
            Su.image(a, src, 512, b -> { if (b != null) { pic.setImageBitmap(b); letter.setVisibility(GONE); } });
        }

        void state(Library.SuGame ng) {
            g = ng;
            int col; String word;
            if (g.building) { col = Su.Pal.ACC1; word = g.percent >= 0 ? g.percent + "%" : "Queued"; }
            else if (g.buildNeeded) { col = Su.Pal.WARN; word = "Build"; }
            else if (!g.supported) { col = 0xFF8F96AB; word = "Not yet"; }
            else { col = 0; word = null; }
            if (word == null) mark.setVisibility(GONE);
            else { mark.setVisibility(VISIBLE); mark.setText(word); mark.setBackground(Su.round(col, Su.dp(a, 10), 0xFFFFFFFF, Su.dp(a, 2))); }
            pic.setAlpha(g.supported ? 1f : 0.45f);
            float want = g.building ? Math.max(0, g.percent) / 100f : g.ready ? 1f : 0f;
            if (shown < 0) shown = want;
            else if (Math.abs(want - shown) > 0.001f) {   // eased over about one poll, so the ring creeps instead of jumping
                if (shownAnim != null) shownAnim.cancel();
                shownAnim = ValueAnimator.ofFloat(shown, want);
                shownAnim.setDuration(want < shown ? 300 : 1400);
                shownAnim.setInterpolator(new android.view.animation.LinearInterpolator());
                shownAnim.addUpdateListener(x -> { shown = (float) x.getAnimatedValue(); invalidate(); });
                shownAnim.start();
            }
            float tint = colour(g);
            if (sat < 0) applySat(tint);
            else if (Math.abs(tint - sat) > 0.005f) {
                if (satAnim != null) satAnim.cancel();
                satAnim = ValueAnimator.ofFloat(sat, tint);
                satAnim.setDuration(1400);
                satAnim.setInterpolator(Su.SOFT);
                satAnim.addUpdateListener(x -> applySat((float) x.getAnimatedValue()));
                satAnim.start();
            }
            invalidate();
        }

        private void applySat(float v) { sat = v; pic.setColorFilter(saturation(v)); letter.setAlpha(0.35f + 0.65f * v); }

        /** Its build finished: the whole ring flashes in the rainbow, then fades */
        void finished() {
            if (flashAnim != null) flashAnim.cancel();
            flashAnim = ValueAnimator.ofFloat(1f, 0f);
            flashAnim.setDuration(2200);
            flashAnim.setInterpolator(Su.SOFT);
            flashAnim.addUpdateListener(x -> { flash = (float) x.getAnimatedValue(); invalidate(); });
            flashAnim.start();
        }

        void focus(boolean on, boolean animate) {
            float to = on ? 1f : 0f;
            if (fa != null) fa.cancel();
            float s = on ? 1.13f : 1f;
            if (!animate) { f = to; setScaleX(s); setScaleY(s); setTranslationZ(on ? Su.dp(a, 8) : 0); invalidate(); return; }
            animate().scaleX(s).scaleY(s).translationZ(on ? Su.dp(a, 8) : 0).setDuration(on ? 560 : 320).setInterpolator(on ? Su.BOUNCE : Su.SOFT).start();
            fa = ValueAnimator.ofFloat(f, to);
            fa.setDuration(on ? 320 : 200);
            fa.addUpdateListener(x -> { f = (float) x.getAnimatedValue(); invalidate(); });
            fa.start();
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            sweep = new SweepGradient(w / 2f, h / 2f, Su.Pal.loop(), null);
            rainbow = new SweepGradient(w / 2f, h / 2f, Su.RAINBOW, null);
            // the border the progress runs round: from the top's middle, clockwise, just outside the tile
            float d = getResources().getDisplayMetrics().density, in = -6 * d, rad = 28 * d;
            float l = in, t = in, rr = w - in, b = h - in;
            border.reset();
            border.moveTo(w / 2f, t);
            border.lineTo(rr - rad, t); border.arcTo(rr - 2 * rad, t, rr, t + 2 * rad, -90, 90, false);
            border.lineTo(rr, b - rad); border.arcTo(rr - 2 * rad, b - 2 * rad, rr, b, 0, 90, false);
            border.lineTo(l + rad, b); border.arcTo(l, b - 2 * rad, l + 2 * rad, b, 90, 90, false);
            border.lineTo(l, t + rad); border.arcTo(l, t, l + 2 * rad, t + 2 * rad, 180, 90, false);
            border.close();
            pm.setPath(border, false);
        }

        /** The share of the border, from the top's middle, in the turning rainbow, with its glow under it */
        private void ringPart(Canvas c, float share, int alpha, float d) {
            if (rainbow == null || share <= 0f) return;
            done.reset();
            float len = pm.getLength();
            if (share >= 0.999f) done.addPath(border); else pm.getSegment(0, len * share, done, true);
            spin.setRotate((SystemClock.uptimeMillis() / 12f) % 360f, getWidth() / 2f, getHeight() / 2f);
            rainbow.setLocalMatrix(spin);
            halo.setStyle(Paint.Style.STROKE);
            halo.setStrokeCap(Paint.Cap.ROUND);
            halo.setShader(rainbow);
            halo.setStrokeWidth(9 * d);
            halo.setMaskFilter(new BlurMaskFilter(9 * d, BlurMaskFilter.Blur.NORMAL));
            halo.setAlpha(alpha / 2);
            c.drawPath(done, halo);
            prog.setShader(rainbow);
            prog.setStrokeWidth(4.5f * d);
            prog.setAlpha(alpha);
            c.drawPath(done, prog);
        }

        @Override public void draw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            boolean building = g.building;
            if (f > 0.01f && sweep != null) {
                float in = -6 * d, rad = 28 * d;
                r.set(in, in, getWidth() - in, getHeight() - in);
                Halo.Look l = Halo.Look.now;   // Studio › Colours › Selection highlight, as the highlight everywhere else
                if (!building && l.glass) { if (glassRing == null) glassRing = new GlassRing(this); glassRing.draw(c, r, rad, f); if (!isCovered) postInvalidateOnAnimation(); }
                else {
                    l.paint(ring, glow, getWidth() / 2f, getHeight() / 2f, d, f);
                    if (glow.getAlpha() > 0) c.drawRoundRect(r, rad, rad, glow);
                    if (!building) c.drawRoundRect(r, rad, rad, ring);   // while it builds the progress ring is its border
                    if (l.turns()) postInvalidateOnAnimation();
                }
            }
            if (building) {   // the build's progress round the tile's border: a faint track, then the rainbow up to the share done
                track.setStyle(Paint.Style.STROKE);
                track.setStrokeWidth(4.5f * d);
                track.setColor(Su.Pal.light ? 0x33000000 : 0x40FFFFFF);
                c.drawPath(border, track);
                ringPart(c, Math.max(0.015f, shown), 255, d);
            }
            if (flash > 0.01f) ringPart(c, 1f, (int) (255 * flash), d);
            super.draw(c);
            if ((building || flash > 0.01f) && !isCovered) postInvalidateOnAnimation();   // the rainbow turns (not under a page)
        }
    }

    // ---- The dock ----

    final class Dock extends Glass {
        private final List<FrameLayout> items = new ArrayList<>();
        private final List<Runnable> actions = new ArrayList<>();
        private final List<String> labels = new ArrayList<>();
        private int sel;
        private boolean on;
        private final TextView label;
        private final LinearLayout holder;

        Dock(Context c) {
            super(c);   // a glass tray of round buttons
            radius(34);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setClipChildren(false);
            label = Su.text(c, "", 12, Su.Pal.TEXT, Su.BOLD);
            holder = Su.row(c);
            holder.setPadding(Su.dp(c, 8), Su.dp(c, 7), Su.dp(c, 8), Su.dp(c, 7));
            holder.setClipChildren(false);
            holder.setClipToPadding(false);   // the selected item grows and lifts past the row's padding: never cut off
            addView(holder);
            add(R.drawable.su_store, "Store", () -> StoreFront.open(a));
            add(R.drawable.su_palette, "Themes", () -> Studio.open(a));
            add(R.drawable.pi_build, "Builds", () -> dev.peanuts.ui.BuildsPage.open(a, null));
            add(R.drawable.su_add, "Add a game", () -> Installer.open(a));
            add(R.drawable.pi_settings, "Settings", Shell::openSettings);
        }

        private void add(int icon, String what, Runnable r) {
            Context c = getContext();
            FrameLayout b = new FrameLayout(c);
            b.setBackground(idle(c));
            b.addView(Su.icon(c, icon, Su.Pal.TEXT, 24), Su.fl(Su.dp(c, 24), Su.dp(c, 24), Gravity.CENTER));
            b.setContentDescription(what);
            int i = items.size();
            b.setOnClickListener(v -> { Su.press(v); sel = i; r.run(); });
            Su.pressable(b);
            LinearLayout.LayoutParams lp = Su.ll(Su.dp(c, 50), Su.dp(c, 50));
            lp.leftMargin = lp.rightMargin = Su.dp(c, 4);
            holder.addView(b, lp);
            items.add(b); actions.add(r); labels.add(what);
        }

        /** A round button at rest: clear, on the tray's glass */
        private android.graphics.drawable.Drawable idle(Context c) { return Su.round(0, Su.dp(c, 25)); }

        void setActive(boolean v) { on = v; paint(); if (v) Notify.hint(a, labels.get(sel)); }

        void step(int d) { int n = Math.max(0, Math.min(items.size() - 1, sel + d)); if (n != sel) { sel = n; Su.tick(this); paint(); Notify.hint(a, labels.get(sel)); } }

        void run() { actions.get(sel).run(); }

        private void paint() {
            for (int i = 0; i < items.size(); i++) {
                FrameLayout b = items.get(i);
                boolean f = on && i == sel;
                b.setBackground(f ? Su.round(Su.Pal.ACC1, Su.dp(getContext(), 25)) : idle(getContext()));
                ((ImageView) b.getChildAt(0)).setImageTintList(android.content.res.ColorStateList.valueOf(f ? Su.Pal.onAccent() : Su.Pal.TEXT));
                b.animate().scaleX(f ? 1.12f : 1f).scaleY(f ? 1.12f : 1f).translationY(0).setDuration(f ? 360 : 220).setInterpolator(f ? Su.SPRING : Su.SOFT).start();
            }
        }
    }

    // ---- The device: Wi-Fi, battery, time ----

    final class Status extends Glass {
        private final TextView time, pct;
        private final Icons wifi, batt;
        private BroadcastReceiver rx;

        Status(Context c) {
            super(c);
            radius(26);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(Su.dp(c, 16), Su.dp(c, 10), Su.dp(c, 18), Su.dp(c, 10));
            wifi = new Icons(c, true);
            addView(wifi, Su.ll(Su.dp(c, 18), Su.dp(c, 18)));
            batt = new Icons(c, false);
            LinearLayout.LayoutParams bp = Su.ll(Su.dp(c, 26), Su.dp(c, 14)); bp.leftMargin = Su.dp(c, 12);
            addView(batt, bp);
            pct = Su.text(c, "", 13, Su.Pal.SUB, Su.BOLD);
            pct.setPadding(Su.dp(c, 5), 0, 0, 0);
            addView(pct);
            time = Su.text(c, "", 17, Su.Pal.TEXT, Su.TITLE);
            time.setPadding(Su.dp(c, 14), 0, 0, 0);
            addView(time);
        }

        void start() {
            if (rx != null) return;
            rx = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    if (Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) {
                        int l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), s = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                        int st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                        batt.level = l < 0 ? -1 : l * 100 / Math.max(1, s);
                        batt.charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
                        pct.setText(batt.level < 0 ? "" : batt.level + "%");
                        batt.invalidate();
                    }
                    tick();
                }
            };
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            f.addAction(Intent.ACTION_TIME_TICK);
            f.addAction(Intent.ACTION_TIME_CHANGED);
            f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            a.registerReceiver(rx, f);
            tick();
        }

        void stop() { if (rx != null) { try { a.unregisterReceiver(rx); } catch (Throwable ignored) {} rx = null; } }

        void tick() {
            time.setText(DateFormat.format(DateFormat.is24HourFormat(a) ? "HH:mm" : "h:mm a", System.currentTimeMillis()));
            ConnectivityManager cm = a.getSystemService(ConnectivityManager.class);
            NetworkCapabilities nc = cm == null ? null : cm.getNetworkCapabilities(cm.getActiveNetwork());
            wifi.level = nc == null ? 0 : nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? 3 : 2;
            wifi.cell = nc != null && !nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            wifi.invalidate();
        }
    }

    /** Wi-Fi's arcs and the battery, drawn (no icon set has them in the page's colours) */
    static final class Icons extends View {
        final boolean isWifi;
        int level = -1;
        boolean charging, cell;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();
        Icons(Context c, boolean wifi) { super(c); isWifi = wifi; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            int ink = Su.Pal.TEXT, dim = Su.alpha(Su.Pal.TEXT, 0x40);
            if (isWifi) {
                if (cell) {
                    p.setStyle(Paint.Style.FILL);
                    for (int i = 0; i < 4; i++) { p.setColor(i < level + 1 ? ink : dim); float bw = w / 5.5f, x = i * (bw * 1.45f); c.drawRoundRect(x, h - h * (i + 1) / 4f, x + bw, h, d, d, p); }
                    return;
                }
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(2.2f * d);
                float cx = w / 2, cy = h * 0.88f;
                for (int i = 1; i <= 3; i++) {
                    float rr = h * 0.27f * i;
                    r.set(cx - rr, cy - rr, cx + rr, cy + rr);
                    p.setColor(i <= level ? ink : dim);
                    c.drawArc(r, 225, 90, false, p);
                }
                p.setStyle(Paint.Style.FILL);
                p.setColor(level > 0 ? ink : dim);
                c.drawCircle(cx, cy - d, 1.8f * d, p);
            } else {
                float tip = 2.5f * d;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.6f * d);
                p.setColor(ink);
                r.set(d, d, w - tip - d, h - d);
                c.drawRoundRect(r, 3.5f * d, 3.5f * d, p);
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(w - tip - 0.5f * d, h * 0.32f, w, h * 0.68f, d, d, p);
                int lv = Math.max(0, level);
                p.setColor(charging ? Su.Pal.GOOD : lv <= 15 ? Su.Pal.BAD : ink);
                float in = 3 * d;
                c.drawRoundRect(r.left + in, r.top + in, r.left + in + (r.width() - 2 * in) * lv / 100f, r.bottom - in, 1.5f * d, 1.5f * d, p);
                if (charging) {
                    path.reset();
                    float mx = r.centerX(), my = r.centerY(), s = h * 0.32f;
                    path.moveTo(mx + s * 0.2f, my - s); path.lineTo(mx - s * 0.5f, my + s * 0.15f); path.lineTo(mx, my + s * 0.15f);
                    path.lineTo(mx - s * 0.2f, my + s); path.lineTo(mx + s * 0.5f, my - s * 0.15f); path.lineTo(mx, my - s * 0.15f); path.close();
                    p.setColor(Su.Pal.light ? 0xFF15161C : 0xFFFFFFFF);
                    c.drawPath(path, p);
                }
            }
        }
    }
}

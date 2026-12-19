package dev.nxnative.android;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.net.ssl.HttpsURLConnection;

/**
 * SWITCHU: the built-in cheats database. Community Atmosphère cheats for the supported games, from HamletDuFromage/switch-cheats-db (a daily mirror of
 * GBAtemp's cheat collection; gameplay codes only, contents.zip). The APK carries a snapshot (assets/cheats_db.zip, made by switchu/cheats_db.py: VERSION,
 * titles.txt and &lt;title ID&gt;/&lt;build&gt;.txt), extracted into &lt;files&gt;/cheatsdb/ as &lt;build&gt;.txt; {@link #update} takes a newer release of the
 * database from its source, keeping only the titles of titles.txt. A game's "Comes with the app" cheats are its file here when its pack has none
 * (Cheats.packFile). extra.tsv names the files that are not the database's (cheats_db.py EXTRA and switchu/cheats): a newer database does not replace
 * them, and a new APK's are put in even when the installed database is newer than the APK's. All credit goes to the authors of the cheat codes.
 */
public final class CheatsDb {
    private CheatsDb() {}

    private static final String TAG = "cheatsdb", ASSET = "cheats_db.zip", VERSION = "VERSION", TITLES = "titles.txt", INDEX = "index.tsv", EXTRA = "extra.tsv";
    static final String SOURCE = "https://github.com/HamletDuFromage/switch-cheats-db/releases/latest/download/";
    private static final Pattern BUILD = Pattern.compile("([0-9A-Fa-f]{16})/([0-9A-Fa-f]{16})\\.txt"),
            SOURCE_BUILD = Pattern.compile("(?:contents/)?([0-9A-Fa-f]{16})/cheats/([0-9A-Fa-f]{16})\\.txt");
    private static final long DAY_MS = 24L * 3600 * 1000;
    private static volatile File root;
    private static final Object LOCK = new Object();

    /** Every process: where the database is (NxApp). The launcher also extracts the APK's snapshot when it is newer than what is there */
    static void init(Context c) {
        root = new File(c.getFilesDir(), "cheatsdb");
        Cheats.dbRoot = root;
    }

    /** The database's file for a build (first 16 hex digits of the main build ID), null when it has none or the database is not there */
    static File file(String build) {
        File r = root;
        if (r == null || build == null || build.length() < 16) return null;
        File f = new File(r, build.substring(0, 16).toUpperCase(Locale.ROOT) + ".txt");
        return f.isFile() ? f : null;
    }

    /** The database's files of this title for builds other than these (build → its file), from index.tsv; empty when it has none */
    static java.util.Map<String, File> otherBuilds(String titleId, Set<String> mine) {
        java.util.Map<String, File> out = new java.util.TreeMap<>();
        File r = root;
        if (r == null || titleId == null) return out;
        try {
            for (String l : new String(Files.readAllBytes(new File(r, INDEX).toPath()), StandardCharsets.UTF_8).split("\n")) {
                String[] c = l.split("\t");
                if (c.length != 2 || !c[0].equalsIgnoreCase(titleId) || mine != null && mine.contains(c[1])) continue;
                File f = file(c[1]);
                if (f != null) out.put(c[1], f);
            }
        } catch (IOException | RuntimeException ignored) { }
        return out;
    }

    /** Whether the database has a file for any of these builds */
    static boolean has(Set<String> builds) {
        if (builds != null) for (String b : builds) if (file(b) != null) return true;
        return false;
    }

    /** The installed database's release date ("2026-11-22"), "" when none is installed */
    static String version() {
        File r = root;
        if (r == null) return "";
        try { return new String(Files.readAllBytes(new File(r, VERSION).toPath()), StandardCharsets.UTF_8).trim(); } catch (IOException e) { return ""; }
    }

    /** How many build files the installed database holds */
    static int count() {
        File r = root; String[] l = r == null ? null : r.list((d, n) -> n.matches("(?i)[0-9a-f]{16}\\.txt"));
        return l == null ? 0 : l.length;
    }

    /** The launcher's start (off the main thread): the APK's snapshot extracted when it is newer than the installed database, then an update check at most once a day */
    static void onStart(Context c) {
        Context app = c.getApplicationContext();
        new Thread(() -> {
            try { installBundled(app); } catch (IOException | RuntimeException e) { Log.w(TAG, "bundled database not installed: " + e); }
            android.content.SharedPreferences p = app.getSharedPreferences("cheatsdb", Context.MODE_PRIVATE);
            long last = p.getLong("checked", 0), now = System.currentTimeMillis();
            if (now - last < DAY_MS) return;
            p.edit().putLong("checked", now).apply();
            try { String v = update(app); if (v != null) Log.i(TAG, "updated to " + v); } catch (IOException | RuntimeException e) { Log.w(TAG, "update check failed: " + e); }
        }, "cheatsdb").start();
    }

    /** Settings › Cheats › Install preloaded cheats: the cheats that came with this APK, installed again */
    static void reinstall(Context c, Consumer<String> done) {
        Context app = c.getApplicationContext(); Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String msg;
            try { installBundled(app, true); msg = count() > 0 ? "Preloaded cheats installed: " + count() + " cheat files (" + version() + ")" : "This app version has no preloaded cheats"; }
            catch (IOException | RuntimeException e) { msg = "Not installed: " + e.getMessage(); }
            String m = msg; main.post(() -> done.accept(m));
        }, "cheatsdb").start();
    }

    /** Check now (Settings): done gets a line for the player on the main thread */
    static void checkNow(Context c, Consumer<String> done) {
        Context app = c.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String msg;
            try {
                installBundled(app);
                String v = update(app);
                app.getSharedPreferences("cheatsdb", Context.MODE_PRIVATE).edit().putLong("checked", System.currentTimeMillis()).apply();
                msg = v != null ? "Cheats updated to " + v + " (" + count() + " files)" : "Cheats are up to date (" + version() + ")";
            } catch (IOException | RuntimeException e) { msg = "Cheats update failed: " + e.getMessage(); }
            String m = msg;
            main.post(() -> done.accept(m));
        }, "cheatsdb").start();
    }

    /** The APK's snapshot, extracted when the installed database is older (or missing) */
    static void installBundled(Context c) throws IOException { installBundled(c, false); }

    /** force: the APK's snapshot even when the installed database is newer (Settings › Cheats › Install preloaded cheats) */
    static void installBundled(Context c, boolean force) throws IOException {
        synchronized (LOCK) {
            byte[] zip;
            try (InputStream in = c.getAssets().open(ASSET)) { zip = readAll(in); } catch (IOException e) { return; }   // an APK built without the database
            String have = version(), bundled = bundledVersion(zip);
            if (bundled == null || !force && have.compareTo(bundled) >= 0 && new File(root, INDEX).isFile()) { extras(zip); return; }   // (an install from before index.tsv: once more)
            Set<String> titles = new HashSet<>(); StringBuilder index = new StringBuilder();
            File tmp = fresh(c);
            try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
                for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                    String n = e.getName();
                    if (n.equals(VERSION) || n.equals(TITLES) || n.equals(EXTRA)) { write(new File(tmp, n), readAll(z)); continue; }
                    Matcher m = BUILD.matcher(n);
                    if (m.matches()) { write(new File(tmp, m.group(2).toUpperCase(Locale.ROOT) + ".txt"), readAll(z)); titles.add(m.group(1)); index.append(m.group(1).toUpperCase(Locale.ROOT)).append('\t').append(m.group(2).toUpperCase(Locale.ROOT)).append('\n'); }
                }
            }
            write(new File(tmp, INDEX), index.toString().getBytes(StandardCharsets.UTF_8));
            swap(tmp);
            Log.i(TAG, "bundled database " + bundled + " installed (" + count() + " files, " + titles.size() + " games)");
        }
    }

    /** The APK's extra files into the installed database, which is as new as the APK's or newer: only when the APK names others than the ones there */
    private static void extras(byte[] zip) throws IOException {
        java.util.Map<String, byte[]> files = new java.util.HashMap<>(); String want = "";
        try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                if (e.getName().equals(EXTRA)) { want = new String(readAll(z), StandardCharsets.UTF_8); if (want.equals(text(new File(root, EXTRA)))) return; }
                else if (BUILD.matcher(e.getName()).matches()) files.put(e.getName(), readAll(z));
            }
        }
        StringBuilder index = new StringBuilder(text(new File(root, INDEX)));
        for (String l : want.split("\n")) {
            String[] t = l.split("\t"); byte[] data = t.length == 3 ? files.get(t[0] + "/" + t[1] + ".txt") : null;
            if (data == null) continue;
            write(new File(root, t[1] + ".txt"), data);
            if (index.indexOf(t[0] + "\t" + t[1] + "\n") < 0) index.append(t[0]).append('\t').append(t[1]).append('\n');
        }
        write(new File(root, INDEX), index.toString().getBytes(StandardCharsets.UTF_8));
        write(new File(root, EXTRA), want.getBytes(StandardCharsets.UTF_8));   // last: a write that failed is tried again at the next start
        Log.i(TAG, "extra cheat files installed");
    }

    private static String text(File f) {
        try { return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); } catch (IOException e) { return ""; }
    }

    /** A newer release of the database from its source, kept to the supported titles: its version, null when the installed one is current */
    static String update(Context c) throws IOException {
        String latest = new String(get(SOURCE + VERSION, 64 * 1024), StandardCharsets.UTF_8).trim();
        if (!latest.matches("\\d{4}-\\d{2}-\\d{2}")) throw new IOException("unexpected version \"" + latest + "\"");
        synchronized (LOCK) {
            if (version().compareTo(latest) >= 0) return null;
            Set<String> titles = supported();
            if (titles.isEmpty()) throw new IOException("no list of supported games (the app's database is missing)");
            byte[] zip = get(SOURCE + "contents.zip", 64L * 1024 * 1024);
            File tmp = fresh(c);
            int n = 0; StringBuilder index = new StringBuilder();
            try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
                for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                    Matcher m = SOURCE_BUILD.matcher(e.getName());
                    if (m.matches() && titles.contains(m.group(1).toUpperCase(Locale.ROOT))) { write(new File(tmp, m.group(2).toUpperCase(Locale.ROOT) + ".txt"), readAll(z)); n++; index.append(m.group(1).toUpperCase(Locale.ROOT)).append('\t').append(m.group(2).toUpperCase(Locale.ROOT)).append('\n'); }
                }
            }
            if (n == 0) throw new IOException("the download holds no cheats for the supported games");
            String extra = text(new File(root, EXTRA));   // the files that are not the database's stay as they are
            for (String l : extra.split("\n")) {
                String[] t = l.split("\t"); File f = t.length == 3 ? file(t[1]) : null;
                if (f == null) continue;
                write(new File(tmp, f.getName()), Files.readAllBytes(f.toPath()));
                if (index.indexOf(t[0] + "\t" + t[1] + "\n") < 0) index.append(t[0]).append('\t').append(t[1]).append('\n');
            }
            write(new File(tmp, EXTRA), extra.getBytes(StandardCharsets.UTF_8));
            write(new File(tmp, VERSION), (latest + "\n").getBytes(StandardCharsets.UTF_8));
            write(new File(tmp, TITLES), String.join("\n", titles).concat("\n").getBytes(StandardCharsets.UTF_8));
            write(new File(tmp, INDEX), index.toString().getBytes(StandardCharsets.UTF_8));
            swap(tmp);
            return latest;
        }
    }

    private static Set<String> supported() {
        Set<String> out = new HashSet<>();
        try {
            for (String l : new String(Files.readAllBytes(new File(root, TITLES).toPath()), StandardCharsets.UTF_8).split("\n"))
                if (l.trim().matches("[0-9A-Fa-f]{16}")) out.add(l.trim().toUpperCase(Locale.ROOT));
        } catch (IOException | RuntimeException ignored) { }
        return out;
    }

    private static String bundledVersion(byte[] zip) throws IOException {
        try (ZipInputStream z = new ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) if (e.getName().equals(VERSION)) return new String(readAll(z), StandardCharsets.UTF_8).trim();
        }
        return null;
    }

    private static File fresh(Context c) throws IOException {
        File tmp = new File(c.getFilesDir(), "cheatsdb.new");
        deleteTree(tmp);
        if (!tmp.mkdirs()) throw new IOException("cannot create " + tmp);
        return tmp;
    }

    /** The new database in place of the old one (a rename each; a reader between them finds no file and runs without the app's cheats once) */
    private static void swap(File tmp) throws IOException {
        File r = root, old = new File(r.getParentFile(), "cheatsdb.old");
        deleteTree(old);
        if (r.exists() && !r.renameTo(old)) throw new IOException("cannot move " + r);
        if (!tmp.renameTo(r)) throw new IOException("cannot move " + tmp);
        deleteTree(old);
    }

    private static byte[] get(String url, long max) throws IOException {
        HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(60000); c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "SwitchUNative"); c.setRequestProperty("Cache-Control", "no-cache");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code + " for " + url);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                byte[] b = new byte[65536];
                for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > max) throw new IOException("download larger than expected: " + url); }
                return o.toByteArray();
            }
        } finally { c.disconnect(); }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
        return o.toByteArray();
    }

    private static void write(File f, byte[] data) throws IOException {
        try (OutputStream o = new FileOutputStream(f)) { o.write(data); }
    }

    private static void deleteTree(File f) {
        File[] l = f.listFiles();
        if (l != null) for (File x : l) deleteTree(x);
        if (f.exists() && !f.delete()) Log.w(TAG, "cannot remove " + f);
    }
}

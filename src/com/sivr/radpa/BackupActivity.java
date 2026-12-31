package com.sivr.radpa;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Backup;
import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.map.TileCache;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Toggle;
import com.sivr.radpa.ui.Ui;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Backup & restore: one .radpa zip (manifest.json first, then db/radpa.db, files/photos/*, files/gpx/*, prefs.json, optional tiles/tiles.db).
 * Export via the system file picker (ACTION_CREATE_DOCUMENT) or share; restore via ACTION_OPEN_DOCUMENT with a confirmation, staged
 * extraction (paths whitelisted by core.Backup.safePath, sizes checked against the manifest) and an app restart. Optional monthly reminder.
 */
public class BackupActivity extends BaseAct {
    static final String P_TILES = "backup_tiles";
    private TextView status, lastTv;
    private volatile boolean busy;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("پشتیبان‌گیری و بازیابی", "دفترچه، مسیرها، عکس‌ها، تنظیمات · یک فایل ‎.radpa", 9182);
        body.addView(Ui.section(this, "گرفتن پشتیبان"));
        lastTv = Ui.muted(this, "");
        lastTv.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(4));
        body.addView(lastTv);
        Toggle tiles = new Toggle(this, Prefs.b(P_TILES, false));
        LinearLayout tr = Ui.listRow(this, Icons.LAYERS, "همراه با نقشه‌های آفلاین", "", tiles);
        TextView tSub = (TextView) ((LinearLayout) tr.getChildAt(1)).getChildAt(1);
        tiles.setListener(on -> Prefs.put(P_TILES, on));
        body.addView(tr);
        new Thread(() -> { long sz = new File(getDatabasePath("tiles.db").getPath()).length(); runOnUiThread(() -> tSub.setText("پیش‌فرض خاموش · حدود " + Fa.num(sz / 1048576.0, 1) + " مگابایت؛ کاشی‌ها دوباره قابل دانلودند")); }).start();
        TextView save = Ui.button(this, "ذخیره در فایل…", Ui.BTN_ACCENT);
        save.setOnClickListener(v -> exportToPicker());
        TextView share = Ui.button(this, "اشتراک‌گذاری", Ui.BTN_OUTLINE);
        share.setOnClickListener(v -> exportShare());
        body.addView(Ui.pair(this, save, share), Ui.lpm(-1, -2, 16, 8, 16, 4));
        status = Ui.text(this, "", T.FS_SMALL, T.GLACIER, T.MED);
        status.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(4));
        body.addView(status);
        TextView hint = Ui.muted(this, "فایل پشتیبان را در جایی بیرون از گوشی هم نگه دارید (رایانه، فلش یا پیام‌رسان). فایل رمزگذاری نمی‌شود؛ شامل مخاطبان اضطراری و مسیرهای شماست.");
        hint.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(4));
        body.addView(hint);

        body.addView(Ui.section(this, "یادآوری ماهانه"));
        Toggle rem = new Toggle(this, Prefs.b(Reminders.P_BACKUP_ON, false));
        body.addView(Ui.listRow(this, Icons.CLOCK, "یادآوری پشتیبان‌گیری", "۳۰ روز پس از آخرین پشتیبان، یک اعلان", rem));
        rem.setListener(on -> {
            if (on && Build.VERSION.SDK_INT >= 33) withPerms(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    () -> { Prefs.put(Reminders.P_BACKUP_ON, true); Reminders.armBackup(this); },
                    () -> { rem.set(false, false); Ui.toast(this, "بدون مجوز اعلان، یادآوری نمایش داده نمی‌شود"); });
            else { Prefs.put(Reminders.P_BACKUP_ON, on); Reminders.armBackup(this); }
        });

        body.addView(Ui.section(this, "بازیابی"));
        body.addView(Ui.note(this, Icons.DANGER, T.ORANGE, "بازیابی، همهٔ داده‌های فعلی ردپا (دفترچه، مسیرها، عکس‌ها، نقاط، فهرست‌ها، تنظیمات) را با محتوای فایل پشتیبان جایگزین می‌کند. پیش از آن از وضع فعلی پشتیبان بگیرید."), Ui.lpm(-1, -2, 16, 6, 16, 4));
        TextView restore = Ui.button(this, "بازیابی از فایل ‎.radpa…", Ui.BTN_OUTLINE);
        restore.setOnClickListener(v -> pickRestore());
        body.addView(restore, Ui.lpm(-1, -2, 16, 8, 16, 4));
        updateLast();
    }
    private void updateLast() {
        long last = Prefs.l(Reminders.P_BACKUP_LAST, 0);
        lastTv.setText(last <= 0 ? "هنوز پشتیبانی گرفته نشده است." : "آخرین پشتیبان: " + Jalali.formatLong(last, Expenses.off()));
    }
    private void setStatus(String s) { runOnUiThread(() -> status.setText(s)); }

    // ---------------- export ----------------
    private void exportToPicker() {
        if (busy) return;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream")
                .putExtra(Intent.EXTRA_TITLE, Backup.fileName(System.currentTimeMillis(), Expenses.off()));
        startForResult(i, (code, data) -> {
            if (code != Activity.RESULT_OK || data == null || data.getData() == null) return;
            Uri u = data.getData();
            run(() -> { try (OutputStream os = getContentResolver().openOutputStream(u, "w")) { return write(os); } }, null);
        });
    }
    private void exportShare() {
        if (busy) return;
        File dir = new File(getFilesDir(), "share"); dir.mkdirs();
        for (File old : list(dir)) if (old.getName().endsWith(Backup.EXT)) old.delete();
        File f = new File(dir, Backup.fileName(System.currentTimeMillis(), Expenses.off()));
        run(() -> { try (OutputStream os = new FileOutputStream(f)) { return write(os); } }, () -> {
            Uri u = Provider.uri(f);
            Intent s = new Intent(Intent.ACTION_SEND).setType("application/octet-stream").putExtra(Intent.EXTRA_STREAM, u)
                    .putExtra(Intent.EXTRA_TEXT, "پشتیبان ردپا · " + Jalali.format(System.currentTimeMillis(), Expenses.off())).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            s.setClipData(ClipData.newRawUri("radpa", u));
            try { startActivity(Intent.createChooser(s, "ارسال فایل پشتیبان")); } catch (Exception e) { Ui.toast(this, "برنامه‌ای برای اشتراک پیدا نشد"); }
        });
    }
    interface Job { Backup.Manifest go() throws Exception; }
    private void run(Job j, Runnable after) {
        busy = true; setStatus("در حال ساخت پشتیبان…");
        new Thread(() -> {
            try {
                Backup.Manifest m = j.go();
                Prefs.put(Reminders.P_BACKUP_LAST, System.currentTimeMillis());
                Reminders.armBackup(this);
                setStatus("پشتیبان آماده شد ✓ " + Fa.d(m.trips) + " برنامه · " + Fa.d(m.photos) + " عکس · " + Fa.d(m.gpx) + " GPX · " + Fa.num(m.bytes() / 1048576.0, 1) + " مگابایت (پیش از فشرده‌سازی)");
                runOnUiThread(() -> { updateLast(); if (after != null) after.run(); });
            } catch (Throwable e) {
                setStatus("ساخت پشتیبان ناموفق بود: " + e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " — " + e.getMessage()));
            } finally { busy = false; }
        }).start();
    }
    private static List<File> list(File dir) {
        List<File> r = new ArrayList<>();
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) if (f.isFile()) r.add(f);
        return r;
    }
    /** consistent copy of an open SQLite database */
    private static void snapshot(SQLiteDatabase db, File src, File out) throws IOException {
        out.delete();
        boolean ok = false;
        if (Build.VERSION.SDK_INT >= 30) {
            try { db.execSQL("VACUUM INTO ?", new Object[]{out.getAbsolutePath()}); ok = out.length() > 0; } catch (Exception ignored) { out.delete(); }
        }
        if (!ok) {
            try (Cursor c = db.rawQuery("PRAGMA wal_checkpoint(FULL)", null)) { c.moveToFirst(); } catch (Exception ignored) {}
            copy(src, out);
        }
    }
    static void copy(File a, File b) throws IOException {
        try (InputStream in = new FileInputStream(a); OutputStream o = new FileOutputStream(b)) { pipe(in, o, Long.MAX_VALUE); }
    }
    static long pipe(InputStream in, OutputStream o, long max) throws IOException {
        byte[] buf = new byte[65536]; long n = 0; int k;
        while ((k = in.read(buf)) > 0) { n += k; if (n > max) throw new IOException("entry larger than declared"); o.write(buf, 0, k); }
        return n;
    }
    private static int count(SQLiteDatabase db, String table) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + table, null)) { return c.moveToFirst() ? c.getInt(0) : 0; } catch (Exception e) { return 0; }
    }
    private Backup.Manifest write(OutputStream os) throws Exception {
        if (os == null) throw new IOException("no output");
        boolean withTiles = Prefs.b(P_TILES, false);
        File tmp = new File(getCacheDir(), "bk"); tmp.mkdirs();
        File dbSnap = new File(tmp, "radpa.db"), tilesSnap = new File(tmp, "tiles.db");
        SQLiteDatabase db = Db.get(this);
        setStatus("در حال آماده‌سازی پایگاه داده…");
        snapshot(db, getDatabasePath("radpa.db"), dbSnap);
        if (withTiles && getDatabasePath("tiles.db").exists()) { setStatus("در حال آماده‌سازی نقشه‌های آفلاین…"); snapshot(TileCache.get(this).getWritableDatabase(), getDatabasePath("tiles.db"), tilesSnap); }
        Map<String, ?> all = new java.util.TreeMap<>(Prefs.sp().getAll());
        for (String k : new ArrayList<>(all.keySet())) if (k.startsWith("return_") || k.equals(Reminders.P_BACKUP_LAST)) all.remove(k);
        byte[] prefs = Backup.prefsToJson(all).getBytes(StandardCharsets.UTF_8);

        Backup.Manifest m = new Backup.Manifest();
        try { android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0); m.appVersionName = pi.versionName; m.appVersionCode = (int) pi.getLongVersionCode(); } catch (Exception ignored) {}
        m.dbVersion = Db.VERSION; m.createdMs = System.currentTimeMillis();
        m.trips = count(db, "trips"); m.tiles = withTiles && tilesSnap.exists();
        List<Object[]> files = new ArrayList<>(); // {path, File}
        files.add(new Object[]{Backup.DB, dbSnap});
        for (File f : list(new File(getFilesDir(), "photos"))) if (Backup.safePath("files/photos/" + f.getName())) { files.add(new Object[]{"files/photos/" + f.getName(), f}); m.photos++; }
        for (File f : list(new File(getFilesDir(), "gpx"))) if (Backup.safePath("files/gpx/" + f.getName())) { files.add(new Object[]{"files/gpx/" + f.getName(), f}); m.gpx++; }
        if (m.tiles) files.add(new Object[]{Backup.TILES, tilesSnap});
        for (Object[] f : files) m.entries.add(new Backup.Entry((String) f[0], ((File) f[1]).length()));
        m.entries.add(new Backup.Entry(Backup.PREFS, prefs.length));

        try (ZipOutputStream z = new ZipOutputStream(new java.io.BufferedOutputStream(os, 65536))) {
            z.setLevel(5);
            z.putNextEntry(new ZipEntry(Backup.MANIFEST)); z.write(Backup.toJson(m).getBytes(StandardCharsets.UTF_8)); z.closeEntry();
            z.putNextEntry(new ZipEntry(Backup.PREFS)); z.write(prefs); z.closeEntry();
            int i = 0;
            for (Object[] f : files) {
                if (++i % 10 == 0) setStatus("در حال نوشتن… " + Fa.d(i) + " از " + Fa.d(files.size()));
                String path = (String) f[0];
                ZipEntry e = new ZipEntry(path);
                if (path.endsWith(".jpg")) z.setLevel(0); else z.setLevel(5);
                z.putNextEntry(e);
                try (InputStream in = new FileInputStream((File) f[1])) { pipe(in, z, Long.MAX_VALUE); }
                z.closeEntry();
            }
        }
        dbSnap.delete(); tilesSnap.delete();
        return m;
    }

    // ---------------- restore ----------------
    private void pickRestore() {
        if (busy) return;
        if (RecState.status != RecState.IDLE) { Ui.toast(this, "در حال ثبت مسیر هستید؛ ابتدا ثبت را تمام کنید"); return; }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        startForResult(i, (code, data) -> {
            if (code != Activity.RESULT_OK || data == null || data.getData() == null) return;
            Uri u = data.getData();
            busy = true; setStatus("در حال خواندن فایل…");
            new Thread(() -> {
                String err = null; Backup.Manifest m = null;
                try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(getContentResolver().openInputStream(u)))) {
                    ZipEntry e = z.getNextEntry();
                    if (e == null || !Backup.MANIFEST.equals(e.getName())) err = "این فایل، پشتیبان ردپا نیست.";
                    else {
                        ByteArrayOutputStream bo = new ByteArrayOutputStream();
                        pipe(z, bo, 4 << 20);
                        m = Backup.parse(new String(bo.toByteArray(), StandardCharsets.UTF_8));
                        err = Backup.check(m, Db.VERSION);
                    }
                } catch (Exception ex) { err = "فایل خوانده نشد (" + ex.getClass().getSimpleName() + ")."; }
                busy = false;
                final String fe = err; final Backup.Manifest fm = m;
                runOnUiThread(() -> {
                    setStatus("");
                    if (fe != null) { Ui.dialog(this, "بازیابی ممکن نیست", Ui.body(this, fe), "بستن", null); return; }
                    String msg = "پشتیبان " + Jalali.formatLong(fm.createdMs, Expenses.off()) + (fm.appVersionName == null ? "" : " · ردپا " + Fa.d(fm.appVersionName)) + "\n"
                            + Fa.d(fm.trips) + " برنامه · " + Fa.d(fm.photos) + " عکس · " + Fa.d(fm.gpx) + " GPX" + (fm.tiles ? " · نقشه‌های آفلاین" : "") + " · "
                            + Fa.num(fm.bytes() / 1048576.0, 1) + " مگابایت\n\nهمهٔ داده‌های فعلی ردپا با این پشتیبان جایگزین می‌شود و برنامه دوباره باز می‌شود. ادامه می‌دهید؟";
                    Ui.confirm(this, "بازیابی پشتیبان", msg, "!جایگزین کن", () -> restore(u, fm));
                });
            }).start();
        });
    }
    private void restore(Uri u, Backup.Manifest m) {
        if (RecState.status != RecState.IDLE) { Ui.toast(this, "در حال ثبت مسیر هستید؛ ابتدا ثبت را تمام کنید"); return; }
        busy = true; setStatus("در حال بازیابی…");
        new Thread(() -> {
            File stage = new File(getFilesDir(), "restore_tmp");
            deleteTree(stage); stage.mkdirs();
            try {
                // 1) extract to staging with checks
                java.util.Set<String> seen = new java.util.HashSet<>();
                try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(getContentResolver().openInputStream(u)))) {
                    ZipEntry e;
                    while ((e = z.getNextEntry()) != null) {
                        String p = e.getName();
                        if (Backup.MANIFEST.equals(p) || e.isDirectory()) continue;
                        Backup.Entry me = m.entry(p);
                        if (!Backup.safePath(p) || me == null) throw new IOException("unexpected entry " + p);
                        if (!seen.add(p)) throw new IOException("duplicate " + p);
                        File out = new File(stage, p);
                        if (!out.getCanonicalPath().startsWith(stage.getCanonicalPath() + File.separator)) throw new IOException("bad path");
                        out.getParentFile().mkdirs();
                        long n;
                        try (OutputStream o = new FileOutputStream(out)) { n = pipe(z, o, me.size); }
                        if (n != me.size) throw new IOException("size mismatch " + p);
                    }
                }
                for (Backup.Entry me : m.entries) if (!seen.contains(me.path)) throw new IOException("missing " + me.path);
                File newDb = new File(stage, Backup.DB);
                try (SQLiteDatabase t = SQLiteDatabase.openDatabase(newDb.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
                    try (Cursor c = t.rawQuery("SELECT COUNT(*) FROM trips", null)) { c.moveToFirst(); }
                }
                new File(newDb.getPath() + "-shm").delete(); new File(newDb.getPath() + "-wal").delete();
                setStatus("در حال جایگزینی داده‌ها…");
                // 2) swap database
                Db.closeAll();
                File dbf = getDatabasePath("radpa.db");
                for (String sfx : new String[]{"", "-wal", "-shm", "-journal"}) new File(dbf.getPath() + sfx).delete();
                move(newDb, dbf);
                // 3) files
                for (String dir : new String[]{"photos", "gpx"}) {
                    File live = new File(getFilesDir(), dir), st = new File(stage, "files/" + dir);
                    live.mkdirs();
                    for (File f : list(live)) f.delete();
                    for (File f : list(st)) move(f, new File(live, f.getName()));
                }
                // 4) tiles (only if included)
                File tl = new File(stage, Backup.TILES);
                if (tl.exists()) {
                    TileCache.closeAll();
                    File tf = getDatabasePath("tiles.db");
                    for (String sfx : new String[]{"", "-wal", "-shm", "-journal"}) new File(tf.getPath() + sfx).delete();
                    move(tl, tf);
                }
                // 5) prefs
                File pf = new File(stage, Backup.PREFS);
                if (pf.exists()) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    try (InputStream in = new FileInputStream(pf)) { pipe(in, bo, 4 << 20); }
                    Map<String, Object> pm = Backup.prefsFromJson(new String(bo.toByteArray(), StandardCharsets.UTF_8));
                    SharedPreferences.Editor ed = Prefs.sp().edit();
                    for (String k : Prefs.sp().getAll().keySet()) if (!k.startsWith("fx_")) ed.remove(k);
                    for (Map.Entry<String, Object> e : pm.entrySet()) {
                        Object v = e.getValue(); String k = e.getKey();
                        if (k.startsWith("return_")) continue;
                        if (v instanceof String) ed.putString(k, (String) v);
                        else if (v instanceof Integer) ed.putInt(k, (Integer) v);
                        else if (v instanceof Long) ed.putLong(k, (Long) v);
                        else if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
                        else if (v instanceof Float) ed.putFloat(k, (Float) v);
                        else if (v instanceof java.util.Set) { @SuppressWarnings("unchecked") java.util.Set<String> ss = (java.util.Set<String>) v; ed.putStringSet(k, ss); }
                    }
                    ed.putBoolean(Prefs.ONBOARDED, true);
                    ed.putLong(Reminders.P_BACKUP_LAST, System.currentTimeMillis());
                    ed.commit();
                }
                // 6) re-point absolute photo paths at this install's files dir, migrate db if older
                SQLiteDatabase db = Db.get(this);
                fixPaths(db, "photos", "path"); fixPaths(db, "photos", "thumb"); fixPaths(db, "waypoints", "photo");
                db.execSQL("UPDATE trips SET status='done' WHERE status IN ('rec','paused')");
                Reminders.rearm(this);
                deleteTree(stage);
                runOnUiThread(() -> Ui.dialog(this, "بازیابی انجام شد ✓", Ui.body(this, "داده‌ها بازیابی شدند. ردپا دوباره باز می‌شود."), "باز کردن دوباره", (Ui.Act) d -> { d.dismiss(); restart(); }));
            } catch (Throwable e) {
                deleteTree(stage);
                busy = false;
                setStatus("بازیابی ناموفق بود: " + e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " — " + e.getMessage()));
            }
        }).start();
    }
    private void fixPaths(SQLiteDatabase db, String table, String col) {
        String base = new File(getFilesDir(), "photos").getAbsolutePath() + "/";
        List<Object[]> upd = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT rowid," + col + " FROM " + table + " WHERE " + col + " IS NOT NULL", null)) {
            while (c.moveToNext()) {
                String p = c.getString(1);
                int k = p.lastIndexOf("/files/photos/");
                if (k < 0) continue;
                String np = base + p.substring(k + "/files/photos/".length());
                if (!np.equals(p)) upd.add(new Object[]{c.getLong(0), np});
            }
        }
        for (Object[] u : upd) { ContentValues v = new ContentValues(); v.put(col, (String) u[1]); db.update(table, v, "rowid=?", new String[]{"" + u[0]}); }
    }
    private static void move(File a, File b) throws IOException {
        b.getParentFile().mkdirs();
        if (!a.renameTo(b)) { copy(a, b); a.delete(); }
    }
    private static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] k = f.listFiles();
        if (k != null) for (File x : k) deleteTree(x);
        f.delete();
    }
    private void restart() {
        Intent i = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        // in-process reset: Db/TileCache helpers were closed and reopen lazily; prefs were committed to the live SharedPreferences;
        // a fresh task rebuilds every screen from the restored data.
        finishAffinity();
        startActivity(i);
    }
}

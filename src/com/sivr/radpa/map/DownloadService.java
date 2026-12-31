package com.sivr.radpa.map;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import com.sivr.radpa.App;
import com.sivr.radpa.Db;
import com.sivr.radpa.R;
import com.sivr.radpa.RegionsActivity;
import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.TileMath;

/** Throttled offline region downloader (foreground, dataSync). Resumable: already-stored tiles are skipped. */
public class DownloadService extends Service {
    private static final int NID = 31;
    public static volatile boolean running;
    public static volatile long currentRegion;
    private static volatile boolean stopFlag;
    public static Runnable onProgress;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Thread worker;

    public static void start(Context c) { c.startForegroundService(new Intent(c, DownloadService.class)); }
    /** Pause: marks running region paused and stops the worker. */
    public static void pauseAll(Context c) {
        stopFlag = true;
        Db.get(c).execSQL("UPDATE regions SET status='paused' WHERE status IN ('queued','running')");
    }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent intent, int flags, int id) {
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NID, notif("آماده‌سازی دانلود…", 0, 0), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            else startForeground(NID, notif("آماده‌سازی دانلود…", 0, 0));
        } catch (Exception e) { stopSelf(); return START_NOT_STICKY; }
        if (worker == null || !worker.isAlive()) {
            stopFlag = false;
            worker = new Thread(this::loop, "radpa-dl");
            worker.start();
        }
        return START_NOT_STICKY;
    }
    private Notification notif(String text, long done, long total) {
        Intent i = new Intent(this, RegionsActivity.class);
        Notification.Builder b = new Notification.Builder(this, App.CH_DL).setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("دانلود نقشهٔ آفلاین").setContentText(text).setOngoing(true).setOnlyAlertOnce(true)
                .setColor(0xFF9FD3C7)
                .setContentIntent(PendingIntent.getActivity(this, 61, i, PendingIntent.FLAG_IMMUTABLE));
        if (total > 0) b.setProgress(1000, (int) (done * 1000 / total), false);
        return b.build();
    }
    private void loop() {
        running = true;
        PowerManager.WakeLock wl = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "radpa:dl");
        wl.acquire(6 * 3600 * 1000L);
        SQLiteDatabase db = Db.get(this);
        TileCache tc = TileCache.get(this);
        try {
            while (!stopFlag) {
                long rid; String name, srcId, url; double n, s, e, w; int zmin, zmax; long total, done, failed, bytes;
                try (Cursor c = db.rawQuery("SELECT id,name,src,url,north,south,east,west,zmin,zmax,total,done,failed,bytes FROM regions WHERE status IN ('queued','running') ORDER BY id LIMIT 1", null)) {
                    if (!c.moveToFirst()) break;
                    rid = c.getLong(0); name = c.getString(1); srcId = c.getString(2); url = c.getString(3);
                    n = c.getDouble(4); s = c.getDouble(5); e = c.getDouble(6); w = c.getDouble(7); zmin = c.getInt(8); zmax = c.getInt(9);
                    total = c.getLong(10); done = 0; failed = 0; bytes = c.getLong(13);
                }
                currentRegion = rid;
                db.execSQL("UPDATE regions SET status='running' WHERE id=?", new Object[]{rid});
                TileSource src = "custom".equals(srcId) ? new TileSource("custom", "custom", url, 18, "", true) : TileSource.byId(srcId);
                String cid = src.cacheId();
                long lastUi = 0, lastNet = 0;
                outer:
                for (int z = zmin; z <= zmax; z++) {
                    int x0 = TileMath.tx(w, z), x1 = TileMath.tx(e, z), y0 = TileMath.ty(n, z), y1 = TileMath.ty(s, z);
                    for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) {
                        if (stopFlag) break outer;
                        if (tc.has(cid, z, x, y)) { tc.pin(cid, z, x, y); done++; }
                        else {
                            long wait = 120 - (System.currentTimeMillis() - lastNet); // ≤ ~8 tiles/s: be gentle with volunteer tile servers
                            if (wait > 0) try { Thread.sleep(wait); } catch (InterruptedException ignored) {}
                            lastNet = System.currentTimeMillis();
                            byte[] d = null;
                            for (int attempt = 0; attempt < 3 && d == null && !stopFlag; attempt++) {
                                d = TileLoader.fetch(src.url(z, x, y));
                                if (d == null) try { Thread.sleep(800L * (attempt + 1)); } catch (InterruptedException ignored) {}
                            }
                            if (d != null) { tc.write(cid, z, x, y, d, true); bytes += d.length; done++; } else { failed++; done++; }
                        }
                        long now = System.currentTimeMillis();
                        if (now - lastUi > 700) {
                            lastUi = now;
                            ContentValues v = new ContentValues(); v.put("done", done); v.put("failed", failed); v.put("bytes", bytes);
                            db.update("regions", v, "id=?", new String[]{"" + rid});
                            final long fd = done, ft = total; final String fn = name;
                            getSystemService(NotificationManager.class).notify(NID, notif((fn == null ? "منطقه" : fn) + " · " + Fa.grp(fd) + " از " + Fa.grp(ft), fd, ft));
                            main.post(() -> { if (onProgress != null) onProgress.run(); });
                        }
                    }
                }
                ContentValues v = new ContentValues(); v.put("done", done); v.put("failed", failed); v.put("bytes", bytes);
                if (!stopFlag) v.put("status", failed > 0 ? "partial" : "done");
                db.update("regions", v, "id=?", new String[]{"" + rid});
                main.post(() -> { if (onProgress != null) onProgress.run(); });
            }
        } finally {
            running = false; currentRegion = 0;
            if (wl.isHeld()) wl.release();
            main.post(() -> { if (onProgress != null) onProgress.run(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); });
        }
    }
    /** Deletes a region and the tiles no other region still covers. */
    public static void deleteRegion(Context c, long id) {
        SQLiteDatabase db = Db.get(c);
        TileCache tc = TileCache.get(c);
        String src = null, url = null; double n = 0, s = 0, e = 0, w = 0; int zmin = 0, zmax = 0;
        try (Cursor cu = db.rawQuery("SELECT src,url,north,south,east,west,zmin,zmax FROM regions WHERE id=?", new String[]{"" + id})) {
            if (!cu.moveToFirst()) return;
            src = cu.getString(0); url = cu.getString(1); n = cu.getDouble(2); s = cu.getDouble(3); e = cu.getDouble(4); w = cu.getDouble(5); zmin = cu.getInt(6); zmax = cu.getInt(7);
        }
        db.delete("regions", "id=?", new String[]{"" + id});
        TileSource ts = "custom".equals(src) ? new TileSource("custom", "", url, 18, "", true) : TileSource.byId(src);
        String cid = ts.cacheId();
        for (int z = zmin; z <= zmax; z++) tc.unpinRange(cid, z, TileMath.tx(w, z), TileMath.tx(e, z), TileMath.ty(n, z), TileMath.ty(s, z));
        // re-pin tiles of remaining regions of the same source
        try (Cursor cu = db.rawQuery("SELECT north,south,east,west,zmin,zmax,url,src FROM regions", null)) {
            while (cu.moveToNext()) {
                TileSource o = "custom".equals(cu.getString(7)) ? new TileSource("custom", "", cu.getString(6), 18, "", true) : TileSource.byId(cu.getString(7));
                if (!o.cacheId().equals(cid)) continue;
                for (int z = cu.getInt(4); z <= cu.getInt(5); z++)
                    tc.pinRange(cid, z, TileMath.tx(cu.getDouble(3), z), TileMath.tx(cu.getDouble(2), z), TileMath.ty(cu.getDouble(0), z), TileMath.ty(cu.getDouble(1), z));
            }
        }
        tc.trim(250L * 1024 * 1024);
    }
}

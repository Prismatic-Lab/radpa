package com.sivr.radpa;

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
import android.location.Location;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Geo;
import com.sivr.radpa.core.Pt;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Foreground GPS recorder (type=location). Points stream to SQLite as they arrive, so if the process is killed the trip
 * is rebuilt by replaying its points (START_STICKY restart, or the next app launch).
 */
public class RecordService extends Service implements LocationHub.Listener {
    public static final String A_START = "com.sivr.radpa.START", A_PAUSE = "com.sivr.radpa.PAUSE", A_RESUME = "com.sivr.radpa.RESUME", A_STOP = "com.sivr.radpa.STOP";
    private static final int NID = 11, NID_OFF = 12, NID_DONE = 13;
    public static long lastStoppedTrip;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler h = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock wl;
    private long lastNotif, lastSave, offSince, lastOffAlert;
    private int segment;
    private double[] rLat, rLon, rCum;
    private boolean active;

    public static void send(Context c, String action) {
        Intent i = new Intent(c, RecordService.class).setAction(action);
        try { c.startForegroundService(i); } catch (Exception e) { try { c.startService(i); } catch (Exception ignored) {} }
    }
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent == null || intent.getAction() == null ? A_START : intent.getAction();
        if (!goForeground()) { stopSelf(); return START_NOT_STICKY; }
        switch (a) {
            case A_START: if (!active) begin(); break;
            case A_PAUSE: if (!active) begin(); pause(); break;
            case A_RESUME: if (!active) begin(); resume(); break;
            case A_STOP: if (!active) begin(); stop(intent != null && intent.getBooleanExtra("notif", false)); return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    private boolean goForeground() {
        try {
            Notification n = buildNotif();
            if (Build.VERSION.SDK_INT >= 29) startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            else startForeground(NID, n);
            return true;
        } catch (Exception e) {
            Db.event(this, "fgs_fail", 0, Double.NaN, 0, String.valueOf(e));
            return false;
        }
    }

    private void begin() {
        active = true;
        SQLiteDatabase db = Db.get(this);
        Db.Trip t = Db.activeTrip(db);
        long now = System.currentTimeMillis();
        RecState.reset();
        if (t == null) {
            ContentValues v = new ContentValues();
            v.put("status", "rec"); v.put("start_ms", now); v.put("date_ms", now); v.put("created_ms", now); v.put("updated_ms", now);
            long rid = Prefs.l(Prefs.ROUTE, 0); if (rid > 0) v.put("route_id", rid);
            long ret = Prefs.l(Prefs.RETURN_MS, 0); if (ret > now) v.put("return_ms", ret);
            RecState.tripId = db.insert("trips", null, v);
            RecState.startMs = now; segment = 0;
            RecState.status = RecState.REC;
        } else {
            RecState.tripId = t.id; RecState.startMs = t.startMs; RecState.pausedMs = t.pausedMs; RecState.pauseStart = t.pauseStart;
            segment = t.segment;
            RecState.status = "paused".equals(t.status) ? RecState.PAUSED : RecState.REC;
            replay(db, t.id);
            Db.event(this, "resume_after_kill", t.id, Double.NaN, 0, null);
        }
        loadRoute();
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "radpa:rec");
        wl.setReferenceCounted(false);
        wl.acquire(14 * 3600 * 1000L);
        LocationHub hub = LocationHub.get(this);
        hub.addListener(this);
        hub.acquire("rec");
        scheduleCrumb();
        for (SafetyMonitor m : SafetyMonitor.Registry.MONITORS) m.onStart(this, RecState.tripId);
        RecState.fire();
        updateNotif(true);
    }
    private void replay(SQLiteDatabase db, long tripId) {
        int curSeg = Integer.MIN_VALUE;
        try (Cursor c = db.rawQuery("SELECT lat,lon,ele,acc,vacc,t,seg FROM trackpoints WHERE trip_id=? ORDER BY id", new String[]{"" + tripId})) {
            while (c.moveToNext()) {
                int seg = c.getInt(6);
                if (seg != curSeg) { if (curSeg != Integer.MIN_VALUE) RecState.stats.newSegment(); curSeg = seg; }
                double la = c.getDouble(0), lo = c.getDouble(1);
                boolean moved = RecState.stats.add(la, lo, c.isNull(2) ? Double.NaN : c.getDouble(2), c.isNull(3) ? 10 : c.getDouble(3),
                        c.isNull(4) ? Double.NaN : c.getDouble(4), c.getLong(5));
                if (moved || RecState.nPts == 0) RecState.addPoint(la, lo);
                RecState.addProfile(RecState.stats.distance, RecState.stats.ele);
            }
        }
    }
    private void loadRoute() {
        long rid = Prefs.l(Prefs.ROUTE, 0);
        RecState.routeId = rid; rLat = null;
        if (rid <= 0) return;
        List<Pt> pts = Db.routePoints(Db.get(this), rid);
        if (pts.size() < 2) return;
        rLat = new double[pts.size()]; rLon = new double[pts.size()];
        for (int i = 0; i < pts.size(); i++) { rLat[i] = pts.get(i).lat; rLon[i] = pts.get(i).lon; }
        rCum = Geo.cumulative(rLat, rLon);
        RecState.routeLen = rCum[rCum.length - 1];
    }
    /** Called by the UI when the followed route changes. */
    public static void routeChanged(Context c) { if (inst != null) inst.loadRoute(); }
    private static RecordService inst;
    @Override public void onCreate() { super.onCreate(); inst = this; }

    @Override public void onFix(Location l) {
        if (!active) return;
        RecState.lastFix = l;
        RecState.speed = l.hasSpeed() ? l.getSpeed() : 0;
        long now = System.currentTimeMillis();
        double acc = l.hasAccuracy() ? l.getAccuracy() : 99;
        if (RecState.status == RecState.REC && "gps".equals(l.getProvider())) {
            double ele = l.hasAltitude() ? l.getAltitude() : Double.NaN;
            double vacc = (Build.VERSION.SDK_INT >= 26 && l.hasVerticalAccuracy()) ? l.getVerticalAccuracyMeters() : Double.NaN;
            long t = l.getTime() > 0 ? l.getTime() : now;
            if (acc <= 50) {
                final ContentValues v = new ContentValues();
                v.put("trip_id", RecState.tripId); v.put("seg", segment); v.put("t", t); v.put("lat", l.getLatitude()); v.put("lon", l.getLongitude());
                if (!Double.isNaN(ele)) v.put("ele", ele);
                v.put("acc", acc);
                if (!Double.isNaN(vacc)) v.put("vacc", vacc);
                if (l.hasSpeed()) v.put("speed", l.getSpeed());
                if (l.hasBearing()) v.put("bearing", l.getBearing());
                io.execute(() -> { try { Db.get(this).insert("trackpoints", null, v); } catch (Exception ignored) {} });
            }
            boolean moved = RecState.stats.add(l.getLatitude(), l.getLongitude(), ele, acc, vacc, t);
            if (moved || (RecState.nPts == 0 && acc <= RecState.stats.maxAcc)) RecState.addPoint(l.getLatitude(), l.getLongitude());
            RecState.addProfile(RecState.stats.distance, RecState.stats.ele);
            for (SafetyMonitor m : SafetyMonitor.Registry.MONITORS) m.onFix(l);
        }
        if (rLat != null && acc <= 50) checkRoute(l, acc, now);
        if (now - lastSave > 30000) { lastSave = now; saveSummary(false); }
        updateNotif(false);
        RecState.fire();
    }

    private void checkRoute(Location l, double acc, long now) {
        Geo.Proj p = Geo.toPolyline(l.getLatitude(), l.getLongitude(), rLat, rLon, rCum);
        RecState.offRoute = p.dist;
        RecState.remaining = Math.max(0, rCum[rCum.length - 1] - p.along);
        if (RecState.status != RecState.REC) return;
        double thr = Prefs.i(Prefs.OFF_M, 50);
        long delay = Prefs.i(Prefs.OFF_S, 30) * 1000L;
        double eff = thr + Math.min(acc, 30) * 0.5; // tolerate GPS error
        if (p.dist > eff) {
            if (offSince == 0) offSince = now;
            else if ((!RecState.offAlert && now - offSince >= delay) || (RecState.offAlert && now - lastOffAlert > 120000)) {
                RecState.offAlert = true; lastOffAlert = now; alertOff(p.dist);
            }
        } else if (p.dist < thr * 0.7) {
            offSince = 0;
            if (RecState.offAlert) {
                RecState.offAlert = false;
                getSystemService(NotificationManager.class).cancel(NID_OFF);
            }
        }
    }
    private void alertOff(double dist) {
        try {
            Vibrator vb = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vb != null) vb.vibrate(VibrationEffect.createWaveform(new long[]{0, 700, 250, 700, 250, 1000}, -1));
        } catch (Exception ignored) {}
        Notification n = new Notification.Builder(this, App.CH_ALERT)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("خارج از مسیر هستید")
                .setContentText("فاصله از مسیر: " + Fa.grp(Math.round(dist)) + " متر — نقشه را بررسی کنید")
                .setColor(0xFFFF6A2B).setCategory(Notification.CATEGORY_NAVIGATION)
                .setContentIntent(openApp(0)).setAutoCancel(true).build();
        getSystemService(NotificationManager.class).notify(NID_OFF, n);
        Db.event(this, "off_route", RecState.tripId, RecState.lastFix == null ? Double.NaN : RecState.lastFix.getLatitude(),
                RecState.lastFix == null ? 0 : RecState.lastFix.getLongitude(), "d=" + Math.round(dist));
    }

    private void pause() {
        if (RecState.status != RecState.REC) return;
        long now = System.currentTimeMillis();
        RecState.status = RecState.PAUSED; RecState.pauseStart = now;
        ContentValues v = new ContentValues(); v.put("status", "paused"); v.put("pause_start", now);
        Db.get(this).update("trips", v, "id=?", new String[]{"" + RecState.tripId});
        saveSummary(false);
        for (SafetyMonitor m : SafetyMonitor.Registry.MONITORS) m.onPause();
        updateNotif(true); RecState.fire();
    }
    private void resume() {
        if (RecState.status != RecState.PAUSED) return;
        long now = System.currentTimeMillis();
        if (RecState.pauseStart > 0) RecState.pausedMs += now - RecState.pauseStart;
        RecState.pauseStart = 0; segment++;
        RecState.stats.newSegment();
        RecState.status = RecState.REC;
        ContentValues v = new ContentValues(); v.put("status", "rec"); v.put("pause_start", 0); v.put("paused_ms", RecState.pausedMs); v.put("segment", segment);
        Db.get(this).update("trips", v, "id=?", new String[]{"" + RecState.tripId});
        for (SafetyMonitor m : SafetyMonitor.Registry.MONITORS) m.onResume();
        updateNotif(true); RecState.fire();
    }
    private void stop(boolean fromNotif) {
        long now = System.currentTimeMillis();
        if (RecState.status == RecState.PAUSED && RecState.pauseStart > 0) { RecState.pausedMs += now - RecState.pauseStart; RecState.pauseStart = 0; }
        RecState.status = RecState.REC; // so totalMs counts correctly once more
        saveSummary(true);
        long id = RecState.tripId;
        lastStoppedTrip = id;
        RecState.status = RecState.IDLE;
        cleanup();
        for (SafetyMonitor m : SafetyMonitor.Registry.MONITORS) m.onStop();
        try { Health.afterTrip(this, id); } catch (Throwable ignored) {}
        RecState.fire();
        if (fromNotif) {
            Intent i = new Intent(this, TripActivity.class).putExtra("id", id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Notification n = new Notification.Builder(this, App.CH_REC).setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle("برنامه در دفترچه ذخیره شد").setContentText("برای افزودن نام قله، عکس و یادداشت بزنید")
                    .setContentIntent(PendingIntent.getActivity(this, 7, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                    .setAutoCancel(true).setColor(0xFFD9C9A3).build();
            getSystemService(NotificationManager.class).notify(NID_DONE, n);
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }
    private void cleanup() {
        active = false;
        LocationHub hub = LocationHub.get(this);
        hub.removeListener(this); hub.release("rec");
        h.removeCallbacksAndMessages(null);
        if (wl != null && wl.isHeld()) wl.release();
        getSystemService(NotificationManager.class).cancel(NID_OFF);
    }
    @Override public void onDestroy() {
        if (active) { saveSummary(false); cleanup(); }
        inst = null;
        io.shutdown();
        super.onDestroy();
    }

    private void saveSummary(boolean fin) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        com.sivr.radpa.core.TrackStats s = RecState.stats;
        v.put("distance_m", s.distance); v.put("moving_ms", s.movingMs); v.put("total_ms", RecState.totalMs(now));
        v.put("ascent_m", s.ascent); v.put("descent_m", s.descent);
        if (!Double.isNaN(s.maxEle)) { v.put("max_ele", s.maxEle); v.put("min_ele", s.minEle); }
        v.put("updated_ms", now); v.put("segment", segment); v.put("paused_ms", RecState.pausedMs);
        if (fin) { v.put("status", "done"); v.put("end_ms", now); v.put("pause_start", 0); }
        final long id = RecState.tripId;
        if (fin) Db.get(this).update("trips", v, "id=?", new String[]{"" + id});
        else io.execute(() -> { try { Db.get(this).update("trips", v, "id=?", new String[]{"" + id}); } catch (Exception ignored) {} });
    }

    // ---- breadcrumbs ----
    private final Runnable crumb = new Runnable() {
        @Override public void run() {
            if (!active) return;
            long cid = Prefs.l(Prefs.CRUMB_CONTACT, 0);
            if (Prefs.b(Prefs.CRUMB_ON, false) && cid > 0) {
                for (Db.Contact k : Db.contacts(Db.get(RecordService.this))) if (k.id == cid) {
                    Location l = RecState.lastFix != null ? RecState.lastFix : LocationHub.get(RecordService.this).bestLastKnown();
                    boolean ok = Sms.send(RecordService.this, k.phone, Sms.text("crumb", l), "crumb");
                    Db.event(RecordService.this, "crumb", RecState.tripId, l == null ? Double.NaN : l.getLatitude(), l == null ? 0 : l.getLongitude(), ok ? "queued" : "fail");
                }
            }
            scheduleCrumb();
        }
    };
    private void scheduleCrumb() {
        h.removeCallbacks(crumb);
        if (Prefs.b(Prefs.CRUMB_ON, false)) h.postDelayed(crumb, Prefs.i(Prefs.CRUMB_MIN, 30) * 60000L);
    }
    public static void crumbSettingsChanged() { if (inst != null && inst.active) inst.scheduleCrumb(); }

    // ---- notification ----
    private PendingIntent openApp(int tab) {
        Intent i = new Intent(this, MainActivity.class).putExtra("tab", tab).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(this, 100 + tab, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private PendingIntent act(String a, int rc) {
        Intent i = new Intent(this, RecordService.class).setAction(a).putExtra("notif", true);
        return PendingIntent.getForegroundService(this, rc, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private Notification buildNotif() {
        com.sivr.radpa.core.TrackStats s = RecState.stats;
        long now = System.currentTimeMillis();
        boolean paused = RecState.status == RecState.PAUSED;
        String title = (paused ? "متوقف · " : "در حال ثبت · ") + Fa.km(s.distance) + " کیلومتر";
        StringBuilder b = new StringBuilder();
        b.append("↑ ").append(Fa.grp(Math.round(s.ascent))).append(" م   ↓ ").append(Fa.grp(Math.round(s.descent))).append(" م   ");
        if (!Double.isNaN(s.ele)) b.append("ارتفاع ").append(Fa.grp(Math.round(s.ele))).append(" م   ");
        b.append(Fa.dur(RecState.totalMs(now)));
        if (!Double.isNaN(RecState.remaining) && RecState.routeId > 0) b.append("\nباقی‌ماندهٔ مسیر: ").append(Fa.km(RecState.remaining)).append(" کم");
        Notification.Builder nb = new Notification.Builder(this, App.CH_REC)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title).setContentText(b.toString())
                .setStyle(new Notification.BigTextStyle().bigText(b.toString()))
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .setColor(0xFFFF6A2B).setCategory(Notification.CATEGORY_SERVICE)
                .setContentIntent(openApp(2));
        if (Build.VERSION.SDK_INT >= 31) nb.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        if (active) {
            if (paused) nb.addAction(new Notification.Action.Builder(null, "ادامه", act(A_RESUME, 1)).build());
            else nb.addAction(new Notification.Action.Builder(null, "توقف موقت", act(A_PAUSE, 2)).build());
            nb.addAction(new Notification.Action.Builder(null, "پایان و ذخیره", act(A_STOP, 3)).build());
        }
        return nb.build();
    }
    private void updateNotif(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - lastNotif < 5000) return;
        lastNotif = now;
        try { getSystemService(NotificationManager.class).notify(NID, buildNotif()); } catch (Exception ignored) {}
    }
}

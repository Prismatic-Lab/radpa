package com.sivr.radpa;

import android.annotation.TargetApi;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Health Connect (Android 14+ framework API, android.health.connect). Reads steps / heart rate / distance for a trip window
 * and writes the hike as an ExerciseSession. Everything is guarded by API level and availability; on older phones the
 * TYPE_STEP_COUNTER fallback (StepMonitor) fills the steps column while recording.
 */
public final class Health {
    private Health() {}
    public static final String READ_STEPS = "android.permission.health.READ_STEPS", READ_HR = "android.permission.health.READ_HEART_RATE",
            READ_DIST = "android.permission.health.READ_DISTANCE", WRITE_EX = "android.permission.health.WRITE_EXERCISE";
    public static final String[] PERMS = {READ_STEPS, READ_HR, READ_DIST, WRITE_EX};
    public static final String AUTO_WRITE = "hc_auto_write";
    private static final Executor EX = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static final class Result { public long steps = -1; public double hrAvg = Double.NaN, hrMin = Double.NaN, hrMax = Double.NaN, distM = Double.NaN; public String error; }
    public interface Cb { void on(Result r); }

    public static boolean available(Context c) {
        if (Build.VERSION.SDK_INT < 34) return false;
        try { return Impl.mgr(c) != null; } catch (Throwable t) { return false; }
    }
    private static boolean has(Context c, String p) { return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    public static boolean canRead(Context c) { return available(c) && (has(c, READ_STEPS) || has(c, READ_HR)); }
    public static boolean canWrite(Context c) { return available(c) && has(c, WRITE_EX); }
    public static String grantedSummary(Context c) {
        if (!available(c)) return "در دسترس نیست";
        List<String> g = new ArrayList<>();
        if (has(c, READ_STEPS)) g.add("قدم"); if (has(c, READ_HR)) g.add("ضربان"); if (has(c, READ_DIST)) g.add("مسافت"); if (has(c, WRITE_EX)) g.add("ثبت فعالیت");
        return g.isEmpty() ? "هیچ مجوزی داده نشده" : "مجوزها: " + android.text.TextUtils.join("، ", g);
    }
    /** Health Connect's own permission screen for this app (fallback when the in-app request does nothing). */
    public static Intent manageIntent(Context c) {
        if (Build.VERSION.SDK_INT < 34) return null;
        return new Intent(Impl.ACTION_MANAGE).putExtra(Intent.EXTRA_PACKAGE_NAME, c.getPackageName());
    }

    public static void read(Context c, long startMs, long endMs, Cb cb) {
        if (!canRead(c) || endMs <= startMs) { Result r = new Result(); r.error = "no-permission"; MAIN.post(() -> cb.on(r)); return; }
        try { Impl.read(c.getApplicationContext(), startMs, endMs, r -> MAIN.post(() -> cb.on(r))); }
        catch (Throwable t) { Result r = new Result(); r.error = String.valueOf(t); MAIN.post(() -> cb.on(r)); }
    }
    public static void writeSession(Context c, Db.Trip t, Cb cb) {
        if (!canWrite(c) || t.endMs <= t.startMs) { Result r = new Result(); r.error = "no-permission"; MAIN.post(() -> cb.on(r)); return; }
        try { Impl.write(c.getApplicationContext(), t, r -> MAIN.post(() -> cb.on(r))); }
        catch (Throwable e) { Result r = new Result(); r.error = String.valueOf(e); MAIN.post(() -> cb.on(r)); }
    }
    /** Stores a read result into the trip row; Health Connect steps win over the sensor count when present. */
    public static void store(Context c, long tripId, Result r) {
        ContentValues v = new ContentValues();
        if (r.steps > 0) { v.put("steps", r.steps); v.put("steps_src", "hc"); }
        if (!Double.isNaN(r.hrAvg)) { v.put("hr_avg", r.hrAvg); v.put("hr_min", r.hrMin); v.put("hr_max", r.hrMax); }
        if (v.size() > 0) Db.get(c).update("trips", v, "id=?", new String[]{"" + tripId});
    }
    /** Called when recording ends: read health data for the trip window and optionally write the session. */
    public static void afterTrip(Context c, long tripId) {
        final Context ac = c.getApplicationContext();
        Db.Trip t = Db.trip(Db.get(ac), tripId);
        if (t == null || !available(ac)) return;
        if (canRead(ac)) read(ac, t.startMs, t.endMs, r -> { if (r.error == null) store(ac, tripId, r); });
        if (Prefs.b(AUTO_WRITE, false) && canWrite(ac) && !t.hcWritten && t.distance > 100)
            writeSession(ac, t, r -> { if (r.error == null) markWritten(ac, tripId); });
    }
    public static void markWritten(Context c, long tripId) { ContentValues v = new ContentValues(); v.put("hc_written", 1); Db.get(c).update("trips", v, "id=?", new String[]{"" + tripId}); }

    @TargetApi(34)
    private static final class Impl {
        static final String ACTION_MANAGE = android.health.connect.HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS;
        static android.health.connect.HealthConnectManager mgr(Context c) { return c.getSystemService(android.health.connect.HealthConnectManager.class); }
        static void read(Context c, long s, long e, Cb cb) {
            android.health.connect.HealthConnectManager m = mgr(c);
            android.health.connect.TimeInstantRangeFilter f = new android.health.connect.TimeInstantRangeFilter.Builder()
                    .setStartTime(java.time.Instant.ofEpochMilli(s)).setEndTime(java.time.Instant.ofEpochMilli(e)).build();
            Result r = new Result();
            android.health.connect.AggregateRecordsRequest.Builder<Long> b = new android.health.connect.AggregateRecordsRequest.Builder<>(f);
            final boolean st = has(c, READ_STEPS), hr = has(c, READ_HR), di = has(c, READ_DIST);
            if (st) b.addAggregationType(android.health.connect.datatypes.StepsRecord.STEPS_COUNT_TOTAL);
            if (hr) {
                b.addAggregationType(android.health.connect.datatypes.HeartRateRecord.BPM_AVG);
                b.addAggregationType(android.health.connect.datatypes.HeartRateRecord.BPM_MIN);
                b.addAggregationType(android.health.connect.datatypes.HeartRateRecord.BPM_MAX);
            }
            Runnable distance = () -> {
                if (!di) { cb.on(r); return; }
                android.health.connect.AggregateRecordsRequest.Builder<android.health.connect.datatypes.units.Length> db = new android.health.connect.AggregateRecordsRequest.Builder<>(f);
                db.addAggregationType(android.health.connect.datatypes.DistanceRecord.DISTANCE_TOTAL);
                m.aggregate(db.build(), EX, new android.os.OutcomeReceiver<android.health.connect.AggregateRecordsResponse<android.health.connect.datatypes.units.Length>, android.health.connect.HealthConnectException>() {
                    @Override public void onResult(android.health.connect.AggregateRecordsResponse<android.health.connect.datatypes.units.Length> res) {
                        android.health.connect.datatypes.units.Length l = res.get(android.health.connect.datatypes.DistanceRecord.DISTANCE_TOTAL);
                        if (l != null) r.distM = l.getInMeters();
                        cb.on(r);
                    }
                    @Override public void onError(android.health.connect.HealthConnectException ex) { cb.on(r); }
                });
            };
            if (!st && !hr) { distance.run(); return; }
            m.aggregate(b.build(), EX, new android.os.OutcomeReceiver<android.health.connect.AggregateRecordsResponse<Long>, android.health.connect.HealthConnectException>() {
                @Override public void onResult(android.health.connect.AggregateRecordsResponse<Long> res) {
                    if (st) { Long v = res.get(android.health.connect.datatypes.StepsRecord.STEPS_COUNT_TOTAL); if (v != null) r.steps = v; }
                    if (hr) {
                        Long a = res.get(android.health.connect.datatypes.HeartRateRecord.BPM_AVG), mn = res.get(android.health.connect.datatypes.HeartRateRecord.BPM_MIN),
                                mx = res.get(android.health.connect.datatypes.HeartRateRecord.BPM_MAX);
                        if (a != null) r.hrAvg = a; if (mn != null) r.hrMin = mn; if (mx != null) r.hrMax = mx;
                    }
                    distance.run();
                }
                @Override public void onError(android.health.connect.HealthConnectException ex) { r.error = ex.getMessage(); cb.on(r); }
            });
        }
        static void write(Context c, Db.Trip t, Cb cb) {
            android.health.connect.datatypes.Metadata md = new android.health.connect.datatypes.Metadata.Builder()
                    .setClientRecordId("radpa-trip-" + t.id).setClientRecordVersion(System.currentTimeMillis())
                    .setRecordingMethod(android.health.connect.datatypes.Metadata.RECORDING_METHOD_ACTIVELY_RECORDED).build();
            java.time.ZoneOffset zo = java.time.ZoneId.systemDefault().getRules().getOffset(java.time.Instant.ofEpochMilli(t.startMs));
            android.health.connect.datatypes.ExerciseSessionRecord rec = new android.health.connect.datatypes.ExerciseSessionRecord.Builder(md,
                    java.time.Instant.ofEpochMilli(t.startMs), java.time.Instant.ofEpochMilli(t.endMs),
                    android.health.connect.datatypes.ExerciseSessionType.EXERCISE_SESSION_TYPE_HIKING)
                    .setTitle(t.displayTitle()).setStartZoneOffset(zo).setEndZoneOffset(zo)
                    .setNotes("ردپا · " + com.sivr.radpa.core.Fa.km(t.distance) + " کم · صعود " + Math.round(t.ascent) + " م").build();
            List<android.health.connect.datatypes.Record> l = new ArrayList<>();
            l.add(rec);
            mgr(c).insertRecords(l, EX, new android.os.OutcomeReceiver<android.health.connect.InsertRecordsResponse, android.health.connect.HealthConnectException>() {
                @Override public void onResult(android.health.connect.InsertRecordsResponse res) { cb.on(new Result()); }
                @Override public void onError(android.health.connect.HealthConnectException ex) { Result r = new Result(); r.error = ex.getMessage(); cb.on(r); }
            });
        }
    }
}

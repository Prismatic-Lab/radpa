package com.sivr.radpa;

import android.Manifest;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.os.Build;

/**
 * Fallback step count while recording (TYPE_STEP_COUNTER, needs ACTIVITY_RECOGNITION on Android 10+). Steps taken while paused
 * are excluded. The running total is saved to trips.steps (steps_src='sensor') and survives a service restart.
 */
public final class StepMonitor implements SafetyMonitor, SensorEventListener {
    public static final String ON = "steps_on";
    public static final StepMonitor INSTANCE = new StepMonitor();
    private Context ctx; private long tripId; private SensorManager sm; private boolean reg;
    private long bank; private float base = -1, last = -1; private long lastSave;
    public static long live = -1; // current trip steps for the UI (-1 = not counting)

    public static boolean permitted(Context c) {
        return Build.VERSION.SDK_INT < 29 || c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
    }
    public static boolean hasSensor(Context c) { return ((SensorManager) c.getSystemService(Context.SENSOR_SERVICE)).getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null; }

    @Override public void onStart(Context c, long tripId) {
        ctx = c.getApplicationContext(); this.tripId = tripId; bank = 0; base = -1; last = -1; live = -1;
        if (!Prefs.b(ON, true) || !permitted(ctx)) return;
        try (Cursor cu = Db.get(ctx).rawQuery("SELECT steps,steps_src FROM trips WHERE id=?", new String[]{"" + tripId})) {
            if (cu.moveToFirst() && !cu.isNull(0) && "sensor".equals(cu.getString(1))) bank = cu.getLong(0);
        } catch (Exception ignored) {}
        register();
    }
    private void register() {
        if (reg || ctx == null) return;
        sm = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);
        Sensor s = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        if (s == null) return;
        base = -1;
        reg = sm.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL, 10_000_000);
        if (reg) live = bank;
    }
    private void unregister() {
        if (!reg) return;
        sm.unregisterListener(this); reg = false;
        if (base >= 0 && last >= base) bank += (long) (last - base);
        base = -1; last = -1;
        save();
    }
    @Override public void onSensorChanged(SensorEvent e) {
        float v = e.values[0];
        if (base < 0 || v < base) base = v; // first event, or counter reset after reboot
        last = v;
        live = bank + (long) (last - base);
        long now = System.currentTimeMillis();
        if (now - lastSave > 120000) save();
    }
    private void save() {
        if (ctx == null || tripId <= 0) return;
        lastSave = System.currentTimeMillis();
        long total = bank + (base >= 0 && last >= base ? (long) (last - base) : 0);
        if (total <= 0) return;
        try (Cursor cu = Db.get(ctx).rawQuery("SELECT steps_src FROM trips WHERE id=?", new String[]{"" + tripId})) {
            if (cu.moveToFirst() && "hc".equals(cu.getString(0))) return; // Health Connect value already stored
        } catch (Exception ignored) {}
        ContentValues cv = new ContentValues(); cv.put("steps", total); cv.put("steps_src", "sensor");
        try { Db.get(ctx).update("trips", cv, "id=?", new String[]{"" + tripId}); } catch (Exception ignored) {}
    }
    @Override public void onAccuracyChanged(Sensor s, int a) {}
    @Override public void onFix(Location l) {}
    @Override public void onPause() { unregister(); }
    @Override public void onResume() { if (Prefs.b(ON, true) && ctx != null && permitted(ctx)) register(); }
    @Override public void onStop() { unregister(); live = -1; }
}

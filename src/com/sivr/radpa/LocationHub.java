package com.sivr.radpa;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.GnssStatus;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.location.OnNmeaMessageListener;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Single source of location for the whole process (UI screens and the recording service).
 * GPS fixes arrive on a background looper; altitude is converted to mean sea level (Android 14 AltitudeConverter, else NMEA GGA),
 * then delivered to listeners on the main thread.
 */
public final class LocationHub {
    public interface Listener { void onFix(Location l); }
    public interface HeadingListener { void onHeading(float deg); }
    private static LocationHub inst;
    public static synchronized LocationHub get(Context c) { if (inst == null) inst = new LocationHub(c.getApplicationContext()); return inst; }

    private final Context ctx;
    private final LocationManager lm;
    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread; private Handler bg;
    private final Set<String> owners = new HashSet<>();
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<HeadingListener> headingL = new CopyOnWriteArrayList<>();
    private volatile Location last;
    public volatile int satsUsed, satsSeen;
    private volatile double ggaAlt = Double.NaN; private volatile long ggaAt;
    private boolean running; private long lastSavedFix;
    public volatile float heading = Float.NaN;

    private LocationHub(Context c) { ctx = c; lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE); }

    public boolean hasPermission() { return ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED; }
    public boolean gpsEnabled() { try { return lm.isProviderEnabled(LocationManager.GPS_PROVIDER); } catch (Exception e) { return false; } }
    public Location last() { return last; }
    public long fixAgeMs() { Location l = last; return l == null ? Long.MAX_VALUE : (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 1000000L; }

    public void addListener(Listener l) { listeners.addIfAbsent(l); }
    public void removeListener(Listener l) { listeners.remove(l); }

    /** Phase 3: GPS update interval (1, 5 or 10 s; longer saves battery, shorter is more precise on twisty trails). */
    public static final String GPS_SEC = "gps_sec";
    public static long intervalMs() { int s = Prefs.i(GPS_SEC, 1); return (s == 5 || s == 10 ? s : 1) * 1000L; }
    /** re-registers updates with the current interval if running */
    public synchronized void restart() { if (!running) return; java.util.Set<String> keep = new java.util.HashSet<>(owners); owners.clear(); update(); owners.addAll(keep); update(); }
    public synchronized void acquire(String owner) { owners.add(owner); update(); }
    public synchronized void release(String owner) { owners.remove(owner); update(); }

    private final LocationListener gpsL = new LocationListener() {
        @Override public void onLocationChanged(Location l) { handle(l, true); }
        @Override public void onStatusChanged(String p, int s, Bundle b) {}
        @Override public void onProviderEnabled(String p) {}
        @Override public void onProviderDisabled(String p) {}
    };
    private final LocationListener netL = new LocationListener() {
        @Override public void onLocationChanged(Location l) { handle(l, false); }
        @Override public void onStatusChanged(String p, int s, Bundle b) {}
        @Override public void onProviderEnabled(String p) {}
        @Override public void onProviderDisabled(String p) {}
    };
    private GnssStatus.Callback gnssCb;
    private OnNmeaMessageListener nmea;

    @SuppressLint("MissingPermission")
    private void update() {
        boolean want = !owners.isEmpty();
        if (want == running) return;
        if (want) {
            if (!hasPermission()) return;
            if (thread == null) { thread = new HandlerThread("radpa-loc"); thread.start(); bg = new Handler(thread.getLooper()); }
            try {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, intervalMs(), 0, gpsL, thread.getLooper());
                if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000, 0, netL, thread.getLooper());
                gnssCb = new GnssStatus.Callback() {
                    @Override public void onSatelliteStatusChanged(GnssStatus s) {
                        int u = 0; for (int i = 0; i < s.getSatelliteCount(); i++) if (s.usedInFix(i)) u++;
                        satsUsed = u; satsSeen = s.getSatelliteCount();
                    }
                };
                lm.registerGnssStatusCallback(gnssCb, bg);
                nmea = (msg, ts) -> parseGga(msg);
                lm.addNmeaListener(nmea, bg);
                if (last == null) {
                    Location g = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                    Location n = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) : null;
                    Location b = g != null ? g : n;
                    if (b != null) last = b;
                }
                running = true;
            } catch (Exception e) { running = false; }
        } else {
            try { lm.removeUpdates(gpsL); lm.removeUpdates(netL); } catch (Exception ignored) {}
            try { if (gnssCb != null) lm.unregisterGnssStatusCallback(gnssCb); } catch (Exception ignored) {}
            try { if (nmea != null) lm.removeNmeaListener(nmea); } catch (Exception ignored) {}
            running = false;
        }
    }
    private void parseGga(String msg) {
        // $GPGGA,hhmmss.ss,lat,N,lon,E,fix,sats,hdop,alt,M,geoid,M,...
        if (msg == null || msg.length() < 7 || !msg.startsWith("GGA", 3)) return;
        String[] f = msg.split(",");
        if (f.length > 9 && !f[6].isEmpty() && !f[6].equals("0") && !f[9].isEmpty()) {
            try { ggaAlt = Double.parseDouble(f[9]); ggaAt = SystemClock.elapsedRealtime(); } catch (Exception ignored) {}
        }
    }
    private void handle(Location l, boolean gps) {
        Location cur = last;
        // prefer GPS: ignore network fixes if a recent GPS fix exists
        if (!gps && cur != null && LocationManager.GPS_PROVIDER.equals(cur.getProvider()) && fixAgeMs() < 15000) return;
        mslAltitude(l);
        last = l;
        long nowE = SystemClock.elapsedRealtime();
        if (nowE - lastSavedFix > 15000) { lastSavedFix = nowE; Prefs.saveFix(l.getLatitude(), l.getLongitude(), l.hasAltitude() ? l.getAltitude() : Double.NaN, l.getAccuracy(), l.getTime()); }
        main.post(() -> { for (Listener x : listeners) x.onFix(l); });
    }
    /** Converts WGS84 ellipsoid height to mean sea level altitude in-place where possible. Marks it in extras "msl". */
    private void mslAltitude(Location l) {
        if (!l.hasAltitude()) return;
        Bundle ex = l.getExtras() == null ? new Bundle() : l.getExtras();
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                android.location.altitude.AltitudeConverter conv = Holder.conv();
                conv.addMslAltitudeToLocation(ctx, l);
                if (l.hasMslAltitude()) { l.setAltitude(l.getMslAltitudeMeters()); ex.putBoolean("msl", true); l.setExtras(ex); return; }
            } catch (Throwable ignored) {}
        }
        if (!Double.isNaN(ggaAlt) && SystemClock.elapsedRealtime() - ggaAt < 2500 && LocationManager.GPS_PROVIDER.equals(l.getProvider())) {
            l.setAltitude(ggaAlt); ex.putBoolean("msl", true); l.setExtras(ex);
        }
    }
    private static final class Holder {
        private static Object c;
        @android.annotation.TargetApi(34)
        static android.location.altitude.AltitudeConverter conv() {
            if (c == null) c = new android.location.altitude.AltitudeConverter();
            return (android.location.altitude.AltitudeConverter) c;
        }
    }

    /** One-shot: delivers a fresh fix (age < 30 s) within timeoutMs, else the best last known (may be null). */
    public void freshFix(long timeoutMs, Listener cb) {
        if (last != null && fixAgeMs() < 30000) { cb.onFix(last); return; }
        final String owner = "oneshot" + SystemClock.uptimeMillis();
        final boolean[] done = {false};
        Listener l = new Listener() {
            @Override public void onFix(Location loc) {
                if (done[0] || loc.getAccuracy() > 100) return;
                done[0] = true; removeListener(this); release(owner); cb.onFix(loc);
            }
        };
        addListener(l); acquire(owner);
        main.postDelayed(() -> {
            if (done[0]) return;
            done[0] = true; removeListener(l); release(owner);
            cb.onFix(bestLastKnown());
        }, timeoutMs);
    }
    @SuppressLint("MissingPermission")
    public Location bestLastKnown() {
        Location best = last;
        if (hasPermission()) {
            for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
                try { Location l = lm.getLastKnownLocation(p); if (l != null && (best == null || l.getTime() > best.getTime() + 60000)) best = l; } catch (Exception ignored) {}
            }
        }
        if (best == null) {
            double[] f = Prefs.lastFix();
            if (f != null) { best = new Location("saved"); best.setLatitude(f[0]); best.setLongitude(f[1]); if (!Double.isNaN(f[2])) best.setAltitude(f[2]); best.setAccuracy((float) f[3]); best.setTime((long) f[4]); }
        }
        return best;
    }

    // ---- compass heading (rotation vector) ----
    private SensorEventListener sensL; private final float[] rot = new float[9], ori = new float[3];
    public void addHeadingListener(HeadingListener h) {
        headingL.addIfAbsent(h);
        if (sensL != null) return;
        SensorManager sm = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);
        Sensor s = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (s == null) s = sm.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR);
        if (s == null) return;
        sensL = new SensorEventListener() {
            long lastT, declAt; float decl;
            long now0() { return SystemClock.uptimeMillis(); }
            @Override public void onSensorChanged(SensorEvent e) {
                SensorManager.getRotationMatrixFromVector(rot, e.values);
                SensorManager.getOrientation(rot, ori);
                float deg = (float) ((Math.toDegrees(ori[0]) + 360) % 360);
                Location l = last;
                if (l != null && (now0() - declAt > 60000 || declAt == 0)) {
                    decl = new android.hardware.GeomagneticField((float) l.getLatitude(), (float) l.getLongitude(), (float) l.getAltitude(), l.getTime()).getDeclination();
                    declAt = now0();
                }
                deg = (deg + decl + 360) % 360;
                if (Float.isNaN(heading)) heading = deg;
                else { float d = ((deg - heading + 540) % 360) - 180; heading = (heading + d * 0.2f + 360) % 360; }
                long now = SystemClock.uptimeMillis();
                if (now - lastT > 50) { lastT = now; for (HeadingListener h2 : headingL) h2.onHeading(heading); }
            }
            @Override public void onAccuracyChanged(Sensor s1, int a) {}
        };
        sm.registerListener(sensL, s, SensorManager.SENSOR_DELAY_UI, main);
    }
    public void removeHeadingListener(HeadingListener h) {
        headingL.remove(h);
        if (headingL.isEmpty() && sensL != null) {
            ((SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE)).unregisterListener(sensL);
            sensL = null; heading = Float.NaN;
        }
    }
}

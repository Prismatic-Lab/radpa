package com.sivr.radpa;

import android.location.Location;

import com.sivr.radpa.core.TrackStats;

import java.util.concurrent.CopyOnWriteArrayList;

/** Live recording state shared (in-process, main thread) between RecordService and the UI. */
public final class RecState {
    private RecState() {}
    public interface Listener { void onRecUpdate(); }
    public static final int IDLE = 0, REC = 1, PAUSED = 2;
    public static volatile int status = IDLE;
    public static long tripId, startMs, pausedMs, pauseStart;
    public static TrackStats stats = new TrackStats();
    public static Location lastFix;
    public static double speed; // current m/s
    // track polyline for the map (accepted points) and the live elevation profile
    public static float[] lat = new float[4096], lon = new float[4096]; public static int nPts;
    public static float[] profD = new float[2048], profE = new float[2048]; public static int nProf;
    // route following
    public static long routeId; public static double offRoute = Double.NaN, remaining = Double.NaN, routeLen; public static boolean offAlert;
    private static final CopyOnWriteArrayList<Listener> L = new CopyOnWriteArrayList<>();
    public static void add(Listener l) { L.addIfAbsent(l); }
    public static void remove(Listener l) { L.remove(l); }
    public static void fire() { for (Listener l : L) l.onRecUpdate(); }

    public static long totalMs(long now) {
        if (status == IDLE) return 0;
        long t = now - startMs - pausedMs;
        if (status == PAUSED && pauseStart > 0) t -= now - pauseStart;
        return Math.max(0, t);
    }
    public static void reset() {
        stats = new TrackStats(); nPts = 0; nProf = 0; speed = 0; lastFix = null; pausedMs = 0; pauseStart = 0;
        offRoute = Double.NaN; remaining = Double.NaN; offAlert = false;
    }
    public static void addPoint(double la, double lo) {
        if (nPts == lat.length) { lat = java.util.Arrays.copyOf(lat, nPts * 2); lon = java.util.Arrays.copyOf(lon, nPts * 2); }
        lat[nPts] = (float) la; lon[nPts] = (float) lo; nPts++;
    }
    public static void addProfile(double d, double e) {
        if (Double.isNaN(e)) return;
        if (nProf > 0 && d - profD[nProf - 1] < 15) { profE[nProf - 1] = (float) e; return; }
        if (nProf == profD.length) { profD = java.util.Arrays.copyOf(profD, nProf * 2); profE = java.util.Arrays.copyOf(profE, nProf * 2); }
        profD[nProf] = (float) d; profE[nProf] = (float) e; nProf++;
    }
}

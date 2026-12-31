package com.sivr.radpa.core;

/**
 * Fall / inactivity detection state machine (pure, host-testable). Fed with accelerometer magnitudes (m/s², gravity included)
 * and GPS fixes; returns an event when the user should be asked «خوبی؟».
 * <ul>
 * <li>Impact: |a| above impactG·g, then after a short settle the phone lies still (low standard deviation of |a|) for stillMs.
 *   If normal movement resumes inside that window (got up and walked on) nothing fires.</li>
 * <li>Inactivity: neither GPS displacement (beyond accuracy) nor body movement (|a| variability) for inactivityMs.</li>
 * <li>Vehicle guard: impacts are ignored while GPS speed suggests a car/ski descent.</li>
 * </ul>
 */
public final class FallLogic {
    public static final int NONE = 0, IMPACT = 1, INACTIVITY = 2;
    public static final double G = 9.80665;
    public boolean impactOn = true, inactivityOn = true;
    public double impactG = 3.0;          // spike threshold in g
    public long settleMs = 1500;          // ignore bouncing right after the spike
    public long stillMs = 15000;          // how long the phone must lie still after the impact
    public double stillStd = 1.2;         // m/s² std-dev regarded as "lying still"
    public double activeStd = 1.5;        // m/s² std-dev over a 2 s window regarded as "body moving"
    public long inactivityMs = 10 * 60000L;
    public double moveRadius = 25;        // m GPS displacement counted as movement
    public double vehicleSpeed = 12;      // m/s

    private static final int IDLE = 0, POST = 1;
    private int state = IDLE;
    private long impactT, lastActive, vehicleUntil, winStart;
    private double sN, sSum, sSq;               // post-impact window
    private double wN, wSum, wSq;               // 2 s activity window
    private double aLat = Double.NaN, aLon;     // GPS anchor
    private boolean started;

    public void reset(long t) { state = IDLE; lastActive = t; winStart = t; wN = wSum = wSq = 0; started = true; }
    public boolean postImpact() { return state == POST; }
    public long lastActive() { return lastActive; }

    public int onAccel(long t, double mag) {
        if (!started) reset(t);
        // activity window
        if (t - winStart >= 2000) {
            if (wN >= 10) {
                double m = wSum / wN, sd = Math.sqrt(Math.max(0, wSq / wN - m * m));
                if (sd > activeStd) lastActive = t;
            }
            winStart = t; wN = wSum = wSq = 0;
        }
        wN++; wSum += mag; wSq += mag * mag;
        if (!impactOn) { state = IDLE; return NONE; }
        if (mag > impactG * G) {
            if (t < vehicleUntil) return NONE;
            state = POST; impactT = t; sN = sSum = sSq = 0;
            return NONE;
        }
        if (state == POST) {
            long dt = t - impactT;
            if (dt < settleMs) return NONE;
            sN++; sSum += mag; sSq += mag * mag;
            if (dt >= settleMs + stillMs) {
                state = IDLE;
                double m = sSum / Math.max(1, sN), sd = Math.sqrt(Math.max(0, sSq / Math.max(1, sN) - m * m));
                if (sN >= 5 && sd < stillStd) { lastActive = t; return IMPACT; }
            }
        }
        return NONE;
    }
    /** GPS fix: movement beyond the anchor radius counts as activity; high speed arms the vehicle guard. */
    public void onFix(long t, double lat, double lon, double acc, double speed) {
        if (!started) reset(t);
        if (!Double.isNaN(speed) && speed > vehicleSpeed) { vehicleUntil = t + 60000; lastActive = t; }
        if (Double.isNaN(aLat)) { aLat = lat; aLon = lon; return; }
        double r = Math.max(moveRadius, Double.isNaN(acc) ? moveRadius : acc * 1.5);
        if (Geo.dist(aLat, aLon, lat, lon) > r) { aLat = lat; aLon = lon; lastActive = t; }
    }
    /** Call periodically (e.g. every 5 s). */
    public int tick(long t) {
        if (!started) { reset(t); return NONE; }
        if (inactivityOn && t - lastActive >= inactivityMs) { lastActive = t; return INACTIVITY; }
        return NONE;
    }
}

package com.sivr.radpa.core;

/**
 * Live track statistics with GPS noise handling.
 * - fixes with horizontal accuracy worse than maxAcc are rejected
 * - distance is accumulated only once displacement exceeds an accuracy-dependent jitter radius
 * - altitude is smoothed with a time-constant EMA, then ascent/descent are counted with a hysteresis threshold
 * Deterministic: replaying the same fixes rebuilds the same state (used for crash recovery).
 */
public class TrackStats {
    public double maxAcc = 30;        // m
    public double maxVAcc = 30;       // m (vertical accuracy, if known)
    public double gainThreshold = 5;  // m hysteresis
    public double tau = 12;           // s EMA time constant for altitude
    public double posTau = 4;         // s EMA time constant for position
    public double maxSpeed = 60;      // m/s: anything faster is a bad fix

    public double distance, ascent, descent;
    public long movingMs;
    public double maxEle = Double.NaN, minEle = Double.NaN;
    public double ele = Double.NaN;   // smoothed current altitude
    public int accepted, rejected;

    private boolean has, hasEle;
    private double aLat, aLon; private long aT; // last accepted point
    private long lastEleT;
    private double ref;
    private boolean hasPos; private double sLat, sLon; private long sT; // smoothed position

    /** Called when a new segment starts (after pause): no distance/time is bridged across the gap. */
    public void newSegment() { has = false; hasPos = false; lastEleT = 0; }

    /**
     * @param ele altitude in m or NaN
     * @param vacc vertical accuracy or NaN
     * @return true if the fix moved the accepted position (distance grew)
     */
    public boolean add(double lat, double lon, double ele, double acc, double vacc, long t) {
        if (acc > maxAcc || Double.isNaN(lat)) { rejected++; return false; }
        // altitude (independent of horizontal jitter)
        if (!Double.isNaN(ele) && (Double.isNaN(vacc) || vacc <= maxVAcc)) addEle(ele, t);
        // position smoothing (reduces white GPS jitter before the distance threshold)
        if (!hasPos || t - sT > 30000) { hasPos = true; sLat = lat; sLon = lon; }
        else {
            double rawJump = Geo.dist(sLat, sLon, lat, lon);
            if (rawJump / Math.max(0.2, (t - sT) / 1000.0) > maxSpeed) { rejected++; return false; }
            double al = 1 - Math.exp(-Math.max(0.2, (t - sT) / 1000.0) / posTau);
            sLat += al * (lat - sLat); sLon += al * (lon - sLon);
        }
        sT = t;
        lat = sLat; lon = sLon;
        if (!has) { has = true; aLat = lat; aLon = lon; aT = t; accepted++; return false; }
        double d = Geo.dist(aLat, aLon, lat, lon);
        double jitter = Math.max(2.5, Math.min(acc, 20) * 0.5);
        if (d < jitter) return false;
        long dt = t - aT;
        if (dt <= 0) return false;
        double v = d / (dt / 1000.0);
        if (v > maxSpeed) { rejected++; return false; }
        distance += d;
        if (v >= 0.2 && dt <= 120000) movingMs += dt;
        else if (dt > 120000) movingMs += (long) (d / 1.0 * 1000); // long gap: assume walking pace for the bridged part
        aLat = lat; aLon = lon; aT = t; accepted++;
        return true;
    }

    private void addEle(double e, long t) {
        if (!hasEle) { hasEle = true; this.ele = e; ref = e; lastEleT = t; upd(); return; }
        double dt = lastEleT == 0 ? 1 : Math.max(0.0, (t - lastEleT) / 1000.0);
        lastEleT = t;
        if (dt > 300) { this.ele = e; ref = e; upd(); return; } // big gap: re-anchor, do not count the jump
        double alpha = 1 - Math.exp(-Math.max(dt, 0.2) / tau);
        this.ele += alpha * (e - this.ele);
        double diff = this.ele - ref;
        if (diff >= gainThreshold) { ascent += diff; ref = this.ele; }
        else if (diff <= -gainThreshold) { descent += -diff; ref = this.ele; }
        upd();
    }
    private void upd() {
        if (Double.isNaN(maxEle) || ele > maxEle) maxEle = ele;
        if (Double.isNaN(minEle) || ele < minEle) minEle = ele;
    }
    public double avgSpeed() { return movingMs > 0 ? distance / (movingMs / 1000.0) : 0; }
}

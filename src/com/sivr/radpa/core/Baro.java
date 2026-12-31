package com.sivr.radpa.core;

/** Barometric altitude (international standard atmosphere) and angle helpers. */
public final class Baro {
    private Baro() {}
    public static final double STD_P0 = 1013.25;
    /** altitude (m) from pressure p and sea-level reference p0 (hPa) */
    public static double altitude(double p, double p0) { return 44330.0 * (1.0 - Math.pow(p / p0, 1.0 / 5.255)); }
    /** sea-level reference p0 that makes pressure p read as altitude h — used to calibrate the barometer from GPS or a known height */
    public static double seaLevel(double p, double h) { return p / Math.pow(1.0 - h / 44330.0, 5.255); }
    /** shortest signed difference b − a in degrees, in (−180, 180] */
    public static double angDiff(double a, double b) { double d = ((b - a) % 360 + 540) % 360 - 180; return d == -180 ? 180 : d; }
    /** exponential smoothing on the circle */
    public static double angLowPass(double prev, double next, double k) {
        if (Double.isNaN(prev)) return ((next % 360) + 360) % 360;
        return ((prev + angDiff(prev, next) * k) % 360 + 360) % 360;
    }
}

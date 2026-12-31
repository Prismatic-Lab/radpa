package com.sivr.radpa.core;

/** Web-Mercator slippy tile math. */
public final class TileMath {
    private TileMath() {}
    public static final double MAX_LAT = 85.05112878;
    /** world x in [0,1) */
    public static double x(double lon) { return (lon + 180.0) / 360.0; }
    public static double y(double lat) {
        lat = Math.max(-MAX_LAT, Math.min(MAX_LAT, lat));
        double s = Math.sin(Math.toRadians(lat));
        return 0.5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI);
    }
    public static double lon(double x) { return x * 360.0 - 180.0; }
    public static double lat(double y) { double n = Math.PI - 2 * Math.PI * y; return Math.toDegrees(Math.atan(Math.sinh(n))); }
    public static int tx(double lon, int z) { return clamp((int) Math.floor(x(lon) * (1 << z)), z); }
    public static int ty(double lat, int z) { return clamp((int) Math.floor(y(lat) * (1 << z)), z); }
    private static int clamp(int v, int z) { return Math.max(0, Math.min((1 << z) - 1, v)); }
    public static long count(double n, double s, double e, double w, int zmin, int zmax) {
        long c = 0;
        for (int z = zmin; z <= zmax; z++) {
            long nx = tx(e, z) - tx(w, z) + 1, ny = ty(s, z) - ty(n, z) + 1;
            c += nx * ny;
        }
        return c;
    }
    /** meters per pixel at a given latitude and (fractional) zoom with 256 px tiles */
    public static double mpp(double lat, double zoom) {
        return Math.cos(Math.toRadians(lat)) * 2 * Math.PI * 6378137.0 / (256.0 * Math.pow(2, zoom));
    }
    public static long key(int z, int x, int y) { return ((long) z << 58) | ((long) x << 29) | y; }
}

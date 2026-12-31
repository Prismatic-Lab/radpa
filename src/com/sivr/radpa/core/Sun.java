package com.sivr.radpa.core;

/** Sunrise/sunset (NOAA simplified algorithm, zenith 90.833°). */
public final class Sun {
    private Sun() {}
    /**
     * @return {sunriseUtcMinutes, sunsetUtcMinutes} from 00:00 UTC of the given date; NaN when polar day/night.
     */
    public static final double OFFICIAL = 90.833, CIVIL = 96.0;
    public static double[] riseSet(int y, int m, int d, double lat, double lon) { return riseSet(y, m, d, lat, lon, OFFICIAL); }
    /** Same with a custom zenith (CIVIL for civil dawn/dusk; OFFICIAL + dip(h) for an observer on a peak). */
    public static double[] riseSet(int y, int m, int d, double lat, double lon, double zenith) {
        int N1 = 275 * m / 9, N2 = (m + 9) / 12, N3 = 1 + (y - 4 * (y / 4) + 2) / 3;
        int N = N1 - N2 * N3 + d - 30;
        return new double[]{calc(N, lat, lon, true, zenith), calc(N, lat, lon, false, zenith)};
    }
    /** Horizon dip in degrees for an observer h metres above the surrounding terrain (≈1.76′·√h). */
    public static double dip(double h) { return h <= 0 || Double.isNaN(h) ? 0 : 0.0293 * Math.sqrt(h); }
    private static double calc(int N, double lat, double lon, boolean rise, double zenith) {
        double lngHour = lon / 15.0;
        double t = N + ((rise ? 6 : 18) - lngHour) / 24.0;
        double M = 0.9856 * t - 3.289;
        double L = M + 1.916 * Math.sin(Math.toRadians(M)) + 0.020 * Math.sin(Math.toRadians(2 * M)) + 282.634;
        L = norm(L, 360);
        double RA = Math.toDegrees(Math.atan(0.91764 * Math.tan(Math.toRadians(L))));
        RA = norm(RA, 360);
        double Lq = Math.floor(L / 90) * 90, RAq = Math.floor(RA / 90) * 90;
        RA = (RA + (Lq - RAq)) / 15.0;
        double sinDec = 0.39782 * Math.sin(Math.toRadians(L));
        double cosDec = Math.cos(Math.asin(sinDec));
        double cosH = (Math.cos(Math.toRadians(zenith)) - sinDec * Math.sin(Math.toRadians(lat))) / (cosDec * Math.cos(Math.toRadians(lat)));
        if (cosH > 1 || cosH < -1) return Double.NaN;
        double H = rise ? 360 - Math.toDegrees(Math.acos(cosH)) : Math.toDegrees(Math.acos(cosH));
        H /= 15.0;
        double T = H + RA - 0.06571 * t - 6.622;
        double UT = norm(T - lngHour, 24);
        return UT * 60.0;
    }
    private static double norm(double v, double r) { v %= r; if (v < 0) v += r; return v; }
}

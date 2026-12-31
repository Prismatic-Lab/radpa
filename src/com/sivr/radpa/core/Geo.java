package com.sivr.radpa.core;

import java.util.Locale;

/** Geodesy helpers: distances, DMS, UTM, distance to polyline. */
public final class Geo {
    private Geo() {}
    public static final double R = 6371008.8;

    public static double dist(double lat1, double lon1, double lat2, double lon2) {
        double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2);
        double dp = p2 - p1, dl = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
    public static double bearing(double lat1, double lon1, double lat2, double lon2) {
        double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2), dl = Math.toRadians(lon2 - lon1);
        double y = Math.sin(dl) * Math.cos(p2);
        double x = Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(dl);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }
    /** 35°57'19.1"N (ASCII digits, for SMS / copy). */
    public static String dms(double v, boolean isLat) {
        char h = isLat ? (v >= 0 ? 'N' : 'S') : (v >= 0 ? 'E' : 'W');
        v = Math.abs(v);
        int deg = (int) v;
        double mf = (v - deg) * 60;
        int min = (int) mf;
        double sec = (mf - min) * 60;
        if (sec >= 59.95) { sec = 0; min++; }
        if (min >= 60) { min = 0; deg++; }
        return String.format(Locale.US, "%d°%02d'%04.1f\"%c", deg, min, sec, h);
    }
    public static final class Utm {
        public int zone; public char band; public double easting, northing;
        @Override public String toString() {
            return String.format(Locale.US, "%d%c %.0f %.0f", zone, band, easting, northing);
        }
    }
    /** WGS84 lat/lon -> UTM (Krüger series, standard USGS formulas). */
    public static Utm utm(double lat, double lon) {
        Utm u = new Utm();
        int zone = (int) Math.floor((lon + 180) / 6) + 1;
        if (lat >= 56 && lat < 64 && lon >= 3 && lon < 12) zone = 32;
        if (lat >= 72 && lat < 84) {
            if (lon >= 0 && lon < 9) zone = 31; else if (lon >= 9 && lon < 21) zone = 33;
            else if (lon >= 21 && lon < 33) zone = 35; else if (lon >= 33 && lon < 42) zone = 37;
        }
        double a = 6378137.0, f = 1 / 298.257223563, k0 = 0.9996;
        double e2 = f * (2 - f), ep2 = e2 / (1 - e2);
        double phi = Math.toRadians(lat), lam = Math.toRadians(lon);
        double lam0 = Math.toRadians((zone - 1) * 6 - 180 + 3);
        double N = a / Math.sqrt(1 - e2 * Math.sin(phi) * Math.sin(phi));
        double T = Math.tan(phi) * Math.tan(phi);
        double C = ep2 * Math.cos(phi) * Math.cos(phi);
        double A = Math.cos(phi) * (lam - lam0);
        double M = a * ((1 - e2 / 4 - 3 * e2 * e2 / 64 - 5 * e2 * e2 * e2 / 256) * phi
                - (3 * e2 / 8 + 3 * e2 * e2 / 32 + 45 * e2 * e2 * e2 / 1024) * Math.sin(2 * phi)
                + (15 * e2 * e2 / 256 + 45 * e2 * e2 * e2 / 1024) * Math.sin(4 * phi)
                - (35 * e2 * e2 * e2 / 3072) * Math.sin(6 * phi));
        double x = k0 * N * (A + (1 - T + C) * A * A * A / 6 + (5 - 18 * T + T * T + 72 * C - 58 * ep2) * Math.pow(A, 5) / 120) + 500000.0;
        double y = k0 * (M + N * Math.tan(phi) * (A * A / 2 + (5 - T + 9 * C + 4 * C * C) * Math.pow(A, 4) / 24
                + (61 - 58 * T + T * T + 600 * C - 330 * ep2) * Math.pow(A, 6) / 720));
        if (lat < 0) y += 10000000.0;
        u.zone = zone; u.easting = x; u.northing = y;
        String bands = "CDEFGHJKLMNPQRSTUVWX";
        int bi = (int) Math.floor((lat + 80) / 8);
        u.band = (lat > 84 || lat < -80) ? 'Z' : bands.charAt(Math.max(0, Math.min(19, bi)));
        return u;
    }

    /** Result of projecting a point onto a polyline. */
    public static final class Proj {
        public double dist;    // meters from polyline
        public double along;   // meters along polyline to the projected point
        public int seg;        // segment index
    }
    /** cumulative distances for a polyline */
    public static double[] cumulative(double[] lat, double[] lon) {
        double[] c = new double[lat.length];
        for (int i = 1; i < lat.length; i++) c[i] = c[i - 1] + dist(lat[i - 1], lon[i - 1], lat[i], lon[i]);
        return c;
    }
    /** Distance from point to polyline using a local equirectangular projection around the point. */
    public static Proj toPolyline(double plat, double plon, double[] lat, double[] lon, double[] cum) {
        Proj best = new Proj();
        best.dist = Double.MAX_VALUE;
        if (lat.length == 0) return best;
        double kx = Math.cos(Math.toRadians(plat)) * Math.PI / 180 * R, ky = Math.PI / 180 * R;
        if (lat.length == 1) { best.dist = dist(plat, plon, lat[0], lon[0]); best.along = 0; return best; }
        for (int i = 0; i < lat.length - 1; i++) {
            double ax = (lon[i] - plon) * kx, ay = (lat[i] - plat) * ky;
            double bx = (lon[i + 1] - plon) * kx, by = (lat[i + 1] - plat) * ky;
            double dx = bx - ax, dy = by - ay;
            double L2 = dx * dx + dy * dy;
            double t = L2 > 0 ? -(ax * dx + ay * dy) / L2 : 0;
            if (t < 0) t = 0; else if (t > 1) t = 1;
            double qx = ax + t * dx, qy = ay + t * dy;
            double d = Math.sqrt(qx * qx + qy * qy);
            if (d < best.dist) {
                best.dist = d; best.seg = i;
                best.along = cum[i] + t * (cum[i + 1] - cum[i]);
            }
        }
        return best;
    }
}

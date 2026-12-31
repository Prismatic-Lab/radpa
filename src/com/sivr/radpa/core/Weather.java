package com.sivr.radpa.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Mountain forecast from Open-Meteo (no key). The request passes the peak's elevation (elevation=…) so temperature is
 * statistically downscaled to that height. Times use timeformat=unixtime; days are grouped in the location's own UTC offset.
 */
public final class Weather {
    private Weather() {}
    public static final String HOURLY = "temperature_2m,precipitation,precipitation_probability,snowfall,wind_speed_10m,wind_gusts_10m,wind_direction_10m,freezing_level_height,cloud_cover,weather_code";

    public static String url(double lat, double lon, double ele, int days) {
        StringBuilder b = new StringBuilder("https://api.open-meteo.com/v1/forecast?");
        b.append(String.format(Locale.US, "latitude=%.4f&longitude=%.4f", lat, lon));
        if (!Double.isNaN(ele)) b.append(String.format(Locale.US, "&elevation=%.0f", ele));
        b.append("&hourly=").append(HOURLY);
        b.append("&wind_speed_unit=kmh&timeformat=unixtime&timezone=auto&forecast_days=").append(Math.max(1, Math.min(16, days)));
        return b.toString();
    }
    /** Cache key: location rounded to ~1 km and elevation to 50 m. */
    public static String key(double lat, double lon, double ele) {
        return String.format(Locale.US, "%.2f,%.2f,%d", lat, lon, Double.isNaN(ele) ? -9999 : Math.round(ele / 50.0) * 50);
    }

    public static final class Hour {
        public long t; // epoch ms (start of hour)
        public double temp = Double.NaN, precip = Double.NaN, pop = Double.NaN, snow = Double.NaN, wind = Double.NaN, gust = Double.NaN,
                dir = Double.NaN, freeze = Double.NaN, cloud = Double.NaN, chill = Double.NaN;
        public int code = -1;
    }
    public static final class Day {
        public int y, m, d;      // Gregorian local date
        public long t;           // epoch ms of local midnight
        public double tMin = Double.NaN, tMax = Double.NaN, chillMin = Double.NaN, windMax = Double.NaN, gustMax = Double.NaN,
                precip = 0, snow = 0, popMax = Double.NaN, freezeMin = Double.NaN, freezeMax = Double.NaN, cloudMean = Double.NaN;
        public int code = -1;
        public final List<Hour> hours = new ArrayList<>();
    }
    public static final class Forecast {
        public double lat, lon, gridEle = Double.NaN;
        public int utcOffsetSec;
        public String tz, error;
        public final List<Hour> hours = new ArrayList<>();
        public final List<Day> days = new ArrayList<>();
    }

    public static Forecast parse(String json) {
        Forecast f = new Forecast();
        Object root;
        try { root = Json.parse(json); } catch (Exception e) { f.error = "پاسخ نامعتبر"; return f; }
        if (Boolean.TRUE.equals(root instanceof Map ? ((Map<?, ?>) root).get("error") : null)) { f.error = Json.str(root, "reason"); if (f.error == null) f.error = "خطای سرویس"; return f; }
        f.lat = Json.num(root, "latitude", Double.NaN); f.lon = Json.num(root, "longitude", Double.NaN);
        f.gridEle = Json.num(root, "elevation", Double.NaN);
        f.utcOffsetSec = (int) Json.num(root, "utc_offset_seconds", 0);
        f.tz = Json.str(root, "timezone");
        Map<String, Object> h = Json.obj(root, "hourly");
        if (h == null) { f.error = "دادهٔ ساعتی نیست"; return f; }
        double[] time = Json.nums(Json.arr(h, "time"));
        if (time == null || time.length == 0) { f.error = "دادهٔ ساعتی نیست"; return f; }
        double[] temp = Json.nums(Json.arr(h, "temperature_2m")), pr = Json.nums(Json.arr(h, "precipitation")), pop = Json.nums(Json.arr(h, "precipitation_probability")),
                sn = Json.nums(Json.arr(h, "snowfall")), ws = Json.nums(Json.arr(h, "wind_speed_10m")), wg = Json.nums(Json.arr(h, "wind_gusts_10m")),
                wd = Json.nums(Json.arr(h, "wind_direction_10m")), fl = Json.nums(Json.arr(h, "freezing_level_height")), cc = Json.nums(Json.arr(h, "cloud_cover")),
                wc = Json.nums(Json.arr(h, "weather_code"));
        boolean secs = time[0] < 1e11; // unixtime seconds vs ms
        Day cur = null; long curKey = Long.MIN_VALUE; double cloudSum = 0; int cloudN = 0;
        for (int k = 0; k < time.length; k++) {
            if (Double.isNaN(time[k])) continue;
            Hour x = new Hour();
            x.t = secs ? (long) time[k] * 1000L : (long) time[k];
            x.temp = at(temp, k); x.precip = at(pr, k); x.pop = at(pop, k); x.snow = at(sn, k); x.wind = at(ws, k); x.gust = at(wg, k);
            x.dir = at(wd, k); x.freeze = at(fl, k); x.cloud = at(cc, k);
            double c = at(wc, k); x.code = Double.isNaN(c) ? -1 : (int) c;
            x.chill = windChill(x.temp, x.wind);
            f.hours.add(x);
            long local = x.t + f.utcOffsetSec * 1000L;
            long dk = Math.floorDiv(local, 86400000L);
            if (dk != curKey) {
                if (cur != null) cur.cloudMean = cloudN == 0 ? Double.NaN : cloudSum / cloudN;
                cur = new Day(); curKey = dk; cloudSum = 0; cloudN = 0;
                cur.t = dk * 86400000L - f.utcOffsetSec * 1000L;
                int[] g = Jalali.d2g((int) (dk + 2440588L));
                cur.y = g[0]; cur.m = g[1]; cur.d = g[2];
                f.days.add(cur);
            }
            cur.hours.add(x);
            cur.tMin = min(cur.tMin, x.temp); cur.tMax = max(cur.tMax, x.temp); cur.chillMin = min(cur.chillMin, x.chill);
            cur.windMax = max(cur.windMax, x.wind); cur.gustMax = max(cur.gustMax, x.gust); cur.popMax = max(cur.popMax, x.pop);
            cur.freezeMin = min(cur.freezeMin, x.freeze); cur.freezeMax = max(cur.freezeMax, x.freeze);
            if (!Double.isNaN(x.precip)) cur.precip += x.precip;
            if (!Double.isNaN(x.snow)) cur.snow += x.snow;
            if (!Double.isNaN(x.cloud)) { cloudSum += x.cloud; cloudN++; }
            if (severity(x.code) > severity(cur.code)) cur.code = x.code;
        }
        if (cur != null) cur.cloudMean = cloudN == 0 ? Double.NaN : cloudSum / cloudN;
        return f;
    }
    private static double at(double[] a, int k) { return a == null || k >= a.length ? Double.NaN : a[k]; }
    private static double min(double a, double b) { return Double.isNaN(a) ? b : Double.isNaN(b) ? a : Math.min(a, b); }
    private static double max(double a, double b) { return Double.isNaN(a) ? b : Double.isNaN(b) ? a : Math.max(a, b); }

    /**
     * Wind chill (Environment Canada / NWS 2001 formula), °C. Defined for T ≤ 10 °C and wind ≥ 4.8 km/h (10 m wind);
     * outside that range the air temperature is returned.
     */
    public static double windChill(double tC, double vKmh) {
        if (Double.isNaN(tC)) return Double.NaN;
        if (Double.isNaN(vKmh) || tC > 10 || vKmh < 4.8) return tC;
        double v = Math.pow(vKmh, 0.16);
        return 13.12 + 0.6215 * tC - 11.37 * v + 0.3965 * tC * v;
    }
    /** Ranking of WMO weather codes for picking a day's most significant condition. */
    public static int severity(int code) {
        if (code < 0) return -1;
        if (code >= 95) return 100 + code;
        if (code >= 71 && code <= 86) return 60 + code / 2;  // snow
        if (code >= 51) return 30 + code / 3;                // drizzle / rain
        if (code >= 45) return 20;                           // fog
        return code;                                         // 0..3
    }
    public static String codeFa(int c) {
        switch (c) {
            case 0: return "صاف";
            case 1: return "عمدتاً صاف";
            case 2: return "نیمه‌ابری";
            case 3: return "ابری";
            case 45: return "مه";
            case 48: return "مه یخ‌زده";
            case 51: case 53: case 55: return "نم‌نم باران";
            case 56: case 57: return "نم‌نم یخ‌زده";
            case 61: return "باران سبک";
            case 63: return "باران";
            case 65: return "باران شدید";
            case 66: case 67: return "باران یخ‌زده";
            case 71: return "برف سبک";
            case 73: return "برف";
            case 75: return "برف سنگین";
            case 77: return "دانه‌های برف";
            case 80: return "رگبار سبک";
            case 81: return "رگبار";
            case 82: return "رگبار شدید";
            case 85: return "رگبار برف";
            case 86: return "رگبار برف سنگین";
            case 95: return "رعد و برق";
            case 96: case 99: return "رعد و برق با تگرگ";
            case 97: return "رعد و برق شدید";
            default: return "–";
        }
    }
    /** Short Persian compass point for a wind direction (direction the wind comes FROM). */
    public static String dirFa(double deg) {
        if (Double.isNaN(deg)) return "";
        String[] n = {"شمال", "شمال‌شرق", "شرق", "جنوب‌شرق", "جنوب", "جنوب‌غرب", "غرب", "شمال‌غرب"};
        return n[(int) Math.floor(((deg % 360) + 360 + 22.5) % 360 / 45)];
    }
    /** Simple mountain-hazard verdict for a day: 0 ok, 1 caution, 2 serious. */
    public static int hazard(Day d) {
        int h = 0;
        if (d.gustMax >= 50 || d.chillMin <= -15 || d.precip >= 5 || d.snow >= 5) h = 1;
        if (d.gustMax >= 75 || d.chillMin <= -25 || d.code >= 95 || d.snow >= 20) h = 2;
        return h;
    }
}

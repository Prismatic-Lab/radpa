package com.sivr.radpa;

import android.content.Context;
import android.content.SharedPreferences;

/** Settings and small runtime state. */
public final class Prefs {
    private Prefs() {}
    private static SharedPreferences sp;
    public static void init(Context c) { sp = c.getApplicationContext().getSharedPreferences("radpa", Context.MODE_PRIVATE); }
    public static SharedPreferences sp() { return sp; }
    public static String s(String k, String d) { return sp.getString(k, d); }
    public static int i(String k, int d) { return sp.getInt(k, d); }
    public static long l(String k, long d) { return sp.getLong(k, d); }
    public static boolean b(String k, boolean d) { return sp.getBoolean(k, d); }
    public static double dbl(String k, double d) { return sp.contains(k) ? Double.longBitsToDouble(sp.getLong(k, 0)) : d; }
    public static void put(String k, Object v) {
        SharedPreferences.Editor e = sp.edit();
        if (v instanceof String) e.putString(k, (String) v);
        else if (v instanceof Integer) e.putInt(k, (Integer) v);
        else if (v instanceof Long) e.putLong(k, (Long) v);
        else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
        else if (v instanceof Double) e.putLong(k, Double.doubleToRawLongBits((Double) v));
        else if (v == null) e.remove(k);
        e.apply();
    }
    // keys
    public static final String MAP_SRC = "map_src", CUSTOM_URL = "custom_url", OFFLINE_ONLY = "offline_only",
            OFF_M = "off_route_m", OFF_S = "off_route_s", GRACE_MIN = "grace_min", DIRECT_CALL = "direct_call",
            CRUMB_ON = "crumb_on", CRUMB_MIN = "crumb_min", CRUMB_CONTACT = "crumb_contact",
            ROUTE = "active_route", RETURN_MS = "return_ms", RETURN_ACK = "return_ack", RETURN_GRACE_AT = "return_grace_at",
            MAP_LAT = "map_lat", MAP_LON = "map_lon", MAP_Z = "map_z", ONBOARDED = "onboarded", MAP_HEADING_UP = "heading_up";
    /** last known fix, persisted for SOS/overdue messages when no live fix exists */
    public static void saveFix(double lat, double lon, double alt, double acc, long t) {
        sp.edit().putLong("fx_lat", Double.doubleToRawLongBits(lat)).putLong("fx_lon", Double.doubleToRawLongBits(lon))
                .putLong("fx_alt", Double.doubleToRawLongBits(alt)).putLong("fx_acc", Double.doubleToRawLongBits(acc)).putLong("fx_t", t).apply();
    }
    /** {lat, lon, alt, acc, t} or null */
    public static double[] lastFix() {
        if (!sp.contains("fx_t")) return null;
        return new double[]{dbl("fx_lat", Double.NaN), dbl("fx_lon", Double.NaN), dbl("fx_alt", Double.NaN), dbl("fx_acc", Double.NaN), sp.getLong("fx_t", 0)};
    }
}

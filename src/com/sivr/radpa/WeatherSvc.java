package com.sivr.radpa;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;

import com.sivr.radpa.core.Weather;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Open-Meteo fetch with an offline cache (weather_cache table: last JSON per rounded location + elevation). */
public final class WeatherSvc {
    private WeatherSvc() {}
    public static final class Result { public Weather.Forecast f; public long fetchedMs; public boolean fromCache; public String netError; public String name; }

    public static boolean online(Context c) {
        try {
            ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
            NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) { return false; }
    }
    /** Blocking: call off the main thread. Tries the network, falls back to the cache. */
    public static Result get(Context c, String name, double lat, double lon, double ele) {
        String key = Weather.key(lat, lon, ele);
        Result r = new Result(); r.name = name;
        if (online(c)) {
            try {
                String json = http(Weather.url(lat, lon, ele, 7));
                Weather.Forecast f = Weather.parse(json);
                if (f.error == null && !f.hours.isEmpty()) {
                    ContentValues v = new ContentValues();
                    v.put("k", key); v.put("name", name); v.put("lat", lat); v.put("lon", lon); if (!Double.isNaN(ele)) v.put("ele", ele);
                    v.put("t", System.currentTimeMillis()); v.put("json", json);
                    Db.get(c).insertWithOnConflict("weather_cache", null, v, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE);
                    r.f = f; r.fetchedMs = System.currentTimeMillis();
                    return r;
                }
                r.netError = f.error;
            } catch (Exception e) { r.netError = "اتصال به سرویس هواشناسی ممکن نشد"; }
        } else r.netError = "اینترنت در دسترس نیست";
        Result cached = cached(c, key);
        if (cached != null) { cached.netError = r.netError; return cached; }
        return r;
    }
    public static Result cached(Context c, String key) {
        try (Cursor cu = Db.get(c).rawQuery("SELECT json,t,name FROM weather_cache WHERE k=?", new String[]{key})) {
            if (cu.moveToFirst()) {
                Result r = new Result();
                r.f = Weather.parse(cu.getString(0)); r.fetchedMs = cu.getLong(1); r.name = cu.getString(2); r.fromCache = true;
                return r.f.error == null ? r : null;
            }
        }
        return null;
    }
    private static String http(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "Radpa/0.2 (Android)");
        c.setRequestProperty("Accept", "application/json");
        try {
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in == null) throw new Exception("http " + code);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) { bo.write(buf, 0, n); if (bo.size() > 4 * 1024 * 1024) throw new Exception("too big"); }
            in.close();
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        } finally { c.disconnect(); }
    }
}

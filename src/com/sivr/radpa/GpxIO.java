package com.sivr.radpa;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.provider.OpenableColumns;

import com.sivr.radpa.core.Geo;
import com.sivr.radpa.core.Gpx;
import com.sivr.radpa.core.Pt;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** GPX import (SAF / VIEW intent) into routes, and trip export. */
public final class GpxIO {
    private GpxIO() {}
    public static final class ImportResult { public long routeId; public String name; public int points, waypoints; public String error; }

    public static ImportResult importUri(Context c, Uri u) {
        ImportResult r = new ImportResult();
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
            if (in == null) { r.error = "فایل باز نشد"; return r; }
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[65536]; int n; long total = 0;
            while ((n = in.read(buf)) > 0) { bo.write(buf, 0, n); total += n; if (total > 60L * 1024 * 1024) { r.error = "فایل بیش از حد بزرگ است"; return r; } }
            String xml = new String(bo.toByteArray(), StandardCharsets.UTF_8);
            Gpx.Data d = Gpx.parse(xml);
            List<Pt> pts = d.allPoints();
            if (pts.size() < 2 && d.waypoints.isEmpty()) { r.error = "مسیر یا نقطه‌ای در فایل پیدا نشد"; return r; }
            String name = d.bestName();
            if (name == null) name = displayName(c, u);
            if (name == null) name = "مسیر وارداتی";
            name = name.replaceAll("(?i)\\.gpx$", "");
            File dir = new File(c.getFilesDir(), "gpx"); dir.mkdirs();
            File f = new File(dir, System.currentTimeMillis() + ".gpx");
            try (OutputStream o = new FileOutputStream(f)) { o.write(bo.toByteArray()); }
            SQLiteDatabase db = Db.get(c);
            db.beginTransaction();
            try {
                double len = 0, asc = 0;
                for (int i = 1; i < pts.size(); i++) {
                    len += Geo.dist(pts.get(i - 1).lat, pts.get(i - 1).lon, pts.get(i).lat, pts.get(i).lon);
                    double de = pts.get(i).ele - pts.get(i - 1).ele; if (de > 0) asc += de;
                }
                ContentValues v = new ContentValues();
                v.put("name", name); v.put("file", f.getAbsolutePath()); v.put("imported_ms", System.currentTimeMillis());
                v.put("length_m", len); v.put("ascent_m", asc); v.put("n_points", pts.size()); v.put("source", "gpx");
                r.routeId = db.insert("routes", null, v);
                android.database.sqlite.SQLiteStatement st = db.compileStatement("INSERT INTO route_points(route_id,seq,lat,lon,ele) VALUES(?,?,?,?,?)");
                for (int i = 0; i < pts.size(); i++) {
                    Pt p = pts.get(i);
                    st.clearBindings();
                    st.bindLong(1, r.routeId); st.bindLong(2, i); st.bindDouble(3, p.lat); st.bindDouble(4, p.lon);
                    if (Double.isNaN(p.ele)) st.bindNull(5); else st.bindDouble(5, p.ele);
                    st.executeInsert();
                }
                for (Pt w : d.waypoints) {
                    ContentValues wv = new ContentValues();
                    wv.put("route_id", r.routeId); wv.put("name", w.name); wv.put("lat", w.lat); wv.put("lon", w.lon);
                    wv.put("kind", w.kind); if (w.desc != null) wv.put("note", w.desc); if (w.t > 0) wv.put("t", w.t);
                    if (!Double.isNaN(w.ele)) wv.put("ele", w.ele);
                    db.insert("waypoints", null, wv);
                }
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            r.name = name; r.points = pts.size(); r.waypoints = d.waypoints.size();
        } catch (Exception e) { r.error = "خطا در خواندن فایل GPX"; }
        return r;
    }
    private static String displayName(Context c, Uri u) {
        try (Cursor cu = c.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cu != null && cu.moveToFirst()) return cu.getString(0);
        } catch (Exception ignored) {}
        return null;
    }
    public static String tripGpx(Context c, long tripId) {
        SQLiteDatabase db = Db.get(c);
        Db.Trip t = Db.trip(db, tripId);
        List<List<Pt>> segs = Db.segments(db, tripId, 30);
        List<Pt> w = Db.waypoints(db, "trip_id=?", new String[]{"" + tripId});
        String desc = t == null ? null : t.notes;
        return Gpx.write(t == null ? "Radpa" : t.displayTitle(), desc, segs, w);
    }
    public static String fileName(Context c, long tripId) {
        Db.Trip t = Db.trip(Db.get(c), tripId);
        String base = t == null ? "radpa" : t.displayTitle();
        base = base.replaceAll("[\\\\/:*?\"<>|]", "_");
        String date = t == null ? "" : com.sivr.radpa.core.Fa.ascii(com.sivr.radpa.core.Jalali.formatNumeric(t.startMs, java.util.TimeZone.getDefault().getOffset(t.startMs) / 60000)).replace('/', '-');
        return base + "_" + date + ".gpx";
    }
    public static boolean writeTo(Context c, long tripId, Uri dest) {
        try (OutputStream o = c.getContentResolver().openOutputStream(dest, "wt")) {
            o.write(tripGpx(c, tripId).getBytes(StandardCharsets.UTF_8)); return true;
        } catch (Exception e) { return false; }
    }
    public static File shareFile(Context c, long tripId) throws Exception {
        File dir = new File(c.getFilesDir(), "share"); dir.mkdirs();
        File f = new File(dir, fileName(c, tripId));
        try (OutputStream o = new FileOutputStream(f)) { o.write(tripGpx(c, tripId).getBytes(StandardCharsets.UTF_8)); }
        return f;
    }
}

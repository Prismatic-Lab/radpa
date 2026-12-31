package com.sivr.radpa;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.sivr.radpa.core.Peaks;
import com.sivr.radpa.core.Stats;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Loads the bundled peaks library once (assets/peaks/iran_peaks.json) and links it to the logbook (trips.peak_id, peak_log). */
public final class PeakLib {
    private PeakLib() {}
    private static Peaks.Library lib;
    public static synchronized Peaks.Library get(Context c) {
        if (lib != null) return lib;
        try (InputStream in = c.getAssets().open("peaks/iran_peaks.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[16384]; int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            lib = Peaks.parse(new String(bo.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            lib = new Peaks.Library(); lib.disclaimer = "اطلاعات راهنماست؛ قبل از برنامه از منابع محلی و هلال احمر بپرسید";
        }
        return lib;
    }
    /** Latest logbook trip for this peak: by trips.peak_id, else by normalised title (Stats.peakKey). 0 if none. */
    public static long tripFor(Context c, Peaks.Peak p) {
        SQLiteDatabase db = Db.get(c);
        try (Cursor k = db.rawQuery("SELECT id FROM trips WHERE status='done' AND peak_id=? ORDER BY COALESCE(date_ms,start_ms) DESC LIMIT 1", new String[]{"" + p.id})) {
            if (k.moveToFirst()) return k.getLong(0);
        }
        String key = Stats.peakKey(p.fa), key2 = Stats.peakKey(p.fa.replaceAll("\\s*\\(.*\\)", ""));
        for (Db.Trip t : Db.trips(db)) {
            if (t.title == null) continue;
            String tk = Stats.peakKey(t.title);
            if (!tk.isEmpty() && (tk.equals(key) || tk.equals(key2))) return t.id;
        }
        return 0;
    }
    public static boolean conquered(Context c, int peakId) { return Db.peakLog(Db.get(c)).containsKey(peakId); }
    public static void setConquered(Context c, Peaks.Peak p, boolean on) {
        SQLiteDatabase db = Db.get(c);
        if (!on) { db.delete("peak_log", "peak_id=?", new String[]{"" + p.id}); return; }
        long trip = tripFor(c, p), when = System.currentTimeMillis();
        if (trip > 0) { Db.Trip t = Db.trip(db, trip); if (t != null) when = t.dateMs > 0 ? t.dateMs : t.startMs; }
        ContentValues v = new ContentValues();
        v.put("peak_id", p.id); v.put("done_ms", when); if (trip > 0) v.put("trip_id", trip);
        db.insertWithOnConflict("peak_log", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }
    public static Map<Integer, long[]> log(Context c) { return Db.peakLog(Db.get(c)); }
}

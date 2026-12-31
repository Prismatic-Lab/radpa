package com.sivr.radpa;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.sivr.radpa.core.Pt;

import java.util.ArrayList;
import java.util.List;

/**
 * App database (radpa.db). Schema documented in NOTES-PHASES.md. Map tiles live in a separate tiles.db (map.TileCache).
 * Version 1 = Phase 1. Version 2 = Phase 2 (checklists, weather cache, waypoint photo, trip health columns).
 * Version 3 = Phase 3 (peak_log, training_plan/training_session, expenses).
 * Later phases add tables with ALTER/CREATE in onUpgrade — never drop user data. A fresh install runs the v1 DDL then every upgrade step.
 */
public final class Db extends SQLiteOpenHelper {
    public static final int VERSION = 3;
    private static Db inst;
    private Db(Context c) { super(c.getApplicationContext(), "radpa.db", null, VERSION); setWriteAheadLoggingEnabled(true); }
    public static synchronized SQLiteDatabase get(Context c) { if (inst == null) inst = new Db(c); return inst.getWritableDatabase(); }
    /** Closes the helper (backup restore swaps the file); the next get() reopens and migrates. */
    public static synchronized void closeAll() { if (inst != null) { try { inst.close(); } catch (Exception ignored) {} inst = null; } }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE trips(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, status TEXT NOT NULL DEFAULT 'done'," +
                " start_ms INTEGER, end_ms INTEGER, paused_ms INTEGER DEFAULT 0, pause_start INTEGER DEFAULT 0, segment INTEGER DEFAULT 0," +
                " distance_m REAL DEFAULT 0, moving_ms INTEGER DEFAULT 0, total_ms INTEGER DEFAULT 0, ascent_m REAL DEFAULT 0, descent_m REAL DEFAULT 0," +
                " max_ele REAL, min_ele REAL, date_ms INTEGER, companions TEXT, notes TEXT, difficulty INTEGER DEFAULT 0," +
                " route_id INTEGER, return_ms INTEGER, peak_id INTEGER, created_ms INTEGER, updated_ms INTEGER, extra TEXT)");
        db.execSQL("CREATE TABLE trackpoints(id INTEGER PRIMARY KEY AUTOINCREMENT, trip_id INTEGER NOT NULL, seg INTEGER NOT NULL DEFAULT 0," +
                " t INTEGER NOT NULL, lat REAL NOT NULL, lon REAL NOT NULL, ele REAL, acc REAL, vacc REAL, speed REAL, bearing REAL, src INTEGER DEFAULT 0)");
        db.execSQL("CREATE INDEX tp_trip ON trackpoints(trip_id, id)");
        db.execSQL("CREATE TABLE photos(id INTEGER PRIMARY KEY AUTOINCREMENT, trip_id INTEGER NOT NULL, path TEXT NOT NULL, thumb TEXT, t INTEGER, lat REAL, lon REAL, caption TEXT)");
        db.execSQL("CREATE INDEX ph_trip ON photos(trip_id)");
        db.execSQL("CREATE TABLE routes(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, file TEXT, imported_ms INTEGER, length_m REAL, ascent_m REAL, n_points INTEGER, source TEXT)");
        db.execSQL("CREATE TABLE route_points(route_id INTEGER NOT NULL, seq INTEGER NOT NULL, lat REAL NOT NULL, lon REAL NOT NULL, ele REAL, PRIMARY KEY(route_id, seq))");
        db.execSQL("CREATE TABLE waypoints(id INTEGER PRIMARY KEY AUTOINCREMENT, route_id INTEGER, trip_id INTEGER, name TEXT, kind TEXT DEFAULT 'generic'," +
                " lat REAL NOT NULL, lon REAL NOT NULL, ele REAL, t INTEGER, note TEXT)");
        db.execSQL("CREATE TABLE contacts(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, phone TEXT NOT NULL, sort INTEGER DEFAULT 0, breadcrumb INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE regions(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, src TEXT, url TEXT, north REAL, south REAL, east REAL, west REAL," +
                " zmin INTEGER, zmax INTEGER, total INTEGER, done INTEGER DEFAULT 0, failed INTEGER DEFAULT 0, bytes INTEGER DEFAULT 0, status TEXT DEFAULT 'queued', created_ms INTEGER)");
        db.execSQL("CREATE TABLE events(id INTEGER PRIMARY KEY AUTOINCREMENT, t INTEGER, kind TEXT, trip_id INTEGER, lat REAL, lon REAL, detail TEXT)");
        db.execSQL("CREATE TABLE kv(k TEXT PRIMARY KEY, v TEXT)");
        onUpgrade(db, 1, VERSION);
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        if (oldV < 2) {
            // Phase 2 — additive only
            db.execSQL("CREATE TABLE IF NOT EXISTS checklists(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, template TEXT, trip_id INTEGER, created_ms INTEGER, updated_ms INTEGER)");
            db.execSQL("CREATE TABLE IF NOT EXISTS checklist_items(id INTEGER PRIMARY KEY AUTOINCREMENT, list_id INTEGER NOT NULL, cat TEXT, text TEXT NOT NULL, done INTEGER DEFAULT 0, sort INTEGER DEFAULT 0)");
            db.execSQL("CREATE INDEX IF NOT EXISTS cli_list ON checklist_items(list_id, sort)");
            db.execSQL("CREATE TABLE IF NOT EXISTS weather_cache(k TEXT PRIMARY KEY, name TEXT, lat REAL, lon REAL, ele REAL, t INTEGER, json TEXT)");
            addCol(db, "waypoints", "photo", "TEXT");
            addCol(db, "trips", "steps", "INTEGER");
            addCol(db, "trips", "steps_src", "TEXT");
            addCol(db, "trips", "hr_avg", "REAL");
            addCol(db, "trips", "hr_min", "REAL");
            addCol(db, "trips", "hr_max", "REAL");
            addCol(db, "trips", "hc_written", "INTEGER DEFAULT 0");
            db.execSQL("CREATE INDEX IF NOT EXISTS wp_route ON waypoints(route_id)");
            db.execSQL("CREATE INDEX IF NOT EXISTS wp_trip ON waypoints(trip_id)");
        }
        if (oldV < 3) {
            // Phase 3 — additive only
            db.execSQL("CREATE TABLE IF NOT EXISTS peak_log(peak_id INTEGER PRIMARY KEY, done_ms INTEGER, trip_id INTEGER, note TEXT)");
            db.execSQL("CREATE TABLE IF NOT EXISTS training_plan(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, target_ele REAL, peak_id INTEGER," +
                    " target_ms INTEGER, start_ms INTEGER, level INTEGER, weeks INTEGER, advice TEXT, created_ms INTEGER, active INTEGER DEFAULT 1)");
            db.execSQL("CREATE TABLE IF NOT EXISTS training_session(id INTEGER PRIMARY KEY AUTOINCREMENT, plan_id INTEGER NOT NULL, week INTEGER, day INTEGER," +
                    " kind TEXT, title TEXT, detail TEXT, minutes INTEGER, ascent INTEGER, pack_kg REAL, done INTEGER DEFAULT 0, done_ms INTEGER)");
            db.execSQL("CREATE INDEX IF NOT EXISTS ts_plan ON training_session(plan_id, week, day)");
            db.execSQL("CREATE TABLE IF NOT EXISTS expenses(id INTEGER PRIMARY KEY AUTOINCREMENT, t INTEGER NOT NULL, amount INTEGER NOT NULL, cat TEXT," +
                    " note TEXT, trip_id INTEGER, gear INTEGER DEFAULT 0, gear_name TEXT, created_ms INTEGER)");
            db.execSQL("CREATE INDEX IF NOT EXISTS ex_t ON expenses(t)");
            db.execSQL("CREATE INDEX IF NOT EXISTS ex_trip ON expenses(trip_id)");
        }
    }
    private static void addCol(SQLiteDatabase db, String table, String col, String type) {
        try (Cursor c = db.rawQuery("PRAGMA table_info(" + table + ")", null)) {
            while (c.moveToNext()) if (col.equalsIgnoreCase(c.getString(1))) return;
        }
        db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + col + " " + type);
    }

    // ---- trips ----
    public static final class Trip {
        public long id, startMs, endMs, pausedMs, pauseStart, movingMs, totalMs, dateMs, routeId, returnMs, peakId;
        public String title, status, companions, notes;
        public int segment, difficulty;
        public double distance, ascent, descent, maxEle = Double.NaN, minEle = Double.NaN;
        // Phase 2 health
        public long steps = -1; public String stepsSrc; public double hrAvg = Double.NaN, hrMin = Double.NaN, hrMax = Double.NaN; public boolean hcWritten;
        public static Trip from(Cursor c) {
            Trip t = new Trip();
            t.id = c.getLong(c.getColumnIndexOrThrow("id"));
            t.title = c.getString(c.getColumnIndexOrThrow("title"));
            t.status = c.getString(c.getColumnIndexOrThrow("status"));
            t.startMs = c.getLong(c.getColumnIndexOrThrow("start_ms"));
            t.endMs = c.getLong(c.getColumnIndexOrThrow("end_ms"));
            t.pausedMs = c.getLong(c.getColumnIndexOrThrow("paused_ms"));
            t.pauseStart = c.getLong(c.getColumnIndexOrThrow("pause_start"));
            t.segment = c.getInt(c.getColumnIndexOrThrow("segment"));
            t.distance = c.getDouble(c.getColumnIndexOrThrow("distance_m"));
            t.movingMs = c.getLong(c.getColumnIndexOrThrow("moving_ms"));
            t.totalMs = c.getLong(c.getColumnIndexOrThrow("total_ms"));
            t.ascent = c.getDouble(c.getColumnIndexOrThrow("ascent_m"));
            t.descent = c.getDouble(c.getColumnIndexOrThrow("descent_m"));
            int mx = c.getColumnIndexOrThrow("max_ele"), mn = c.getColumnIndexOrThrow("min_ele");
            if (!c.isNull(mx)) t.maxEle = c.getDouble(mx);
            if (!c.isNull(mn)) t.minEle = c.getDouble(mn);
            t.dateMs = c.getLong(c.getColumnIndexOrThrow("date_ms"));
            t.companions = c.getString(c.getColumnIndexOrThrow("companions"));
            t.notes = c.getString(c.getColumnIndexOrThrow("notes"));
            t.difficulty = c.getInt(c.getColumnIndexOrThrow("difficulty"));
            t.routeId = c.getLong(c.getColumnIndexOrThrow("route_id"));
            t.returnMs = c.getLong(c.getColumnIndexOrThrow("return_ms"));
            int k;
            if ((k = c.getColumnIndex("peak_id")) >= 0 && !c.isNull(k)) t.peakId = c.getLong(k);
            if ((k = c.getColumnIndex("steps")) >= 0 && !c.isNull(k)) t.steps = c.getLong(k);
            if ((k = c.getColumnIndex("steps_src")) >= 0) t.stepsSrc = c.getString(k);
            if ((k = c.getColumnIndex("hr_avg")) >= 0 && !c.isNull(k)) t.hrAvg = c.getDouble(k);
            if ((k = c.getColumnIndex("hr_min")) >= 0 && !c.isNull(k)) t.hrMin = c.getDouble(k);
            if ((k = c.getColumnIndex("hr_max")) >= 0 && !c.isNull(k)) t.hrMax = c.getDouble(k);
            if ((k = c.getColumnIndex("hc_written")) >= 0) t.hcWritten = c.getInt(k) != 0;
            return t;
        }
        public String displayTitle() { return title == null || title.trim().isEmpty() ? "برنامهٔ بی‌نام" : title; }
    }
    public static Trip trip(SQLiteDatabase db, long id) {
        try (Cursor c = db.rawQuery("SELECT * FROM trips WHERE id=?", new String[]{"" + id})) { return c.moveToFirst() ? Trip.from(c) : null; }
    }
    public static Trip activeTrip(SQLiteDatabase db) {
        try (Cursor c = db.rawQuery("SELECT * FROM trips WHERE status IN ('rec','paused') ORDER BY id DESC LIMIT 1", null)) { return c.moveToFirst() ? Trip.from(c) : null; }
    }
    public static List<Trip> trips(SQLiteDatabase db) {
        List<Trip> r = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT * FROM trips WHERE status='done' ORDER BY COALESCE(date_ms,start_ms) DESC", null)) { while (c.moveToNext()) r.add(Trip.from(c)); }
        return r;
    }
    public static List<Pt> points(SQLiteDatabase db, long tripId, double maxAcc) {
        List<Pt> r = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT lat,lon,ele,t,seg FROM trackpoints WHERE trip_id=? AND (acc IS NULL OR acc<=?) ORDER BY id", new String[]{"" + tripId, "" + maxAcc})) {
            while (c.moveToNext()) {
                Pt p = new Pt(c.getDouble(0), c.getDouble(1), c.isNull(2) ? Double.NaN : c.getDouble(2), c.getLong(3));
                p.name = Integer.toString(c.getInt(4)); // segment index travels in name
                r.add(p);
            }
        }
        return r;
    }
    public static List<List<Pt>> segments(SQLiteDatabase db, long tripId, double maxAcc) {
        List<List<Pt>> segs = new ArrayList<>();
        String cur = null; List<Pt> s = null;
        for (Pt p : points(db, tripId, maxAcc)) {
            if (s == null || !p.name.equals(cur)) { s = new ArrayList<>(); segs.add(s); cur = p.name; }
            p.name = null; s.add(p);
        }
        return segs;
    }
    public static List<Pt> routePoints(SQLiteDatabase db, long routeId) {
        List<Pt> r = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT lat,lon,ele FROM route_points WHERE route_id=? ORDER BY seq", new String[]{"" + routeId})) {
            while (c.moveToNext()) r.add(new Pt(c.getDouble(0), c.getDouble(1), c.isNull(2) ? Double.NaN : c.getDouble(2), 0));
        }
        return r;
    }
    public static List<Pt> waypoints(SQLiteDatabase db, String where, String[] args) {
        List<Pt> r = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT lat,lon,ele,t,name,kind,note FROM waypoints" + (where == null ? "" : " WHERE " + where) + " ORDER BY id", args)) {
            while (c.moveToNext()) {
                Pt p = new Pt(c.getDouble(0), c.getDouble(1), c.isNull(2) ? Double.NaN : c.getDouble(2), c.getLong(3));
                p.name = c.getString(4); p.kind = c.getString(5); p.desc = c.getString(6); r.add(p);
            }
        }
        return r;
    }
    /** Full waypoint row (Phase 2 manager). kind: spring, shelter, camp, danger, view, other (legacy generic/user = other). */
    public static final class Wpt {
        public long id, routeId, tripId, t;
        public String name, kind, note, photo;
        public double lat, lon, ele = Double.NaN;
        public Pt pt() { Pt p = new Pt(lat, lon, ele, t); p.name = name; p.kind = kind; p.desc = note; return p; }
    }
    public static List<Wpt> wpts(SQLiteDatabase db, String where, String[] args) {
        List<Wpt> r = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id,route_id,trip_id,name,kind,lat,lon,ele,t,note,photo FROM waypoints" + (where == null ? "" : " WHERE " + where) + " ORDER BY t DESC, id DESC", args)) {
            while (c.moveToNext()) {
                Wpt w = new Wpt();
                w.id = c.getLong(0); w.routeId = c.isNull(1) ? 0 : c.getLong(1); w.tripId = c.isNull(2) ? 0 : c.getLong(2);
                w.name = c.getString(3); w.kind = c.getString(4); w.lat = c.getDouble(5); w.lon = c.getDouble(6);
                if (!c.isNull(7)) w.ele = c.getDouble(7);
                w.t = c.getLong(8); w.note = c.getString(9); w.photo = c.getString(10);
                r.add(w);
            }
        }
        return r;
    }
    public static Wpt wpt(SQLiteDatabase db, long id) { List<Wpt> l = wpts(db, "id=?", new String[]{"" + id}); return l.isEmpty() ? null : l.get(0); }
    public static String kv(SQLiteDatabase db, String k) {
        try (Cursor c = db.rawQuery("SELECT v FROM kv WHERE k=?", new String[]{k})) { return c.moveToFirst() ? c.getString(0) : null; }
    }
    public static void kv(SQLiteDatabase db, String k, String v) { ContentValues cv = new ContentValues(); cv.put("k", k); cv.put("v", v); db.insertWithOnConflict("kv", null, cv, SQLiteDatabase.CONFLICT_REPLACE); }
    public static final class Contact { public long id; public String name, phone; public boolean breadcrumb; }
    public static List<Contact> contacts(SQLiteDatabase db) {
        List<Contact> r = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id,name,phone,breadcrumb FROM contacts ORDER BY sort,id", null)) {
            while (c.moveToNext()) { Contact k = new Contact(); k.id = c.getLong(0); k.name = c.getString(1); k.phone = c.getString(2); k.breadcrumb = c.getInt(3) != 0; r.add(k); }
        }
        return r;
    }
    public static void event(Context ctx, String kind, long tripId, double lat, double lon, String detail) {
        try {
            ContentValues v = new ContentValues();
            v.put("t", System.currentTimeMillis()); v.put("kind", kind); v.put("trip_id", tripId);
            if (!Double.isNaN(lat)) { v.put("lat", lat); v.put("lon", lon); }
            v.put("detail", detail);
            get(ctx).insert("events", null, v);
        } catch (Exception ignored) {}
    }

    // ---- Phase 3: expenses (amount in Toman) ----
    public static java.util.List<com.sivr.radpa.core.Money.Expense> expenses(SQLiteDatabase db, String where, String[] args) {
        java.util.List<com.sivr.radpa.core.Money.Expense> r = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id,t,amount,cat,note,trip_id,gear,gear_name FROM expenses" + (where == null ? "" : " WHERE " + where) + " ORDER BY t DESC, id DESC", args)) {
            while (c.moveToNext()) {
                com.sivr.radpa.core.Money.Expense e = new com.sivr.radpa.core.Money.Expense();
                e.id = c.getLong(0); e.t = c.getLong(1); e.toman = c.getLong(2); e.cat = c.getString(3); e.note = c.getString(4);
                e.tripId = c.isNull(5) ? 0 : c.getLong(5); e.gear = c.getInt(6) != 0; e.gearName = c.getString(7);
                r.add(e);
            }
        }
        return r;
    }
    /** peak_id → {done_ms, trip_id} for conquered library peaks */
    public static java.util.Map<Integer, long[]> peakLog(SQLiteDatabase db) {
        java.util.Map<Integer, long[]> m = new java.util.HashMap<>();
        try (Cursor c = db.rawQuery("SELECT peak_id,done_ms,trip_id FROM peak_log", null)) {
            while (c.moveToNext()) m.put(c.getInt(0), new long[]{c.getLong(1), c.isNull(2) ? 0 : c.getLong(2)});
        }
        return m;
    }
}

package com.sivr.radpa.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Backup file format (Phase 3). A .radpa file is a zip whose FIRST entry is manifest.json, followed by:
 *   db/radpa.db · files/photos/* · files/gpx/* · prefs.json · (optional) tiles/tiles.db
 * Pure Java manifest + prefs (de)serialisation and validation, host-tested; zip I/O lives in the Android BackupActivity.
 */
public final class Backup {
    private Backup() {}
    public static final String FORMAT = "radpa-backup", EXT = ".radpa", MANIFEST = "manifest.json", DB = "db/radpa.db", PREFS = "prefs.json", TILES = "tiles/tiles.db";
    public static final int FORMAT_VERSION = 1;

    public static final class Entry { public String path; public long size; public Entry(String p, long s) { path = p; size = s; } }
    public static final class Manifest {
        public String format = FORMAT, appVersionName; public int formatVersion = FORMAT_VERSION, appVersionCode, dbVersion;
        public long createdMs; public boolean tiles; public int trips, photos, gpx;
        public final List<Entry> entries = new ArrayList<>();
        public long bytes() { long b = 0; for (Entry e : entries) b += e.size; return b; }
        public Entry entry(String p) { for (Entry e : entries) if (e.path.equals(p)) return e; return null; }
    }

    // ---- tiny JSON writer ----
    public static String q(String s) {
        if (s == null) return "null";
        StringBuilder b = new StringBuilder(s.length() + 2).append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break; case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break; case '\r': b.append("\\r"); break; case '\t': b.append("\\t"); break;
                default: if (c < 0x20) b.append(String.format(java.util.Locale.US, "\\u%04x", (int) c)); else b.append(c);
            }
        }
        return b.append('"').toString();
    }
    public static String toJson(Manifest m) {
        StringBuilder b = new StringBuilder("{");
        b.append("\"format\":").append(q(m.format)).append(",\"formatVersion\":").append(m.formatVersion)
                .append(",\"appVersionCode\":").append(m.appVersionCode).append(",\"appVersionName\":").append(q(m.appVersionName))
                .append(",\"dbVersion\":").append(m.dbVersion).append(",\"createdMs\":").append(m.createdMs)
                .append(",\"tiles\":").append(m.tiles).append(",\"trips\":").append(m.trips).append(",\"photos\":").append(m.photos).append(",\"gpx\":").append(m.gpx)
                .append(",\"entries\":[");
        for (int i = 0; i < m.entries.size(); i++) {
            Entry e = m.entries.get(i);
            if (i > 0) b.append(',');
            b.append("{\"path\":").append(q(e.path)).append(",\"size\":").append(e.size).append('}');
        }
        return b.append("]}").toString();
    }
    public static Manifest parse(String json) {
        Object o = Json.parse(json);
        if (!(o instanceof Map)) throw new IllegalArgumentException("manifest is not an object");
        Manifest m = new Manifest();
        m.format = Json.str(o, "format");
        m.formatVersion = (int) Json.num(o, "formatVersion", -1);
        m.appVersionCode = (int) Json.num(o, "appVersionCode", -1);
        m.appVersionName = Json.str(o, "appVersionName");
        m.dbVersion = (int) Json.num(o, "dbVersion", -1);
        m.createdMs = (long) Json.num(o, "createdMs", 0);
        Object t = ((Map<?, ?>) o).get("tiles"); m.tiles = Boolean.TRUE.equals(t);
        m.trips = (int) Json.num(o, "trips", 0); m.photos = (int) Json.num(o, "photos", 0); m.gpx = (int) Json.num(o, "gpx", 0);
        List<Object> es = Json.arr(o, "entries");
        if (es != null) for (Object e : es) m.entries.add(new Entry(Json.str(e, "path"), (long) Json.num(e, "size", -1)));
        return m;
    }
    /** Only these paths may be written on restore (no traversal, no absolute paths). */
    public static boolean safePath(String p) {
        if (p == null || p.isEmpty() || p.startsWith("/") || p.contains("..") || p.contains("\\") || p.contains("//")) return false;
        if (p.equals(MANIFEST) || p.equals(DB) || p.equals(PREFS) || p.equals(TILES)) return true;
        String rest;
        if (p.startsWith("files/photos/")) rest = p.substring(13);
        else if (p.startsWith("files/gpx/")) rest = p.substring(10);
        else return false;
        return !rest.isEmpty() && !rest.contains("/");
    }
    /** null if the backup can be restored by this app, else a Persian reason. */
    public static String check(Manifest m, int appDbVersion) {
        if (m == null || !FORMAT.equals(m.format)) return "این فایل، پشتیبان ردپا نیست.";
        if (m.formatVersion < 1) return "نسخهٔ فایل پشتیبان نامعتبر است.";
        if (m.formatVersion > FORMAT_VERSION) return "این پشتیبان با نسخهٔ جدیدتری از ردپا ساخته شده؛ ابتدا برنامه را به‌روز کنید.";
        if (m.dbVersion < 1) return "پایگاه دادهٔ پشتیبان نامعتبر است.";
        if (m.dbVersion > appDbVersion) return "پایگاه دادهٔ این پشتیبان (نسخهٔ " + Fa.d(m.dbVersion) + ") از این برنامه جدیدتر است؛ ابتدا ردپا را به‌روز کنید.";
        if (m.entry(DB) == null) return "پایگاه داده در فایل پشتیبان نیست.";
        Set<String> seen = new HashSet<>();
        for (Entry e : m.entries) {
            if (!safePath(e.path)) return "مسیر نامعتبر در فایل پشتیبان: " + e.path;
            if (!seen.add(e.path)) return "فایل تکراری در پشتیبان: " + e.path;
            if (e.size < 0) return "اندازهٔ نامعتبر در فایل پشتیبان.";
        }
        return null;
    }

    // ---- SharedPreferences ⇄ JSON with type tags (s, i, l, b, f, set) ----
    public static String prefsToJson(Map<String, ?> all) {
        StringBuilder b = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, ?> e : new java.util.TreeMap<>(all).entrySet()) {
            Object v = e.getValue(); String t; String val;
            if (v instanceof String) { t = "s"; val = q((String) v); }
            else if (v instanceof Integer) { t = "i"; val = "\"" + v + "\""; }
            else if (v instanceof Long) { t = "l"; val = "\"" + v + "\""; }
            else if (v instanceof Boolean) { t = "b"; val = v.toString(); }
            else if (v instanceof Float) { t = "f"; val = "\"" + Float.floatToRawIntBits((Float) v) + "\""; }
            else if (v instanceof Set) {
                t = "set"; StringBuilder sb = new StringBuilder("[");
                boolean f2 = true; for (Object x : new java.util.TreeSet<>((Set<?>) v)) { if (!f2) sb.append(','); sb.append(q(String.valueOf(x))); f2 = false; }
                val = sb.append(']').toString();
            } else continue;
            if (!first) b.append(',');
            b.append(q(e.getKey())).append(":{\"t\":\"").append(t).append("\",\"v\":").append(val).append('}');
            first = false;
        }
        return b.append('}').toString();
    }
    /** typed values: String, Integer, Long, Boolean, Float, Set&lt;String&gt; (longs/ints travel as strings to keep 64-bit precision) */
    public static Map<String, Object> prefsFromJson(String json) {
        Map<String, Object> r = new LinkedHashMap<>();
        Object o = Json.parse(json);
        if (!(o instanceof Map)) throw new IllegalArgumentException("prefs not an object");
        for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
            String k = (String) e.getKey(); Object box = e.getValue();
            String t = Json.str(box, "t");
            Object v = box instanceof Map ? ((Map<?, ?>) box).get("v") : null;
            if (t == null) continue;
            try {
                switch (t) {
                    case "s": if (v instanceof String) r.put(k, v); break;
                    case "i": r.put(k, Integer.parseInt((String) v)); break;
                    case "l": r.put(k, Long.parseLong((String) v)); break;
                    case "b": r.put(k, Boolean.TRUE.equals(v)); break;
                    case "f": r.put(k, Float.intBitsToFloat(Integer.parseInt((String) v))); break;
                    case "set": { Set<String> s = new java.util.LinkedHashSet<>(); if (v instanceof List) for (Object x : (List<?>) v) s.add(String.valueOf(x)); r.put(k, s); break; }
                    default: break;
                }
            } catch (Exception ignored) {}
        }
        return r;
    }
    /** «radpa-1405-09-26.radpa» */
    public static String fileName(long ms, int off) {
        int[] j = Jalali.fromMillis(ms, off);
        return String.format(java.util.Locale.US, "radpa-%04d-%02d-%02d%s", j[0], j[1], j[2], EXT);
    }
}

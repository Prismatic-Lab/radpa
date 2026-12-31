package com.sivr.radpa.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Iran peaks library (Phase 3): parses the bundled assets/peaks/iran_peaks.json, Persian-aware search, province filter, validation.
 * Pure Java, host-tested. Data policy (see tools/peaks/build_peaks.py): summit coords from OSM nodes cross-checked with Wikipedia/Wikidata,
 * elevation = value two sources agree on (±15 m) else a median with a range; routes/shelters only where a source says so.
 */
public final class Peaks {
    private Peaks() {}
    /** generous Iran bounding box (mainland + islands) */
    public static final double LAT_MIN = 25.0, LAT_MAX = 39.8, LON_MIN = 44.0, LON_MAX = 63.4;

    public static final class Route { public String name, start, grade, up, down, src; }
    public static final class Shelter { public String name, note, src; public double ele = Double.NaN, lat = Double.NaN, lon = Double.NaN; }
    public static final class Peak {
        public int id, eleAgree;
        public String key, fa, en, province, range, season, hazards, notes, coordSrc, checked;
        public double ele, eleMin, eleMax, lat, lon, coordDiffM = Double.NaN;
        public final Map<String, Double> eleSources = new LinkedHashMap<>();
        public final List<Route> routes = new ArrayList<>();
        public final List<Shelter> shelters = new ArrayList<>();
        public final List<String> sources = new ArrayList<>();
        /** elevation spread between sources is notable */
        public boolean disputed() { return eleMax - eleMin > 15; }
        public boolean singleSource() { return eleSources.size() < 2; }
    }
    public static final class Library {
        public String checked, disclaimer, license;
        public final List<Peak> peaks = new ArrayList<>();
        public Peak byId(int id) { for (Peak p : peaks) if (p.id == id) return p; return null; }
        public Peak byKey(String k) { for (Peak p : peaks) if (p.key.equals(k)) return p; return null; }
    }

    public static Library parse(String json) {
        Object root = Json.parse(json);
        Library lib = new Library();
        lib.checked = Json.str(root, "checked"); lib.disclaimer = Json.str(root, "disclaimer"); lib.license = Json.str(root, "license");
        List<Object> ps = Json.arr(root, "peaks");
        if (ps == null) throw new IllegalArgumentException("no peaks");
        for (Object o : ps) {
            Peak p = new Peak();
            p.id = (int) Json.num(o, "id", 0);
            p.key = Json.str(o, "key"); p.fa = Json.str(o, "fa"); p.en = Json.str(o, "en");
            p.province = Json.str(o, "province"); p.range = Json.str(o, "range");
            p.season = Json.str(o, "season"); p.hazards = Json.str(o, "hazards"); p.notes = Json.str(o, "notes");
            p.coordSrc = Json.str(o, "coordSrc"); p.checked = Json.str(o, "checked");
            p.ele = Json.num(o, "ele", Double.NaN); p.eleMin = Json.num(o, "eleMin", p.ele); p.eleMax = Json.num(o, "eleMax", p.ele);
            p.eleAgree = (int) Json.num(o, "eleAgree", 0);
            p.lat = Json.num(o, "lat", Double.NaN); p.lon = Json.num(o, "lon", Double.NaN);
            p.coordDiffM = Json.num(o, "coordDiffM", Double.NaN);
            Map<String, Object> es = Json.obj(o, "eleSources");
            if (es != null) for (Map.Entry<String, Object> e : es.entrySet()) if (e.getValue() instanceof Double) p.eleSources.put(e.getKey(), (Double) e.getValue());
            List<Object> rs = Json.arr(o, "routes");
            if (rs != null) for (Object r : rs) {
                Route x = new Route();
                x.name = Json.str(r, "name"); x.start = Json.str(r, "start"); x.grade = Json.str(r, "grade");
                x.up = Json.str(r, "up"); x.down = Json.str(r, "down"); x.src = Json.str(r, "src");
                p.routes.add(x);
            }
            List<Object> ss = Json.arr(o, "shelters");
            if (ss != null) for (Object s : ss) {
                Shelter x = new Shelter();
                x.name = Json.str(s, "name"); x.note = Json.str(s, "note"); x.src = Json.str(s, "src");
                x.ele = Json.num(s, "ele", Double.NaN); x.lat = Json.num(s, "lat", Double.NaN); x.lon = Json.num(s, "lon", Double.NaN);
                p.shelters.add(x);
            }
            List<Object> src = Json.arr(o, "sources");
            if (src != null) for (Object s : src) if (s instanceof String) p.sources.add((String) s);
            lib.peaks.add(p);
        }
        return lib;
    }

    /** Folds Arabic/Persian letter variants, removes ZWNJ/spaces/diacritics and «قله»/«کوه» prefixes; lower-cases Latin. */
    public static String norm(String s) {
        if (s == null) return "";
        s = Fa.ascii(s).toLowerCase(java.util.Locale.ROOT);
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u064A' || c == '\u0649') c = '\u06CC';       // ي ى → ی
            else if (c == '\u0643') c = '\u06A9';                   // ك → ک
            else if (c == '\u0622' || c == '\u0623' || c == '\u0625') c = '\u0627'; // آ أ إ → ا
            else if (c == '\u0629') c = '\u0647';                   // ة → ه
            else if (c == '\u06C0') c = '\u0647';                   // ۀ → ه
            if (c == '\u200C' || c == '\u200D' || c == ' ' || c == '-' || c == '\u0640' || c == '(' || c == ')' || c == '\'') continue;
            if ((c >= '\u064B' && c <= '\u065F') || c == '\u0670' || c == '\u0654') continue; // harakat, hamza above
            b.append(c);
        }
        String r = b.toString();
        for (String pre : new String[]{"قله", "کوه", "mount", "kuhe", "kuh"}) if (r.startsWith(pre) && r.length() > pre.length() + 1) { r = r.substring(pre.length()); break; }
        return r;
    }
    public static boolean matches(Peak p, String q) {
        String n = norm(q);
        if (n.isEmpty()) return true;
        return norm(p.fa).contains(n) || norm(p.en).contains(n) || norm(p.key).contains(n) || norm(p.province).contains(n) || norm(p.range).contains(n);
    }
    /** provinces a peak lies in («البرز / قزوین» → two) */
    public static List<String> provincesOf(Peak p) {
        List<String> r = new ArrayList<>();
        if (p.province == null) return r;
        for (String s : p.province.split("/")) { s = s.trim(); if (!s.isEmpty()) r.add(s); }
        return r;
    }
    public static List<String> provinces(List<Peak> all) {
        TreeSet<String> t = new TreeSet<>();
        for (Peak p : all) t.addAll(provincesOf(p));
        return new ArrayList<>(t);
    }
    public static final int SORT_ELE = 0, SORT_NAME = 1;
    public static List<Peak> filter(List<Peak> all, String q, String province, int sort) {
        List<Peak> r = new ArrayList<>();
        for (Peak p : all) {
            if (province != null && !provincesOf(p).contains(province)) continue;
            if (!matches(p, q)) continue;
            r.add(p);
        }
        if (sort == SORT_NAME) Collections.sort(r, (a, b) -> norm(a.fa).compareTo(norm(b.fa)));
        else Collections.sort(r, (a, b) -> Double.compare(b.ele, a.ele));
        return r;
    }
    public static boolean inIran(double lat, double lon) { return lat >= LAT_MIN && lat <= LAT_MAX && lon >= LON_MIN && lon <= LON_MAX; }

    /** Data sanity checks; empty list = valid. Used by host tests (and could be shown in a debug screen). */
    public static List<String> validate(Library lib) {
        List<String> e = new ArrayList<>();
        java.util.Set<Integer> ids = new java.util.HashSet<>(); java.util.Set<String> keys = new java.util.HashSet<>();
        if (lib.disclaimer == null || lib.disclaimer.isEmpty()) e.add("disclaimer missing");
        if (lib.checked == null) e.add("checked date missing");
        for (Peak p : lib.peaks) {
            String n = p.key + ": ";
            if (p.id <= 0 || !ids.add(p.id)) e.add(n + "bad/duplicate id");
            if (p.key == null || !keys.add(p.key)) e.add(n + "bad/duplicate key");
            if (p.fa == null || p.fa.isEmpty() || p.en == null || p.en.isEmpty()) e.add(n + "name missing");
            if (!inIran(p.lat, p.lon)) e.add(n + "summit outside Iran bbox " + p.lat + "," + p.lon);
            if (!(p.ele >= 2000 && p.ele <= 5700)) e.add(n + "implausible elevation " + p.ele);
            if (!(p.eleMin <= p.ele && p.ele <= p.eleMax)) e.add(n + "elevation outside its source range");
            if (p.eleMax - p.eleMin > 250) e.add(n + "source spread > 250 m");
            if (p.eleSources.isEmpty()) e.add(n + "no elevation source");
            if (p.sources.isEmpty()) e.add(n + "no source url");
            for (String s : p.sources) if (!s.startsWith("https://")) e.add(n + "bad source url " + s);
            if (p.checked == null) e.add(n + "no checked date");
            if (!Double.isNaN(p.coordDiffM) && p.coordDiffM > 10000) e.add(n + "coord sources disagree by " + p.coordDiffM + " m");
            for (Shelter s : p.shelters) {
                if (s.name == null || s.name.isEmpty()) e.add(n + "shelter without name");
                if (s.src == null) e.add(n + "shelter without source");
                if (!Double.isNaN(s.ele) && (s.ele < 500 || s.ele >= p.ele)) e.add(n + "shelter elevation not below summit: " + s.name);
                if (!Double.isNaN(s.lat)) {
                    if (!inIran(s.lat, s.lon)) e.add(n + "shelter outside Iran " + s.name);
                    else if (Geo.dist(s.lat, s.lon, p.lat, p.lon) > 30000) e.add(n + "shelter > 30 km from summit " + s.name);
                }
            }
            for (Route r : p.routes) {
                if (r.name == null || r.name.isEmpty()) e.add(n + "route without name");
                if (r.src == null) e.add(n + "route without source");
            }
        }
        return e;
    }
}

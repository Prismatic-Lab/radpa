package com.sivr.radpa.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Logbook statistics: per Jalali month / year totals, records and conquered peaks. Pure Java. */
public final class Stats {
    private Stats() {}
    public static final class Trip {
        public long id, dateMs, movingMs, totalMs;
        public double dist, asc, maxEle = Double.NaN;
        public String title;
        public Trip() {}
        public Trip(long id, long dateMs, double dist, double asc, double maxEle, long movingMs, long totalMs, String title) {
            this.id = id; this.dateMs = dateMs; this.dist = dist; this.asc = asc; this.maxEle = maxEle; this.movingMs = movingMs; this.totalMs = totalMs; this.title = title;
        }
    }
    public static final class Bucket { public int jy, jm; public double dist, asc; public int count; }
    public static final class Peak { public String name; public int count; public double bestEle = Double.NaN; public long bestDateMs, lastMs, tripId; }
    public static final class Result {
        public int count;
        public double dist, asc;
        public long moving;
        public Trip longestDist, longestDur, highest, mostAscent;
        public final List<Bucket> months = new ArrayList<>(), years = new ArrayList<>();
        public final List<Peak> peaks = new ArrayList<>();
    }

    /**
     * @param monthsBack number of month buckets ending with the current Jalali month (gaps filled with zeros)
     */
    public static Result compute(List<Trip> trips, int tzOffsetMin, long nowMs, int monthsBack) {
        Result r = new Result();
        Map<Integer, Bucket> mon = new HashMap<>(), yr = new HashMap<>();
        Map<String, Peak> peaks = new LinkedHashMap<>();
        int minYear = Integer.MAX_VALUE;
        for (Trip t : trips) {
            r.count++;
            r.dist += t.dist; r.asc += t.asc; r.moving += t.movingMs;
            if (t.dist > 0 && (r.longestDist == null || t.dist > r.longestDist.dist)) r.longestDist = t;
            long dur = t.totalMs > 0 ? t.totalMs : t.movingMs;
            if (dur > 0 && (r.longestDur == null || dur > (r.longestDur.totalMs > 0 ? r.longestDur.totalMs : r.longestDur.movingMs))) r.longestDur = t;
            if (!Double.isNaN(t.maxEle) && (r.highest == null || t.maxEle > r.highest.maxEle)) r.highest = t;
            if (t.asc > 0 && (r.mostAscent == null || t.asc > r.mostAscent.asc)) r.mostAscent = t;
            int[] j = Jalali.fromMillis(t.dateMs, tzOffsetMin);
            minYear = Math.min(minYear, j[0]);
            add(mon, j[0] * 12 + j[1] - 1, j[0], j[1], t);
            add(yr, j[0], j[0], 0, t);
            String key = peakKey(t.title);
            if (key != null) {
                Peak p = peaks.get(key);
                if (p == null) { p = new Peak(); p.name = key; peaks.put(key, p); }
                p.count++;
                p.lastMs = Math.max(p.lastMs, t.dateMs);
                if (!Double.isNaN(t.maxEle) && (Double.isNaN(p.bestEle) || t.maxEle > p.bestEle)) { p.bestEle = t.maxEle; p.bestDateMs = t.dateMs; p.tripId = t.id; }
                if (p.tripId == 0) { p.tripId = t.id; p.bestDateMs = t.dateMs; }
            }
        }
        int[] now = Jalali.fromMillis(nowMs, tzOffsetMin);
        int endIdx = now[0] * 12 + now[1] - 1;
        for (int k = endIdx - monthsBack + 1; k <= endIdx; k++) {
            Bucket b = mon.get(k);
            if (b == null) { b = new Bucket(); b.jy = Math.floorDiv(k, 12); b.jm = Math.floorMod(k, 12) + 1; }
            r.months.add(b);
        }
        if (minYear != Integer.MAX_VALUE) {
            for (int y = Math.min(minYear, now[0]); y <= now[0]; y++) {
                Bucket b = yr.get(y);
                if (b == null) { b = new Bucket(); b.jy = y; }
                r.years.add(b);
            }
        }
        r.peaks.addAll(peaks.values());
        Collections.sort(r.peaks, (a, b) -> {
            if (Double.isNaN(a.bestEle) != Double.isNaN(b.bestEle)) return Double.isNaN(a.bestEle) ? 1 : -1;
            if (!Double.isNaN(a.bestEle) && a.bestEle != b.bestEle) return Double.compare(b.bestEle, a.bestEle);
            if (a.count != b.count) return b.count - a.count;
            return a.name.compareTo(b.name);
        });
        return r;
    }
    private static void add(Map<Integer, Bucket> m, int key, int jy, int jm, Trip t) {
        Bucket b = m.get(key);
        if (b == null) { b = new Bucket(); b.jy = jy; b.jm = jm; m.put(key, b); }
        b.dist += t.dist; b.asc += t.asc; b.count++;
    }

    /**
     * Normalises a logbook title to a peak name: Arabic ي/ك → Persian, whitespace collapsed, a leading «قله» dropped and
     * route descriptors after « از » / « - » / «(» cut. «قلهٔ توچال از دربند» → «توچال». Returns null for empty titles.
     */
    public static String peakKey(String title) {
        if (title == null) return null;
        String s = title.replace('ي', 'ی').replace('ك', 'ک').replace('\u200c', ' ').replaceAll("\\s+", " ").trim();
        for (String cut : new String[]{" از ", " - ", " – ", " — ", "(", "،", ","}) {
            int k = s.indexOf(cut);
            if (k > 0) s = s.substring(0, k).trim();
        }
        s = s.replaceFirst("^(قلهٔ|قله‌ی|قله ی|قلهء|قله)\\s*", "").trim();
        if (s.startsWith("ی ")) s = s.substring(2).trim();
        return s.isEmpty() ? null : s;
    }
}

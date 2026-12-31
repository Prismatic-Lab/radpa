package com.sivr.radpa.core;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Minimal, dependency-free GPX 1.0/1.1 reader and writer. */
public final class Gpx {
    private Gpx() {}
    public static final class Line { public String name; public List<List<Pt>> segs = new ArrayList<>(); }
    public static final class Data {
        public String name;
        public List<Line> tracks = new ArrayList<>();
        public List<Line> routes = new ArrayList<>();
        public List<Pt> waypoints = new ArrayList<>();
        /** all track+route points flattened, in order (for following) */
        public List<Pt> allPoints() {
            List<Pt> r = new ArrayList<>();
            for (Line l : tracks) for (List<Pt> s : l.segs) r.addAll(s);
            for (Line l : routes) for (List<Pt> s : l.segs) r.addAll(s);
            return r;
        }
        public String bestName() {
            if (name != null && !name.isEmpty()) return name;
            for (Line l : tracks) if (l.name != null && !l.name.isEmpty()) return l.name;
            for (Line l : routes) if (l.name != null && !l.name.isEmpty()) return l.name;
            return null;
        }
    }

    public static Data parse(String xml) {
        Data d = new Data();
        int i = 0, n = xml.length();
        Line curLine = null; List<Pt> curSeg = null; Pt curPt = null;
        boolean inMeta = false;
        String textTag = null; StringBuilder text = new StringBuilder();
        while (i < n) {
            int lt = xml.indexOf('<', i);
            if (lt < 0) break;
            if (textTag != null) text.append(xml, i, lt);
            if (xml.startsWith("<!--", lt)) { int e = xml.indexOf("-->", lt); i = e < 0 ? n : e + 3; continue; }
            if (xml.startsWith("<![CDATA[", lt)) {
                int e = xml.indexOf("]]>", lt); if (e < 0) e = n;
                if (textTag != null) text.append(xml, lt + 9, e);
                i = Math.min(n, e + 3); continue;
            }
            if (xml.startsWith("<?", lt) || xml.startsWith("<!", lt)) { int e = xml.indexOf('>', lt); i = e < 0 ? n : e + 1; continue; }
            int gt = xml.indexOf('>', lt);
            if (gt < 0) break;
            String tag = xml.substring(lt + 1, gt);
            i = gt + 1;
            boolean close = tag.startsWith("/");
            boolean selfClose = tag.endsWith("/");
            if (close) tag = tag.substring(1);
            if (selfClose) tag = tag.substring(0, tag.length() - 1);
            String nm = tag.trim(); int sp = indexOfWs(nm);
            String attrs = sp < 0 ? "" : nm.substring(sp);
            if (sp >= 0) nm = nm.substring(0, sp);
            int colon = nm.indexOf(':'); if (colon >= 0) nm = nm.substring(colon + 1);
            if (!close) {
                switch (nm) {
                    case "metadata": inMeta = true; break;
                    case "trk": curLine = new Line(); d.tracks.add(curLine); break;
                    case "rte": curLine = new Line(); d.routes.add(curLine); curSeg = new ArrayList<>(); curLine.segs.add(curSeg); break;
                    case "trkseg": if (curLine == null) { curLine = new Line(); d.tracks.add(curLine); } curSeg = new ArrayList<>(); curLine.segs.add(curSeg); break;
                    case "trkpt": case "rtept": case "wpt": {
                        curPt = new Pt();
                        curPt.lat = parseD(attr(attrs, "lat")); curPt.lon = parseD(attr(attrs, "lon"));
                        if (nm.equals("wpt")) d.waypoints.add(curPt);
                        else { if (curSeg == null) { if (curLine == null) { curLine = new Line(); d.tracks.add(curLine); } curSeg = new ArrayList<>(); curLine.segs.add(curSeg); } curSeg.add(curPt); }
                        if (selfClose) curPt = null;
                        break;
                    }
                    case "ele": case "time": case "name": case "desc": case "cmt": case "type": case "sym":
                        if (!selfClose) { textTag = nm; text.setLength(0); }
                        break;
                    default: break;
                }
            } else {
                switch (nm) {
                    case "metadata": inMeta = false; break;
                    case "trk": case "rte": curLine = null; curSeg = null; break;
                    case "trkseg": curSeg = null; break;
                    case "trkpt": case "rtept": case "wpt": curPt = null; break;
                    case "ele": case "time": case "name": case "desc": case "cmt": case "type": case "sym": {
                        if (textTag != null && textTag.equals(nm)) {
                            String v = unescape(text.toString().trim());
                            if (curPt != null) {
                                if (nm.equals("ele")) curPt.ele = parseD(v);
                                else if (nm.equals("time")) curPt.t = parseTime(v);
                                else if (nm.equals("name")) curPt.name = v;
                                else if (nm.equals("desc") || nm.equals("cmt")) { if (curPt.desc == null || nm.equals("desc")) curPt.desc = v; }
                                else if (nm.equals("type")) curPt.kind = v;
                                else if (curPt.kind == null || !isKind(curPt.kind)) curPt.kind = "sym:" + v;
                            } else if (nm.equals("name")) {
                                if (curLine != null && curLine.name == null) curLine.name = v;
                                else if (inMeta && d.name == null) d.name = v;
                            }
                        }
                        textTag = null; break;
                    }
                    default: break;
                }
            }
        }
        for (Pt w : d.waypoints) {
            String k = w.kind, sym = null, type = null;
            if (k != null && k.startsWith("sym:")) sym = k.substring(4); else type = k;
            w.kind = WptKind.fromGpx(type, sym, w.name);
        }
        // drop empty segments
        for (Line l : d.tracks) l.segs.removeIf(s -> s.isEmpty());
        for (Line l : d.routes) l.segs.removeIf(s -> s.isEmpty());
        d.tracks.removeIf(l -> l.segs.isEmpty());
        d.routes.removeIf(l -> l.segs.isEmpty());
        return d;
    }
    private static boolean isKind(String k) { for (String id : WptKind.IDS) if (id.equals(k)) return true; return false; }
    private static int indexOfWs(String s) { for (int k = 0; k < s.length(); k++) if (Character.isWhitespace(s.charAt(k))) return k; return -1; }
    static String attr(String attrs, String key) {
        int k = 0;
        while (true) {
            k = attrs.indexOf(key, k);
            if (k < 0) return null;
            boolean startOk = k == 0 || Character.isWhitespace(attrs.charAt(k - 1));
            int e = k + key.length();
            while (e < attrs.length() && Character.isWhitespace(attrs.charAt(e))) e++;
            if (startOk && e < attrs.length() && attrs.charAt(e) == '=') {
                e++;
                while (e < attrs.length() && Character.isWhitespace(attrs.charAt(e))) e++;
                if (e >= attrs.length()) return null;
                char q = attrs.charAt(e);
                if (q == '"' || q == '\'') { int end = attrs.indexOf(q, e + 1); return end < 0 ? null : attrs.substring(e + 1, end); }
                int end = e; while (end < attrs.length() && !Character.isWhitespace(attrs.charAt(end))) end++;
                return attrs.substring(e, end);
            }
            k = k + key.length();
        }
    }
    private static double parseD(String s) { if (s == null) return Double.NaN; try { return Double.parseDouble(s.trim()); } catch (Exception e) { return Double.NaN; } }
    static String unescape(String s) {
        if (s.indexOf('&') < 0) return s;
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
    }
    static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
    /** ISO-8601 (2024-05-01T10:20:30Z, with optional fraction and offset) -> epoch ms; 0 on failure. */
    public static long parseTime(String s) {
        try {
            s = s.trim();
            int y = Integer.parseInt(s.substring(0, 4)), mo = Integer.parseInt(s.substring(5, 7)), d = Integer.parseInt(s.substring(8, 10));
            int h = 0, mi = 0; double sec = 0; int off = 0;
            if (s.length() > 10) {
                h = Integer.parseInt(s.substring(11, 13)); mi = Integer.parseInt(s.substring(14, 16));
                int p = 16;
                if (s.length() > 16 && s.charAt(16) == ':') {
                    int e = 17; while (e < s.length() && (Character.isDigit(s.charAt(e)) || s.charAt(e) == '.')) e++;
                    sec = Double.parseDouble(s.substring(17, e)); p = e;
                }
                if (p < s.length()) {
                    char c = s.charAt(p);
                    if (c == '+' || c == '-') {
                        int oh = Integer.parseInt(s.substring(p + 1, p + 3));
                        int om = s.length() >= p + 5 ? Integer.parseInt(s.substring(s.length() - 2)) : 0;
                        off = (oh * 60 + om) * (c == '-' ? -1 : 1);
                    }
                }
            }
            long days = Jalali.g2d(y, mo, d) - 2440588L;
            return days * 86400000L + (h * 3600000L) + (mi * 60000L) + Math.round(sec * 1000) - off * 60000L;
        } catch (Exception e) { return 0; }
    }
    public static String formatTime(long ms) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        c.setTimeInMillis(ms);
        return String.format(Locale.US, "%04d-%02d-%02dT%02d:%02d:%02dZ", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND));
    }
    public static String write(String name, String desc, List<List<Pt>> segs, List<Pt> wpts) {
        StringBuilder b = new StringBuilder(64 + segs.size() * 4096);
        b.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        b.append("<gpx version=\"1.1\" creator=\"Radpa\" xmlns=\"http://www.topografix.com/GPX/1/1\" ")
         .append("xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xsi:schemaLocation=\"http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd\">\n");
        b.append(" <metadata><name>").append(esc(name)).append("</name>");
        if (desc != null && !desc.isEmpty()) b.append("<desc>").append(esc(desc)).append("</desc>");
        b.append("</metadata>\n");
        if (wpts != null) for (Pt p : wpts) {
            b.append(" <wpt lat=\"").append(fmt(p.lat, 7)).append("\" lon=\"").append(fmt(p.lon, 7)).append("\">");
            if (!Double.isNaN(p.ele)) b.append("<ele>").append(fmt(p.ele, 1)).append("</ele>");
            if (p.t > 0) b.append("<time>").append(formatTime(p.t)).append("</time>");
            if (p.name != null) b.append("<name>").append(esc(p.name)).append("</name>");
            if (p.desc != null && !p.desc.isEmpty()) b.append("<desc>").append(esc(p.desc)).append("</desc>");
            if (p.kind != null) b.append("<sym>").append(esc(WptKind.sym(p.kind))).append("</sym><type>").append(esc(WptKind.IDS[WptKind.index(p.kind)])).append("</type>");
            b.append("</wpt>\n");
        }
        b.append(" <trk><name>").append(esc(name)).append("</name>\n");
        for (List<Pt> s : segs) {
            if (s.isEmpty()) continue;
            b.append("  <trkseg>\n");
            for (Pt p : s) {
                b.append("   <trkpt lat=\"").append(fmt(p.lat, 7)).append("\" lon=\"").append(fmt(p.lon, 7)).append("\">");
                if (!Double.isNaN(p.ele)) b.append("<ele>").append(fmt(p.ele, 1)).append("</ele>");
                if (p.t > 0) b.append("<time>").append(formatTime(p.t)).append("</time>");
                b.append("</trkpt>\n");
            }
            b.append("  </trkseg>\n");
        }
        b.append(" </trk>\n</gpx>\n");
        return b.toString();
    }
    private static String fmt(double v, int dec) { return String.format(Locale.US, "%." + dec + "f", v); }
}

import com.sivr.radpa.core.*;
import java.util.*;

/** Host-JVM tests for pure logic. Run: sh test/run.sh */
public class CoreTest {
    static int pass, fail;
    static void ok(boolean c, String m) { if (c) pass++; else { fail++; System.out.println("FAIL: " + m); } }
    static void near(double a, double b, double tol, String m) { ok(Math.abs(a - b) <= tol, m + " got=" + a + " want=" + b); }

    public static void main(String[] a) {
        jalali(); fa(); geo(); stats(); gpx(); sun(); tiles(); contours(); sos(); morse();
        System.out.println("tests passed=" + pass + " failed=" + fail);
        if (fail > 0) System.exit(1);
    }
    static void jalali() {
        ok(Arrays.equals(Jalali.toJalali(2024, 3, 20), new int[]{1403, 1, 1}), "nowruz 1403");
        ok(Arrays.equals(Jalali.toJalali(1979, 2, 11), new int[]{1357, 11, 22}), "22 bahman 1357");
        ok(Arrays.equals(Jalali.toJalali(2026, 12, 16), new int[]{1405, 9, 25}), "2026-12-16");
        ok(Arrays.equals(Jalali.toJalali(2025, 3, 21), new int[]{1404, 1, 1}), "nowruz 1404");
        ok(Arrays.equals(Jalali.toGregorian(1403, 12, 30), new int[]{2025, 3, 20}), "1403/12/30 (leap)");
        ok(Jalali.isLeap(1403) && !Jalali.isLeap(1404) && Jalali.isLeap(1399), "leap years");
        ok(Jalali.monthLength(1404, 12) == 29 && Jalali.monthLength(1403, 12) == 30 && Jalali.monthLength(1404, 1) == 31 && Jalali.monthLength(1404, 7) == 30, "month lengths");
        // round trip over many days
        boolean rt = true;
        for (int d = Jalali.g2d(1950, 1, 1); d < Jalali.g2d(2100, 1, 1); d += 3) {
            int[] j = Jalali.d2j(d); if (Jalali.j2d(j[0], j[1], j[2]) != d) { rt = false; break; }
        }
        ok(rt, "round trip 1950..2100");
        int jdn = Jalali.g2d(2026, 12, 16);
        ok(Jalali.WEEKDAYS[Jalali.weekday(jdn)].equals("چهارشنبه"), "weekday wed");
        long ms = Jalali.toMillis(1405, 9, 25, 23, 13, 210);
        int[] f = Jalali.fromMillis(ms, 210);
        ok(f[0] == 1405 && f[1] == 9 && f[2] == 25 && f[3] == 23 && f[4] == 13, "millis round trip");
        ok(Jalali.format(ms, 210).equals("۲۵ آذر ۱۴۰۵"), "format: " + Jalali.format(ms, 210));
    }
    static void fa() {
        ok(Fa.d("12:05").equals("۱۲:۰۵"), "digits");
        ok(Fa.num(3.14159, 2).equals("۳٫۱۴"), "decimal");
        ok(Fa.grp(1234567).equals("۱٬۲۳۴٬۵۶۷"), "grouping " + Fa.grp(1234567));
        ok(Fa.ascii("۱۲٫۵").equals("12.5"), "ascii");
        ok(Fa.dur(3723000).equals("۱:۰۲:۰۳"), "dur");
    }
    static void geo() {
        near(Geo.dist(35.6892, 51.3890, 35.9553, 52.1100), 71000, 2500, "tehran-damavand ~71km");
        near(Geo.dist(0, 0, 0, 1), 111195, 10, "1 deg lon at equator");
        Geo.Utm u = Geo.utm(48.8584, 2.2945);
        ok(u.zone == 31 && u.band == 'U', "eiffel zone " + u);
        near(u.easting, 448252, 5, "eiffel E"); near(u.northing, 5411954.9, 0.5, "eiffel N (ref: python utm)");
        Geo.Utm u0 = Geo.utm(0, 3);
        near(u0.easting, 500000, 0.01, "equator cm E"); near(u0.northing, 0, 0.01, "equator N");
        Geo.Utm us = Geo.utm(-33.8568, 151.2153); // Sydney Opera House ~ 56H 334873 6252266
        ok(us.zone == 56 && us.band == 'H', "sydney zone"); near(us.easting, 334900.6, 0.5, "sydney E"); near(us.northing, 6252288.8, 0.5, "sydney N");
        ok(Geo.dms(35.955278, true).equals("35°57'19.0\"N"), "dms " + Geo.dms(35.955278, true));
        ok(Geo.dms(-51.5, false).equals("51°30'00.0\"W"), "dms W");
        // off-route: straight line north along lon 51, point 0.001 deg east (~90m at lat 35.7)
        double[] la = {35.70, 35.71, 35.72}, lo = {51.0, 51.0, 51.0};
        double[] cum = Geo.cumulative(la, lo);
        Geo.Proj p = Geo.toPolyline(35.705, 51.001, la, lo, cum);
        near(p.dist, Geo.dist(35.705, 51.0, 35.705, 51.001), 0.5, "off-route dist");
        near(p.along, Geo.dist(35.70, 51.0, 35.705, 51.0), 1, "along");
        Geo.Proj p2 = Geo.toPolyline(35.73, 51.0, la, lo, cum);
        near(p2.dist, Geo.dist(35.72, 51.0, 35.73, 51.0), 1, "beyond end clamps"); ok(p2.seg == 1, "last seg");
        near(Geo.bearing(35, 51, 36, 51), 0, 0.01, "bearing north");
    }
    static void stats() {
        Random r = new Random(7);
        // climb 500 m over 2 km horizontal, 1 fix / s at 1 m/s, altitude noise ±6 m, horizontal noise ±3 m
        TrackStats s = new TrackStats();
        double lat0 = 35.9, lon0 = 52.0;
        long t = 1_700_000_000_000L;
        int N = 2000;
        for (int i = 0; i <= N; i++) {
            double north = i * 1.0;
            double la = lat0 + (north + r.nextGaussian() * 2) / 111195.0;
            double lo = lon0 + (r.nextGaussian() * 2) / (111195.0 * Math.cos(Math.toRadians(lat0)));
            double ele = 3000 + 500.0 * i / N + r.nextGaussian() * 6;
            s.add(la, lo, ele, 6, 8, t + i * 1000L);
        }
        near(s.ascent, 500, 35, "noisy climb ascent");
        ok(s.descent < 25, "noisy climb descent small: " + s.descent);
        near(s.distance, 2000, 160, "distance on noisy line");
        near(s.movingMs / 1000.0, 2000, 250, "moving time");
        // standing still 30 min: tiny noise -> nearly no distance or gain
        TrackStats st = new TrackStats();
        for (int i = 0; i < 1800; i++) st.add(lat0 + r.nextGaussian() * 1.5 / 111195.0, lon0 + r.nextGaussian() * 1.5 / 90000.0, 2500 + r.nextGaussian() * 5, 5, Double.NaN, t + i * 1000L);
        ok(st.ascent < 20, "still ascent (30 min, white ±5 m noise) " + st.ascent);
        ok(st.distance < 60, "still distance " + st.distance);
        // bad accuracy rejected
        TrackStats sb = new TrackStats();
        sb.add(lat0, lon0, 1000, 5, Double.NaN, t);
        sb.add(lat0 + 0.01, lon0, 1200, 80, Double.NaN, t + 1000);
        ok(sb.distance == 0 && sb.rejected == 1, "reject poor accuracy");
        // teleport spike rejected
        sb.add(lat0 + 0.05, lon0, 1000, 5, Double.NaN, t + 2000);
        ok(sb.distance == 0, "reject speed spike");
        // determinism (replay)
        TrackStats a1 = new TrackStats(), a2 = new TrackStats();
        Random r1 = new Random(3);
        double[][] pts = new double[500][3];
        for (int i = 0; i < 500; i++) pts[i] = new double[]{lat0 + i * 1.2 / 111195.0, lon0, 2000 + i * 0.3 + r1.nextGaussian() * 4};
        for (int i = 0; i < 500; i++) a1.add(pts[i][0], pts[i][1], pts[i][2], 5, Double.NaN, t + i * 1000L);
        for (int i = 0; i < 500; i++) a2.add(pts[i][0], pts[i][1], pts[i][2], 5, Double.NaN, t + i * 1000L);
        ok(a1.ascent == a2.ascent && a1.distance == a2.distance, "deterministic replay");
    }
    static void gpx() {
        String x = "<?xml version='1.0'?><gpx xmlns='http://www.topografix.com/GPX/1/1'><metadata><name>Test &amp; Go</name></metadata>"
                + "<wpt lat=\"35.95\" lon=\"52.11\"><ele>5609</ele><name><![CDATA[قله دماوند]]></name></wpt>"
                + "<trk><name>T1</name><trkseg><trkpt lat=\"35.1\" lon=\"51.1\"><ele>1000.5</ele><time>2024-05-01T10:20:30Z</time></trkpt>"
                + "<trkpt lon='51.2' lat='35.2'/><!-- c --></trkseg><trkseg></trkseg></trk>"
                + "<rte><name>R</name><rtept lat=\"1\" lon=\"2\"/><rtept lat=\"3\" lon=\"4\"><ele>9</ele></rtept></rte></gpx>";
        Gpx.Data d = Gpx.parse(x);
        ok("Test & Go".equals(d.name), "meta name " + d.name);
        ok(d.waypoints.size() == 1 && "قله دماوند".equals(d.waypoints.get(0).name), "wpt cdata name");
        ok(d.tracks.size() == 1 && d.tracks.get(0).segs.size() == 1 && d.tracks.get(0).segs.get(0).size() == 2, "trk segs");
        Pt p0 = d.tracks.get(0).segs.get(0).get(0);
        near(p0.ele, 1000.5, 1e-9, "ele"); ok(p0.t == 1714558830000L, "time " + p0.t);
        near(d.tracks.get(0).segs.get(0).get(1).lat, 35.2, 1e-12, "single-quoted reordered attrs");
        ok(d.routes.size() == 1 && d.routes.get(0).segs.get(0).size() == 2, "route");
        ok(d.allPoints().size() == 4, "allPoints");
        ok(Gpx.parseTime("2024-05-01T13:50:30.500+03:30") == 1714558830500L, "offset time");
        // write -> parse round trip
        List<Pt> seg = new ArrayList<>();
        for (int i = 0; i < 10; i++) seg.add(new Pt(35 + i * 0.001, 51, 2000 + i, 1714558830000L + i * 1000));
        List<Pt> w = new ArrayList<>(); Pt wp = new Pt(35, 51); wp.name = "<چشمه>"; w.add(wp);
        String out = Gpx.write("قله توچال", "desc", Collections.singletonList(seg), w);
        Gpx.Data d2 = Gpx.parse(out);
        ok(d2.tracks.get(0).segs.get(0).size() == 10, "rt count");
        Pt q = d2.tracks.get(0).segs.get(0).get(9);
        near(q.lat, 35.009, 1e-7, "rt lat"); near(q.ele, 2009, 0.05, "rt ele"); ok(q.t == 1714558839000L, "rt time");
        ok("<چشمه>".equals(d2.waypoints.get(0).name), "rt escaped name");
        ok("قله توچال".equals(d2.bestName()), "rt name");
    }
    static void sun() {
        // Tehran, 2026-06-21, IRST = UTC+3:30 (no DST): sunrise ~04:48, sunset ~19:23 local
        double[] rs = Sun.riseSet(2026, 6, 21, 35.6892, 51.3890);
        near(rs[0] + 210, 4 * 60 + 48, 8, "tehran sunrise");
        near(rs[1] + 210, 19 * 60 + 23, 8, "tehran sunset");
        double[] eq = Sun.riseSet(2026, 3, 20, 0, 0);
        near(eq[0], 6 * 60 - 4, 12, "equator equinox sunrise");
        ok(Double.isNaN(Sun.riseSet(2026, 6, 21, 80, 0)[0]), "polar day");
    }
    static void tiles() {
        ok(TileMath.tx(0, 1) == 1 && TileMath.ty(0.0001, 1) == 0, "tile basic");
        ok(TileMath.tx(51.389, 12) == 2632 && TileMath.ty(35.6892, 12) == 1612, "tehran z12 " + TileMath.tx(51.389, 12) + "," + TileMath.ty(35.6892, 12));
        ok(TileMath.count(35.8, 35.7, 51.5, 51.3, 10, 10) >= 1, "count");
        near(TileMath.lat(TileMath.y(35.5)), 35.5, 1e-9, "merc rt");
    }
    static void contours() {
        double[][] f = Contours.field(40, 30, 0.12, 5);
        int segs = 0;
        for (int k = 1; k < 10; k++) segs += Contours.iso(f, k / 10.0).length / 4;
        ok(segs > 50, "contours produce segments " + segs);
        ok(Contours.fbm(1.3, 2.7, 9) == Contours.fbm(1.3, 2.7, 9), "noise deterministic");
    }
    static void sos() {
        String s = SosText.build("sos", 35.955278, 52.110000, 5609, 8, 1714558830000L, 1714558830000L + 300000, 210);
        ok(s.contains("35.955278, 52.110000") && s.contains("35°57'19.0\"N") && s.contains("maps.google.com/?q=35.955278,52.110000") && s.contains("geo:") && s.contains("5 دقیقه پیش"), "sos text\n" + s);
        ok(SosText.build("sos", Double.NaN, 0, 0, 0, 0, 0, 0).contains("در دسترس نیست"), "sos no fix");
    }
    static void morse() {
        long[] m = Morse.sos(200);
        ok(m.length == 18, "morse len " + m.length);
        ok(m[0] == 200 && m[5] == 600 && m[6] == 600 && m[17] == 1400, "morse timing " + Arrays.toString(m));
    }
}

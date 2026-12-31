import com.sivr.radpa.core.*;
import java.util.*;

/** Host-JVM tests for Phase-2 pure logic: stats, checklists, weather JSON, wind chill, fall detection, baro, sun twilight, GPX waypoints. */
public class Phase2Test {
    static int pass, fail;
    static void ok(boolean c, String m) { if (c) pass++; else { fail++; System.out.println("FAIL: " + m); } }
    static void near(double a, double b, double tol, String m) { ok(Math.abs(a - b) <= tol, m + " got=" + a + " want=" + b); }

    public static void main(String[] a) {
        stats(); peakKey(); checklists(); json(); weather(); windChill(); fall(); baro(); twilight(); gpxWpt();
        System.out.println("phase2 tests passed=" + pass + " failed=" + fail);
        if (fail > 0) System.exit(1);
    }
    static final int OFF = 210;
    static long jms(int y, int m, int d) { return Jalali.toMillis(y, m, d, 9, 0, OFF); }

    static void stats() {
        List<Stats.Trip> t = new ArrayList<>();
        t.add(new Stats.Trip(1, jms(1405, 9, 5), 12000, 1100, 3964, 5 * 3600000L, 6 * 3600000L, "قله توچال از دربند"));
        t.add(new Stats.Trip(2, jms(1405, 9, 20), 8000, 700, 2800, 3 * 3600000L, 4 * 3600000L, "قلهٔ دارآباد"));
        t.add(new Stats.Trip(3, jms(1405, 6, 1), 24000, 2400, 5609, 14 * 3600000L, 30 * 3600000L, "دماوند - جبهه جنوبی"));
        t.add(new Stats.Trip(4, jms(1404, 11, 10), 10000, 900, 3800, 4 * 3600000L, 5 * 3600000L, "توچال"));
        t.add(new Stats.Trip(5, jms(1403, 2, 2), 5000, 300, Double.NaN, 0, 0, "")); // manual entry, no altitude, no name
        long now = Jalali.toMillis(1405, 9, 25, 23, 0, OFF);
        Stats.Result r = Stats.compute(t, OFF, now, 12);
        ok(r.count == 5, "count");
        near(r.dist, 59000, 1e-6, "total dist"); near(r.asc, 5400, 1e-6, "total asc");
        ok(r.longestDist.id == 3, "longest distance");
        ok(r.longestDur.id == 3, "longest duration");
        ok(r.highest.id == 3 && r.highest.maxEle == 5609, "highest");
        ok(r.months.size() == 12, "12 month buckets " + r.months.size());
        Stats.Bucket last = r.months.get(11);
        ok(last.jy == 1405 && last.jm == 9 && last.count == 2, "current month bucket");
        near(last.dist, 20000, 1e-6, "azar km"); near(last.asc, 1800, 1e-6, "azar asc");
        Stats.Bucket first = r.months.get(0);
        ok(first.jy == 1404 && first.jm == 10 && first.count == 0, "first bucket = dey 1404 (gap filled) " + first.jy + "/" + first.jm);
        ok(r.months.get(1).jm == 11 && r.months.get(1).count == 1, "bahman 1404");
        ok(r.years.size() == 3 && r.years.get(0).jy == 1403 && r.years.get(2).jy == 1405, "years 1403..1405");
        near(r.years.get(2).dist, 44000, 1e-6, "1405 km"); ok(r.years.get(1).count == 1, "1404 count");
        // peaks: توچال twice (best 3964 on trip 1), دماوند, دارآباد; unnamed skipped
        ok(r.peaks.size() == 3, "3 peaks " + r.peaks.size());
        ok(r.peaks.get(0).name.equals("دماوند") && r.peaks.get(0).bestEle == 5609, "top peak damavand " + r.peaks.get(0).name);
        Stats.Peak toch = null; for (Stats.Peak p : r.peaks) if (p.name.equals("توچال")) toch = p;
        ok(toch != null && toch.count == 2 && toch.bestEle == 3964 && toch.tripId == 1, "tochal count/best");
        ok(Stats.compute(new ArrayList<>(), OFF, now, 12).years.isEmpty(), "empty logbook");
        // month boundary in local time: 23:50 on 30 Azar (local) belongs to Azar even though UTC is earlier/later
        List<Stats.Trip> b = new ArrayList<>();
        b.add(new Stats.Trip(9, Jalali.toMillis(1405, 9, 30, 23, 50, OFF), 1000, 10, 100, 1, 1, "x"));
        Stats.Result rb = Stats.compute(b, OFF, Jalali.toMillis(1405, 10, 2, 10, 0, OFF), 2);
        ok(rb.months.get(0).jm == 9 && rb.months.get(0).count == 1 && rb.months.get(1).count == 0, "local month boundary");
    }
    static void peakKey() {
        ok("توچال".equals(Stats.peakKey("قله توچال از دربند")), "pk 1");
        ok("توچال".equals(Stats.peakKey("  قلهٔ   توچال ")), "pk 2");
        ok("علم‌کوه".equals(Stats.peakKey("علم‌کوه (گردهٔ آلمان‌ها)").replace(' ', '\u200c')) || "علم کوه".equals(Stats.peakKey("علم‌کوه (گردهٔ آلمان‌ها)")), "pk zwnj " + Stats.peakKey("علم‌کوه (گردهٔ آلمان‌ها)"));
        ok("سبلان".equals(Stats.peakKey("قله سبلان")) && "كلكچال".replace('ك', 'ک').equals(Stats.peakKey("كلكچال")), "pk arabic kaf");
        ok(Stats.peakKey("  ") == null && Stats.peakKey(null) == null, "pk empty");
    }
    static void checklists() {
        ok(Checklists.TEMPLATES.length == 4, "4 templates");
        String[] names = {"هایک یک‌روزه", "زمستانی", "چندروزه", "دماوند"};
        for (int i = 0; i < 4; i++) ok(Checklists.TEMPLATES[i].name.equals(names[i]), "template name " + i);
        for (Checklists.Template t : Checklists.TEMPLATES) {
            ok(t.cats.length >= 4, t.id + " has >=4 categories");
            ok(t.itemCount() >= 25, t.id + " has >=25 items: " + t.itemCount());
            Set<String> seen = new HashSet<>();
            for (String[] c : t.cats) {
                ok(c.length >= 3, t.id + "/" + c[0] + " has >=2 items");
                for (int k = 1; k < c.length; k++) { ok(seen.add(c[k]), t.id + " duplicate item " + c[k]); ok(!c[k].trim().isEmpty() && c[k].equals(c[k].trim()), "clean item"); }
            }
        }
        boolean cramp = false; for (String[] c : Checklists.byId("winter").cats) for (String s : c) if (s.contains("کرامپون")) cramp = true;
        ok(cramp, "winter has crampons");
        boolean accl = false; for (String[] c : Checklists.byId("damavand").cats) for (String s : c) if (s.contains("هم‌هوایی")) accl = true;
        ok(accl, "damavand has acclimatisation");
        ok(Checklists.byId("nope") == null, "unknown id");
    }
    static void json() {
        Object o = Json.parse("{\"a\":[1,2.5,-3e2,null],\"b\":{\"c\":\"x\\\"y\\u0041\"},\"t\":true,\"f\":false}");
        double[] n = Json.nums(Json.arr(o, "a"));
        ok(n.length == 4 && n[0] == 1 && n[1] == 2.5 && n[2] == -300 && Double.isNaN(n[3]), "json nums");
        ok("x\"yA".equals(Json.str(Json.obj(o, "b"), "c")), "json string escapes");
        boolean threw = false; try { Json.parse("{\"a\":1"); } catch (Exception e) { threw = true; } ok(threw, "json truncated throws");
    }
    static String sampleForecast() {
        // Open-Meteo shape (timeformat=unixtime, timezone=auto): 48 h starting 2026-12-16 00:00 Tehran (UTC+3:30) = 2026-12-15T20:30Z
        long t0 = 1797366600L;
        StringBuilder time = new StringBuilder(), temp = new StringBuilder(), pr = new StringBuilder(), ws = new StringBuilder(), wg = new StringBuilder(),
                fl = new StringBuilder(), cc = new StringBuilder(), wc = new StringBuilder(), pop = new StringBuilder(), sn = new StringBuilder(), wd = new StringBuilder();
        for (int i = 0; i < 48; i++) {
            String sep = i == 0 ? "" : ",";
            time.append(sep).append(t0 + i * 3600L);
            temp.append(sep).append(i < 24 ? String.format(Locale.US, "%.1f", -12 + i * 0.25) : "-20.0");
            pr.append(sep).append(i == 30 ? "2.4" : "0.0");
            ws.append(sep).append(i < 24 ? "20.0" : "45.0");
            wg.append(sep).append(i == 40 ? "88.0" : i < 24 ? "35.0" : "60.0");
            fl.append(sep).append(i == 5 ? "null" : "3100");
            cc.append(sep).append(i < 24 ? "10" : "90");
            wc.append(sep).append(i == 30 ? "73" : i < 24 ? "1" : "3");
            pop.append(sep).append("null");
            sn.append(sep).append(i == 30 ? "1.68" : "0.00");
            wd.append(sep).append("315");
        }
        return "{\"latitude\":35.95,\"longitude\":52.125,\"generationtime_ms\":0.5,\"utc_offset_seconds\":12600,\"timezone\":\"Asia/Tehran\",\"timezone_abbreviation\":\"GMT+3:30\",\"elevation\":5610.0," +
                "\"hourly_units\":{\"time\":\"unixtime\",\"temperature_2m\":\"°C\"},\"hourly\":{\"time\":[" + time + "],\"temperature_2m\":[" + temp + "],\"precipitation\":[" + pr +
                "],\"precipitation_probability\":[" + pop + "],\"snowfall\":[" + sn + "],\"wind_speed_10m\":[" + ws + "],\"wind_gusts_10m\":[" + wg + "],\"wind_direction_10m\":[" + wd +
                "],\"freezing_level_height\":[" + fl + "],\"cloud_cover\":[" + cc + "],\"weather_code\":[" + wc + "]}}";
    }
    static void weather() {
        String u = Weather.url(35.9553, 52.11, 5609, 7);
        ok(u.contains("latitude=35.9553") && u.contains("longitude=52.1100") && u.contains("elevation=5609") && u.contains("freezing_level_height")
                && u.contains("wind_gusts_10m") && u.contains("forecast_days=7") && u.contains("timeformat=unixtime"), "url " + u);
        ok(!Weather.url(35, 52, Double.NaN, 3).contains("elevation="), "no elevation param when unknown");
        ok(Weather.key(35.9553, 52.11, 5609).equals("35.96,52.11,5600"), "cache key " + Weather.key(35.9553, 52.11, 5609));
        Weather.Forecast f = Weather.parse(sampleForecast());
        ok(f.error == null, "no error");
        ok(f.hours.size() == 48 && f.days.size() == 2, "48 h / 2 days: " + f.hours.size() + "/" + f.days.size());
        ok(f.utcOffsetSec == 12600 && "Asia/Tehran".equals(f.tz), "tz");
        near(f.gridEle, 5610, 1e-9, "elevation");
        Weather.Day d0 = f.days.get(0), d1 = f.days.get(1);
        ok(d0.y == 2026 && d0.m == 12 && d0.d == 16 && d0.hours.size() == 24, "day0 date " + d0.y + "-" + d0.m + "-" + d0.d);
        ok(d0.t == 1797366600000L, "day0 local midnight");
        near(d0.tMin, -12, 1e-9, "tmin"); near(d0.tMax, -6.25, 0.06, "tmax");
        near(d1.gustMax, 88, 1e-9, "gust max"); near(d1.precip, 2.4, 1e-9, "precip sum"); near(d1.snow, 1.68, 1e-9, "snow sum");
        ok(Double.isNaN(f.hours.get(5).freeze) && d0.freezeMin == 3100, "null freezing level tolerated");
        ok(Double.isNaN(f.hours.get(0).pop) && Double.isNaN(d0.popMax), "null probabilities");
        ok(d1.code == 73 && d0.code == 1, "most significant code " + d1.code);
        near(f.hours.get(30).chill, Weather.windChill(-20, 45), 1e-9, "hourly wind chill");
        ok(d1.chillMin < -30, "day1 chill " + d1.chillMin);
        ok(Weather.hazard(d1) == 2 && Weather.hazard(d0) <= 1, "hazard levels " + Weather.hazard(d0) + "," + Weather.hazard(d1));
        ok(Weather.codeFa(73).equals("برف") && Weather.codeFa(95).equals("رعد و برق"), "codes fa");
        ok(Weather.dirFa(315).equals("شمال‌غرب") && Weather.dirFa(0).equals("شمال") && Weather.dirFa(350).equals("شمال"), "dir fa");
        Weather.Forecast e = Weather.parse("{\"error\":true,\"reason\":\"Daily API request limit exceeded.\"}");
        ok(e.error != null && e.error.contains("limit") && e.hours.isEmpty(), "error object");
        ok(Weather.parse("<html>").error != null, "garbage");
    }
    static void windChill() {
        near(Weather.windChill(-10, 30), -19.5, 0.1, "wc -10/30 (EC table -20)");
        near(Weather.windChill(-20, 50), -35.4, 0.2, "wc -20/50 (EC table -35)");
        near(Weather.windChill(0, 10), -3.3, 0.1, "wc 0/10");
        ok(Weather.windChill(15, 40) == 15, "warm → air temp");
        ok(Weather.windChill(-5, 3) == -5, "calm → air temp");
        ok(Double.isNaN(Weather.windChill(Double.NaN, 10)), "nan");
        ok(Weather.windChill(-5, Double.NaN) == -5, "unknown wind");
    }
    static void fall() {
        Random r = new Random(11);
        double g = FallLogic.G;
        // 1) 30 min of walking (2 Hz gait, ±3 m/s²), GPS moving → nothing
        FallLogic f = new FallLogic();
        long t = 0; f.reset(0); int ev = 0;
        for (; t < 30 * 60000L; t += 40) {
            ev |= f.onAccel(t, g + 3 * Math.sin(2 * Math.PI * 2 * t / 1000.0) + r.nextGaussian() * 0.3);
            if (t % 1000 == 0) f.onFix(t, 35.9 + t / 1000.0 / 111195.0, 52.0, 5, 1.0);
            if (t % 5000 == 0) ev |= f.tick(t);
        }
        ok(ev == 0, "walking: no event");
        // 2) impact spike then lying still → IMPACT ≈ settle + still after spike
        f = new FallLogic(); f.reset(0);
        long hit = 60000, fired = -1;
        for (t = 0; t < 120000; t += 40) {
            double m;
            if (t < hit) m = g + 3 * Math.sin(2 * Math.PI * 2 * t / 1000.0);
            else if (t < hit + 200) m = 4.2 * g;
            else if (t < hit + 1200) m = g + r.nextGaussian() * 6; // bouncing
            else m = g + r.nextGaussian() * 0.1;
            if (f.onAccel(t, m) == FallLogic.IMPACT && fired < 0) fired = t;
        }
        ok(fired > hit + 16000 && fired < hit + 17500, "impact fired at " + fired);
        // 3) spike (phone bumped / jump) then normal walking → nothing
        f = new FallLogic(); f.reset(0); ev = 0;
        for (t = 0; t < 60000; t += 40) {
            double m = (t >= 20000 && t < 20120) ? 3.6 * g : g + 3 * Math.sin(2 * Math.PI * 2 * t / 1000.0) + r.nextGaussian() * 0.3;
            ev |= f.onAccel(t, m);
        }
        ok(ev == 0, "spike then walking: no event");
        // 4) spike below threshold (2.5 g) then still → nothing
        f = new FallLogic(); f.reset(0); ev = 0;
        for (t = 0; t < 40000; t += 40) ev |= f.onAccel(t, t >= 5000 && t < 5100 ? 2.5 * g : g + r.nextGaussian() * 0.05);
        ok(ev == 0, "2.5 g: no impact");
        // 5) vehicle guard: driving at 20 m/s, pothole spike then still → ignored
        f = new FallLogic(); f.reset(0); ev = 0;
        for (t = 0; t < 40000; t += 40) {
            if (t % 1000 == 0) f.onFix(t, 35.9 + t * 0.02 / 111195.0, 52.0, 5, 20);
            ev |= f.onAccel(t, t >= 10000 && t < 10100 ? 4 * g : g + r.nextGaussian() * 0.05);
        }
        ok(ev == 0, "vehicle guard");
        // 6) inactivity: still phone, no GPS movement → INACTIVITY at ~10 min, then re-armed
        f = new FallLogic(); f.reset(0);
        long first = -1, second = -1;
        for (t = 0; t < 25 * 60000L; t += 40) {
            f.onAccel(t, g + r.nextGaussian() * 0.05);
            if (t % 1000 == 0) f.onFix(t, 35.9 + r.nextGaussian() * 3 / 111195.0, 52.0, 6, 0.2);
            if (t % 5000 == 0) { int e = f.tick(t); if (e == FallLogic.INACTIVITY) { if (first < 0) first = t; else if (second < 0) second = t; } }
        }
        ok(first >= 10 * 60000L && first <= 10 * 60000L + 5000, "inactivity at 10 min: " + first);
        ok(second >= 20 * 60000L && second <= 20 * 60000L + 5000, "re-armed: " + second);
        // 7) configurable minutes and disable switches
        f = new FallLogic(); f.inactivityMs = 3 * 60000L; f.reset(0); first = -1;
        for (t = 0; t < 5 * 60000L; t += 1000) { f.onAccel(t, g); if (f.tick(t) == FallLogic.INACTIVITY && first < 0) first = t; }
        ok(first == 3 * 60000L, "3 min setting " + first);
        f = new FallLogic(); f.inactivityOn = false; f.impactOn = false; f.reset(0); ev = 0;
        for (t = 0; t < 15 * 60000L; t += 40) { ev |= f.onAccel(t, t == 1000 ? 5 * g : g); ev |= f.tick(t); }
        ok(ev == 0, "both disabled");
        // 8) GPS movement alone (phone very still on a chest strap) keeps inactivity away
        f = new FallLogic(); f.reset(0); ev = 0;
        for (t = 0; t < 30 * 60000L; t += 1000) { f.onAccel(t, g); f.onFix(t, 35.9 + t / 1000.0 * 0.8 / 111195.0, 52, 5, 0.8); ev |= f.tick(t); }
        ok(ev == 0, "gps movement resets inactivity");
    }
    static void baro() {
        near(Baro.altitude(1013.25, 1013.25), 0, 1e-9, "baro sea level");
        near(Baro.altitude(898.76, 1013.25), 1000, 3, "baro 1000 m ISA");
        double p0 = Baro.seaLevel(780.0, 2200);
        near(Baro.altitude(780.0, p0), 2200, 1e-6, "baro calibration round trip");
        near(Baro.angDiff(350, 10), 20, 1e-9, "angdiff wrap"); near(Baro.angDiff(10, 350), -20, 1e-9, "angdiff neg");
        near(Baro.angLowPass(359, 1, 0.5), 0, 1e-9, "circular low pass");
        near(Baro.angLowPass(Double.NaN, 370, 0.5), 10, 1e-9, "low pass init");
    }
    static void twilight() {
        double[] rs = Sun.riseSet(2026, 12, 16, 35.6892, 51.3890);
        double[] cv = Sun.riseSet(2026, 12, 16, 35.6892, 51.3890, Sun.CIVIL);
        double dawnLead = rs[0] - cv[0], duskLag = cv[1] - rs[1];
        ok(dawnLead > 24 && dawnLead < 34, "civil dawn lead " + dawnLead);
        ok(duskLag > 24 && duskLag < 34, "civil dusk lag " + duskLag);
        // Tehran 16 Dec: sunrise ≈ 07:05, sunset ≈ 16:56 IRST
        near(rs[0] + 210, 7 * 60 + 5, 8, "tehran dec sunrise"); near(rs[1] + 210, 16 * 60 + 56, 8, "tehran dec sunset");
        near(Sun.dip(5600), 2.19, 0.05, "dip at 5600 m");
        double[] pk = Sun.riseSet(2026, 12, 16, 35.955, 52.11, Sun.OFFICIAL + Sun.dip(3000));
        double[] base = Sun.riseSet(2026, 12, 16, 35.955, 52.11);
        ok(pk[0] < base[0] && pk[1] > base[1], "peak sees longer day");
    }
    static void gpxWpt() {
        List<Pt> w = new ArrayList<>();
        String[] kinds = WptKind.IDS;
        for (int i = 0; i < kinds.length; i++) { Pt p = new Pt(35 + i * 0.01, 51, 2000 + i, 1714558830000L); p.name = "n" + i; p.kind = kinds[i]; p.desc = i == 0 ? "آب خنک & زلال" : null; w.add(p); }
        String out = Gpx.write("x", null, new ArrayList<>(), w);
        Gpx.Data d = Gpx.parse(out);
        ok(d.waypoints.size() == 6, "wpt count");
        for (int i = 0; i < kinds.length; i++) ok(kinds[i].equals(d.waypoints.get(i).kind), "kind rt " + kinds[i] + " got " + d.waypoints.get(i).kind);
        ok("آب خنک & زلال".equals(d.waypoints.get(0).desc), "desc rt");
        near(d.waypoints.get(3).ele, 2003, 0.05, "wpt ele");
        // foreign GPX (Garmin/Wikiloc style)
        String x = "<gpx><wpt lat='1' lon='2'><name>Spring A</name><sym>Drinking Water</sym></wpt>"
                + "<wpt lat='1' lon='2'><name>Hut</name><type>Refuge</type><sym>Building</sym></wpt>"
                + "<wpt lat='1' lon='2'><name>چشمهٔ پیازچال</name></wpt>"
                + "<wpt lat='1' lon='2'><name>x</name><cmt>note</cmt><sym>Flag, Red</sym></wpt>"
                + "<wpt lat='1' lon='2'><name>Cliff</name><type>Waypoint</type><sym>Danger Area</sym></wpt></gpx>";
        Gpx.Data e = Gpx.parse(x);
        ok("spring".equals(e.waypoints.get(0).kind), "sym water → spring");
        ok("shelter".equals(e.waypoints.get(1).kind), "refuge → shelter");
        ok("spring".equals(e.waypoints.get(2).kind), "persian name → spring");
        ok("other".equals(e.waypoints.get(3).kind) && "note".equals(e.waypoints.get(3).desc), "other + cmt");
        ok("danger".equals(e.waypoints.get(4).kind), "type waypoint + sym danger → danger, got " + e.waypoints.get(4).kind);
        ok(WptKind.fa("camp").equals("جای کمپ") && WptKind.index("generic") == 5, "kind fa / legacy");
    }
}

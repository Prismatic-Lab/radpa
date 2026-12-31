import com.sivr.radpa.core.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Host-JVM tests for Phase-3 pure logic: peaks JSON, training plan generator, Toman formatting/totals, backup manifest & prefs round-trip. */
public class Phase3Test {
    static int pass, fail;
    static void ok(boolean c, String m) { if (c) pass++; else { fail++; System.out.println("FAIL: " + m); } }
    static final int OFF = 210;
    static long jms(int y, int m, int d) { return Jalali.toMillis(y, m, d, 9, 0, OFF); }

    public static void main(String[] a) throws Exception {
        peaks(); search(); training(); money(); backup();
        System.out.println("phase3 tests passed=" + pass + " failed=" + fail);
        if (fail > 0) System.exit(1);
    }

    static Peaks.Library lib;
    static void peaks() throws Exception {
        String js = new String(Files.readAllBytes(Paths.get("assets/peaks/iran_peaks.json")), StandardCharsets.UTF_8);
        lib = Peaks.parse(js);
        List<String> errs = Peaks.validate(lib);
        for (String e : errs) System.out.println("  peak data: " + e);
        ok(errs.isEmpty(), "peak JSON validates (" + errs.size() + " problems)");
        ok(lib.peaks.size() >= 25 && lib.peaks.size() <= 35, "25–35 peaks: " + lib.peaks.size());
        for (Peaks.Peak p : lib.peaks) {
            ok(Peaks.inIran(p.lat, p.lon), p.key + " in Iran bbox");
            ok(p.ele >= 2000 && p.ele <= 5700, p.key + " plausible elevation " + p.ele);
            ok(p.eleSources.size() >= 1 && !p.sources.isEmpty(), p.key + " has sources");
        }
        Peaks.Peak d = lib.byKey("damavand");
        ok(d != null && d.ele == 5610 && d.id == 1, "damavand 5610 m");
        ok(d != null && Math.abs(d.lat - 35.954) < 0.01 && Math.abs(d.lon - 52.110) < 0.01, "damavand summit coords");
        ok(d != null && d.disputed() && d.eleMax == 5671, "damavand disputed 5609–5671");
        boolean bargah = false;
        for (Peaks.Shelter s : d.shelters) if (s.name.contains("بارگاه سوم") && s.ele > 4100 && s.ele < 4300) bargah = true;
        ok(bargah, "bargah sevom ~4200 m");
        Peaks.Peak t = lib.byKey("tochal");
        ok(t != null && t.ele == 3964 && t.routes.size() >= 3 && t.shelters.size() >= 4, "tochal routes/shelters");
        ok(lib.byKey("sabalan").ele == 4811 && !lib.byKey("sabalan").disputed(), "sabalan 4811 agreed");
        ok(lib.byKey("alamkuh").ele > 4800 && lib.byKey("alamkuh").ele < 4860, "alam-kuh 48xx");
        // highest first
        List<Peaks.Peak> byEle = Peaks.filter(lib.peaks, "", null, Peaks.SORT_ELE);
        ok(byEle.get(0).key.equals("damavand"), "sorted by elevation: damavand first");
        for (int i = 1; i < byEle.size(); i++) ok(byEle.get(i - 1).ele >= byEle.get(i).ele, "elevation order " + i);
        // broken data is caught
        Peaks.Library bad = Peaks.parse("{\"checked\":\"x\",\"disclaimer\":\"d\",\"peaks\":[{\"id\":1,\"key\":\"x\",\"fa\":\"ایکس\",\"en\":\"X\",\"ele\":9000,\"eleMin\":9000,\"eleMax\":9000,\"lat\":48.8,\"lon\":2.3,\"eleSources\":{\"a\":9000},\"sources\":[\"http://x\"],\"checked\":\"x\"}]}");
        List<String> be = Peaks.validate(bad);
        ok(be.size() >= 3, "validator catches bbox/elevation/url: " + be);
    }
    static void search() {
        ok(Peaks.norm("قلهٔ توچال").equals(Peaks.norm("توچال")), "norm strips «قله»");
        ok(Peaks.norm("علم‌کوه").equals(Peaks.norm("علم كوه")), "norm ZWNJ/space/Arabic kaf");
        ok(Peaks.norm("دارآباد").equals(Peaks.norm("داراباد")), "norm آ → ا");
        ok(Peaks.norm("سبلان").equals(Peaks.norm("سبلان")), "norm stable");
        List<Peaks.Peak> r = Peaks.filter(lib.peaks, "علم كوه", null, 0);
        ok(r.size() == 1 && r.get(0).key.equals("alamkuh"), "search Arabic-kaf Alam Kuh");
        ok(Peaks.filter(lib.peaks, "damav", null, 0).size() == 1, "search English");
        ok(Peaks.filter(lib.peaks, "قله دماوند", null, 0).size() == 1, "search with «قله»");
        List<Peaks.Peak> teh = Peaks.filter(lib.peaks, "", "تهران", Peaks.SORT_NAME);
        ok(teh.size() >= 5, "Tehran province peaks " + teh.size());
        for (Peaks.Peak p : teh) ok(Peaks.provincesOf(p).contains("تهران"), "province filter " + p.key);
        List<String> provs = Peaks.provinces(lib.peaks);
        ok(provs.contains("مازندران") && provs.contains("قزوین") && provs.contains("کرمان"), "province list splits «/»");
        ok(Peaks.filter(lib.peaks, "zzzz", null, 0).isEmpty(), "no match");
    }
    static void training() {
        // Damavand, beginner, 16 weeks
        Training.Plan p = Training.generate(5610, Training.BEGINNER, 16);
        ok(p.weeks == 16 && p.weekList.size() == 16, "16 weeks");
        ok(p.highAltitude, "damavand is high altitude");
        ok(Training.TAPER.equals(p.weekList.get(15).phase), "last week taper");
        ok(Training.BASE.equals(p.weekList.get(0).phase), "first week base");
        boolean hasAcclim = false, advAcclim = false;
        for (Training.Week w : p.weekList) {
            ok(w.sessions.size() == 7, "7 days in week " + w.index);
            int rest = 0; for (Training.Session s : w.sessions) if (!s.training()) rest++;
            ok(rest >= 1, "≥1 rest day week " + w.index);
            for (Training.Session s : w.sessions) { if (Training.ACCLIM.equals(s.kind)) hasAcclim = true; ok(s.week == w.index && s.day >= 0 && s.day <= 6, "session index"); }
        }
        for (String s : p.advice) if (s.contains("هم‌هوایی")) advAcclim = true;
        ok(hasAcclim && advAcclim, "acclimatization sessions + advice for >4000 m");
        boolean physician = false; for (String s : p.advice) if (s.contains("پزشک")) physician = true;
        ok(physician, "physician safety note");
        // progressive pack load across non-recovery base/build/peak weeks
        double prev = 0; boolean mono = true;
        for (Training.Week w : p.weekList) {
            if (w.recovery || Training.TAPER.equals(w.phase)) continue;
            double k = w.maxPack(); if (k + 1e-9 < prev) mono = false; prev = k;
        }
        ok(mono, "pack load non-decreasing");
        ok(p.weekList.get(14).maxPack() > p.weekList.get(0).maxPack() + 4, "pack load grows by >4 kg");
        Training.Week last = p.weekList.get(15), peakWk = p.weekList.get(14);
        ok(last.minutes() < peakWk.minutes() * 0.8, "taper volume < 80% of peak week");
        ok(last.maxPack() < peakWk.maxPack(), "taper pack lighter");
        boolean recov = false; for (Training.Week w : p.weekList) if (w.recovery) { recov = true; ok(w.minutes() < p.weekList.get(w.index - 1).minutes(), "recovery week lighter " + w.index); }
        ok(recov, "has recovery weeks");
        // level differences
        Training.Plan adv = Training.generate(5610, Training.ADVANCED, 16);
        ok(adv.weekList.get(10).minutes() > p.weekList.get(10).minutes(), "advanced more volume");
        ok(adv.weekList.get(10).trainingDays() > p.weekList.get(10).trainingDays(), "advanced more days");
        // low peak: no acclimatization
        Training.Plan low = Training.generate(3964, Training.INTERMEDIATE, 8);
        ok(!low.highAltitude, "tochal not high altitude");
        for (Training.Week w : low.weekList) for (Training.Session s : w.sessions) ok(!Training.ACCLIM.equals(s.kind), "no acclim for 3964 m");
        // short notice
        Training.Plan sh = Training.generate(4811, Training.INTERMEDIATE, 2);
        ok(sh.shortNotice && sh.weekList.size() == 2, "short notice plan 2 weeks");
        Training.Plan one = Training.generate(4811, Training.INTERMEDIATE, 0);
        ok(one.weeks == 1 && one.weekList.size() == 1, "≥1 week");
        Training.Plan cap = Training.generate(4811, Training.BEGINNER, 40);
        ok(cap.weeks == Training.MAX_WEEKS && cap.capped, "capped at 24 weeks");
        ok(Training.weeksBetween(jms(1405, 9, 26), jms(1406, 2, 1)) == 17, "weeks between: " + Training.weeksBetween(jms(1405, 9, 26), jms(1406, 2, 1)));
        ok(Training.weeksBetween(jms(1405, 9, 26), jms(1405, 9, 20)) == 1, "past target → 1 week");
    }
    static void money() {
        ok(Money.format(1250000, false).equals("۱٬۲۵۰٬۰۰۰ تومان"), "toman format: " + Money.format(1250000, false));
        ok(Money.format(1250000, true).equals("۱۲٬۵۰۰٬۰۰۰ ریال"), "rial format");
        ok(Money.format(0, false).equals("۰ تومان"), "zero");
        ok(Money.parse("۱٬۲۵۰٬۰۰۰", false) == 1250000, "parse Persian digits + separators");
        ok(Money.parse("1,250,000", false) == 1250000, "parse Latin");
        ok(Money.parse("١٢٣", false) == 123, "parse Arabic-Indic");
        ok(Money.parse("12500005", true) == 1250001, "parse rial → toman rounded");
        ok(Money.parse("", false) == -1 && Money.parse("12a", false) == -1 && Money.parse("-5", false) == -1, "parse invalid");
        ok(Money.compact(850000, false).equals("۸۵۰ هزار"), "compact thousand: " + Money.compact(850000, false));
        ok(Money.compact(1200000, false).equals("۱٫۲ میلیون"), "compact million: " + Money.compact(1200000, false));
        ok(Money.compact(2000000000L, false).equals("۲ میلیارد"), "compact billion");
        List<Money.Expense> l = new ArrayList<>();
        Money.Expense e1 = new Money.Expense(jms(1405, 9, 5), 300000, "transport"); e1.tripId = 7; l.add(e1);
        Money.Expense e2 = new Money.Expense(jms(1405, 9, 6), 150000, "food"); e2.tripId = 7; l.add(e2);
        Money.Expense e3 = new Money.Expense(jms(1405, 8, 20), 4500000, "gear"); e3.gear = true; e3.gearName = "کفش"; l.add(e3);
        Money.Expense e4 = new Money.Expense(jms(1404, 12, 29), 200000, "lodging"); l.add(e4);
        Money.Expense e5 = new Money.Expense(jms(1405, 9, 25), 50000, "nonsense"); l.add(e5);
        ok(Money.total(l) == 5200000, "total");
        long[] bc = Money.byCategory(l);
        ok(bc[0] == 300000 && bc[1] == 150000 && bc[2] == 200000 && bc[3] == 4500000 && bc[5] == 50000, "by category (unknown → other)");
        ok(Money.tripTotal(l, 7) == 450000, "per-trip total");
        ok(Money.gearTotal(l) == 4500000, "gear inventory cost");
        ok(Money.inMonth(l, 1405, 9, OFF) == 500000, "month total azar");
        ok(Money.inYear(l, 1405, OFF) == 5000000 && Money.inYear(l, 1404, OFF) == 200000, "year totals");
        long[][] lm = Money.lastMonths(l, OFF, jms(1405, 9, 26), 12);
        ok(lm.length == 12 && lm[11][0] == 1405 && lm[11][1] == 9 && lm[11][2] == 500000, "last month bucket");
        ok(lm[10][1] == 8 && lm[10][2] == 4500000 && lm[8][0] == 1405 && lm[8][1] == 6, "aban bucket");
        ok(lm[0][0] == 1404 && lm[0][1] == 10, "12 months back = dey 1404");
        ok(lm[2][1] == 12 && lm[2][2] == 200000, "esfand 1404");
    }
    static void backup() {
        Backup.Manifest m = new Backup.Manifest();
        m.appVersionCode = 3; m.appVersionName = "0.3.0"; m.dbVersion = 3; m.createdMs = 1797000000123L; m.trips = 4; m.photos = 2; m.gpx = 1;
        m.entries.add(new Backup.Entry(Backup.DB, 123456)); m.entries.add(new Backup.Entry("files/photos/p_1.jpg", 9999));
        m.entries.add(new Backup.Entry("files/gpx/route \"1\".gpx", 50)); m.entries.add(new Backup.Entry(Backup.PREFS, 400));
        String js = Backup.toJson(m);
        Backup.Manifest r = Backup.parse(js);
        ok(Backup.FORMAT.equals(r.format) && r.formatVersion == 1 && r.appVersionCode == 3 && "0.3.0".equals(r.appVersionName), "manifest header round-trip");
        ok(r.dbVersion == 3 && r.createdMs == 1797000000123L && r.trips == 4 && r.photos == 2 && r.gpx == 1 && !r.tiles, "manifest fields round-trip");
        ok(r.entries.size() == 4 && r.entries.get(2).path.equals("files/gpx/route \"1\".gpx") && r.entries.get(0).size == 123456, "entries round-trip (escaped)");
        ok(r.bytes() == 123456 + 9999 + 50 + 400, "bytes");
        ok(Backup.check(r, 3) == null, "valid backup accepted");
        ok(Backup.check(r, 2) != null, "newer DB rejected by older app");
        Backup.Manifest old = Backup.parse(js.replace("\"dbVersion\":3", "\"dbVersion\":2"));
        ok(Backup.check(old, 3) == null, "older DB (v2) accepted → migrates");
        ok(Backup.check(Backup.parse("{\"format\":\"other\"}"), 3) != null, "foreign file rejected");
        ok(Backup.check(Backup.parse(js.replace("\"formatVersion\":1", "\"formatVersion\":9")), 3) != null, "future format rejected");
        Backup.Manifest ev = Backup.parse(js.replace("files/photos/p_1.jpg", "../../shared_prefs/x.xml"));
        ok(Backup.check(ev, 3) != null, "path traversal rejected");
        Backup.Manifest nodb = Backup.parse(js.replace(Backup.DB, "files/photos/db.jpg"));
        ok(Backup.check(nodb, 3) != null, "missing db rejected");
        ok(Backup.safePath("files/photos/a.jpg") && Backup.safePath(Backup.TILES) && !Backup.safePath("/data/x") && !Backup.safePath("files/photos/") &&
                !Backup.safePath("files/photos/a/b.jpg") && !Backup.safePath("db/other.db") && !Backup.safePath("files\\photos\\x"), "safePath rules");
        // prefs round-trip
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("map_src", "otm"); p.put("off_route_m", 50); p.put("fx_lat", Double.doubleToRawLongBits(35.95)); p.put("onboarded", true);
        p.put("f", 1.5f); p.put("q", "a\"b\\c\nd"); p.put("set", new HashSet<>(Arrays.asList("x", "y")));
        Map<String, Object> back = Backup.prefsFromJson(Backup.prefsToJson(p));
        ok("otm".equals(back.get("map_src")) && Integer.valueOf(50).equals(back.get("off_route_m")), "prefs string/int");
        ok(Long.valueOf(Double.doubleToRawLongBits(35.95)).equals(back.get("fx_lat")), "prefs long (64-bit exact)");
        ok(Boolean.TRUE.equals(back.get("onboarded")) && Float.valueOf(1.5f).equals(back.get("f")), "prefs bool/float");
        ok("a\"b\\c\nd".equals(back.get("q")), "prefs escaping");
        ok(back.get("set") instanceof Set && ((Set<?>) back.get("set")).size() == 2, "prefs set");
        ok(Backup.fileName(jms(1405, 9, 26), OFF).equals("radpa-1405-09-26.radpa"), "file name");
    }
}

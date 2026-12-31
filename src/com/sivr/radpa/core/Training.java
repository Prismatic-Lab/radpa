package com.sivr.radpa.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Progressive multi-week training plan for a target peak (Phase 3). Pure Java, host-tested.
 * Week runs Saturday (day 0) → Friday (day 6); the long pack hike sits on Friday (Iranian weekend).
 * Phases: پایه (base) → ساخت (build) → اوج (peak) → کاهش بار (taper, last week). Every 4th base/build week is a lighter recovery week
 * when the plan is ≥ 8 weeks. Pack load, long-hike duration/ascent, cardio minutes and hill reps ramp linearly to the peak phase.
 * Numbers are generic and deliberately conservative; the UI always shows the "consult a physician" note.
 */
public final class Training {
    private Training() {}
    public static final int BEGINNER = 0, INTERMEDIATE = 1, ADVANCED = 2;
    public static final String[] LEVELS = {"مبتدی", "متوسط", "حرفه‌ای"};
    public static final String CARDIO = "cardio", HILL = "hill", PACK = "pack", STRENGTH = "strength", MOBILITY = "mobility", REST = "rest", ACCLIM = "acclim";
    public static final String BASE = "base", BUILD = "build", PEAK = "peak", TAPER = "taper";
    public static final int MAX_WEEKS = 24;

    public static final class Session {
        public int week, day, minutes, ascent; public String kind, title, detail; public double packKg;
        public boolean training() { return !REST.equals(kind); }
    }
    public static final class Week {
        public int index; public String phase; public boolean recovery; public final List<Session> sessions = new ArrayList<>();
        public int minutes() { int m = 0; for (Session s : sessions) m += s.minutes; return m; }
        public double maxPack() { double m = 0; for (Session s : sessions) m = Math.max(m, s.packKg); return m; }
        public int trainingDays() { int n = 0; for (Session s : sessions) if (s.training()) n++; return n; }
    }
    public static final class Plan {
        public double targetEle; public int level, weeks; public boolean highAltitude, shortNotice, capped;
        public final List<Week> weekList = new ArrayList<>();
        public final List<String> advice = new ArrayList<>();
        public int sessionCount() { int n = 0; for (Week w : weekList) for (Session s : w.sessions) if (s.training()) n++; return n; }
    }

    public static String phaseFa(String p) {
        switch (p) { case BASE: return "پایه"; case BUILD: return "ساخت"; case PEAK: return "اوج"; default: return "کاهش بار"; }
    }
    public static String kindFa(String k) {
        switch (k) {
            case CARDIO: return "هوازی"; case HILL: return "شیب و پله"; case PACK: return "کوهپیمایی با کوله"; case STRENGTH: return "قدرتی و مرکزی";
            case MOBILITY: return "انعطاف"; case ACCLIM: return "هم‌هوایی"; default: return "استراحت";
        }
    }
    /** whole weeks from start to target (at least 1) */
    public static int weeksBetween(long startMs, long targetMs) {
        long days = Math.floorDiv(targetMs - startMs, 86400000L);
        return (int) Math.max(1, days / 7);
    }

    private static double lerp(double a, double b, double t) { return a + (b - a) * Math.max(0, Math.min(1, t)); }
    private static int r5(double v) { return (int) Math.round(v / 5.0) * 5; }
    private static double half(double kg) { return Math.round(kg * 2) / 2.0; }

    public static Plan generate(double targetEle, int level, int weeksAvailable) {
        level = Math.max(0, Math.min(2, level));
        Plan p = new Plan();
        p.targetEle = targetEle; p.level = level;
        p.capped = weeksAvailable > MAX_WEEKS;
        int n = Math.max(1, Math.min(MAX_WEEKS, weeksAvailable));
        p.weeks = n;
        p.highAltitude = targetEle > 4000;
        p.shortNotice = n < 4;
        double e = Math.max(0, Math.min(1, (targetEle - 2000) / 3600.0)); // 0 @ 2000 m … 1 @ 5600 m

        // phase lengths
        int taper = n >= 3 ? 1 : 0;
        int rest = n - taper;
        int peak = n >= 6 ? Math.max(1, Math.round(rest * 0.25f)) : (rest >= 2 ? 1 : 0);
        int build = n >= 4 ? Math.max(1, Math.round(rest * 0.4f)) : 0;
        int base = rest - peak - build;
        if (base < 0) { build += base; base = 0; }

        double packStart = new double[]{4, 6, 8}[level], packEnd = new double[]{10, 13, 16}[level] + 3 * e;
        double hikeStart = new double[]{120, 150, 180}[level], hikeEnd = new double[]{300, 360, 420}[level] * (0.7 + 0.3 * e);
        double ascStart = new double[]{400, 600, 800}[level], ascEnd = new double[]{1000, 1300, 1600}[level] * (0.6 + 0.4 * e);
        double cardioStart = new double[]{30, 40, 45}[level], cardioEnd = new double[]{45, 60, 75}[level];
        double repStart = new double[]{4, 6, 8}[level], repEnd = new double[]{8, 10, 14}[level];
        int strengthMin = new int[]{30, 40, 45}[level];
        int progWeeks = Math.max(1, base + build + peak - 1);

        for (int w = 0; w < n; w++) {
            Week wk = new Week(); wk.index = w;
            wk.phase = w < base ? BASE : w < base + build ? BUILD : w < base + build + peak ? PEAK : TAPER;
            if (n < 3 && w == n - 1 && n > 1) wk.phase = TAPER;
            boolean taperWk = TAPER.equals(wk.phase);
            wk.recovery = n >= 8 && !taperWk && !PEAK.equals(wk.phase) && (w + 1) % 4 == 0;
            double t = taperWk ? 0.5 : Math.min(1, w / (double) progWeeks);
            double vol = wk.recovery ? 0.7 : taperWk ? 0.5 : 1.0;
            double pack = taperWk ? packStart : half(lerp(packStart, packEnd, t) * (wk.recovery ? 0.75 : 1));
            int hike = r5(lerp(hikeStart, hikeEnd, t) * vol);
            int asc = (int) (Math.round(lerp(ascStart, ascEnd, t) * vol / 50.0) * 50);
            int cardio = r5(lerp(cardioStart, cardioEnd, t) * (taperWk ? 0.6 : wk.recovery ? 0.8 : 1));
            int reps = (int) Math.round(lerp(repStart, repEnd, t) * (wk.recovery ? 0.7 : 1));
            boolean hills = !BASE.equals(wk.phase) || level == ADVANCED;

            // Sat: zone-2 cardio
            add(wk, 0, CARDIO, "هوازی آرام (ناحیهٔ ۲)", cardio, 0, 0,
                    "پیاده‌روی تند، دوچرخه یا دوی آرام با شدتی که بتوانید هم‌زمان حرف بزنید. ضربان تقریباً ۶۰–۷۰٪ بیشینه.");
            // Sun: strength + core
            add(wk, 1, STRENGTH, "قدرتی پا و مرکز بدن", taperWk ? strengthMin - 15 : strengthMin, 0, 0,
                    "اسکوات، لانج، استپ‌آپ روی پله، ددلیفت سبک، بالا آمدن روی پنجه، پلانک و پلانک پهلو. " +
                            (taperWk ? "سبک و با تکرار کم؛ به خستگی نرسید." : "۳ ست × ۱۰–۱۵ تکرار؛ فرم درست مهم‌تر از وزنه است."));
            // Mon: hill / stair repeats (base: easy cardio)
            if (hills && !taperWk) add(wk, 2, HILL, "تکرار شیب یا پله", r5(reps * 4 + 20), 0, 0,
                    Fa.d(reps) + " بار ۳–۴ دقیقه بالا رفتن تند از شیب یا پله، پایین آمدن آرام برای استراحت. گرم‌کردن و سردکردن ۱۰ دقیقه‌ای.");
            else add(wk, 2, CARDIO, "هوازی آرام", r5(cardio * 0.8), 0, 0, "مثل شنبه، کمی کوتاه‌تر.");
            // Tue: rest / mobility
            add(wk, 3, level == BEGINNER ? REST : MOBILITY, level == BEGINNER ? "استراحت" : "انعطاف و حرکات کششی", level == BEGINNER ? 0 : 20, 0, 0,
                    level == BEGINNER ? "استراحت کامل یا پیاده‌روی کوتاه." : "کشش ران، همسترینگ، ساق، لگن و کمر؛ غلتک فومی.");
            // Wed: tempo / intervals (int+adv), mobility for beginners
            if (level == BEGINNER) add(wk, 4, MOBILITY, "انعطاف و تعادل", 20, 0, 0, "کشش‌ها، ایستادن روی یک پا، حرکات مچ پا.");
            else add(wk, 4, CARDIO, taperWk ? "هوازی کوتاه با چند شتاب" : "هوازی تمپو", r5(cardio * (taperWk ? 0.6 : 0.9)), 0, 0,
                    taperWk ? "۲۰–۳۰ دقیقه آرام با ۴–۵ شتاب کوتاه." : "۱۰ دقیقه گرم‌کردن، ۲۰–۳۰ دقیقه با شدت «کمی سخت»، ۱۰ دقیقه سردکردن.");
            // Thu: rest (beg/int) or strength (adv)
            if (level == ADVANCED && !taperWk) add(wk, 5, STRENGTH, "قدرتی تکمیلی و مرکز بدن", 30, 0, 0, "استپ‌آپ با کوله، اسکوات تک‌پا، پلانک‌ها.");
            else add(wk, 5, REST, "استراحت", 0, 0, 0, "استراحت پیش از برنامهٔ آخر هفته؛ آب کافی و خواب خوب.");
            // Fri: long pack hike / acclimatization / taper hike
            if (taperWk) add(wk, 6, PACK, "کوهپیمایی سبک", r5(hikeStart), (int) (Math.round(ascStart / 50.0) * 50), packStart,
                    "کوتاه و راحت با کولهٔ سبک؛ هدف حفظ آمادگی است، نه خسته شدن. وسایل صعود را امتحان کنید.");
            else if (p.highAltitude && PEAK.equals(wk.phase)) add(wk, 6, ACCLIM, "هم‌هوایی در ارتفاع", Math.max(hike, 360), asc, pack,
                    "در صورت امکان شب‌مانی بالای ۳۰۰۰ متر (مثلاً پناهگاه‌های اطراف تهران) یا صعود به یک قلهٔ ۳۵۰۰–۴۰۰۰ متری. «بالا برو، پایین بخواب». کولهٔ " + Fa.num(pack, pack % 1 == 0 ? 0 : 1) + " کیلویی.");
            else add(wk, 6, PACK, "کوهپیمایی طولانی با کوله", hike, asc, pack,
                    "حدود " + Fa.durWords(hike * 60000L) + " با صعود تقریبی " + Fa.grp(asc) + " متر و کولهٔ " + Fa.num(pack, pack % 1 == 0 ? 0 : 1) + " کیلویی. با کفش و جوراب صعود.");
            for (Session s : wk.sessions) s.week = w;
            p.weekList.add(wk);
        }

        p.advice.add("پیش از شروع برنامه با پزشک مشورت کنید؛ به‌ویژه اگر بیماری قلبی، فشار خون، آسم یا آسیب مفصلی دارید.");
        p.advice.add("در صورت درد قفسهٔ سینه، تنگی نفس غیرعادی، سرگیجه یا درد مفصلی تمرین را قطع کنید.");
        p.advice.add("هر هفته بیش از حدود ۱۰٪ به حجم یا وزن کوله اضافه نکنید؛ خواب و تغذیه بخشی از تمرین است.");
        if (p.shortNotice) p.advice.add("زمان تا صعود کوتاه است؛ این برنامه فقط آمادگی فعلی را حفظ می‌کند. اگر آماده نیستید هدف را عقب بیندازید یا قلهٔ کوتاه‌تری انتخاب کنید.");
        if (p.capped) p.advice.add("برنامه از " + Fa.d(MAX_WEEKS) + " هفته پیش از صعود شروع می‌شود؛ تا آن زمان با هوازی و کوهپیمایی سبک هفتگی آماده بمانید.");
        if (p.highAltitude) {
            p.advice.add("قلهٔ بالای ۴۰۰۰ متر: هم‌هوایی مهم‌تر از آمادگی جسمانی است. بالای ۳۰۰۰ متر ارتفاع محل خواب را روزانه بیش از حدود ۳۰۰–۵۰۰ متر بالا نبرید و هر چند روز یک روز استراحت در همان ارتفاع داشته باشید.");
            p.advice.add("علائم ارتفاع‌زدگی (سردرد، تهوع، بی‌اشتهایی، سرگیجه، بی‌خوابی) را جدی بگیرید؛ اگر بدتر شد صعود را متوقف کنید و پایین بیایید. گیجی، عدم تعادل یا تنگی نفس در حال استراحت = فرود فوری.");
            p.advice.add("برای قله‌هایی مثل دماوند، یک شب در پناهگاه میانی (مثلاً بارگاه سوم) پیش از روز صعود رایج است. داروهای ارتفاع فقط با نظر پزشک.");
        }
        return p;
    }
    private static void add(Week w, int day, String kind, String title, int minutes, int ascent, double pack, String detail) {
        Session s = new Session();
        s.day = day; s.kind = kind; s.title = title; s.minutes = Math.max(0, minutes); s.ascent = ascent; s.packKg = pack; s.detail = detail;
        w.sessions.add(s);
    }
}

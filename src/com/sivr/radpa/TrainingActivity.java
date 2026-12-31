package com.sivr.radpa;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.core.Money;
import com.sivr.radpa.core.Peaks;
import com.sivr.radpa.core.Training;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Progress;
import com.sivr.radpa.ui.Readout;
import com.sivr.radpa.ui.Segmented;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Toggle;
import com.sivr.radpa.ui.Ui;

import java.util.List;
import java.util.TimeZone;

/**
 * Training plan for a target peak: setup (peak from the library or a manual altitude, Jalali target date, level) → generated plan
 * (core.Training) stored in SQLite; today's session, this week, all weeks with ticks, advice, daily reminder.
 * Generic numbers only — no body data is used or stored. Always shows the physician note.
 */
public class TrainingActivity extends BaseAct {
    static final String PHYSICIAN = "این برنامه عمومی است و جای نظر پزشک یا مربی را نمی‌گیرد. پیش از شروع، به‌ویژه با بیماری قلبی، فشار خون، آسم، دیابت یا آسیب مفصلی، با پزشک مشورت کنید و با هر درد یا علامت غیرعادی تمرین را قطع کنید.";
    static final int[] HOURS = {6, 7, 8, 18, 20};
    private LinearLayout body;
    private int peakId;
    private double manualEle = Double.NaN;
    private long targetMs;
    private int level = 0;
    private int expandedWeek = -1;
    private boolean setupMode;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        body = scaffold("برنامهٔ تمرین", "آمادگی تدریجی برای قلهٔ هدف · عمومی و محتاطانه", 2468);
        peakId = getIntent().getIntExtra("peak_id", 0);
        targetMs = System.currentTimeMillis() + 12 * 7 * Train.DAY;
        render();
    }
    private int off() { return TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000; }
    private void render() {
        body.removeAllViews();
        Train.Plan p = Train.active(this);
        if (p == null || setupMode) setup(p);
        else showPlan(p);
    }

    // ---------------- setup ----------------
    private void setup(Train.Plan existing) {
        body.addView(Ui.note(this, Icons.HEART, T.ORANGE, PHYSICIAN), Ui.lpm(-1, -2, 16, 10, 16, 4));
        if (existing != null) body.addView(Ui.note(this, Icons.DANGER, T.SAND, "ساخت برنامهٔ تازه، برنامهٔ فعلی («" + existing.name + "») را کنار می‌گذارد."), Ui.lpm(-1, -2, 16, 6, 16, 4));
        body.addView(Ui.section(this, "قلهٔ هدف"));
        Peaks.Peak pk = peakId > 0 ? PeakLib.get(this).byId(peakId) : null;
        LinearLayout pr = Ui.listRow(this, Icons.PEAK, pk == null ? "انتخاب از کتابخانهٔ قله‌ها" : pk.fa, pk == null ? "یا ارتفاع هدف را دستی بنویسید" : Fa.grp(Math.round(pk.ele)) + " متر · " + pk.province, null);
        pr.setOnClickListener(v -> startForResult(new Intent(this, PeaksActivity.class).putExtra("pick", true), (code, data) -> {
            if (code == RESULT_OK && data != null) { peakId = data.getIntExtra("peak_id", 0); manualEle = Double.NaN; render(); }
        }));
        body.addView(pr);
        EditText ele = Ui.edit(this, "ارتفاع هدف (متر)، مثلاً ۳۹۶۴", Double.isNaN(manualEle) ? "" : Long.toString(Math.round(manualEle)), false);
        ele.setInputType(InputType.TYPE_CLASS_NUMBER);
        body.addView(ele, Ui.lpm(-1, -2, 16, 2, 16, 4));

        body.addView(Ui.section(this, "تاریخ صعود"));
        LinearLayout dr = Ui.listRow(this, Icons.CLOCK, Jalali.formatLong(targetMs, off()), weeksText(), null);
        TextView dTitle = (TextView) ((LinearLayout) dr.getChildAt(1)).getChildAt(0), dSub = (TextView) ((LinearLayout) dr.getChildAt(1)).getChildAt(1);
        dr.setOnClickListener(v -> Pickers.jalaliDate(this, targetMs, ms -> { targetMs = ms; dTitle.setText(Jalali.formatLong(ms, off())); dSub.setText(weeksText()); }));
        body.addView(dr);

        body.addView(Ui.section(this, "سطح فعلی آمادگی"));
        Segmented lv = new Segmented(this, Training.LEVELS, level);
        lv.setListener(i -> level = i);
        body.addView(lv, Ui.lpm(-1, -2, 16, 6, 16, 4));
        TextView lh = Ui.muted(this, "مبتدی: کمتر از یک کوهپیمایی در ماه · متوسط: کوهپیمایی منظم یک‌روزه · حرفه‌ای: صعودهای بلند و منظم با کوله.");
        lh.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(6));
        body.addView(lh);

        TextView go = Ui.button(this, "ساخت برنامه", Ui.BTN_ACCENT);
        go.setOnClickListener(v -> {
            Peaks.Peak k = peakId > 0 ? PeakLib.get(this).byId(peakId) : null;
            long typed = Money.parse(ele.getText().toString(), false);
            double target = k != null && typed < 0 ? k.ele : typed;
            if (!(target >= 500 && target <= 8900)) { Ui.toast(this, "قلهٔ هدف را انتخاب کنید یا ارتفاعی بین ۵۰۰ تا ۸۹۰۰ متر بنویسید"); return; }
            if (targetMs < System.currentTimeMillis() + 2 * Train.DAY) { Ui.toast(this, "تاریخ صعود باید دست‌کم چند روز بعد باشد"); return; }
            create(k, typed >= 0 ? null : k, target);
        });
        body.addView(go, Ui.lpm(-1, -2, 16, 18, 16, 4));
        if (existing != null) {
            TextView cancel = Ui.button(this, "انصراف و بازگشت به برنامهٔ فعلی", Ui.BTN_GHOST);
            cancel.setOnClickListener(v -> { setupMode = false; render(); });
            body.addView(cancel, Ui.lpm(-1, -2, 16, 2, 16, 4));
        }
    }
    private String weeksText() {
        long start = Train.saturdayOnOrBefore(System.currentTimeMillis());
        int w = (int) ((Train.dayNum(targetMs) - Train.dayNum(start)) / 7) + 1;
        return Fa.d(Math.max(0, w)) + " هفته تا صعود" + (w > Training.MAX_WEEKS ? " (برنامه " + Fa.d(Training.MAX_WEEKS) + " هفتهٔ آخر را پوشش می‌دهد)" : "");
    }
    private void create(Peaks.Peak k, Peaks.Peak linked, double target) {
        long start = Train.saturdayOnOrBefore(System.currentTimeMillis());
        int avail = (int) ((Train.dayNum(targetMs) - Train.dayNum(start)) / 7) + 1;
        Training.Plan g = Training.generate(target, level, avail);
        if (avail > g.weeks) start = Train.midnightOfDay(Train.dayNum(start) + (avail - g.weeks) * 7L);
        String name = linked != null ? linked.fa : (k != null && Math.abs(k.ele - target) < 1 ? k.fa : "قلهٔ " + Fa.grp(Math.round(target)) + " متری");
        Train.save(this, g, name, linked != null ? linked.id : 0, targetMs, start);
        setupMode = false;
        Reminders.armTraining(this);
        expandedWeek = -1;
        render();
    }

    // ---------------- plan ----------------
    private void showPlan(Train.Plan p) {
        List<Train.Sess> ss = Train.sessions(this, p.id);
        long now = System.currentTimeMillis();
        int di = Train.dayIndex(p, now), curWeek = Math.max(0, Math.min(p.weeks - 1, di / 7));
        int total = 0, done = 0;
        for (Train.Sess s : ss) if (!Training.REST.equals(s.kind)) { total++; if (s.done) done++; }

        LinearLayout h = Ui.row(this);
        h.setPadding(T.dpi(20), T.dpi(8), T.dpi(20), T.dpi(2));
        Readout tg = new Readout(this, "هدف · " + p.name, "متر", 26).icon(Icons.PEAK, T.SAND); tg.set(Fa.grp(Math.round(p.targetEle)));
        long days = Train.dayNum(p.targetMs) - Train.dayNum(now);
        Readout dl = new Readout(this, "تا صعود", "روز", 26); dl.set(days >= 0 ? Fa.d(days) : "گذشت");
        h.addView(tg, Ui.lpw(1.3f)); h.addView(dl, Ui.lpw(0.8f));
        body.addView(h);
        TextView when = Ui.muted(this, Jalali.formatLong(p.targetMs, off()) + " · " + Fa.d(p.weeks) + " هفته · سطح " + Training.LEVELS[Math.max(0, Math.min(2, p.level))]);
        when.setPadding(T.dpi(20), 0, T.dpi(20), T.dpi(4));
        body.addView(when);
        LinearLayout pg = Ui.col(this);
        pg.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(4));
        pg.addView(Ui.text(this, "انجام‌شده: " + Fa.d(done) + " از " + Fa.d(total) + " جلسه", T.FS_SMALL, T.TEXT, T.MED));
        Progress bar = new Progress(this, 6); bar.set(total == 0 ? 0 : done / (float) total);
        pg.addView(bar, Ui.lpm(-1, -2, 0, 6, 0, 0));
        body.addView(pg);
        body.addView(Ui.note(this, Icons.HEART, T.ORANGE, PHYSICIAN), Ui.lpm(-1, -2, 16, 8, 16, 4));
        if (peakId > 0 && p.peakId != peakId) {
            Peaks.Peak other = PeakLib.get(this).byId(peakId);
            if (other != null) {
                TextView sw = Ui.button(this, "ساخت برنامه برای " + other.fa + " به‌جای این برنامه", Ui.BTN_OUTLINE);
                sw.setOnClickListener(v -> { setupMode = true; render(); });
                body.addView(sw, Ui.lpm(-1, -2, 16, 6, 16, 2));
            }
        }

        // today
        body.addView(Ui.section(this, "امروز"));
        Train.Sess today = null;
        for (Train.Sess s : ss) if (s.week * 7 + s.day == di) today = s;
        if (di < 0) addMuted("برنامه از " + Jalali.formatLong(p.startMs, off()) + " شروع می‌شود.");
        else if (today == null) addMuted(di >= p.weeks * 7 ? "برنامه تمام شده است. صعود خوبی داشته باشید! بازگشت به خانه را فراموش نکنید." : "جلسه‌ای برای امروز نیست.");
        else body.addView(sessRow(p, today, true));

        // this week
        if (di >= 0 && di < p.weeks * 7) {
            phaseOf(p, ss, curWeek);
            boolean rec = curWeek < skel.weekList.size() && skel.weekList.get(curWeek).recovery;
            body.addView(Ui.section(this, "این هفته · هفتهٔ " + Fa.d(curWeek + 1) + " · " + Training.phaseFa(phaseOf(p, ss, curWeek)) + (rec ? " (هفتهٔ سبک)" : "")));
            for (Train.Sess s : ss) if (s.week == curWeek) body.addView(sessRow(p, s, false));
        }

        // all weeks
        body.addView(Ui.section(this, "همهٔ هفته‌ها"));
        for (int w = 0; w < p.weeks; w++) {
            int wt = 0, wd = 0, mins = 0; double pack = 0;
            for (Train.Sess s : ss) if (s.week == w) { mins += s.minutes; pack = Math.max(pack, s.packKg); if (!Training.REST.equals(s.kind)) { wt++; if (s.done) wd++; } }
            final int fw = w;
            String sub = Training.phaseFa(phaseOf(p, ss, w)) + " · " + Fa.durWords(mins * 60000L) + (pack > 0 ? " · کوله تا " + Fa.num(pack, pack % 1 == 0 ? 0 : 1) + " کیلو" : "")
                    + " · " + Jalali.format(Train.dateOf(p, w, 0), off());
            TextView cnt = Ui.text(this, Fa.d(wd) + "/" + Fa.d(wt), T.FS_BODY, wd == wt && wt > 0 ? T.GLACIER : w == curWeek ? T.ORANGE : T.MUTED, T.BOLD);
            LinearLayout row = Ui.listRow(this, w == curWeek ? Icons.FLAG : Icons.CLOCK, "هفتهٔ " + Fa.d(w + 1), sub, cnt);
            row.setOnClickListener(v -> { expandedWeek = expandedWeek == fw ? -1 : fw; render(); });
            body.addView(row);
            if (expandedWeek == w) for (Train.Sess s : ss) if (s.week == w) body.addView(sessRow(p, s, false));
            body.addView(Ui.hair(this));
        }

        // advice
        body.addView(Ui.section(this, "نکته‌ها"));
        for (String a : p.advice) { TextView t = Ui.body(this, "• " + a); t.setPadding(T.dpi(20), T.dpi(3), T.dpi(20), T.dpi(3)); body.addView(t); }

        // reminder
        body.addView(Ui.section(this, "یادآوری روزانه"));
        Toggle rt = new Toggle(this, Prefs.b(Reminders.P_TRAIN_ON, false));
        body.addView(Ui.listRow(this, Icons.CLOCK, "اعلان جلسهٔ تمرین امروز", "روزهای استراحت اعلان نمی‌آید؛ پس از راه‌اندازی دوبارهٔ گوشی هم فعال می‌ماند", rt));
        int hr = Prefs.i(Reminders.P_TRAIN_HOUR, 7), sel = 1;
        String[] hl = new String[HOURS.length];
        for (int i = 0; i < HOURS.length; i++) { hl[i] = Fa.hm(HOURS[i], 0); if (HOURS[i] == hr) sel = i; }
        Segmented hs = new Segmented(this, hl, sel);
        hs.setListener(i -> { Prefs.put(Reminders.P_TRAIN_HOUR, HOURS[i]); Reminders.armTraining(this); });
        body.addView(hs, Ui.lpm(-1, -2, 16, 2, 16, 6));
        rt.setListener(on -> {
            if (on && Build.VERSION.SDK_INT >= 33) withPerms(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    () -> { Prefs.put(Reminders.P_TRAIN_ON, true); Reminders.armTraining(this); },
                    () -> { rt.set(false, false); Ui.toast(this, "بدون مجوز اعلان، یادآوری نمایش داده نمی‌شود"); });
            else { Prefs.put(Reminders.P_TRAIN_ON, on); Reminders.armTraining(this); }
        });

        body.addView(Ui.space(this, 16));
        TextView nw = Ui.button(this, "برنامهٔ تازه", Ui.BTN_OUTLINE);
        nw.setOnClickListener(v -> { setupMode = true; render(); });
        TextView del = Ui.button(this, "حذف برنامه", Ui.BTN_GHOST);
        del.setTextColor(T.RED);
        del.setOnClickListener(v -> Ui.confirm(this, "حذف برنامه", "برنامهٔ تمرین «" + p.name + "» و تیک‌هایش حذف شود؟", "!حذف", () -> {
            Train.delete(this, p.id); Reminders.armTraining(this); render();
        }));
        body.addView(Ui.pair(this, nw, del), Ui.lpm(-1, -2, 16, 4, 16, 4));
    }
    private void addMuted(String s) { TextView t = Ui.muted(this, s); t.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(6)); body.addView(t); }
    /** phase isn't stored per session; regenerate the plan skeleton (cheap and deterministic) */
    private Training.Plan skel;
    private String phaseOf(Train.Plan p, List<Train.Sess> ss, int w) {
        if (skel == null || skel.weeks != p.weeks || skel.targetEle != p.targetEle || skel.level != p.level) skel = Training.generate(p.targetEle, p.level, p.weeks);
        return w < skel.weekList.size() ? skel.weekList.get(w).phase : Training.TAPER;
    }
    private View sessRow(Train.Plan p, Train.Sess s, boolean big) {
        boolean rest = Training.REST.equals(s.kind);
        long date = Train.dateOf(p, s.week, s.day);
        String sub = Jalali.WEEKDAYS[s.day] + " " + Jalali.format(date, off()) + (s.minutes > 0 ? " · " + Fa.durWords(s.minutes * 60000L) : "")
                + (s.ascent > 0 ? " · صعود " + Fa.grp(s.ascent) + " م" : "") + (s.packKg > 0 ? " · کوله " + Fa.num(s.packKg, s.packKg % 1 == 0 ? 0 : 1) + " کیلو" : "");
        if (big) sub += "\n" + s.detail;
        IconView chk = new IconView(this, Icons.CHECK, s.done ? T.ON_ACCENT : 0);
        chk.setPadding(T.dpi(5), T.dpi(5), T.dpi(5), T.dpi(5));
        chk.setBackground(new Chamfer(s.done ? T.GLACIER : 0, s.done ? 0 : T.INK2, s.done ? 0 : 1.2f, T.R_S));
        LinearLayout row = Ui.listRow(this, kindIcon(s.kind), s.title + (rest ? "" : " · " + Training.kindFa(s.kind)), sub, rest ? null : chk);
        if (!rest) {
            ((LinearLayout.LayoutParams) chk.getLayoutParams()).width = T.dpi(30);
            ((LinearLayout.LayoutParams) chk.getLayoutParams()).height = T.dpi(30);
            chk.setOnClickListener(v -> { Train.setDone(this, s.id, !s.done); render(); });
        }
        if (rest) row.setAlpha(0.65f);
        final String info = sub.split("\n")[0] + "\n\n" + s.detail;
        row.setOnClickListener(v -> {
            if (rest) Ui.dialog(this, s.title, Ui.body(this, info), "بستن", null);
            else Ui.dialog(this, s.title, Ui.body(this, info), s.done ? "برداشتن تیک" : "انجام شد", (Ui.Act) d -> { d.dismiss(); Train.setDone(this, s.id, !s.done); render(); }, "بستن", null);
        });
        return row;
    }
    private static int kindIcon(String k) {
        switch (k) {
            case Training.PACK: return Icons.BOOT;
            case Training.HILL: return Icons.UP;
            case Training.ACCLIM: return Icons.TENT;
            case Training.STRENGTH: return Icons.HEX;
            case Training.CARDIO: return Icons.HEART;
            case Training.MOBILITY: return Icons.USER;
            default: return Icons.CLOCK;
        }
    }
}

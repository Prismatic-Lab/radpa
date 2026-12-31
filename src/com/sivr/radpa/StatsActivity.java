package com.sivr.radpa;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.core.Stats;
import com.sivr.radpa.ui.BarChart;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Readout;
import com.sivr.radpa.ui.Segmented;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/** Stats & records: km / ascent per Jalali month and year, records, conquered peaks. */
public class StatsActivity extends BaseAct {
    static final String[] MON_SHORT = {"فرو", "ارد", "خرد", "تیر", "مرد", "شهر", "مهر", "آبا", "آذر", "دی", "بهم", "اسف"};
    private Stats.Result r;
    private BarChart chart;
    private Segmented periodSeg, metricSeg;
    private TextView caption;
    private int off;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("آمار و رکوردها", "کیلومتر و صعود به ماه و سال شمسی، رکوردها و قله‌ها", 1357);
        off = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
        List<Stats.Trip> ts = new ArrayList<>();
        for (Db.Trip t : Db.trips(Db.get(this)))
            ts.add(new Stats.Trip(t.id, t.dateMs > 0 ? t.dateMs : t.startMs, t.distance, t.ascent, t.maxEle, t.movingMs, t.totalMs, t.title));
        r = Stats.compute(ts, off, System.currentTimeMillis(), 12);

        LinearLayout h1 = Ui.row(this);
        h1.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(6));
        Readout c = new Readout(this, "برنامه‌ها", "", 30); c.set(Fa.d(r.count));
        Readout d = new Readout(this, "پیمایش کل", "کیلومتر", 30); d.set(Fa.grp(Math.round(r.dist / 1000)));
        h1.addView(c, Ui.lpw(0.8f)); h1.addView(d, Ui.lpw(1.2f));
        body.addView(h1);
        LinearLayout h2 = Ui.row(this);
        h2.setPadding(T.dpi(20), T.dpi(0), T.dpi(20), T.dpi(10));
        Readout a = new Readout(this, "صعود کل", "متر", 30).icon(Icons.UP, T.GLACIER); a.set(Fa.grp(Math.round(r.asc)));
        Readout m = new Readout(this, "زمان حرکت", "ساعت", 30); m.set(Fa.grp(Math.round(r.moving / 3600000.0)));
        h2.addView(a, Ui.lpw(1.2f)); h2.addView(m, Ui.lpw(0.8f));
        body.addView(h2);

        body.addView(Ui.section(this, "نمودار"));
        periodSeg = new Segmented(this, new String[]{"۱۲ ماه اخیر", "سالانه"}, 0);
        metricSeg = new Segmented(this, new String[]{"کیلومتر", "صعود (متر)"}, 0);
        body.addView(periodSeg, Ui.lpm(-1, -2, 20, 6, 20, 4));
        body.addView(metricSeg, Ui.lpm(-1, -2, 20, 4, 20, 4));
        chart = new BarChart(this);
        body.addView(chart, Ui.lpm(-1, -2, 12, 6, 12, 0));
        caption = Ui.text(this, "", T.FS_SMALL, T.TEXT, T.MED);
        caption.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), 0);
        body.addView(caption);
        periodSeg.setListener(i -> renderChart());
        metricSeg.setListener(i -> renderChart());
        chart.setListener(this::describe);
        renderChart();

        body.addView(Ui.section(this, "رکوردها"));
        record(body, Icons.ROUTE, "طولانی‌ترین مسیر", r.longestDist, r.longestDist == null ? null : Fa.km(r.longestDist.dist) + " کیلومتر");
        long dur = r.longestDur == null ? 0 : (r.longestDur.totalMs > 0 ? r.longestDur.totalMs : r.longestDur.movingMs);
        record(body, Icons.CLOCK, "طولانی‌ترین زمان", r.longestDur, r.longestDur == null ? null : Fa.durWords(dur));
        record(body, Icons.PEAK, "بلندترین نقطه", r.highest, r.highest == null ? null : Fa.grp(Math.round(r.highest.maxEle)) + " متر");
        record(body, Icons.UP, "بیشترین صعود در یک برنامه", r.mostAscent, r.mostAscent == null ? null : Fa.grp(Math.round(r.mostAscent.asc)) + " متر");

        conquered(body);
        body.addView(Ui.section(this, "قله‌ها و مقصدها (" + Fa.d(r.peaks.size()) + ")"));
        if (r.peaks.isEmpty()) {
            TextView e = Ui.muted(this, "نام قله را در صفحهٔ هر برنامهٔ دفترچه بنویسید تا اینجا جمع شود.");
            e.setPadding(T.dpi(20), T.dpi(8), T.dpi(20), T.dpi(8)); body.addView(e);
        }
        for (Stats.Peak p : r.peaks) {
            String sub = (Double.isNaN(p.bestEle) ? "" : "بیشینه " + Fa.grp(Math.round(p.bestEle)) + " م · ") + Jalali.format(Double.isNaN(p.bestEle) ? p.lastMs : p.bestDateMs, off);
            TextView cnt = Ui.text(this, "×" + Fa.d(p.count), T.FS_ROW, p.count > 1 ? T.GLACIER : T.MUTED, T.BOLD);
            LinearLayout row = Ui.listRow(this, Icons.PEAK, p.name, sub, cnt);
            final long tid = p.tripId;
            row.setOnClickListener(v -> { if (tid > 0) startActivity(new Intent(this, TripActivity.class).putExtra("id", tid)); });
            body.addView(row);
            body.addView(Ui.hair(this));
        }
    }
    /** Phase 3: library peaks marked as conquered (peak_log), highest first. */
    private void conquered(LinearLayout body) {
        com.sivr.radpa.core.Peaks.Library lib = PeakLib.get(this);
        java.util.Map<Integer, long[]> log = PeakLib.log(this);
        List<com.sivr.radpa.core.Peaks.Peak> done = new ArrayList<>();
        for (com.sivr.radpa.core.Peaks.Peak p : lib.peaks) if (log.containsKey(p.id)) done.add(p);
        java.util.Collections.sort(done, (x, y) -> Double.compare(y.ele, x.ele));
        body.addView(Ui.section(this, "قله‌های فتح‌شدهٔ کتابخانه (" + Fa.d(done.size()) + " از " + Fa.d(lib.peaks.size()) + ")"));
        com.sivr.radpa.ui.Progress pr = new com.sivr.radpa.ui.Progress(this, 6);
        pr.set(lib.peaks.isEmpty() ? 0 : done.size() / (float) lib.peaks.size());
        body.addView(pr, Ui.lpm(-1, -2, 20, 6, 20, 4));
        if (done.isEmpty()) {
            TextView e = Ui.muted(this, "در «بیشتر ← قله‌های ایران» روی هر قله «فتح کرده‌ام» را بزنید.");
            e.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(8)); body.addView(e);
        } else {
            double hi = done.get(0).ele, sum = 0; for (com.sivr.radpa.core.Peaks.Peak p : done) sum += p.ele;
            TextView s = Ui.muted(this, "بلندترین: " + done.get(0).fa + " " + Fa.grp(Math.round(hi)) + " م · مجموع ارتفاع قله‌ها " + Fa.grp(Math.round(sum)) + " م");
            s.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(4)); body.addView(s);
        }
        for (com.sivr.radpa.core.Peaks.Peak p : done) {
            long[] l = log.get(p.id);
            TextView ev = Ui.text(this, Fa.grp(Math.round(p.ele)), T.FS_ROW, p.ele >= 4000 ? T.GLACIER : T.SAND, T.BOLD);
            LinearLayout row = Ui.listRow(this, Icons.FLAG, p.fa, Jalali.format(l[0], off) + (p.province == null ? "" : " · " + p.province), ev);
            row.setOnClickListener(v -> startActivity(new Intent(this, PeakActivity.class).putExtra("id", p.id)));
            body.addView(row);
            body.addView(Ui.hair(this));
        }
    }
    private void record(LinearLayout body, int icon, String title, Stats.Trip t, String value) {
        String sub = t == null ? "–" : value + " · " + (t.title == null || t.title.trim().isEmpty() ? "برنامهٔ بی‌نام" : t.title) + " · " + Jalali.format(t.dateMs, off);
        LinearLayout row = Ui.listRow(this, icon, title, sub, null);
        if (t != null) row.setOnClickListener(v -> startActivity(new Intent(this, TripActivity.class).putExtra("id", t.id)));
        body.addView(row);
        body.addView(Ui.hair(this));
    }
    private List<Stats.Bucket> buckets() { return periodSeg.get() == 0 ? r.months : r.years; }
    private void renderChart() {
        List<Stats.Bucket> bs = buckets();
        boolean km = metricSeg.get() == 0;
        double[] v = new double[bs.size()]; String[] lab = new String[bs.size()], vl = new String[bs.size()];
        for (int i = 0; i < bs.size(); i++) {
            Stats.Bucket b = bs.get(i);
            v[i] = km ? b.dist / 1000 : b.asc;
            lab[i] = periodSeg.get() == 0 ? MON_SHORT[b.jm - 1] : Fa.d(b.jy % 100 < 10 ? "0" + b.jy % 100 : "" + b.jy % 100);
            if (periodSeg.get() == 1) lab[i] = Fa.d(b.jy);
            vl[i] = km ? Fa.num(v[i], v[i] < 10 ? 1 : 0) : Fa.grp(Math.round(v[i]));
        }
        chart.set(v, lab, vl, bs.size() - 1);
        describe(bs.size() - 1);
    }
    private void describe(int i) {
        List<Stats.Bucket> bs = buckets();
        if (i < 0 || i >= bs.size()) { caption.setText(""); return; }
        Stats.Bucket b = bs.get(i);
        String when = periodSeg.get() == 0 ? Jalali.MONTHS[b.jm - 1] + " " + Fa.d(b.jy) : "سال " + Fa.d(b.jy);
        caption.setText(when + ": " + Fa.d(b.count) + " برنامه · " + Fa.km(b.dist) + " کیلومتر · صعود " + Fa.grp(Math.round(b.asc)) + " متر");
    }
}

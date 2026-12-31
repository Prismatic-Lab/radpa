package com.sivr.radpa;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.core.Sun;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Readout;
import com.sivr.radpa.ui.SunArcView;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.Locale;
import java.util.TimeZone;

/** Sunrise / sunset, civil twilight, day length and remaining daylight for a place and a Jalali date. */
public class SunActivity extends BaseAct {
    private Places.Place place;
    private long dateMs = System.currentTimeMillis();
    private TextView placeTv, dateTv, remainTv;
    private Readout dawnR, riseR, noonR, setR, duskR, lenR;
    private SunArcView arc;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("طلوع و غروب", "گرگ‌ومیش شهری، طول روز و روشنایی باقی‌مانده", 6060);
        placeTv = Ui.button(this, "انتخاب مکان", Ui.BTN_OUTLINE);
        placeTv.setOnClickListener(v -> Places.choose(this, this::setPlace));
        body.addView(placeTv, Ui.lpm(-1, -2, 16, 8, 16, 4));
        LinearLayout dr = Ui.row(this);
        dr.setPadding(T.dpi(16), T.dpi(4), T.dpi(16), T.dpi(4));
        TextView prev = Ui.button(this, "روز قبل", Ui.BTN_GHOST);
        dateTv = Ui.button(this, "", Ui.BTN_FILL);
        TextView next = Ui.button(this, "روز بعد", Ui.BTN_GHOST);
        // RTL row: first child at right → «روز قبل» right, «روز بعد» left
        prev.setOnClickListener(v -> { dateMs -= 86400000L; refresh(); });
        next.setOnClickListener(v -> { dateMs += 86400000L; refresh(); });
        dateTv.setOnClickListener(v -> Pickers.jalaliDate(this, dateMs, ms -> { dateMs = ms; refresh(); }));
        dr.addView(prev); dr.addView(dateTv, Ui.lpw(1)); dr.addView(next);
        body.addView(dr);
        TextView today = Ui.button(this, "امروز", Ui.BTN_GHOST);
        today.setOnClickListener(v -> { dateMs = System.currentTimeMillis(); refresh(); });
        body.addView(today, Ui.lpm(-1, -2, 16, 0, 16, 0));
        arc = new SunArcView(this);
        body.addView(arc, Ui.lpm(-1, -2, 12, 6, 12, 0));
        remainTv = Ui.text(this, "", T.FS_H2, T.TEXT, T.MED);
        remainTv.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(6));
        body.addView(remainTv);
        body.addView(Ui.hair(this));
        body.addView(row(dawnR = new Readout(this, "سپیده (گرگ‌ومیش شهری)", "", 26), riseR = new Readout(this, "طلوع", "", 30).icon(Icons.DAWN, T.SAND)));
        body.addView(Ui.hair(this));
        body.addView(row(setR = new Readout(this, "غروب", "", 30).icon(Icons.SUN, T.SAND), duskR = new Readout(this, "پایان گرگ‌ومیش شهری", "", 26)));
        body.addView(Ui.hair(this));
        body.addView(row(noonR = new Readout(this, "ظهر خورشیدی", "", 24), lenR = new Readout(this, "طول روز", "", 24)));
        body.addView(Ui.hair(this));
        TextView note = Ui.muted(this, "گرگ‌ومیش شهری: خورشید تا ۶ درجه زیر افق؛ هنوز بدون چراغ می‌توان راه رفت. زمان‌ها به وقت گوشی و برای افق صاف است؛ کوه‌های اطراف، طلوع را دیرتر و غروب را زودتر می‌کنند. برنامهٔ برگشت را با حاشیهٔ امن بچینید و چراغ پیشانی همراه داشته باشید.");
        note.setPadding(T.dpi(20), T.dpi(12), T.dpi(20), T.dpi(10));
        body.addView(note);
        Places.Place given = Places.fromIntent(getIntent());
        if (given != null) setPlace(given); else Places.current(this, this::setPlace);
        refresh();
    }
    private LinearLayout row(Readout a1, Readout a2) {
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(10));
        r.addView(a1, Ui.lpw(1)); r.addView(a2, Ui.lpw(1));
        return r;
    }
    private void setPlace(Places.Place p) {
        if (p == null) return;
        if (place != null && "موقعیت فعلی".equals(p.name) && !"موقعیت فعلی".equals(place.name)) return; // late GPS fix must not override a user choice
        place = p; refresh();
    }
    private String hm(double localMin) {
        if (Double.isNaN(localMin)) return "–";
        int m = (int) Math.round(localMin); m = ((m % 1440) + 1440) % 1440;
        return Fa.hm(m / 60, m % 60);
    }
    private void refresh() {
        int off = TimeZone.getDefault().getOffset(dateMs) / 60000;
        dateTv.setText(Jalali.formatLong(dateMs, off));
        if (place == null) { placeTv.setText("انتخاب مکان (در انتظار GPS…)"); return; }
        placeTv.setText(place.name + " · " + Fa.d(String.format(Locale.US, "%.3f, %.3f", place.lat, place.lon)) + (Double.isNaN(place.ele) ? "" : " · " + Fa.grp(Math.round(place.ele)) + " م"));
        int[] j = Jalali.fromMillis(dateMs, off);
        int[] g = Jalali.toGregorian(j[0], j[1], j[2]);
        double[] rs = Sun.riseSet(g[0], g[1], g[2], place.lat, place.lon);
        double[] cv = Sun.riseSet(g[0], g[1], g[2], place.lat, place.lon, Sun.CIVIL);
        double rise = loc(rs[0], off), set = loc(rs[1], off), dawn = loc(cv[0], off), dusk = loc(cv[1], off);
        if (!Double.isNaN(set) && !Double.isNaN(rise) && set < rise) set += 1440;
        if (!Double.isNaN(dusk) && !Double.isNaN(dawn) && dusk < dawn) dusk += 1440;
        riseR.set(hm(rise)); setR.set(hm(set)); dawnR.set(hm(dawn)); duskR.set(hm(dusk));
        noonR.set(Double.isNaN(rise) || Double.isNaN(set) ? "–" : hm((rise + set) / 2));
        lenR.set(Double.isNaN(rise) || Double.isNaN(set) ? "–" : Fa.durWords((long) ((set - rise) * 60000)));
        long now = System.currentTimeMillis();
        int[] tn = Jalali.fromMillis(now, off);
        boolean isToday = tn[0] == j[0] && tn[1] == j[1] && tn[2] == j[2];
        double nowMin = tn[3] * 60 + tn[4];
        arc.set(dawn, rise, set, dusk, isToday ? nowMin : Double.NaN);
        if (!isToday || Double.isNaN(rise)) { remainTv.setText(""); return; }
        if (nowMin < rise) { remainTv.setText("تا طلوع: " + Fa.durWords((long) ((rise - nowMin) * 60000))); remainTv.setTextColor(T.TEXT); }
        else if (nowMin < set) {
            double left = set - nowMin;
            remainTv.setText("روشنایی باقی‌مانده تا غروب: " + Fa.durWords((long) (left * 60000)) + (Double.isNaN(dusk) ? "" : " (تا تاریکی: " + Fa.durWords((long) ((dusk - nowMin) * 60000)) + ")"));
            remainTv.setTextColor(left < 60 ? T.RED : left < 120 ? T.SAND : T.TEXT);
        } else if (!Double.isNaN(dusk) && nowMin < dusk) { remainTv.setText("گرگ‌ومیش: " + Fa.durWords((long) ((dusk - nowMin) * 60000)) + " تا تاریکی کامل"); remainTv.setTextColor(T.RED); }
        else { remainTv.setText("خورشید غروب کرده است"); remainTv.setTextColor(T.MUTED); }
    }
    private static double loc(double utcMin, int off) { return Double.isNaN(utcMin) ? Double.NaN : ((utcMin + off) % 1440 + 1440) % 1440; }
}

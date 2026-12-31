package com.sivr.radpa;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.core.Weather;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Segmented;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;
import com.sivr.radpa.ui.WeatherChart;

import java.util.Locale;
import java.util.TimeZone;

/** Mountain forecast (Open-Meteo, downscaled to the peak's elevation): days, hourly chart and table, wind-chill, freezing level, offline cache. */
public class WeatherActivity extends BaseAct {
    private Places.Place place;
    private TextView placeTv, status;
    private EditText eleEt;
    private Segmented daysSeg;
    private LinearLayout daysBox, hourBox;
    private WeatherChart chart;
    private TextView dayTitle;
    private WeatherSvc.Result res;
    private int selDay;
    private boolean loading;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("هوای کوهستان", "پیش‌بینی Open-Meteo برای ارتفاع قله — باد، تندباد، سرمای باد و سطح یخبندان", 9595);
        placeTv = Ui.button(this, "انتخاب مکان", Ui.BTN_OUTLINE);
        placeTv.setOnClickListener(v -> Places.choose(this, p -> { place = p; eleEt.setText(Double.isNaN(p.ele) ? "" : Fa.grp(Math.round(p.ele))); load(false); }));
        body.addView(placeTv, Ui.lpm(-1, -2, 16, 8, 16, 4));
        LinearLayout er = Ui.row(this);
        er.setPadding(T.dpi(20), T.dpi(4), T.dpi(16), T.dpi(4));
        er.addView(Ui.body(this, "ارتفاع پیش‌بینی (متر):"));
        eleEt = Ui.edit(this, "خودکار", "", false);
        eleEt.setInputType(InputType.TYPE_CLASS_NUMBER);
        er.addView(eleEt, Ui.lpm(0, -2, 8, 0, 8, 0)); ((LinearLayout.LayoutParams) eleEt.getLayoutParams()).weight = 1;
        TextView go = Ui.button(this, "دریافت", Ui.BTN_FILL);
        go.setOnClickListener(v -> load(true));
        er.addView(go);
        body.addView(er);
        status = Ui.muted(this, "");
        status.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(4));
        body.addView(status);
        daysSeg = new Segmented(this, new String[]{"۳ روز", "۷ روز"}, Prefs.i("wx_days", 7) == 3 ? 0 : 1);
        daysSeg.setListener(i -> { Prefs.put("wx_days", i == 0 ? 3 : 7); render(); });
        body.addView(daysSeg, Ui.lpm(-1, -2, 20, 6, 20, 6));
        daysBox = Ui.col(this);
        body.addView(daysBox);
        body.addView(Ui.section(this, "ساعت به ساعت"));
        dayTitle = Ui.text(this, "", T.FS_BODY, T.SAND, T.MED);
        dayTitle.setPadding(T.dpi(20), 0, T.dpi(20), T.dpi(2));
        body.addView(dayTitle);
        LinearLayout legend = Ui.row(this);
        legend.setPadding(T.dpi(20), 0, T.dpi(20), T.dpi(4));
        legend.addView(leg("دما", T.TEXT)); legend.addView(leg("سرمای باد", T.GLACIER)); legend.addView(leg("باد/تندباد", T.alpha(T.SAND, 0.6f))); legend.addView(leg("بارش", T.alpha(T.GLACIER, 0.7f)));
        body.addView(legend);
        chart = new WeatherChart(this);
        body.addView(chart, Ui.lpm(-1, -2, 12, 0, 12, 4));
        hourBox = Ui.col(this);
        body.addView(hourBox);
        TextView note = Ui.muted(this, "پیش‌بینی مدل عددی است و در کوهستان خطا دارد؛ باد در یال و قله معمولاً از پیش‌بینی ۱۰ متری شدیدتر است. سرمای باد با فرمول استاندارد (دمای ≤۱۰° و باد ≥۵ کم/س). داده: Open-Meteo.com (CC BY 4.0).");
        note.setPadding(T.dpi(20), T.dpi(12), T.dpi(20), T.dpi(10));
        body.addView(note);
        Places.Place given = Places.fromIntent(getIntent());
        if (given != null) { place = given; eleEt.setText(Double.isNaN(given.ele) ? "" : Fa.grp(Math.round(given.ele))); load(false); }
        else Places.current(this, p -> { if (place == null || "موقعیت فعلی".equals(place.name)) { boolean first = place == null; place = p; if (first) { eleEt.setText(Double.isNaN(p.ele) ? "" : Fa.grp(Math.round(p.ele))); load(false); } } });
        refreshPlace();
    }
    private TextView leg(String s, int color) {
        TextView t = Ui.text(this, "■ " + s, T.FS_LABEL, T.MUTED, T.REG);
        android.text.SpannableString sp = new android.text.SpannableString(t.getText());
        sp.setSpan(new android.text.style.ForegroundColorSpan(color), 0, 1, 0);
        t.setText(sp); t.setPadding(0, 0, T.dpi(12), 0);
        return t;
    }
    private void refreshPlace() {
        placeTv.setText(place == null ? "انتخاب مکان" : place.name + " · " + Fa.d(String.format(Locale.US, "%.3f, %.3f", place.lat, place.lon)));
    }
    private double ele() {
        try { String s = Fa.ascii(eleEt.getText().toString()).trim(); return s.isEmpty() ? Double.NaN : Double.parseDouble(s); } catch (Exception e) { return Double.NaN; }
    }
    private void load(boolean user) {
        if (place == null) { if (user) Ui.toast(this, "ابتدا مکان را انتخاب کنید"); return; }
        if (loading) return;
        refreshPlace();
        final Places.Place p = place; final double e = ele();
        // show cache immediately
        WeatherSvc.Result c = WeatherSvc.cached(this, Weather.key(p.lat, p.lon, e));
        if (c != null) { res = c; render(); }
        if (!user && c != null && System.currentTimeMillis() - c.fetchedMs < 3600000L) return; // fresh enough
        loading = true;
        status.setText("در حال دریافت پیش‌بینی…"); status.setTextColor(T.MUTED);
        new Thread(() -> {
            WeatherSvc.Result r = WeatherSvc.get(this, p.name, p.lat, p.lon, e);
            runOnUiThread(() -> {
                loading = false;
                if (r.f == null) { status.setText((r.netError == null ? "خطا" : r.netError) + " — پیش‌بینی ذخیره‌شده‌ای هم برای این مکان نیست."); status.setTextColor(T.RED); return; }
                res = r; selDay = 0; render();
            });
        }).start();
    }
    private String ago(long ms) { long a = System.currentTimeMillis() - ms; return a < 60000 ? "همین حالا" : Fa.durWords(a) + " پیش"; }
    private void render() {
        daysBox.removeAllViews(); hourBox.removeAllViews();
        if (res == null || res.f == null) return;
        Weather.Forecast f = res.f;
        int off = TimeZone.getDefault().getOffset(res.fetchedMs) / 60000;
        String st = "به‌روزرسانی: " + Jalali.format(res.fetchedMs, off) + " " + hmLocal(res.fetchedMs, off) + " (" + ago(res.fetchedMs) + ")";
        if (res.fromCache) st += " · ذخیرهٔ آفلاین" + (res.netError != null ? " — " + res.netError : "");
        st += " · ارتفاع مدل " + (Double.isNaN(f.gridEle) ? "–" : Fa.grp(Math.round(f.gridEle)) + " م");
        status.setText(st); status.setTextColor(res.fromCache ? T.SAND : T.MUTED);
        int nd = Math.min(f.days.size(), Prefs.i("wx_days", 7));
        if (selDay >= nd) selDay = 0;
        for (int i = 0; i < nd; i++) daysBox.addView(dayRow(f, i));
        if (nd > 0) renderDay(f, f.days.get(selDay));
    }
    private static String hmLocal(long ms, int off) { int[] j = Jalali.fromMillis(ms, off); return Fa.hm(j[3], j[4]); }
    private LinearLayout dayRow(Weather.Forecast f, int i) {
        Weather.Day d = f.days.get(i);
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(16), T.dpi(10), T.dpi(16), T.dpi(10));
        if (i == selDay) r.setBackground(new Chamfer(T.alpha(T.SAND, 0.08f), T.INK2, 1, T.R_S));
        else Ui.rippleRow(r);
        int[] jd = Jalali.toJalali(d.y, d.m, d.d);
        int wd = Jalali.weekday(Jalali.g2d(d.y, d.m, d.d));
        LinearLayout c1 = Ui.col(this);
        c1.addView(Ui.text(this, (i == 0 ? "امروز" : Jalali.WEEKDAYS[wd]), T.FS_ROW, T.TEXT, T.MED));
        c1.addView(Ui.muted(this, Fa.d(jd[2]) + " " + Jalali.MONTHS[jd[1] - 1]));
        r.addView(c1, Ui.lpm(T.dpi(78), -2, 0, 0, 0, 0));
        IconView ic = new IconView(this, d.code >= 71 && d.code <= 86 || d.code >= 45 && d.code < 71 || d.code >= 95 || d.code == 3 ? Icons.CLOUD : Icons.SUN, T.SAND);
        r.addView(ic, new LinearLayout.LayoutParams(T.dpi(26), T.dpi(26)));
        LinearLayout c2 = Ui.col(this); c2.setPadding(T.dpi(10), 0, 0, 0);
        c2.addView(Ui.text(this, Weather.codeFa(d.code) + " · " + t(d.tMin) + " تا " + t(d.tMax), T.FS_BODY, T.TEXT, T.REG));
        StringBuilder s = new StringBuilder("سرمای باد " + t(d.chillMin) + " · تندباد " + Fa.grp(Math.round(nz(d.gustMax))) + " کم/س");
        if (d.precip >= 0.2) s.append(" · بارش ").append(Fa.num(d.precip, 1)).append(" مم");
        if (d.snow >= 0.2) s.append(" (برف ").append(Fa.num(d.snow, 0)).append(" سانت)");
        if (!Double.isNaN(d.freezeMin)) s.append(" · یخبندان ").append(Fa.grp(Math.round(d.freezeMin / 50) * 50)).append("–").append(Fa.grp(Math.round(d.freezeMax / 50) * 50)).append(" م");
        c2.addView(Ui.muted(this, s.toString()));
        r.addView(c2, Ui.lpw(1));
        int hz = Weather.hazard(d);
        if (hz > 0) {
            TextView b = Ui.text(this, hz == 2 ? "خطرناک" : "احتیاط", T.FS_LABEL, hz == 2 ? T.ON_RED : T.ON_ACCENT, T.MED);
            b.setBackground(new Chamfer(hz == 2 ? T.RED : T.ORANGE, 0, 0, T.R_S));
            b.setPadding(T.dpi(8), T.dpi(2), T.dpi(8), T.dpi(2));
            r.addView(b);
        }
        final int fi = i;
        r.setOnClickListener(v -> { selDay = fi; render(); });
        return r;
    }
    private static double nz(double v) { return Double.isNaN(v) ? 0 : v; }
    private static String t(double v) { return Double.isNaN(v) ? "–" : (v < 0 ? "−" : "") + Fa.grp(Math.round(Math.abs(v))) + "°"; }
    private void renderDay(Weather.Forecast f, Weather.Day d) {
        int[] jd = Jalali.toJalali(d.y, d.m, d.d);
        dayTitle.setText(Jalali.WEEKDAYS[Jalali.weekday(Jalali.g2d(d.y, d.m, d.d))] + " " + Fa.d(jd[2]) + " " + Jalali.MONTHS[jd[1] - 1] + " — ساعت به وقت محل");
        chart.set(d.hours, f.utcOffsetSec);
        LinearLayout hdr = Ui.row(this);
        hdr.setPadding(T.dpi(16), T.dpi(6), T.dpi(16), T.dpi(4));
        String[] hs = {"ساعت", "دما", "سرمای باد", "باد / تندباد", "بارش", "ابر", "یخبندان"};
        float[] wts = {0.8f, 0.8f, 1f, 1.5f, 0.9f, 0.7f, 1.1f};
        for (int k = 0; k < hs.length; k++) { TextView tv = Ui.text(this, hs[k], T.FS_MICRO, T.SAND, T.MED); tv.setGravity(Gravity.CENTER); hdr.addView(tv, Ui.lpw(wts[k])); }
        hourBox.addView(hdr);
        hourBox.addView(Ui.hair(this));
        for (Weather.Hour x : d.hours) {
            long local = x.t + f.utcOffsetSec * 1000L;
            int hr = (int) (Math.floorMod(local, 86400000L) / 3600000L);
            if (hr % 3 != 0) continue;
            LinearLayout r = Ui.row(this);
            r.setPadding(T.dpi(16), T.dpi(6), T.dpi(16), T.dpi(6));
            String[] v = {
                    Fa.hm(hr, 0), t(x.temp), t(x.chill),
                    Fa.grp(Math.round(nz(x.wind))) + "/" + Fa.grp(Math.round(nz(x.gust))) + " " + Weather.dirFa(x.dir),
                    Double.isNaN(x.precip) || x.precip < 0.1 ? "–" : Fa.num(x.precip, 1),
                    Double.isNaN(x.cloud) ? "–" : Fa.grp(Math.round(x.cloud)) + "٪",
                    Double.isNaN(x.freeze) ? "–" : Fa.grp(Math.round(x.freeze / 50) * 50)};
            for (int k = 0; k < v.length; k++) {
                int col = T.TEXT;
                if (k == 3 && x.gust >= 60) col = T.ORANGE;
                if (k == 2 && x.chill <= -20) col = T.GLACIER;
                TextView tv = Ui.text(this, v[k], 12, col, k == 0 ? T.MED : T.REG); tv.setGravity(Gravity.CENTER);
                r.addView(tv, Ui.lpw(wts[k]));
            }
            hourBox.addView(r);
            hourBox.addView(Ui.hair(this));
        }
    }
}

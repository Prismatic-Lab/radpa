package com.sivr.radpa;

import android.Manifest;
import android.content.Intent;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.core.Sun;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.ContourDrawable;
import com.sivr.radpa.ui.ElevChart;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Readout;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.Calendar;
import java.util.TimeZone;

/** Live recording: altimeter-style telemetry, live elevation profile, start / pause / resume / hold-to-stop. */
public class RecordScreen extends Screen implements RecState.Listener, LocationHub.Listener {
    private final Readout dist, alt, moving, total, asc, desc, spd, avg;
    private final TextView status, gps, sun, routeInfo, banner;
    private final ElevChart chart;
    private final LinearLayout controls;
    private int lastStatus = -1;
    private boolean shown;

    public RecordScreen(MainActivity a) {
        super(a);
        ScrollView sv = new ScrollView(a);
        LinearLayout col = Ui.col(a);
        sv.addView(col);
        addView(sv, new FrameLayout.LayoutParams(-1, -1));

        // header
        LinearLayout head = Ui.col(a);
        head.setBackground(new ContourDrawable(1405));
        head.setPadding(T.dpi(20), T.dpi(18), T.dpi(20), T.dpi(10));
        LinearLayout hr = Ui.row(a);
        status = Ui.text(a, "آمادهٔ ثبت", T.FS_SMALL, T.SAND, T.MED);
        hr.addView(status, Ui.lpw(1));
        gps = Ui.text(a, "", T.FS_CAPTION, T.MUTED, T.REG);
        gps.setGravity(Gravity.END);
        hr.addView(gps);
        head.addView(hr);
        dist = new Readout(a, "مسافت", "کیلومتر", 64);
        head.addView(dist, Ui.lpm(-1, -2, 0, 6, 0, 0));
        sun = Ui.text(a, "", T.FS_CAPTION, T.MUTED, T.REG);
        head.addView(sun);
        col.addView(head);

        banner = Ui.text(a, "برای ثبت بی‌وقفه با صفحهٔ خاموش، بهینه‌سازی باتری را برای ردپا خاموش کنید ←", T.FS_SMALL, T.ON_ACCENT, T.MED);
        banner.setBackground(new Chamfer(T.SAND, 0, 0, T.R_S));
        banner.setPadding(T.dpi(14), T.dpi(10), T.dpi(14), T.dpi(10));
        banner.setOnClickListener(v -> a.startActivity(new Intent(a, BatteryGuideActivity.class)));
        col.addView(banner, Ui.lpm(-1, -2, 16, 6, 16, 6));

        // telemetry grid with hairlines
        alt = new Readout(a, "ارتفاع", "متر", 40).icon(Icons.PEAK, T.SAND);
        LinearLayout r1 = gridRow(alt, asc = new Readout(a, "صعود کل", "متر", 30).icon(Icons.UP, T.GLACIER), desc = new Readout(a, "فرود کل", "متر", 30).icon(Icons.DOWN, T.GLACIER));
        LinearLayout r2 = gridRow(moving = new Readout(a, "زمان حرکت", "", 26), total = new Readout(a, "زمان کل", "", 26), null);
        LinearLayout r3 = gridRow(spd = new Readout(a, "سرعت", "کم/س", 26), avg = new Readout(a, "میانگین", "کم/س", 26), null);
        col.addView(Ui.hair(a)); col.addView(r1); col.addView(Ui.hair(a)); col.addView(r2); col.addView(Ui.hair(a)); col.addView(r3); col.addView(Ui.hair(a));

        routeInfo = Ui.text(a, "", T.FS_SMALL, T.GLACIER, T.MED);
        routeInfo.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), 0);
        col.addView(routeInfo);

        col.addView(Ui.section(a, "پروفایل ارتفاع"));
        chart = new ElevChart(a);
        chart.setPadding(T.dpi(12), 0, T.dpi(12), 0);
        col.addView(chart, Ui.lpm(-1, T.dpi(160), 12, 0, 12, 0));

        controls = Ui.row(a);
        controls.setPadding(T.dpi(16), T.dpi(18), T.dpi(16), T.dpi(8));
        col.addView(controls);
        TextView mark = Ui.button(a, "+ ثبت نقطهٔ نشانه در همین‌جا", Ui.BTN_GHOST);
        mark.setOnClickListener(v -> markHere());
        col.addView(mark, Ui.lpm(-1, -2, 16, 0, 16, 24));
        update(true);
    }
    private LinearLayout gridRow(View a1, View a2, View a3) {
        LinearLayout r = Ui.row(a);
        r.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(10));
        r.addView(a1, Ui.lpw(a3 == null ? 1 : 1.25f));
        r.addView(Ui.vhair(a), new LinearLayout.LayoutParams(Math.round(T.line(0.7f)), -1));
        ((LinearLayout.LayoutParams) r.getChildAt(1).getLayoutParams()).setMargins(T.dpi(12), 0, T.dpi(12), 0);
        r.addView(a2, Ui.lpw(1));
        if (a3 != null) {
            View h = Ui.vhair(a);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Math.round(T.line(0.7f)), -1); p.setMargins(T.dpi(12), 0, T.dpi(12), 0);
            r.addView(h, p);
            r.addView(a3, Ui.lpw(1));
        }
        return r;
    }
    private void buildControls(int st) {
        controls.removeAllViews();
        if (st == RecState.IDLE) {
            TextView start = Ui.button(a, "شروع ثبت مسیر", Ui.BTN_ACCENT);
            start.setTextSize(17); start.setMinHeight(T.dpi(60));
            start.setOnClickListener(v -> startFlow());
            controls.addView(start, Ui.lpw(1));
        } else {
            boolean paused = st == RecState.PAUSED;
            TextView pr = Ui.button(a, paused ? "ادامه" : "توقف موقت", paused ? Ui.BTN_ACCENT : Ui.BTN_FILL);
            pr.setMinHeight(T.dpi(58));
            pr.setOnClickListener(v -> RecordService.send(a, paused ? RecordService.A_RESUME : RecordService.A_PAUSE));
            TextView stop = Ui.button(a, "پایان (نگه دارید)", Ui.BTN_OUTLINE);
            stop.setMinHeight(T.dpi(58));
            stop.setTextColor(T.RED);
            stop.setOnClickListener(v -> Ui.toast(a, "برای پایان و ذخیره، دکمه را نگه دارید"));
            stop.setOnLongClickListener(v -> { stopTrip(); return true; });
            controls.addView(pr, Ui.lpw(1));
            View gap = new View(a); controls.addView(gap, new LinearLayout.LayoutParams(T.dpi(12), 1));
            controls.addView(stop, Ui.lpw(1));
        }
    }
    private void markHere() {
        Location l = RecState.status != RecState.IDLE && RecState.lastFix != null ? RecState.lastFix : LocationHub.get(a).last();
        if (l == null || LocationHub.get(a).fixAgeMs() > 120000) { Ui.toast(a, "موقعیت تازهٔ GPS نیست"); return; }
        Waypoints.edit(a, null, l.getLatitude(), l.getLongitude(), l.hasAltitude() ? l.getAltitude() : Double.NaN, id -> Ui.toast(a, "نقطه ذخیره شد"));
    }
    private void stopTrip() {
        final long id = RecState.tripId;
        RecordService.send(a, RecordService.A_STOP);
        postDelayed(() -> a.startActivity(new Intent(a, TripActivity.class).putExtra("id", id).putExtra("fresh", true)), 400);
    }

    private void startFlow() {
        a.withPerms(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, () -> {
            Runnable afterNotif = () -> {
                if (!LocationHub.get(a).gpsEnabled()) {
                    Ui.confirm(a, "GPS خاموش است", "برای ثبت مسیر، موقعیت مکانی گوشی را روشن کنید.", "تنظیمات موقعیت", () ->
                            a.startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
                    return;
                }
                if (Build.VERSION.SDK_INT >= 29 && !a.has(Manifest.permission.ACCESS_BACKGROUND_LOCATION) && !Prefs.b("bg_asked", false)) {
                    Prefs.put("bg_asked", true);
                    Ui.dialog(a, "ثبت با صفحهٔ خاموش", Ui.body(a, "ثبت در پس‌زمینه با سرویس پیش‌زمینه انجام می‌شود. برای اطمینان بیشتر (مثلاً اگر Realme برنامه را ببندد و دوباره باز شود)، در صفحهٔ بعد «همیشه مجاز» را انتخاب کنید."),
                            "ادامه", (Ui.Act) d -> { d.dismiss(); a.withPerms(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, this::go, this::go); },
                            "فعلاً نه", (Ui.Act) d -> { d.dismiss(); go(); });
                    return;
                }
                go();
            };
            if (Build.VERSION.SDK_INT >= 33) a.withPerms(new String[]{Manifest.permission.POST_NOTIFICATIONS}, afterNotif, afterNotif);
            else afterNotif.run();
        }, () -> Ui.toast(a, "بدون مجوز موقعیت مکانی، ثبت مسیر ممکن نیست"));
    }
    private void go() {
        RecordService.send(a, RecordService.A_START);
        chart.setData(new float[0], new float[0], 0, false);
        postDelayed(() -> update(true), 300);
    }

    private final Runnable ticker = new Runnable() {
        @Override public void run() { update(false); if (shown) postDelayed(this, 1000); }
    };
    @Override public void onShow() {
        shown = true; RecState.add(this);
        LocationHub hub = LocationHub.get(a);
        hub.addListener(this);
        if (hub.hasPermission()) hub.acquire("recscreen");
        update(true); removeCallbacks(ticker); post(ticker);
        chart.setData(RecState.profD, RecState.profE, RecState.nProf, true);
    }
    @Override public void onHide() {
        shown = false; RecState.remove(this); removeCallbacks(ticker);
        LocationHub hub = LocationHub.get(a); hub.removeListener(this); hub.release("recscreen");
    }
    @Override public void onActResume() { if (shown) onShow(); }
    @Override public void onActPause() { if (shown) { removeCallbacks(ticker); LocationHub.get(a).release("recscreen"); } }
    @Override public void onRecUpdate() { update(false); chart.setData(RecState.profD, RecState.profE, RecState.nProf, false); chart.setMarker(RecState.nProf > 0 ? RecState.profD[RecState.nProf - 1] : -1); }
    @Override public void onFix(Location l) { if (RecState.status == RecState.IDLE) update(false); }

    private void update(boolean force) {
        int st = RecState.status;
        if (st != lastStatus || force) { buildControls(st); lastStatus = st; }
        long now = System.currentTimeMillis();
        com.sivr.radpa.core.TrackStats s = RecState.stats;
        LocationHub hub = LocationHub.get(a);
        Location l = st != RecState.IDLE && RecState.lastFix != null ? RecState.lastFix : hub.last();
        status.setText(st == RecState.REC ? "● در حال ثبت" : st == RecState.PAUSED ? "Ⅱ متوقف" : "آمادهٔ ثبت");
        status.setTextColor(st == RecState.REC ? T.ORANGE : T.SAND);
        long age = hub.fixAgeMs();
        String g;
        if (!hub.hasPermission()) g = "بدون مجوز موقعیت";
        else if (!hub.gpsEnabled()) g = "GPS خاموش";
        else if (l == null || age > 30000) g = "در جستجوی ماهواره… " + (hub.satsSeen > 0 ? Fa.d(hub.satsUsed) + "/" + Fa.d(hub.satsSeen) : "");
        else g = "GPS ±" + Fa.grp(Math.round(l.getAccuracy())) + " م · " + Fa.d(hub.satsUsed) + " ماهواره";
        gps.setText(g);
        gps.setTextColor(l != null && age < 30000 && l.getAccuracy() <= 15 ? T.GLACIER : T.MUTED);
        dist.set(Fa.km(s.distance));
        double ele = st != RecState.IDLE && !Double.isNaN(s.ele) ? s.ele : (l != null && l.hasAltitude() ? l.getAltitude() : Double.NaN);
        alt.set(Double.isNaN(ele) ? "–" : Fa.grp(Math.round(ele)));
        asc.set(Fa.grp(Math.round(s.ascent))); desc.set(Fa.grp(Math.round(s.descent)));
        moving.set(Fa.dur(s.movingMs)); total.set(Fa.dur(RecState.totalMs(now)));
        double sp = st != RecState.IDLE ? RecState.speed : (l != null && l.hasSpeed() ? l.getSpeed() : 0);
        spd.set(Fa.num(sp * 3.6, 1)); avg.set(Fa.num(s.avgSpeed() * 3.6, 1));
        if (l != null) {
            Calendar c = Calendar.getInstance();
            double[] rs = Sun.riseSet(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), l.getLatitude(), l.getLongitude());
            int off = TimeZone.getDefault().getOffset(now) / 60000;
            if (!Double.isNaN(rs[1])) {
                int ss = (int) Math.round(rs[1] + off) % 1440, sr = (int) Math.round(rs[0] + off) % 1440;
                if (ss < 0) ss += 1440; if (sr < 0) sr += 1440;
                int nowMin = (int) ((now / 60000 + off) % 1440);
                String left = nowMin < ss ? " · " + Fa.durWords((ss - nowMin) * 60000L) + " تا غروب" : "";
                sun.setText(Jalali.formatLong(now, off) + " · طلوع " + Fa.hm(sr / 60, sr % 60) + " · غروب " + Fa.hm(ss / 60, ss % 60) + left);
            }
        } else sun.setText(Jalali.formatLong(now, TimeZone.getDefault().getOffset(now) / 60000));
        if (RecState.routeId > 0 && !Double.isNaN(RecState.remaining) && st != RecState.IDLE) {
            String t = "مسیر: باقی‌مانده " + Fa.km(RecState.remaining) + " کم";
            if (!Double.isNaN(RecState.offRoute)) t += " · فاصله از مسیر " + Fa.grp(Math.round(RecState.offRoute)) + " م";
            routeInfo.setText(t); routeInfo.setTextColor(RecState.offAlert ? T.ORANGE : T.GLACIER); routeInfo.setVisibility(VISIBLE);
        } else routeInfo.setVisibility(GONE);
        PowerManager pm = (PowerManager) a.getSystemService(Context_POWER);
        banner.setVisibility(pm.isIgnoringBatteryOptimizations(a.getPackageName()) ? GONE : VISIBLE);
    }
    private static final String Context_POWER = android.content.Context.POWER_SERVICE;
}

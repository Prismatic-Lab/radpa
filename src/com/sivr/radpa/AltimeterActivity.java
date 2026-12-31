package com.sivr.radpa;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Baro;
import com.sivr.radpa.core.Fa;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Readout;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/**
 * Altimeter: barometric altitude when the phone has a pressure sensor (auto-calibrated from a good GPS fix, or manually to
 * a known height), otherwise GPS altitude (mean sea level). Always shows which source is used.
 */
public class AltimeterActivity extends BaseAct implements SensorEventListener, LocationHub.Listener {
    static final String P0 = "baro_p0", P0_T = "baro_p0_t", P0_SRC = "baro_p0_src";
    private SensorManager sm; private Sensor pS;
    private double p = Double.NaN;
    private Readout altR, gpsR, presR, trendR;
    private TextView srcChip, srcLine;
    private long lastUi;
    private double p1h = Double.NaN; private long p1hT;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        pS = sm.getDefaultSensor(Sensor.TYPE_PRESSURE);
        LinearLayout body = scaffold("ارتفاع‌سنج", pS != null ? "فشارسنج گوشی + کالیبراسیون با GPS" : "این گوشی فشارسنج ندارد؛ ارتفاع از GPS", 8848);
        srcChip = Ui.text(this, "", T.FS_SMALL, T.ON_ACCENT, T.MED);
        srcChip.setBackground(new Chamfer(T.GLACIER, 0, 0, T.R_S));
        srcChip.setPadding(T.dpi(12), T.dpi(6), T.dpi(12), T.dpi(6));
        LinearLayout cr = Ui.row(this); cr.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), 0);
        cr.addView(srcChip);
        body.addView(cr);
        altR = new Readout(this, "ارتفاع از سطح دریا", "متر", 72).icon(Icons.ALTI, T.SAND);
        body.addView(altR, Ui.lpm(-1, -2, 20, 8, 20, 0));
        srcLine = Ui.muted(this, "");
        srcLine.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(8));
        body.addView(srcLine);
        body.addView(Ui.hair(this));
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(10));
        r.addView(gpsR = new Readout(this, "ارتفاع GPS", "متر", 28).icon(Icons.LOCATE, T.SAND), Ui.lpw(1));
        r.addView(presR = new Readout(this, "فشار هوا", "هکتوپاسکال", 28), Ui.lpw(1));
        body.addView(r);
        body.addView(Ui.hair(this));
        trendR = new Readout(this, "روند فشار (این جلسه)", "", 20);
        body.addView(trendR, Ui.lpm(-1, -2, 20, 10, 20, 6));
        if (pS != null) {
            body.addView(Ui.section(this, "کالیبراسیون فشارسنج"));
            TextView exp = Ui.muted(this, "فشار هوا با تغییر آب‌وهوا عوض می‌شود (هر ۱ هکتوپاسکال ≈ ۸ متر). ردپا با اولین موقعیت دقیق GPS خودکار کالیبره می‌کند؛ کنار تابلوی ارتفاع یا روی قله‌ای با ارتفاع معلوم، دستی کالیبره کنید.");
            exp.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(6));
            body.addView(exp);
            LinearLayout br = Ui.row(this);
            br.setPadding(T.dpi(16), T.dpi(6), T.dpi(16), 0);
            TextView gps = Ui.button(this, "کالیبره با GPS", Ui.BTN_FILL);
            gps.setOnClickListener(v -> calibrateGps(true));
            TextView man = Ui.button(this, "ارتفاع معلوم…", Ui.BTN_OUTLINE);
            man.setOnClickListener(v -> manual());
            br.addView(gps, Ui.lpw(1)); br.addView(Ui.space(this, 1), new LinearLayout.LayoutParams(T.dpi(10), 1)); br.addView(man, Ui.lpw(1));
            body.addView(br);
            TextView rst = Ui.button(this, "بازگشت به فشار استاندارد", Ui.BTN_GHOST);
            rst.setOnClickListener(v -> { Prefs.put(P0, null); Prefs.put(P0_T, null); Prefs.put(P0_SRC, null); refresh(); });
            body.addView(rst, Ui.lpm(-1, -2, 16, 4, 16, 0));
        }
        TextView note = Ui.muted(this, "ارتفاع GPS معمولاً ±۱۰ تا ۲۰ متر خطا دارد و در دره‌ها بیشتر. ارتفاع ثبت مسیر فعلاً از GPS است.");
        note.setPadding(T.dpi(20), T.dpi(14), T.dpi(20), T.dpi(10));
        body.addView(note);
        refresh();
    }
    @Override protected void onResume() {
        super.onResume();
        if (pS != null) sm.registerListener(this, pS, SensorManager.SENSOR_DELAY_NORMAL);
        LocationHub h = LocationHub.get(this);
        h.addListener(this);
        if (h.hasPermission()) h.acquire("alti");
        else withPerms(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, () -> h.acquire("alti"), null);
    }
    @Override protected void onPause() { super.onPause(); sm.unregisterListener(this); LocationHub h = LocationHub.get(this); h.removeListener(this); h.release("alti"); }
    @Override public void onSensorChanged(SensorEvent e) {
        double v = e.values[0];
        p = Double.isNaN(p) ? v : p + 0.1 * (v - p);
        long now = System.currentTimeMillis();
        if (Double.isNaN(p1h) || now - p1hT > 3600000L) { p1h = p; p1hT = now; }
        if (now - lastUi > 500) { lastUi = now; refresh(); }
    }
    @Override public void onAccuracyChanged(Sensor s, int a) {}
    @Override public void onFix(Location l) {
        // auto-calibrate: first good GPS fix, or the last calibration is older than 6 h and came from GPS
        long age = System.currentTimeMillis() - Prefs.l(P0_T, 0);
        boolean manualCal = "manual".equals(Prefs.s(P0_SRC, ""));
        if (pS != null && !Double.isNaN(p) && (!Prefs.sp().contains(P0) || (!manualCal && age > 6 * 3600000L))) calibrateGps(false);
        refresh();
    }
    private static double vacc(Location l) { return Build.VERSION.SDK_INT >= 26 && l.hasVerticalAccuracy() ? l.getVerticalAccuracyMeters() : Double.NaN; }
    private void calibrateGps(boolean user) {
        Location l = LocationHub.get(this).last();
        if (Double.isNaN(p)) { if (user) Ui.toast(this, "فشارسنج هنوز داده نداده"); return; }
        if (l == null || !l.hasAltitude() || LocationHub.get(this).fixAgeMs() > 30000) { if (user) Ui.toast(this, "موقعیت تازهٔ GPS نیست؛ در فضای باز صبر کنید"); return; }
        double va = vacc(l);
        boolean good = !Double.isNaN(va) ? va <= 10 : l.getAccuracy() <= 10;
        if (!good && !user) return;
        if (!good) Ui.toast(this, "دقت ارتفاع GPS پایین است؛ کالیبراسیون تقریبی شد");
        Prefs.put(P0, Baro.seaLevel(p, l.getAltitude())); Prefs.put(P0_T, System.currentTimeMillis()); Prefs.put(P0_SRC, "gps");
        if (user) Ui.toast(this, "با GPS کالیبره شد");
        refresh();
    }
    private void manual() {
        if (Double.isNaN(p)) { Ui.toast(this, "فشارسنج هنوز داده نداده"); return; }
        EditText e = Ui.edit(this, "مثلاً ۴۲۰۰ (تابلوی بارگاه سوم)", "", false);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        Ui.dialog(this, "ارتفاع معلوم این نقطه (متر)", e, "کالیبره", (Ui.Act) d -> {
            try {
                double h = Double.parseDouble(Fa.ascii(e.getText().toString()).trim());
                if (h < -500 || h > 9000) throw new IllegalArgumentException();
                Prefs.put(P0, Baro.seaLevel(p, h)); Prefs.put(P0_T, System.currentTimeMillis()); Prefs.put(P0_SRC, "manual");
                d.dismiss(); refresh();
            } catch (Exception ex) { Ui.toast(this, "عدد معتبر وارد کنید"); }
        }, "انصراف", null);
    }
    private void refresh() {
        Location l = LocationHub.get(this).last();
        boolean fresh = l != null && LocationHub.get(this).fixAgeMs() < 60000 && l.hasAltitude();
        if (fresh) {
            double va = vacc(l);
            gpsR.set(Fa.grp(Math.round(l.getAltitude())), Double.isNaN(va) ? "متر" : "متر ±" + Fa.grp(Math.round(va)));
        } else gpsR.set("–");
        if (pS != null && !Double.isNaN(p)) {
            presR.set(Fa.num(p, 1));
            boolean cal = Prefs.sp().contains(P0);
            double p0 = cal ? Prefs.dbl(P0, Baro.STD_P0) : Baro.STD_P0;
            altR.set(Fa.grp(Math.round(Baro.altitude(p, p0))));
            srcChip.setText("منبع: فشارسنج");
            if (cal) {
                long age = System.currentTimeMillis() - Prefs.l(P0_T, 0);
                srcLine.setText("کالیبره با " + ("manual".equals(Prefs.s(P0_SRC, "")) ? "ارتفاع معلوم" : "GPS") + "، " + Fa.durWords(age) + " پیش · فشار مرجع " + Fa.num(p0, 1) + " هکتوپاسکال");
                srcChip.setBackground(new Chamfer(T.GLACIER, 0, 0, T.R_S));
            } else {
                srcLine.setText("هنوز کالیبره نشده؛ فرض فشار استاندارد ۱۰۱۳٫۲۵ (ممکن است ده‌ها متر خطا داشته باشد)");
                srcChip.setBackground(new Chamfer(T.SAND, 0, 0, T.R_S));
            }
            if (!Double.isNaN(p1h) && System.currentTimeMillis() - p1hT > 20 * 60000L) {
                double dp = p - p1h; long min = (System.currentTimeMillis() - p1hT) / 60000;
                trendR.set((dp >= 0 ? "+" : "−") + Fa.num(Math.abs(dp), 1) + " هکتوپاسکال در " + Fa.d(min) + " دقیقه" + (dp < -1.5 ? " — افت فشار؛ احتمال بدتر شدن هوا (یا صعود کرده‌اید)" : ""));
            } else trendR.set("پس از ۲۰ دقیقه نمایش داده می‌شود");
        } else {
            presR.set("–");
            srcChip.setText("منبع: GPS");
            srcChip.setBackground(new Chamfer(T.SAND, 0, 0, T.R_S));
            altR.set(fresh ? Fa.grp(Math.round(l.getAltitude())) : "–");
            boolean msl = l != null && l.getExtras() != null && l.getExtras().getBoolean("msl", false);
            srcLine.setText(fresh ? (msl ? "ارتفاع GPS تبدیل‌شده به سطح دریا" : "ارتفاع خام GPS (بیضوی؛ در ایران حدود ۲۰ متر اختلاف ممکن است)") : "در انتظار GPS…");
            trendR.set(pS == null ? "فشارسنج در این گوشی نیست" : "در انتظار حسگر");
        }
    }
}

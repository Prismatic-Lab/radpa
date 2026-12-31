package com.sivr.radpa;

import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Baro;
import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Geo;
import com.sivr.radpa.core.WptKind;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.CompassView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Readout;
import com.sivr.radpa.ui.Segmented;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.Collections;
import java.util.List;

/**
 * Compass: rotation-vector (fallback accelerometer+magnetometer) heading, circular low-pass smoothing, true north via
 * GeomagneticField declination, calibration hint from magnetometer accuracy, bearing lock and navigate-to-waypoint.
 */
public class CompassActivity extends BaseAct implements SensorEventListener, LocationHub.Listener {
    private SensorManager sm;
    private Sensor rotS, accS, magS;
    private final float[] rot = new float[9], rot2 = new float[9], ori = new float[3], grav = new float[3], geo = new float[3];
    private boolean hasG, hasM;
    private double heading = Double.NaN; private long lastT, lastDraw;
    private float decl; private boolean declKnown;
    private int magAcc = SensorManager.SENSOR_STATUS_ACCURACY_HIGH;
    private float headAcc = Float.NaN;
    private CompassView dial;
    private Readout hdR, tgtR, distR, eleR;
    private TextView src, calib, tgtName, devLine;
    private Segmented northSeg;
    private Db.Wpt target;
    private double lockedBearing = Double.NaN;
    private boolean aligned;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotS = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        accS = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        magS = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        LinearLayout body = scaffold("قطب‌نما", "گوشی را افقی نگه دارید؛ دور از فلز، آهن‌ربا و خودرو", 2468);
        calib = Ui.text(this, "قطب‌نما نیاز به کالیبره دارد: گوشی را چند بار به شکل عدد ۸ در هوا بچرخانید.", T.FS_SMALL, T.ON_ACCENT, T.MED);
        calib.setBackground(new Chamfer(T.SAND, 0, 0, T.R_S));
        calib.setPadding(T.dpi(14), T.dpi(10), T.dpi(14), T.dpi(10));
        calib.setVisibility(android.view.View.GONE);
        body.addView(calib, Ui.lpm(-1, -2, 16, 6, 16, 2));
        dial = new CompassView(this);
        body.addView(dial, Ui.lpm(-1, -2, 16, 4, 16, 0));
        northSeg = new Segmented(this, new String[]{"شمال جغرافیایی", "شمال مغناطیسی"}, Prefs.b("compass_mag", false) ? 1 : 0);
        northSeg.setListener(i -> Prefs.put("compass_mag", i == 1));
        body.addView(northSeg, Ui.lpm(-1, -2, 20, 6, 20, 0));
        src = Ui.muted(this, "");
        src.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), 0);
        body.addView(src);

        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(20), T.dpi(12), T.dpi(20), T.dpi(6));
        r.addView(hdR = new Readout(this, "جهت گوشی", "درجه", 32).icon(Icons.COMPASS, T.SAND), Ui.lpw(1));
        r.addView(tgtR = new Readout(this, "سمت هدف", "درجه", 32).icon(Icons.NAV, T.GLACIER), Ui.lpw(1));
        body.addView(r);
        LinearLayout r2 = Ui.row(this);
        r2.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(6));
        r2.addView(distR = new Readout(this, "فاصله", "", 26), Ui.lpw(1));
        r2.addView(eleR = new Readout(this, "اختلاف ارتفاع", "متر", 26), Ui.lpw(1));
        body.addView(r2);
        tgtName = Ui.text(this, "", T.FS_BODY, T.GLACIER, T.MED);
        tgtName.setPadding(T.dpi(20), 0, T.dpi(20), 0);
        body.addView(tgtName);
        devLine = Ui.text(this, "", T.FS_ROW, T.TEXT, T.MED);
        devLine.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), 0);
        body.addView(devLine);

        LinearLayout br = Ui.row(this);
        br.setPadding(T.dpi(16), T.dpi(14), T.dpi(16), 0);
        TextView pick = Ui.button(this, "انتخاب هدف", Ui.BTN_FILL);
        pick.setOnClickListener(v -> pickTarget());
        TextView lock = Ui.button(this, "قفل جهت فعلی", Ui.BTN_OUTLINE);
        lock.setOnClickListener(v -> {
            if (Double.isNaN(heading)) return;
            lockedBearing = Double.isNaN(lockedBearing) ? Math.round(heading) : Double.NaN;
            lock.setText(Double.isNaN(lockedBearing) ? "قفل جهت فعلی" : "باز کردن قفل");
            if (!Double.isNaN(lockedBearing)) Ui.toast(this, "جهت " + Fa.grp(Math.round(lockedBearing)) + "° قفل شد؛ نشانگر شنی را دنبال کنید");
        });
        br.addView(pick, Ui.lpw(1)); br.addView(Ui.space(this, 1), new LinearLayout.LayoutParams(T.dpi(10), 1)); br.addView(lock, Ui.lpw(1));
        body.addView(br);
        TextView clr = Ui.button(this, "حذف هدف", Ui.BTN_GHOST);
        clr.setOnClickListener(v -> { target = null; updateTarget(); });
        body.addView(clr, Ui.lpm(-1, -2, 16, 4, 16, 0));
        TextView note = Ui.muted(this, "سمت‌ها نسبت به شمال جغرافیایی (نقشه) است مگر «مغناطیسی» را انتخاب کنید. در کنار صخره‌های آهن‌دار یا خطوط برق، قطب‌نمای گوشی خطا دارد؛ با قطب‌نمای واقعی مقایسه کنید.");
        note.setPadding(T.dpi(20), T.dpi(12), T.dpi(20), T.dpi(10));
        body.addView(note);

        long wid = getIntent().getLongExtra("wpt", 0);
        if (wid > 0) target = Db.wpt(Db.get(this), wid);
        if (rotS == null && (accS == null || magS == null)) { src.setText("این گوشی حسگر قطب‌نما (مغناطیس‌سنج) ندارد."); }
        updateTarget();
    }
    @Override protected void onResume() {
        super.onResume();
        if (rotS != null) sm.registerListener(this, rotS, SensorManager.SENSOR_DELAY_GAME);
        else if (accS != null) sm.registerListener(this, accS, SensorManager.SENSOR_DELAY_GAME);
        if (magS != null) sm.registerListener(this, magS, rotS != null ? SensorManager.SENSOR_DELAY_NORMAL : SensorManager.SENSOR_DELAY_GAME);
        LocationHub h = LocationHub.get(this);
        h.addListener(this);
        if (h.hasPermission()) h.acquire("compass");
        else withPerms(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, () -> h.acquire("compass"), null);
        updateDecl(h.bestLastKnown());
    }
    @Override protected void onPause() { super.onPause(); sm.unregisterListener(this); LocationHub h = LocationHub.get(this); h.removeListener(this); h.release("compass"); }

    private void updateDecl(Location l) {
        if (l == null) return;
        decl = new GeomagneticField((float) l.getLatitude(), (float) l.getLongitude(), l.hasAltitude() ? (float) l.getAltitude() : 0f, System.currentTimeMillis()).getDeclination();
        declKnown = true;
    }
    @Override public void onSensorChanged(SensorEvent e) {
        int type = e.sensor.getType();
        boolean have = false;
        if (type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rot, e.values);
            if (e.values.length >= 5 && e.values[4] > 0) headAcc = (float) Math.toDegrees(e.values[4]);
            have = true;
        } else if (type == Sensor.TYPE_ACCELEROMETER) { lp(grav, e.values, 0.2f); hasG = true; }
        else if (type == Sensor.TYPE_MAGNETIC_FIELD) {
            if (rotS != null) return; // only used for accuracy reporting
            lp(geo, e.values, 0.25f); hasM = true;
        }
        if (rotS == null && hasG && hasM) have = SensorManager.getRotationMatrix(rot, null, grav, geo);
        if (!have) return;
        SensorManager.getOrientation(rot, ori);
        float[] m = rot;
        if (Math.abs(Math.toDegrees(ori[1])) > 55) { // phone held upright: use the camera axis as heading
            SensorManager.remapCoordinateSystem(rot, SensorManager.AXIS_X, SensorManager.AXIS_Z, rot2);
            SensorManager.getOrientation(rot2, ori); m = rot2;
        }
        double mag = (Math.toDegrees(ori[0]) + 360) % 360;
        double h = Prefs.b("compass_mag", false) || !declKnown ? mag : (mag + decl + 360) % 360;
        long now = SystemClock.uptimeMillis();
        double dt = lastT == 0 ? 0.05 : Math.min(0.5, (now - lastT) / 1000.0);
        lastT = now;
        heading = Baro.angLowPass(heading, h, 1 - Math.exp(-dt / 0.22));
        if (now - lastDraw > 33) { lastDraw = now; draw(); }
    }
    private static void lp(float[] out, float[] in, float k) { for (int i = 0; i < 3; i++) out[i] = out[i] == 0 ? in[i] : out[i] + k * (in[i] - out[i]); }
    @Override public void onAccuracyChanged(Sensor s, int acc) {
        if (s.getType() == Sensor.TYPE_MAGNETIC_FIELD) { magAcc = acc; calib.setVisibility(acc <= SensorManager.SENSOR_STATUS_ACCURACY_LOW ? android.view.View.VISIBLE : android.view.View.GONE); }
    }
    @Override public void onFix(Location l) { if (!declKnown || l.getAccuracy() < 100) updateDecl(l); updateTarget(); }

    private double targetBearing() {
        Location me = LocationHub.get(this).last();
        if (target == null || me == null) return Double.NaN;
        return Geo.bearing(me.getLatitude(), me.getLongitude(), target.lat, target.lon);
    }
    private void updateTarget() {
        Location me = LocationHub.get(this).last();
        if (target == null) {
            tgtName.setText("هدفی انتخاب نشده — یک نقطهٔ نشانه را برای مسیریابی انتخاب کنید.");
            tgtName.setTextColor(T.MUTED); tgtR.set("–"); distR.set("–"); eleR.set("–");
            return;
        }
        tgtName.setText("هدف: " + (target.name == null ? WptKind.fa(target.kind) : target.name) + " (" + WptKind.fa(target.kind) + ")");
        tgtName.setTextColor(T.GLACIER);
        if (me == null) { tgtR.set("–"); distR.set("در انتظار GPS"); eleR.set("–"); return; }
        double d = Geo.dist(me.getLatitude(), me.getLongitude(), target.lat, target.lon);
        double brg = targetBearing();
        if (Prefs.b("compass_mag", false) && declKnown) brg = (brg - decl + 360) % 360;
        tgtR.set(Fa.grp(Math.round(brg) % 360));
        distR.set(d >= 1000 ? Fa.km(d) : Fa.grp(Math.round(d)), d >= 1000 ? "کیلومتر" : "متر");
        eleR.set(Double.isNaN(target.ele) || !me.hasAltitude() ? "–" : (target.ele >= me.getAltitude() ? "+" : "−") + Fa.grp(Math.round(Math.abs(target.ele - me.getAltitude()))));
        draw();
    }
    private void draw() {
        double tb = targetBearing();
        if (!Double.isNaN(tb) && Prefs.b("compass_mag", false) && declKnown) tb = (tb - decl + 360) % 360;
        String sub = Prefs.b("compass_mag", false) ? "مغناطیسی" : declKnown ? "جغرافیایی" : "مغناطیسی (بدون موقعیت)";
        dial.set((float) heading, (float) tb, (float) lockedBearing, sub);
        if (Double.isNaN(heading)) return;
        hdR.set(Fa.grp(Math.round(heading) % 360));
        double ref = !Double.isNaN(tb) ? tb : lockedBearing;
        if (!Double.isNaN(ref)) {
            double dev = Baro.angDiff(heading, ref);
            boolean ok = Math.abs(dev) <= 5;
            devLine.setText(ok ? "در جهت درست هستید ✓" : Fa.grp(Math.round(Math.abs(dev))) + "° به " + (dev > 0 ? "راست" : "چپ") + " بچرخید");
            devLine.setTextColor(ok ? T.GLACIER : T.TEXT);
            if (ok && !aligned) dial.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            aligned = ok;
        } else devLine.setText("");
        StringBuilder s = new StringBuilder(rotS != null ? "حسگر: بردار چرخش" : "حسگر: شتاب‌سنج + مغناطیس‌سنج");
        if (!Float.isNaN(headAcc)) s.append(" · دقت ±").append(Fa.grp(Math.round(headAcc))).append("°");
        if (declKnown) s.append(" · انحراف مغناطیسی ").append(Fa.num(Math.abs(decl), 1)).append("° ").append(decl >= 0 ? "شرقی" : "غربی");
        if (magAcc <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) s.append(" · کالیبره نیست");
        src.setText(s.toString());
    }
    private void pickTarget() {
        List<Db.Wpt> ws = Db.wpts(Db.get(this), null, null);
        if (ws.isEmpty()) { Ui.toast(this, "نقطهٔ نشانه‌ای ندارید؛ از «نقاط نشانه» یا نگه‌داشتن انگشت روی نقشه بسازید"); return; }
        Location me = LocationHub.get(this).last();
        if (me != null) { final double la = me.getLatitude(), lo = me.getLongitude(); Collections.sort(ws, (x, y) -> Double.compare(Geo.dist(la, lo, x.lat, x.lon), Geo.dist(la, lo, y.lat, y.lon))); }
        LinearLayout l = Ui.col(this);
        final android.app.Dialog[] dd = new android.app.Dialog[1];
        for (Db.Wpt w : ws) {
            String db = Waypoints.distBearing(me, w.lat, w.lon);
            LinearLayout row = Ui.listRow(this, Icons.wpt(w.kind), w.name == null ? WptKind.fa(w.kind) : w.name, WptKind.fa(w.kind) + (db == null ? "" : " · " + db), null);
            row.setPadding(T.dpi(4), T.dpi(8), T.dpi(4), T.dpi(8));
            row.setOnClickListener(v -> { target = w; updateTarget(); dd[0].dismiss(); });
            l.addView(row);
        }
        dd[0] = Ui.dialog(this, "مسیریابی به…", l, "بستن", null);
    }
}

package com.sivr.radpa;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Geo;
import com.sivr.radpa.ui.Segmented;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.Locale;

/** Huge, readable coordinates for reading out to rescuers: decimal, DMS, UTM, altitude, accuracy. Screen on, max brightness. */
public class CoordsActivity extends BaseAct implements LocationHub.Listener {
    private TextView dec, dms, utm, alt, acc, age;
    private boolean latin;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams lp = getWindow().getAttributes(); lp.screenBrightness = 1f; getWindow().setAttributes(lp);
        LinearLayout body = scaffold("مختصات من", "برای خواندن پشت تلفن به امدادگر", 35);
        Segmented digits = new Segmented(this, new String[]{"ارقام فارسی", "Latin 123"}, 0);
        digits.setListener(i -> { latin = i == 1; onFix(LocationHub.get(this).last()); });
        body.addView(digits, Ui.lpm(-1, -2, 20, 8, 20, 8));
        body.addView(Ui.section(this, "عرض و طول جغرافیایی (اعشاری)"));
        dec = big(34); body.addView(dec);
        body.addView(Ui.section(this, "درجه، دقیقه، ثانیه"));
        dms = big(28); body.addView(dms);
        body.addView(Ui.section(this, "UTM"));
        utm = big(28); body.addView(utm);
        body.addView(Ui.section(this, "ارتفاع و دقت"));
        alt = big(30); body.addView(alt);
        acc = big(20); acc.setTextColor(T.SAND); body.addView(acc);
        age = Ui.muted(this, ""); age.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), 0); body.addView(age);
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(16), T.dpi(20), T.dpi(16), 0);
        TextView copy = Ui.button(this, "کپی", Ui.BTN_FILL);
        copy.setOnClickListener(v -> {
            Location l = LocationHub.get(this).last(); if (l == null) return;
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("coords", Sms.text("crumb", l)));
            Ui.toast(this, "کپی شد");
        });
        TextView sms = Ui.button(this, "ارسال با پیامک", Ui.BTN_OUTLINE);
        sms.setOnClickListener(v -> {
            Location l = LocationHub.get(this).last(); if (l == null) { Ui.toast(this, "موقعیت در دسترس نیست"); return; }
            Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).putExtra("sms_body", Sms.text("crumb", l));
            try { startActivity(i); } catch (Exception e) { Ui.toast(this, "برنامهٔ پیامک پیدا نشد"); }
        });
        r.addView(copy, Ui.lpw(1)); View g = new View(this); r.addView(g, new LinearLayout.LayoutParams(T.dpi(10), 1)); r.addView(sms, Ui.lpw(1));
        body.addView(r);
    }
    private TextView big(float sp) {
        TextView t = Ui.text(this, "–", sp, T.TEXT, T.BOLD);
        t.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(2));
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        t.setTextIsSelectable(true);
        return t;
    }
    private String D(String s) { return latin ? s : Fa.d(s); }
    @Override public void onFix(Location l) {
        if (l == null) { dec.setText("در انتظار GPS…"); return; }
        dec.setText(D(String.format(Locale.US, "%.6f\n%.6f", l.getLatitude(), l.getLongitude())));
        dms.setText(D(Geo.dms(l.getLatitude(), true) + "\n" + Geo.dms(l.getLongitude(), false)));
        Geo.Utm u = Geo.utm(l.getLatitude(), l.getLongitude());
        utm.setText(D(String.format(Locale.US, "%d%c\nE %.0f\nN %.0f", u.zone, u.band, u.easting, u.northing)));
        alt.setText(l.hasAltitude() ? D(String.format(Locale.US, "%.0f", l.getAltitude())) + " متر" : "ارتفاع نامعلوم");
        acc.setText("دقت ± " + D(String.format(Locale.US, "%.0f", l.getAccuracy())) + " متر");
        long a = LocationHub.get(this).fixAgeMs();
        age.setText(a < 60000 ? "به‌روز: " + Fa.d(a / 1000) + " ثانیه پیش" : "آخرین موقعیت: " + Fa.durWords(a) + " پیش");
    }
    @Override protected void onResume() {
        super.onResume();
        LocationHub h = LocationHub.get(this); h.addListener(this); if (h.hasPermission()) h.acquire("coords");
        onFix(h.last() != null ? h.last() : h.bestLastKnown());
    }
    @Override protected void onPause() { super.onPause(); LocationHub h = LocationHub.get(this); h.removeListener(this); h.release("coords"); }
}

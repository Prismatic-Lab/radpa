package com.sivr.radpa;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Toggle;
import com.sivr.radpa.ui.Ui;

/** Health settings: Health Connect permissions (Android 14+), auto-write of hikes, and the step-counter fallback. */
public class HealthActivity extends BaseAct {
    private TextView hcStatus, stepStatus;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("سلامت", "قدم و ضربان قلب هر برنامه از Health Connect؛ ثبت کوهپیمایی به‌عنوان فعالیت", 7272);
        body.addView(Ui.section(this, "Health Connect"));
        hcStatus = Ui.body(this, "");
        hcStatus.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(6));
        body.addView(hcStatus);
        if (Health.available(this)) {
            LinearLayout r = Ui.row(this);
            r.setPadding(T.dpi(16), T.dpi(4), T.dpi(16), T.dpi(4));
            TextView grant = Ui.button(this, "دادن مجوزها", Ui.BTN_FILL);
            grant.setOnClickListener(v -> withPerms(Health.PERMS, this::refresh, () -> {
                refresh();
                Ui.dialog(this, "مجوزها کامل داده نشد", Ui.body(this, "می‌توانید از صفحهٔ Health Connect مجوزهای ردپا را دستی روشن کنید."),
                        "باز کردن Health Connect", (Ui.Act) d -> { d.dismiss(); openManage(); }, "بستن", null);
            }));
            TextView manage = Ui.button(this, "تنظیمات Health Connect", Ui.BTN_OUTLINE);
            manage.setOnClickListener(v -> openManage());
            r.addView(grant, Ui.lpw(1)); r.addView(Ui.space(this, 1), new LinearLayout.LayoutParams(T.dpi(10), 1)); r.addView(manage, Ui.lpw(1));
            body.addView(r);
            Toggle auto = new Toggle(this, Prefs.b(Health.AUTO_WRITE, false));
            LinearLayout ar = Ui.listRow(this, Icons.HEART, "ثبت خودکار کوهپیمایی", "پس از پایان هر ثبت، به‌عنوان فعالیت «کوهپیمایی» در Health Connect ذخیره شود", auto);
            auto.setListener(on -> {
                if (on && !Health.canWrite(this)) withPerms(new String[]{Health.WRITE_EX}, () -> Prefs.put(Health.AUTO_WRITE, true), () -> { auto.set(false, false); Ui.toast(this, "مجوز ثبت فعالیت داده نشد"); });
                else Prefs.put(Health.AUTO_WRITE, on);
            });
            body.addView(ar);
        }
        body.addView(Ui.section(this, "شمارش قدم با حسگر گوشی"));
        stepStatus = Ui.body(this, "");
        stepStatus.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(6));
        body.addView(stepStatus);
        Toggle st = new Toggle(this, Prefs.b(StepMonitor.ON, true) && StepMonitor.permitted(this));
        LinearLayout sr = Ui.listRow(this, Icons.BOOT, "شمارش قدم هنگام ثبت", "اگر Health Connect داده نداشت، قدم‌ها از حسگر گوشی شمرده می‌شود (مجوز «فعالیت بدنی»)", st);
        st.setListener(on -> {
            if (on && Build.VERSION.SDK_INT >= 29 && !StepMonitor.permitted(this))
                withPerms(new String[]{Manifest.permission.ACTIVITY_RECOGNITION}, () -> { Prefs.put(StepMonitor.ON, true); refresh(); }, () -> { st.set(false, false); Ui.toast(this, "مجوز فعالیت بدنی داده نشد"); });
            else { Prefs.put(StepMonitor.ON, on); refresh(); }
        });
        body.addView(sr);
        TextView note = Ui.muted(this, "ضربان قلب فقط وقتی هست که ساعت یا مچ‌بند هوشمند داده‌اش را در Health Connect بنویسد. داده‌های سلامت فقط روی گوشی شما می‌ماند و جایی ارسال نمی‌شود.");
        note.setPadding(T.dpi(20), T.dpi(14), T.dpi(20), T.dpi(10));
        body.addView(note);
        TextView priv = Ui.button(this, "سیاست حریم خصوصی داده‌های سلامت", Ui.BTN_GHOST);
        priv.setOnClickListener(v -> startActivity(new Intent(this, HealthRationaleActivity.class)));
        body.addView(priv, Ui.lpm(-1, -2, 16, 0, 16, 0));
        refresh();
    }
    private void openManage() {
        Intent i = Health.manageIntent(this);
        try { if (i != null) startActivity(i); } catch (Exception e) {
            try { startActivity(new Intent("android.health.connect.action.HEALTH_HOME_SETTINGS")); } catch (Exception e2) { Ui.toast(this, "صفحهٔ Health Connect باز نشد"); }
        }
    }
    @Override protected void onResume() { super.onResume(); if (hcStatus != null) refresh(); }
    private void refresh() {
        if (Build.VERSION.SDK_INT < 34) hcStatus.setText("Health Connect داخلی از اندروید ۱۴ به بعد در دسترس است. در این گوشی فقط شمارش قدم با حسگر کار می‌کند.");
        else if (!Health.available(this)) hcStatus.setText("Health Connect در این گوشی فعال نیست.");
        else hcStatus.setText(Health.grantedSummary(this));
        boolean sensor = StepMonitor.hasSensor(this);
        stepStatus.setText(!sensor ? "این گوشی حسگر شمارش قدم ندارد." : StepMonitor.permitted(this) ? (Prefs.b(StepMonitor.ON, true) ? "فعال — هنگام ثبت مسیر قدم‌ها شمرده می‌شود." : "خاموش") : "مجوز «فعالیت بدنی» داده نشده.");
    }
}

package com.sivr.radpa;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/** Realme/ColorOS background-survival guide with live status of every permission that matters. */
public class BatteryGuideActivity extends BaseAct {
    private LinearLayout status;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("باتری و پس‌زمینه", "Realme برنامه‌های پس‌زمینه را می‌بندد؛ این تنظیمات ثبت مسیر را زنده نگه می‌دارند", 2024);
        body.addView(Ui.section(this, "وضعیت"));
        status = Ui.col(this);
        body.addView(status);
        body.addView(Ui.section(this, "Realme UI (اندروید ۱۴) — گام‌به‌گام"));
        String[] steps = {
                "۱. تنظیمات ← برنامه‌ها ← مدیریت برنامه ← ردپا ← «مصرف باتری»: «اجازهٔ فعالیت در پس‌زمینه» و «اجازهٔ راه‌اندازی خودکار» را روشن کنید.",
                "۲. در همان صفحه «بهینه‌سازی مصرف باتری» را روی «بدون محدودیت / بهینه نشود» بگذارید (دکمهٔ زیر).",
                "۳. در صفحهٔ برنامه‌های اخیر، کارت ردپا را پایین بکشید (یا منوی سه‌نقطه) و «قفل» کنید تا با پاک‌سازی بسته نشود.",
                "۴. تنظیمات ← باتری: «حالت صرفه‌جویی» و «بهینه‌سازی هوشمند خواب/Sleep standby optimization» را هنگام برنامهٔ کوه خاموش کنید.",
                "۵. مجوز موقعیت مکانی ردپا را «همیشه مجاز» و «دقیق» بگذارید.",
                "۶. پیش از حرکت یک ثبت آزمایشی ۵ دقیقه‌ای با صفحهٔ خاموش انجام دهید و ببینید مسافت ثبت می‌شود."};
        for (String s : steps) { TextView t = Ui.body(this, s); t.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(6)); body.addView(t); }
        body.addView(Ui.section(this, "میان‌برها"));
        LinearLayout r1 = Ui.listRow(this, Icons.GEAR, "صفحهٔ اطلاعات برنامه", "مجوزها، مصرف باتری، اجرای خودکار", null);
        r1.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        body.addView(r1);
        LinearLayout r2 = Ui.listRow(this, Icons.BATTERY, "مدیریت راه‌اندازی خودکار (Realme/ColorOS)", "اگر باز نشد، از مسیر گام ۱ بروید", null);
        r2.setOnClickListener(v -> openAutostart());
        body.addView(r2);
        LinearLayout r3 = Ui.listRow(this, Icons.BATTERY, "فهرست بهینه‌سازی باتری", null, null);
        r3.setOnClickListener(v -> tryStart(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        body.addView(r3);
    }
    @Override protected void onResume() { super.onResume(); refresh(); }
    private void refresh() {
        status.removeAllViews();
        PowerManager pm = getSystemService(PowerManager.class);
        boolean bat = pm.isIgnoringBatteryOptimizations(getPackageName());
        item(bat, "بهینه‌سازی باتری خاموش است", "بهینه‌سازی باتری روشن است — بزنید", () -> {
            try { startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); }
            catch (Exception e) { tryStart(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
        });
        boolean loc = has(Manifest.permission.ACCESS_FINE_LOCATION);
        item(loc, "مجوز موقعیت دقیق داده شده", "مجوز موقعیت داده نشده — بزنید", () -> withPerms(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, this::refresh, this::refresh));
        if (Build.VERSION.SDK_INT >= 29) {
            boolean bg = has(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
            item(bg, "موقعیت «همیشه مجاز» است", "موقعیت فقط هنگام استفاده — برای اطمینان «همیشه» را انتخاب کنید", () -> {
                if (!loc) { Ui.toast(this, "ابتدا مجوز موقعیت را بدهید"); return; }
                withPerms(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, this::refresh, this::refresh);
            });
        }
        if (Build.VERSION.SDK_INT >= 33) {
            boolean n = has(Manifest.permission.POST_NOTIFICATIONS);
            item(n, "اعلان‌ها مجاز است", "اعلان‌ها غیرفعال است — بزنید", () -> withPerms(new String[]{Manifest.permission.POST_NOTIFICATIONS}, this::refresh, this::refresh));
        }
        boolean sms = has(Manifest.permission.SEND_SMS);
        item(sms, "مجوز پیامک (SOS) داده شده", "مجوز پیامک داده نشده — بزنید", () -> withPerms(new String[]{Manifest.permission.SEND_SMS}, this::refresh, this::refresh));
        if (Build.VERSION.SDK_INT >= 31) {
            boolean ex = getSystemService(AlarmManager.class).canScheduleExactAlarms();
            item(ex, "هشدار دقیق زمان بازگشت مجاز است", "هشدار دقیق مجاز نیست — بزنید", () -> tryStart(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))));
        }
        if (Build.VERSION.SDK_INT >= 34) {
            boolean fs = getSystemService(NotificationManager.class).canUseFullScreenIntent();
            item(fs, "هشدار تمام‌صفحه مجاز است", "هشدار تمام‌صفحه مجاز نیست — بزنید", () -> tryStart(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName()))));
        }
    }
    private void item(boolean ok, String okText, String badText, Runnable fix) {
        TextView t = Ui.text(this, (ok ? "✓  " : "!  ") + (ok ? okText : badText), T.FS_BODY, ok ? T.GLACIER : T.ORANGE, T.MED);
        t.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(10));
        if (!ok) { Ui.rippleRow(t); t.setOnClickListener(v -> fix.run()); }
        status.addView(t);
        status.addView(Ui.hair(this));
    }
    private void tryStart(Intent i) { try { startActivity(i); } catch (Exception e) { Ui.toast(this, "این صفحه در گوشی شما در دسترس نیست"); } }
    private void openAutostart() {
        String[][] comps = {
                {"com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
                {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                {"com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"},
                {"com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"},
                {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
                {"com.realme.securitycheck", "com.realme.securitycheck.MainActivity"}};
        for (String[] c : comps) {
            try { startActivity(new Intent().setComponent(new ComponentName(c[0], c[1])).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (Exception ignored) {}
        }
        Ui.toast(this, "صفحهٔ اجرای خودکار پیدا نشد؛ از «اطلاعات برنامه» اقدام کنید");
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }
}

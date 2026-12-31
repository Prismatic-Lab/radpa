package com.sivr.radpa;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;

import com.sivr.radpa.ui.T;

public class App extends Application {
    public static final String CH_REC = "rec", CH_ALERT = "alert", CH_ALARM = "alarm", CH_DL = "download", CH_SOS = "sos", CH_REMIND = "remind";
    private static App inst;
    public static App get() { return inst; }
    @Override public void onCreate() {
        super.onCreate();
        inst = this;
        T.init(this);
        Prefs.init(this);
        channels();
        // Phase 2 SafetyMonitor hooks (run inside RecordService while recording)
        if (!SafetyMonitor.Registry.MONITORS.contains(FallMonitor.INSTANCE)) SafetyMonitor.Registry.MONITORS.add(FallMonitor.INSTANCE);
        if (!SafetyMonitor.Registry.MONITORS.contains(StepMonitor.INSTANCE)) SafetyMonitor.Registry.MONITORS.add(StepMonitor.INSTANCE);
    }
    private void channels() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel rec = new NotificationChannel(CH_REC, "ثبت مسیر", NotificationManager.IMPORTANCE_LOW);
        rec.setDescription("وضعیت زندهٔ ثبت مسیر"); rec.setShowBadge(false);
        NotificationChannel alert = new NotificationChannel(CH_ALERT, "هشدار خروج از مسیر", NotificationManager.IMPORTANCE_HIGH);
        alert.enableVibration(true); alert.setVibrationPattern(new long[]{0, 600, 250, 600, 250, 900});
        alert.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        NotificationChannel alarm = new NotificationChannel(CH_ALARM, "زمان بازگشت", NotificationManager.IMPORTANCE_HIGH);
        alarm.enableVibration(true); alarm.setBypassDnd(true);
        alarm.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        NotificationChannel dl = new NotificationChannel(CH_DL, "دانلود نقشه", NotificationManager.IMPORTANCE_LOW);
        NotificationChannel sos = new NotificationChannel(CH_SOS, "پیامک‌های ایمنی", NotificationManager.IMPORTANCE_HIGH);
        nm.createNotificationChannel(rec); nm.createNotificationChannel(alert); nm.createNotificationChannel(alarm);
        nm.createNotificationChannel(dl); nm.createNotificationChannel(sos);
        NotificationChannel rem = new NotificationChannel(CH_REMIND, "یادآوری‌ها (تمرین، پشتیبان)", NotificationManager.IMPORTANCE_DEFAULT);
        rem.setDescription("یادآوری جلسهٔ تمرین روزانه و پشتیبان‌گیری ماهانه");
        nm.createNotificationChannel(rem);
    }
}

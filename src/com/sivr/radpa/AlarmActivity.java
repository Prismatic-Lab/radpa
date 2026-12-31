package com.sivr.radpa;

import android.app.KeyguardManager;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.ui.ContourDrawable;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/** Full-screen return-time alarm: loud until the user answers. */
public class AlarmActivity extends BaseAct {
    private MediaPlayer mp; private Vibrator vib;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); getSystemService(KeyguardManager.class).requestDismissKeyguard(this, null); }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        LinearLayout c = Ui.col(this);
        c.setBackground(new ContourDrawable(911, T.ALARM_BG, 1.2f, false));
        c.setGravity(Gravity.CENTER);
        c.setPadding(T.dpi(28), T.dpi(28), T.dpi(28), T.dpi(28));
        TextView t = Ui.text(this, "زمان بازگشت رسید", 30, T.TEXT, T.BOLD); t.setGravity(Gravity.CENTER);
        TextView s = Ui.text(this, "سالم هستید؟\nاگر تا " + Fa.d(Prefs.i(Prefs.GRACE_MIN, 30)) + " دقیقه پاسخ ندهید، موقعیت شما برای مخاطبان اضطراری پیامک می‌شود.", T.FS_H2, T.SAND, T.MED);
        s.setGravity(Gravity.CENTER);
        TextView ok = Ui.button(this, "سالمم / برگشتم", Ui.BTN_ACCENT); ok.setTextSize(20); ok.setMinHeight(T.dpi(68));
        TextView sn = Ui.button(this, "+۳۰ دقیقه وقت بیشتر", Ui.BTN_OUTLINE); sn.setMinHeight(T.dpi(56));
        c.addView(t); c.addView(Ui.space(this, 12)); c.addView(s);
        c.addView(ok, Ui.lpm(-1, -2, 0, 36, 0, 0)); c.addView(sn, Ui.lpm(-1, -2, 0, 12, 0, 0));
        ok.setOnClickListener(v -> { ReturnAlarm.ack(this); finish(); });
        sn.setOnClickListener(v -> { ReturnAlarm.snooze(this, 30); Ui.toast(this, "هشدار ۳۰ دقیقهٔ دیگر تکرار می‌شود"); finish(); });
        setRoot(c);
        barColors(T.ALARM_BG, T.ALARM_BG, T.LIGHT);
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            mp.setDataSource(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
            mp.setLooping(true); mp.prepare(); mp.start();
        } catch (Exception ignored) {}
        vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        try { vib.vibrate(VibrationEffect.createWaveform(new long[]{0, 800, 400, 800, 400}, 0)); } catch (Exception ignored) {}
    }
    @Override protected void onDestroy() {
        try { if (mp != null) { mp.stop(); mp.release(); } } catch (Exception ignored) {}
        try { if (vib != null) vib.cancel(); } catch (Exception ignored) {}
        super.onDestroy();
    }
    @Override public void onBackPressed() { /* require an explicit answer */ }
}

package com.sivr.radpa;

import android.app.KeyguardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.FallLogic;
import com.sivr.radpa.ui.ContourDrawable;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/** Full-screen «خوبی؟» with a 60 s countdown ring. Shown over the lock screen; the timer itself lives in FallMonitor. */
public class FallAlertActivity extends BaseAct implements FallMonitor.Listener {
    private Ring ring; private TextView secs;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); getSystemService(KeyguardManager.class).requestDismissKeyguard(this, null); }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        FallMonitor m = FallMonitor.INSTANCE;
        LinearLayout c = Ui.col(this);
        c.setBackground(new ContourDrawable(4040, T.ALARM_BG, 1.2f, false));
        c.setGravity(Gravity.CENTER);
        c.setPadding(T.dpi(26), T.dpi(20), T.dpi(26), T.dpi(20));
        TextView t = Ui.text(this, "خوبی؟", 54, T.TEXT, T.BOLD); t.setGravity(Gravity.CENTER);
        TextView why = Ui.text(this, (m.test ? "(آزمایش) " : "") + (m.reason == FallLogic.IMPACT ? "ضربهٔ شدید و سپس بی‌حرکتی تشخیص داده شد." : "مدتی است هیچ حرکتی ثبت نشده."), T.FS_H2, T.SAND, T.MED);
        why.setGravity(Gravity.CENTER);
        android.widget.FrameLayout fr = new android.widget.FrameLayout(this);
        ring = new Ring(this);
        fr.addView(ring, new android.widget.FrameLayout.LayoutParams(T.dpi(190), T.dpi(190), Gravity.CENTER));
        secs = Ui.text(this, "", 52, T.RED, T.BOLD); secs.setGravity(Gravity.CENTER);
        fr.addView(secs, new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        TextView info = Ui.text(this, "اگر پاسخ ندهید، پیامک SOS با مختصات شما برای مخاطبان اضطراری ارسال می‌شود.", T.FS_BODY, T.TEXT, T.REG);
        info.setGravity(Gravity.CENTER);
        TextView ok = Ui.button(this, "خوبم", Ui.BTN_ACCENT); ok.setTextSize(24); ok.setMinHeight(T.dpi(76));
        TextView snooze = Ui.button(this, "خوبم — ۳۰ دقیقه استراحت می‌کنم", Ui.BTN_OUTLINE); snooze.setMinHeight(T.dpi(54));
        TextView help = Ui.button(this, "کمک لازم دارم — همین حالا SOS", Ui.BTN_DANGER); help.setMinHeight(T.dpi(54));
        c.addView(t); c.addView(why); c.addView(fr, Ui.lpm(-1, T.dpi(200), 0, 14, 0, 8)); c.addView(info);
        c.addView(ok, Ui.lpm(-1, -2, 0, 22, 0, 0));
        if (m.reason == FallLogic.INACTIVITY) c.addView(snooze, Ui.lpm(-1, -2, 0, 10, 0, 0));
        c.addView(help, Ui.lpm(-1, -2, 0, 10, 0, 0));
        ok.setOnClickListener(v -> { m.cancel(false); finish(); });
        snooze.setOnClickListener(v -> { m.cancel(true); Ui.toast(this, "هشدار بی‌حرکتی تا ۳۰ دقیقه خاموش است"); finish(); });
        help.setOnClickListener(v -> { m.sendSos(); finish(); });
        setRoot(c);
        barColors(T.ALARM_BG, T.ALARM_BG, T.LIGHT);
        if (!m.alerting) { finish(); return; }
        tick.run();
    }
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            FallMonitor m = FallMonitor.INSTANCE;
            if (!m.alerting) { finish(); return; }
            long left = Math.max(0, m.deadline - SystemClock.elapsedRealtime());
            secs.setText(Fa.d((left + 999) / 1000));
            ring.f = left / (float) FallMonitor.COUNTDOWN_MS; ring.invalidate();
            secs.postDelayed(this, 200);
        }
    };
    @Override protected void onResume() { super.onResume(); FallMonitor.LISTENERS.add(this); }
    @Override protected void onPause() { super.onPause(); FallMonitor.LISTENERS.remove(this); }
    @Override public void onAlertChanged() { runOnUiThread(() -> { if (!FallMonitor.INSTANCE.alerting) finish(); }); }
    @Override public void onBackPressed() { /* explicit answer required */ }
    static final class Ring extends View {
        float f = 1; final Paint bg = T.stroke(T.alpha(T.RED, 0.25f), 10), fg = T.stroke(T.RED, 10); final RectF r = new RectF();
        Ring(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            float p = T.dp(8); r.set(p, p, getWidth() - p, getHeight() - p);
            c.drawArc(r, 0, 360, false, bg); c.drawArc(r, -90, -360 * f, false, fg);
        }
    }
}

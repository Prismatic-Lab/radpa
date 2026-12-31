package com.sivr.radpa;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;

import com.sivr.radpa.core.FallLogic;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Fall / inactivity detection while recording (SafetyMonitor hook). The accelerometer runs at ~25 Hz on a background thread
 * and feeds core.FallLogic; on an event the user gets a loud full-screen «خوبی؟» with a 60 s countdown. No answer → the SOS
 * SMS (kind "fall") with coordinates goes to all emergency contacts. Disabled with the settings toggle; suspended while paused.
 */
public final class FallMonitor implements SafetyMonitor, SensorEventListener {
    public static final String ON = "fall_on", IMPACT = "fall_impact", IDLE = "fall_idle", IDLE_MIN = "fall_idle_min";
    public static final FallMonitor INSTANCE = new FallMonitor();
    static final int NID = 61, NID_SENT = 62;
    public static final long COUNTDOWN_MS = 60000;
    public interface Listener { void onAlertChanged(); }
    public static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private Context ctx; private long tripId;
    private final FallLogic logic = new FallLogic();
    private SensorManager sm; private boolean reg, running;
    private HandlerThread th; private Handler bg;
    private final Handler main = new Handler(Looper.getMainLooper());
    // alert state (main thread)
    public volatile boolean alerting, test; public volatile int reason; public volatile long deadline;
    private long snoozeIdleUntil;
    private MediaPlayer mp; private int savedVol = -1;

    public static boolean enabled() { return Prefs.b(ON, true) && (Prefs.b(IMPACT, true) || Prefs.b(IDLE, true)); }

    @Override public void onStart(Context c, long tripId) {
        ctx = c.getApplicationContext(); this.tripId = tripId;
        if (!enabled()) return;
        running = true;
        configure();
        startSensors();
    }
    private void configure() {
        synchronized (logic) {
            logic.impactOn = Prefs.b(IMPACT, true);
            logic.inactivityOn = Prefs.b(IDLE, true);
            logic.inactivityMs = Math.max(3, Prefs.i(IDLE_MIN, 10)) * 60000L;
            logic.reset(SystemClock.elapsedRealtime());
        }
    }
    /** Settings changed: re-read while a recording runs. */
    public static void settingsChanged() {
        FallMonitor m = INSTANCE;
        if (m.ctx == null || RecState.status == RecState.IDLE) return;
        if (!enabled()) { m.running = false; m.stopSensors(); return; }
        m.running = true; m.configure();
        if (RecState.status == RecState.REC) m.startSensors();
    }
    private void startSensors() {
        if (reg || ctx == null) return;
        sm = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);
        Sensor acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (th == null) { th = new HandlerThread("radpa-fall"); th.start(); bg = new Handler(th.getLooper()); }
        if (acc != null) reg = sm.registerListener(this, acc, 40000, 1000000, bg);
        bg.removeCallbacks(tick); bg.postDelayed(tick, 5000);
    }
    private void stopSensors() {
        if (sm != null && reg) sm.unregisterListener(this);
        reg = false;
        if (bg != null) bg.removeCallbacks(tick);
    }
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            int ev;
            synchronized (logic) { ev = logic.tick(SystemClock.elapsedRealtime()); }
            if (ev == FallLogic.INACTIVITY && SystemClock.elapsedRealtime() < snoozeIdleUntil) ev = FallLogic.NONE;
            if (ev != FallLogic.NONE) { final int e = ev; main.post(() -> alert(e, false)); }
            if (reg) bg.postDelayed(this, 5000);
        }
    };
    @Override public void onSensorChanged(SensorEvent e) {
        float x = e.values[0], y = e.values[1], z = e.values[2];
        double mag = Math.sqrt(x * x + y * y + z * z);
        long t = SystemClock.elapsedRealtime() - (SystemClock.elapsedRealtimeNanos() - e.timestamp) / 1000000L;
        int ev;
        synchronized (logic) { ev = logic.onAccel(t, mag); }
        if (ev == FallLogic.IMPACT) main.post(() -> alert(FallLogic.IMPACT, false));
    }
    @Override public void onAccuracyChanged(Sensor s, int a) {}
    @Override public void onFix(Location l) {
        if (!running) return;
        synchronized (logic) { logic.onFix(SystemClock.elapsedRealtime(), l.getLatitude(), l.getLongitude(), l.hasAccuracy() ? l.getAccuracy() : Double.NaN, l.hasSpeed() ? l.getSpeed() : Double.NaN); }
    }
    @Override public void onPause() { stopSensors(); }
    @Override public void onResume() { if (running) { synchronized (logic) { logic.reset(SystemClock.elapsedRealtime()); } startSensors(); } }
    @Override public void onStop() { running = false; stopSensors(); if (alerting && !test) cancel(false); }

    // ---- alert flow ----
    /** Starts the «خوبی؟» alarm. test=true never sends SMS. */
    public void alert(int why, boolean isTest) {
        if (alerting) return;
        if (ctx == null) ctx = App.get();
        alerting = true; test = isTest; reason = why;
        deadline = SystemClock.elapsedRealtime() + COUNTDOWN_MS;
        if (!isTest) Db.event(ctx, "fall_alert", tripId, Double.NaN, 0, why == FallLogic.IMPACT ? "impact" : "inactivity");
        LocationHub.get(ctx).acquire("fall-warm");
        startSound();
        Intent fi = new Intent(ctx, FallAlertActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent fp = PendingIntent.getActivity(ctx, 61, fi, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent ok = new Intent(ctx, Receiver.class).setAction("ok");
        Notification n = new Notification.Builder(ctx, App.CH_ALARM).setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("خوبی؟").setContentText(why == FallLogic.IMPACT ? "ضربهٔ شدید و بی‌حرکتی تشخیص داده شد" : "مدتی است حرکتی ثبت نشده")
                .setCategory(Notification.CATEGORY_ALARM).setPriority(Notification.PRIORITY_MAX).setOngoing(true).setColor(0xFFE5484D)
                .setFullScreenIntent(fp, true).setContentIntent(fp)
                .addAction(new Notification.Action.Builder(null, "خوبم", PendingIntent.getBroadcast(ctx, 63, ok, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build())
                .build();
        try { ctx.getSystemService(NotificationManager.class).notify(NID, n); } catch (Exception ignored) {}
        try { ctx.startActivity(fi); } catch (Exception ignored) {} // works when in foreground; otherwise the full-screen intent shows it
        main.removeCallbacks(timeout);
        main.postDelayed(timeout, COUNTDOWN_MS);
        fire();
    }
    private final Runnable timeout = () -> { if (alerting) sendSos(); };
    /** User answered. snoozeIdle: also suppress inactivity alerts for 30 minutes. */
    public void cancel(boolean snoozeIdle) {
        if (!alerting) return;
        alerting = false;
        main.removeCallbacks(timeout);
        stopSound();
        if (ctx != null) {
            ctx.getSystemService(NotificationManager.class).cancel(NID);
            LocationHub.get(ctx).release("fall-warm");
            if (!test) Db.event(ctx, "fall_ok", tripId, Double.NaN, 0, snoozeIdle ? "snooze" : null);
        }
        if (snoozeIdle) snoozeIdleUntil = SystemClock.elapsedRealtime() + 30 * 60000L;
        synchronized (logic) { logic.reset(SystemClock.elapsedRealtime()); }
        fire();
    }
    /** Immediate SOS (user pressed «کمک») or countdown expired. */
    public void sendSos() {
        if (!alerting) return;
        final boolean wasTest = test;
        alerting = false;
        main.removeCallbacks(timeout);
        stopSound();
        final Context c = ctx;
        c.getSystemService(NotificationManager.class).cancel(NID);
        fire();
        if (wasTest) { LocationHub.get(c).release("fall-warm"); note(c, "آزمایش تمام شد", "در حالت واقعی، اکنون پیامک SOS با مختصات برای مخاطبان اضطراری ارسال می‌شد."); return; }
        LocationHub.get(c).freshFix(20000, l -> {
            LocationHub.get(c).release("fall-warm");
            Location loc = l != null ? l : LocationHub.get(c).bestLastKnown();
            int n = Sms.sendAll(c, "fall", loc);
            note(c, n > 0 ? "پیامک SOS ارسال شد" : "پیامک SOS ارسال نشد",
                    n > 0 ? "برای " + com.sivr.radpa.core.Fa.d(n) + " مخاطب اضطراری، با مختصات" : "مخاطب اضطراری، مجوز پیامک یا آنتن ندارید — در صورت امکان با ۱۱۲ تماس بگیرید");
        });
        synchronized (logic) { logic.reset(SystemClock.elapsedRealtime()); }
    }
    private static void note(Context c, String title, String text) {
        Notification nn = new Notification.Builder(c, App.CH_SOS).setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setColor(0xFFE5484D).setAutoCancel(true).build();
        try { c.getSystemService(NotificationManager.class).notify(NID_SENT, nn); } catch (Exception ignored) {}
    }
    private void fire() { for (Listener l : LISTENERS) l.onAlertChanged(); }
    private void startSound() {
        try {
            AudioManager am = ctx.getSystemService(AudioManager.class);
            savedVol = am.getStreamVolume(AudioManager.STREAM_ALARM);
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
        } catch (Exception ignored) { savedVol = -1; }
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            mp.setDataSource(ctx, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
            mp.setLooping(true); mp.prepare(); mp.start();
        } catch (Exception ignored) {}
        try { ctx.getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(new long[]{0, 900, 300, 900, 300}, 0)); } catch (Exception ignored) {}
    }
    private void stopSound() {
        try { if (mp != null) { mp.stop(); mp.release(); } } catch (Exception ignored) {}
        mp = null;
        try { ctx.getSystemService(Vibrator.class).cancel(); } catch (Exception ignored) {}
        try { if (savedVol >= 0) ctx.getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_ALARM, savedVol, 0); } catch (Exception ignored) {}
        savedVol = -1;
    }
    public static class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { if ("ok".equals(i.getAction())) INSTANCE.cancel(false); }
    }
}

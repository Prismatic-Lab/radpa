package com.sivr.radpa;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.os.Build;

import com.sivr.radpa.core.Fa;

/**
 * Expected-return alarm. At the return time a loud full-screen alarm asks "are you OK?". If it is not acknowledged
 * within the grace period, an "overdue" SMS with the last coordinates goes to every emergency contact.
 */
public final class ReturnAlarm {
    private ReturnAlarm() {}
    public static final String DUE = "com.sivr.radpa.RETURN_DUE", GRACE = "com.sivr.radpa.RETURN_GRACE";
    public static final int NID = 21;

    private static PendingIntent pi(Context c, String action) {
        Intent i = new Intent(c, Receiver.class).setAction(action);
        return PendingIntent.getBroadcast(c, action.hashCode(), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    public static boolean canExact(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
    }
    private static void at(Context c, long when, PendingIntent p) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (canExact(c)) {
            Intent show = new Intent(c, MainActivity.class).putExtra("tab", 3);
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, PendingIntent.getActivity(c, 31, show, PendingIntent.FLAG_IMMUTABLE)), p);
        } else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, p);
    }
    public static void set(Context c, long when) {
        Prefs.put(Prefs.RETURN_MS, when); Prefs.put(Prefs.RETURN_ACK, false); Prefs.put(Prefs.RETURN_GRACE_AT, 0L);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(pi(c, GRACE));
        at(c, when, pi(c, DUE));
        Db.event(c, "return_set", RecState.tripId, Double.NaN, 0, "" + when);
    }
    public static void cancel(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(pi(c, DUE)); am.cancel(pi(c, GRACE));
        Prefs.put(Prefs.RETURN_MS, 0L); Prefs.put(Prefs.RETURN_GRACE_AT, 0L);
        c.getSystemService(NotificationManager.class).cancel(NID);
    }
    /** "I'm OK / back" */
    public static void ack(Context c) {
        Prefs.put(Prefs.RETURN_ACK, true);
        cancel(c);
        Db.event(c, "return_ack", RecState.tripId, Double.NaN, 0, null);
    }
    public static void snooze(Context c, int minutes) { set(c, System.currentTimeMillis() + minutes * 60000L); c.getSystemService(NotificationManager.class).cancel(NID); }
    /** Re-arm after reboot */
    public static void rearm(Context c) {
        long due = Prefs.l(Prefs.RETURN_MS, 0), grace = Prefs.l(Prefs.RETURN_GRACE_AT, 0);
        if (due <= 0 || Prefs.b(Prefs.RETURN_ACK, false)) return;
        long now = System.currentTimeMillis();
        if (grace > 0) at(c, Math.max(now + 5000, grace), pi(c, GRACE));
        else at(c, Math.max(now + 5000, due), pi(c, DUE));
    }

    public static class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (DUE.equals(a)) {
                if (Prefs.b(Prefs.RETURN_ACK, false)) return;
                long grace = System.currentTimeMillis() + Prefs.i(Prefs.GRACE_MIN, 30) * 60000L;
                Prefs.put(Prefs.RETURN_GRACE_AT, grace);
                at(c, grace, pi(c, GRACE));
                Intent full = new Intent(c, AlarmActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
                PendingIntent fp = PendingIntent.getActivity(c, 41, full, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                Intent okI = new Intent(c, Receiver.class).setAction("com.sivr.radpa.RETURN_OK");
                Notification n = new Notification.Builder(c, App.CH_ALARM)
                        .setSmallIcon(R.drawable.ic_stat)
                        .setContentTitle("زمان بازگشت رسید — سالم هستید؟")
                        .setContentText("اگر تا " + Fa.d(Prefs.i(Prefs.GRACE_MIN, 30)) + " دقیقه پاسخ ندهید، موقعیت شما برای مخاطبان اضطراری پیامک می‌شود.")
                        .setCategory(Notification.CATEGORY_ALARM).setColor(0xFFE5484D)
                        .setFullScreenIntent(fp, true).setContentIntent(fp).setOngoing(true)
                        .addAction(new Notification.Action.Builder(null, "سالمم",
                                PendingIntent.getBroadcast(c, 42, okI, PendingIntent.FLAG_IMMUTABLE)).build())
                        .build();
                c.getSystemService(NotificationManager.class).notify(NID, n);
                try { c.startActivity(full); } catch (Exception ignored) {} // allowed only in some states; full-screen intent covers the rest
            } else if (GRACE.equals(a)) {
                if (Prefs.b(Prefs.RETURN_ACK, false)) return;
                final PendingResult pr = goAsync();
                LocationHub.get(c).freshFix(20000, l -> {
                    Location loc = l != null ? l : LocationHub.get(c).bestLastKnown();
                    int n = Sms.sendAll(c, "overdue", loc);
                    Prefs.put(Prefs.RETURN_GRACE_AT, 0L);
                    Notification nn = new Notification.Builder(c, App.CH_SOS).setSmallIcon(R.drawable.ic_stat)
                            .setContentTitle(n > 0 ? "پیامک هشدار تأخیر ارسال شد" : "ارسال پیامک هشدار ممکن نشد")
                            .setContentText(n > 0 ? "به " + Fa.d(n) + " مخاطب اضطراری. اگر سالمید با آن‌ها تماس بگیرید." : "مخاطب اضطراری یا مجوز پیامک وجود ندارد.")
                            .setColor(0xFFE5484D).setAutoCancel(true).build();
                    NotificationManager nm = c.getSystemService(NotificationManager.class);
                    nm.cancel(NID); nm.notify(NID + 1, nn);
                    pr.finish();
                });
            } else if ("com.sivr.radpa.RETURN_OK".equals(a)) {
                ack(c);
            }
        }
    }
    public static class Boot extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            rearm(c);
            Reminders.rearm(c);
            Db.Trip t = Db.activeTrip(Db.get(c));
            if (t != null) {
                Intent open = new Intent(c, MainActivity.class).putExtra("tab", 2).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                Notification n = new Notification.Builder(c, App.CH_ALERT).setSmallIcon(R.drawable.ic_stat)
                        .setContentTitle("ثبت مسیر نیمه‌کاره ماند").setContentText("گوشی خاموش شده بود. برای ادامهٔ ثبت بزنید.")
                        .setContentIntent(PendingIntent.getActivity(c, 51, open, PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(true).build();
                c.getSystemService(NotificationManager.class).notify(52, n);
            }
        }
    }
}

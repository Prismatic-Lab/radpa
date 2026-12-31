package com.sivr.radpa;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Training;

import java.util.Calendar;

/**
 * Phase 3 reminders (inexact, battery-friendly; no exact-alarm use):
 *  - training: daily at the chosen hour, a notification with today's session of the active plan (skipped on rest days / when done);
 *  - backup: monthly nudge (30 days after the last backup) to make a .radpa backup.
 * Both are re-armed after boot and app update (ReturnAlarm.Boot → rearm) and whenever the app starts.
 */
public final class Reminders {
    private Reminders() {}
    public static final String TRAIN = "com.sivr.radpa.TRAIN_REMIND", BACKUP = "com.sivr.radpa.BACKUP_REMIND";
    public static final String P_TRAIN_ON = "train_remind", P_TRAIN_HOUR = "train_hour", P_BACKUP_ON = "backup_remind", P_BACKUP_LAST = "backup_last";
    public static final int NID_TRAIN = 61, NID_BACKUP = 62;
    public static final long MONTH = 30L * 86400000L;

    private static PendingIntent pi(Context c, String action) {
        return PendingIntent.getBroadcast(c, action.hashCode(), new Intent(c, Receiver.class).setAction(action),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    /** next occurrence of hour:00 local after now */
    static long nextAt(long now, int hour) {
        Calendar k = Calendar.getInstance();
        k.setTimeInMillis(now);
        k.set(Calendar.HOUR_OF_DAY, hour); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
        if (k.getTimeInMillis() <= now + 30000) k.add(Calendar.DAY_OF_MONTH, 1);
        return k.getTimeInMillis();
    }
    public static void armTraining(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(pi(c, TRAIN));
        if (!Prefs.b(P_TRAIN_ON, false) || Train.active(c) == null) return;
        long at = nextAt(System.currentTimeMillis(), Prefs.i(P_TRAIN_HOUR, 7));
        am.setWindow(AlarmManager.RTC_WAKEUP, at, 15 * 60000L, pi(c, TRAIN));
    }
    public static void armBackup(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(pi(c, BACKUP));
        if (!Prefs.b(P_BACKUP_ON, false)) return;
        long now = System.currentTimeMillis(), last = Prefs.l(P_BACKUP_LAST, 0);
        long at = last <= 0 ? now + MONTH : last + MONTH;
        if (at < now + 60000) at = nextAt(now, 19); // overdue → this/next evening
        am.setWindow(AlarmManager.RTC_WAKEUP, at, 60 * 60000L, pi(c, BACKUP));
    }
    public static void rearm(Context c) {
        try { armTraining(c); } catch (Exception ignored) {}
        try { armBackup(c); } catch (Exception ignored) {}
    }

    public static class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (TRAIN.equals(a)) {
                try {
                    Train.Plan p = Train.active(c);
                    if (p != null) {
                        Train.Sess s = Train.today(c, p, System.currentTimeMillis());
                        if (s != null && !s.done && !Training.REST.equals(s.kind)) {
                            String txt = s.title + (s.minutes > 0 ? " · " + Fa.durWords(s.minutes * 60000L) : "") + (s.packKg > 0 ? " · کوله " + Fa.num(s.packKg, s.packKg % 1 == 0 ? 0 : 1) + " کیلو" : "");
                            Intent open = new Intent(c, TrainingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            Notification n = new Notification.Builder(c, App.CH_REMIND).setSmallIcon(R.drawable.ic_stat)
                                    .setContentTitle("تمرین امروز: " + Training.kindFa(s.kind)).setContentText(txt)
                                    .setStyle(new Notification.BigTextStyle().bigText(txt + "\n" + s.detail))
                                    .setContentIntent(PendingIntent.getActivity(c, 63, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                                    .setAutoCancel(true).build();
                            nm.notify(NID_TRAIN, n);
                        }
                    }
                } catch (Exception ignored) {}
                armTraining(c);
            } else if (BACKUP.equals(a)) {
                Intent open = new Intent(c, BackupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                long last = Prefs.l(P_BACKUP_LAST, 0);
                String txt = last <= 0 ? "هنوز از دفترچه و عکس‌هایتان پشتیبان نگرفته‌اید." : "بیش از یک ماه از آخرین پشتیبان گذشته است.";
                Notification n = new Notification.Builder(c, App.CH_REMIND).setSmallIcon(R.drawable.ic_stat)
                        .setContentTitle("پشتیبان‌گیری ماهانهٔ ردپا").setContentText(txt)
                        .setContentIntent(PendingIntent.getActivity(c, 64, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                        .setAutoCancel(true).build();
                nm.notify(NID_BACKUP, n);
                // nudge again in a week if still no backup
                AlarmManager am = c.getSystemService(AlarmManager.class);
                if (Prefs.b(P_BACKUP_ON, false)) am.setWindow(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 7 * 86400000L, 60 * 60000L, pi(c, BACKUP));
            }
        }
    }
}

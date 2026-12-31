package com.sivr.radpa;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Build;
import android.telephony.SmsManager;

import com.sivr.radpa.core.SosText;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/** SMS sending (works without internet). Delivery results come back to Sms.Status. */
public final class Sms {
    private Sms() {}
    public static boolean canSend(Context c) {
        return c.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
                && c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
    }
    @SuppressWarnings("deprecation")
    private static SmsManager mgr(Context c) {
        if (Build.VERSION.SDK_INT >= 31) { SmsManager m = c.getSystemService(SmsManager.class); if (m != null) return m; }
        return SmsManager.getDefault();
    }
    private static int reqCode = 1000;
    /** @return true if handed to the radio */
    public static boolean send(Context c, String phone, String text, String kind) {
        if (!canSend(c)) return false;
        try {
            SmsManager m = mgr(c);
            ArrayList<String> parts = m.divideMessage(text);
            ArrayList<PendingIntent> sent = new ArrayList<>();
            for (int i = 0; i < parts.size(); i++) {
                Intent it = new Intent(c, Status.class).putExtra("phone", phone).putExtra("kind", kind).putExtra("last", i == parts.size() - 1);
                sent.add(PendingIntent.getBroadcast(c, reqCode++, it, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_ONE_SHOT));
            }
            if (parts.size() == 1) m.sendTextMessage(phone, null, text, sent.get(0), null);
            else m.sendMultipartTextMessage(phone, null, parts, sent, null);
            return true;
        } catch (Exception e) { return false; }
    }
    public static String text(String kind, Location l) {
        int off = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
        if (l == null) return SosText.build(kind, Double.NaN, 0, 0, 0, 0, 0, off);
        return SosText.build(kind, l.getLatitude(), l.getLongitude(), l.hasAltitude() ? l.getAltitude() : Double.NaN,
                l.hasAccuracy() ? l.getAccuracy() : Double.NaN, l.getTime(), System.currentTimeMillis(), off);
    }
    /** Sends to all emergency contacts. Returns number handed to the radio. */
    public static int sendAll(Context c, String kind, Location l) {
        List<Db.Contact> cs = Db.contacts(Db.get(c));
        String t = text(kind, l);
        int n = 0;
        for (Db.Contact k : cs) if (send(c, k.phone, t, kind)) n++;
        Db.event(c, kind, RecState.tripId, l == null ? Double.NaN : l.getLatitude(), l == null ? 0 : l.getLongitude(), "sent=" + n + "/" + cs.size());
        return n;
    }

    public static class Status extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            if (!i.getBooleanExtra("last", true)) return;
            boolean ok = getResultCode() == android.app.Activity.RESULT_OK;
            String phone = i.getStringExtra("phone"), kind = i.getStringExtra("kind");
            Db.event(c, "sms_" + (ok ? "ok" : "fail"), RecState.tripId, Double.NaN, 0, kind + " " + phone + " rc=" + getResultCode());
            if (!ok || "sos".equals(kind) || "overdue".equals(kind)) {
                Notification n = new Notification.Builder(c, App.CH_SOS)
                        .setSmallIcon(R.drawable.ic_stat)
                        .setContentTitle(ok ? "پیامک ارسال شد" : "ارسال پیامک ناموفق بود")
                        .setContentText((ok ? "به " : "به ") + phone + (ok ? "" : " — آنتن را بررسی کنید؛ دوباره تلاش کنید"))
                        .setColor(ok ? 0xFF9FD3C7 : 0xFFE5484D).setAutoCancel(true).build();
                c.getSystemService(NotificationManager.class).notify(("sms" + phone).hashCode(), n);
            }
        }
    }
}

package com.sivr.radpa.core;

import java.util.Locale;

/** Builds the Persian emergency SMS. Coordinates stay in ASCII digits so receivers can copy/paste them. */
public final class SosText {
    private SosText() {}
    public static String build(String kind, double lat, double lon, double alt, double acc, long fixTime, long now, int tzOffsetMin) {
        StringBuilder b = new StringBuilder();
        if ("sos".equals(kind)) b.append("کمک! وضعیت اضطراری در کوه. لطفاً با ۱۱۲ (هلال احمر) تماس بگیرید.\n");
        else if ("overdue".equals(kind)) b.append("هشدار ردپا: از زمان بازگشت گذشته و پاسخی نداده‌ام. لطفاً پیگیری کنید.\n");
        else if ("fall".equals(kind)) b.append("هشدار خودکار ردپا: احتمال سقوط یا بی‌حرکتی طولانی در کوه؛ به هشدار گوشی پاسخ نداده‌ام. لطفاً تماس بگیرید و در صورت نیاز با ۱۱۲ (هلال احمر) هماهنگ کنید.\n");
        else b.append("ردپا: موقعیت من\n");
        if (Double.isNaN(lat)) { b.append("موقعیت GPS در دسترس نیست."); return b.toString(); }
        b.append(String.format(Locale.US, "%.6f, %.6f\n", lat, lon));
        b.append(Geo.dms(lat, true)).append(' ').append(Geo.dms(lon, false)).append('\n');
        if (!Double.isNaN(alt)) b.append(String.format(Locale.US, "ارتفاع: %.0f m", alt)).append('\n');
        if (!Double.isNaN(acc)) b.append(String.format(Locale.US, "دقت: ±%.0f m", acc)).append('\n');
        if (fixTime > 0) {
            int[] j = Jalali.fromMillis(fixTime, tzOffsetMin);
            b.append(String.format(Locale.US, "زمان: %04d/%02d/%02d %02d:%02d", j[0], j[1], j[2], j[3], j[4]));
            long age = (now - fixTime) / 60000;
            if (age >= 2) b.append(String.format(Locale.US, " (%d دقیقه پیش)", age));
            b.append('\n');
        }
        b.append(String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f\n", lat, lon));
        b.append(String.format(Locale.US, "https://osm.org/?mlat=%.6f&mlon=%.6f#map=15/%.5f/%.5f\n", lat, lon, lat, lon));
        b.append(String.format(Locale.US, "geo:%.6f,%.6f", lat, lon));
        return b.toString();
    }
}

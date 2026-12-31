package com.sivr.radpa.core;

/** Jalali (Shamsi) calendar conversion, after the jalaali-js algorithm (Borkowski). Pure Java. */
public final class Jalali {
    private Jalali() {}
    public static final String[] MONTHS = {"فروردین","اردیبهشت","خرداد","تیر","مرداد","شهریور","مهر","آبان","آذر","دی","بهمن","اسفند"};
    /** Index 0 = Saturday. */
    public static final String[] WEEKDAYS = {"شنبه","یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه"};
    private static final int[] BREAKS = {-61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178};

    /** returns {leap, gy, march} */
    static int[] jalCal(int jy) {
        int bl = BREAKS.length, gy = jy + 621, leapJ = -14, jp = BREAKS[0], jm, jump = 0, leap, leapG, march, n, i;
        for (i = 1; i < bl; i++) {
            jm = BREAKS[i]; jump = jm - jp;
            if (jy < jm) break;
            leapJ = leapJ + (jump / 33) * 8 + (jump % 33) / 4;
            jp = jm;
        }
        n = jy - jp;
        leapJ = leapJ + (n / 33) * 8 + ((n % 33) + 3) / 4;
        if ((jump % 33) == 4 && jump - n == 4) leapJ += 1;
        leapG = (gy / 4) - ((gy / 100 + 1) * 3) / 4 - 150;
        march = 20 + leapJ - leapG;
        if (jump - n < 6) n = n - jump + ((jump + 4) / 33) * 33;
        leap = (((n + 1) % 33) - 1) % 4;
        if (leap == -1) leap = 4;
        return new int[]{leap, gy, march};
    }
    public static int g2d(int gy, int gm, int gd) {
        int d = ((gy + (gm - 8) / 6 + 100100) * 1461) / 4 + (153 * ((gm + 9) % 12) + 2) / 5 + gd - 34840408;
        d = d - (((gy + 100100 + (gm - 8) / 6) / 100) * 3) / 4 + 752;
        return d;
    }
    /** returns {gy, gm, gd} */
    public static int[] d2g(int jdn) {
        int j = 4 * jdn + 139361631;
        j = j + (((4 * jdn + 183187720) / 146097) * 3 / 4) * 4 - 3908;
        int i = ((j % 1461) / 4) * 5 + 308;
        int gd = (i % 153) / 5 + 1;
        int gm = ((i / 153) % 12) + 1;
        int gy = j / 1461 - 100100 + (8 - gm) / 6;
        return new int[]{gy, gm, gd};
    }
    public static int j2d(int jy, int jm, int jd) {
        int[] r = jalCal(jy);
        return g2d(r[1], 3, r[2]) + (jm - 1) * 31 - (jm / 7) * (jm - 7) + jd - 1;
    }
    /** returns {jy, jm, jd} */
    public static int[] d2j(int jdn) {
        int gy = d2g(jdn)[0];
        int jy = gy - 621;
        int[] r = jalCal(jy);
        int jdn1f = g2d(gy, 3, r[2]);
        int k = jdn - jdn1f, jm, jd;
        if (k >= 0) {
            if (k <= 185) { jm = 1 + k / 31; jd = (k % 31) + 1; return new int[]{jy, jm, jd}; }
            k -= 186;
        } else {
            jy -= 1; k += 179;
            if (r[0] == 1) k += 1;
        }
        jm = 7 + k / 30; jd = (k % 30) + 1;
        return new int[]{jy, jm, jd};
    }
    public static int[] toJalali(int gy, int gm, int gd) { return d2j(g2d(gy, gm, gd)); }
    public static int[] toGregorian(int jy, int jm, int jd) { return d2g(j2d(jy, jm, jd)); }
    public static boolean isLeap(int jy) { return jalCal(jy)[0] == 0; }
    public static int monthLength(int jy, int jm) {
        if (jm <= 6) return 31;
        if (jm <= 11) return 30;
        return isLeap(jy) ? 30 : 29;
    }
    /** 0 = Saturday */
    public static int weekday(int jdn) { return (jdn + 2) % 7; }

    /** Epoch millis -> {jy,jm,jd,hour,min,weekday} in the given UTC offset (minutes). */
    public static int[] fromMillis(long ms, int offsetMin) {
        long local = ms + offsetMin * 60000L;
        long days = Math.floorDiv(local, 86400000L);
        int mins = (int) (Math.floorMod(local, 86400000L) / 60000L);
        int jdn = (int) (days + 2440588L); // 1970-01-01 = JDN 2440588
        int[] j = d2j(jdn);
        return new int[]{j[0], j[1], j[2], mins / 60, mins % 60, weekday(jdn)};
    }
    /** Jalali date + local time -> epoch millis. */
    public static long toMillis(int jy, int jm, int jd, int h, int m, int offsetMin) {
        long days = j2d(jy, jm, jd) - 2440588L;
        return days * 86400000L + (h * 60L + m - offsetMin) * 60000L;
    }
    /** e.g. «۲۵ آذر ۱۴۰۵» */
    public static String format(long ms, int offsetMin) {
        int[] j = fromMillis(ms, offsetMin);
        return Fa.d(j[2] + " " + MONTHS[j[1] - 1] + " " + j[0]);
    }
    public static String formatLong(long ms, int offsetMin) {
        int[] j = fromMillis(ms, offsetMin);
        return WEEKDAYS[j[5]] + " " + Fa.d(j[2] + " " + MONTHS[j[1] - 1] + " " + j[0]);
    }
    public static String formatNumeric(long ms, int offsetMin) {
        int[] j = fromMillis(ms, offsetMin);
        return Fa.d(String.format(java.util.Locale.US, "%04d/%02d/%02d", j[0], j[1], j[2]));
    }
}

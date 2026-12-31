package com.sivr.radpa.core;

import java.util.Locale;

/** Persian digit & number formatting. */
public final class Fa {
    private Fa() {}
    public static final char DEC = '\u066B'; // Arabic decimal separator «٫»
    public static String d(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') b.append((char) ('\u06F0' + (c - '0')));
            else b.append(c);
        }
        return b.toString();
    }
    public static String d(long v) { return d(Long.toString(v)); }
    /** Converts Persian/Arabic-Indic digits back to ASCII (for parsing user input). */
    public static String ascii(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u06F0' && c <= '\u06F9') b.append((char) ('0' + (c - '\u06F0')));
            else if (c >= '\u0660' && c <= '\u0669') b.append((char) ('0' + (c - '\u0660')));
            else if (c == '\u066B') b.append('.');
            else b.append(c);
        }
        return b.toString();
    }
    /** Fixed decimals with Persian decimal separator. */
    public static String num(double v, int decimals) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "–";
        String s = String.format(Locale.US, "%." + decimals + "f", v);
        return d(s.replace('.', DEC));
    }
    /** Integer with thousands separator «٬». */
    public static String grp(long v) {
        String s = String.format(Locale.US, "%,d", v).replace(',', '\u066C');
        return d(s);
    }
    /** km with smart decimals */
    public static String km(double meters) {
        double k = meters / 1000.0;
        return num(k, k < 10 ? 2 : 1);
    }
    /** h:mm:ss */
    public static String dur(long ms) {
        long s = Math.max(0, ms / 1000);
        long h = s / 3600, m = (s / 60) % 60, sec = s % 60;
        return d(h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, sec) : String.format(Locale.US, "%02d:%02d", m, sec));
    }
    /** compact «۳ ساعت ۱۲ دقیقه» */
    public static String durWords(long ms) {
        long m = Math.max(0, ms / 60000);
        long h = m / 60; m %= 60;
        if (h == 0) return d(m) + " دقیقه";
        if (m == 0) return d(h) + " ساعت";
        return d(h) + " ساعت و " + d(m) + " دقیقه";
    }
    public static String hm(int h, int m) { return d(String.format(Locale.US, "%02d:%02d", h, m)); }
}

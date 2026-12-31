package com.sivr.radpa.core;

import java.util.List;

/** Budget (Phase 3): Toman formatting with Persian digits and «٬» separators, optional Rial display, parsing, totals. Pure Java, host-tested. */
public final class Money {
    private Money() {}
    public static final String[] CATS = {"transport", "food", "lodging", "gear", "permit", "other"};
    public static final String[] CATS_FA = {"حمل‌ونقل", "غذا", "اقامت/پناهگاه", "وسایل", "مجوز/راهنما", "دیگر"};
    public static int catIndex(String id) { for (int i = 0; i < CATS.length; i++) if (CATS[i].equals(id)) return i; return CATS.length - 1; }
    public static String catFa(String id) { return CATS_FA[catIndex(id)]; }

    public static final class Expense {
        public long id, t, toman, tripId; public String cat = "other", note, gearName; public boolean gear;
        public Expense() {}
        public Expense(long t, long toman, String cat) { this.t = t; this.toman = toman; this.cat = cat; }
    }

    /** «۱٬۲۵۰٬۰۰۰ تومان» or, with rial=true, «۱۲٬۵۰۰٬۰۰۰ ریال» */
    public static String format(long toman, boolean rial) { return Fa.grp(rial ? toman * 10 : toman) + (rial ? " ریال" : " تومان"); }
    public static String number(long toman, boolean rial) { return Fa.grp(rial ? toman * 10 : toman); }
    public static String unit(boolean rial) { return rial ? "ریال" : "تومان"; }
    /** compact label for charts: «۸۵۰ هزار»، «۱٫۲ میلیون»، «۲ میلیارد» */
    public static String compact(long toman, boolean rial) {
        long v = rial ? toman * 10 : toman;
        long a = Math.abs(v);
        if (a < 1000) return Fa.d(v);
        if (a < 1_000_000) return Fa.d(Math.round(v / 1000.0)) + " هزار";
        if (a < 1_000_000_000) return trim(v / 1e6) + " میلیون";
        return trim(v / 1e9) + " میلیارد";
    }
    private static String trim(double x) {
        double r = Math.round(x * 10) / 10.0;
        return r == Math.rint(r) ? Fa.d((long) r) : Fa.num(r, 1);
    }
    /** Parses user input (Persian/Arabic/Latin digits, «٬» «,» separators, spaces). Returns Toman, or -1 if empty/invalid. Rial input is ÷10 (rounded). */
    public static long parse(String in, boolean inputIsRial) {
        if (in == null) return -1;
        String s = Fa.ascii(in);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') b.append(c);
            else if (c == ',' || c == '\u066C' || c == ' ' || c == '\u00A0' || c == '_' || c == '\u060C') continue;
            else return -1;
        }
        if (b.length() == 0 || b.length() > 15) return -1;
        long v = Long.parseLong(b.toString());
        return inputIsRial ? (v + 5) / 10 : v;
    }

    public static long total(List<Expense> l) { long s = 0; for (Expense e : l) s += e.toman; return s; }
    /** totals per category, indexed like CATS */
    public static long[] byCategory(List<Expense> l) {
        long[] r = new long[CATS.length];
        for (Expense e : l) r[catIndex(e.cat)] += e.toman;
        return r;
    }
    public static long tripTotal(List<Expense> l, long tripId) { long s = 0; for (Expense e : l) if (e.tripId == tripId) s += e.toman; return s; }
    public static long gearTotal(List<Expense> l) { long s = 0; for (Expense e : l) if (e.gear) s += e.toman; return s; }
    public static long inMonth(List<Expense> l, int jy, int jm, int off) {
        long s = 0;
        for (Expense e : l) { int[] j = Jalali.fromMillis(e.t, off); if (j[0] == jy && j[1] == jm) s += e.toman; }
        return s;
    }
    public static long inYear(List<Expense> l, int jy, int off) {
        long s = 0;
        for (Expense e : l) if (Jalali.fromMillis(e.t, off)[0] == jy) s += e.toman;
        return s;
    }
    /** last n Jalali months ending at nowMs: {jy, jm, total} oldest → newest */
    public static long[][] lastMonths(List<Expense> l, int off, long nowMs, int n) {
        int[] j = Jalali.fromMillis(nowMs, off);
        long[][] r = new long[n][];
        int y = j[0], m = j[1];
        for (int i = n - 1; i >= 0; i--) {
            r[i] = new long[]{y, m, inMonth(l, y, m, off)};
            if (--m == 0) { m = 12; y--; }
        }
        return r;
    }
}

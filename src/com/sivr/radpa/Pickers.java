package com.sivr.radpa;

import android.app.Activity;
import android.widget.LinearLayout;
import android.widget.NumberPicker;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.TimeZone;

/** Jalali date picker and time picker dialogs built from NumberPickers with Persian labels. */
public final class Pickers {
    private Pickers() {}
    public interface DateCb { void on(long ms); }
    private static NumberPicker np(Activity a, int min, int max, int val, String[] labels) {
        NumberPicker p = new NumberPicker(a);
        p.setMinValue(min); p.setMaxValue(max);
        if (labels != null) p.setDisplayedValues(labels);
        else { String[] l = new String[max - min + 1]; for (int i = 0; i < l.length; i++) l[i] = Fa.d(min + i); p.setDisplayedValues(l); }
        p.setValue(Math.max(min, Math.min(max, val)));
        p.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);
        if (android.os.Build.VERSION.SDK_INT >= 29) { p.setTextColor(T.TEXT); p.setSelectionDividerHeight(T.dpi(1)); }
        return p;
    }
    /** Jalali date; keeps the time-of-day of ms. */
    public static void jalaliDate(Activity a, long ms, DateCb cb) {
        int off = TimeZone.getDefault().getOffset(ms) / 60000;
        int[] j = Jalali.fromMillis(ms, off);
        LinearLayout r = Ui.row(a);
        NumberPicker day = np(a, 1, Jalali.monthLength(j[0], j[1]), j[2], null);
        NumberPicker mon = np(a, 1, 12, j[1], Jalali.MONTHS);
        NumberPicker yr = np(a, 1350, 1450, j[0], null);
        NumberPicker.OnValueChangeListener fix = (p, o, n) -> {
            int ml = Jalali.monthLength(yr.getValue(), mon.getValue());
            int d = Math.min(day.getValue(), ml);
            day.setDisplayedValues(null); day.setMaxValue(ml);
            String[] l = new String[ml]; for (int i = 0; i < ml; i++) l[i] = Fa.d(i + 1);
            day.setDisplayedValues(l); day.setValue(d);
        };
        mon.setOnValueChangedListener(fix); yr.setOnValueChangedListener(fix);
        r.addView(day, Ui.lpw(1)); r.addView(mon, Ui.lpw(1.6f)); r.addView(yr, Ui.lpw(1.2f));
        Ui.dialog(a, "تاریخ (شمسی)", r, "تأیید", (Ui.Act) d -> {
            d.dismiss();
            cb.on(Jalali.toMillis(yr.getValue(), mon.getValue(), day.getValue(), j[3], j[4], off));
        }, "انصراف", null);
    }
    /** Time + day offset (today / tomorrow / +2). Returns epoch ms. */
    public static void returnTime(Activity a, long initial, DateCb cb) {
        long now = System.currentTimeMillis();
        int off = TimeZone.getDefault().getOffset(now) / 60000;
        long base = initial > now ? initial : now + 4 * 3600000L;
        int[] j = Jalali.fromMillis(base, off);
        int[] today = Jalali.fromMillis(now, off);
        int dayIdx = (int) Math.max(0, Math.min(2, (Jalali.j2d(j[0], j[1], j[2]) - Jalali.j2d(today[0], today[1], today[2]))));
        String[] days = new String[3];
        for (int i = 0; i < 3; i++) {
            int[] d = Jalali.fromMillis(now + i * 86400000L, off);
            days[i] = (i == 0 ? "امروز" : i == 1 ? "فردا" : "پس‌فردا") + " " + Fa.d(d[2]) + " " + Jalali.MONTHS[d[1] - 1];
        }
        LinearLayout r = Ui.row(a);
        NumberPicker dp = np(a, 0, 2, dayIdx, days);
        NumberPicker hp = np(a, 0, 23, j[3], null);
        String[] mins = new String[12]; for (int i = 0; i < 12; i++) mins[i] = Fa.d(String.format(java.util.Locale.US, "%02d", i * 5));
        NumberPicker mp = np(a, 0, 11, j[4] / 5, mins);
        r.addView(dp, Ui.lpw(2)); r.addView(hp, Ui.lpw(1)); r.addView(Ui.text(a, ":", 20, T.SAND, T.BOLD)); r.addView(mp, Ui.lpw(1));
        Ui.dialog(a, "زمان بازگشت مورد انتظار", r, "تنظیم هشدار", (Ui.Act) d -> {
            int[] dd = Jalali.fromMillis(now + dp.getValue() * 86400000L, off);
            long ms = Jalali.toMillis(dd[0], dd[1], dd[2], hp.getValue(), mp.getValue() * 5, off);
            if (ms <= System.currentTimeMillis() + 60000) { Ui.toast(a, "زمان باید در آینده باشد"); return; }
            d.dismiss(); cb.on(ms);
        }, "انصراف", null);
    }
}

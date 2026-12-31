package com.sivr.radpa;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.ui.ContourDrawable;
import com.sivr.radpa.ui.DifficultyView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Readout;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** Logbook (دفترچه): trip list with contour-styled rows and elevation sparklines. */
public class LogScreen extends Screen {
    private final LinearLayout list;
    private final Readout cnt, ascSum, distSum, high;
    private static final Map<Long, float[]> SPARK = new HashMap<>();

    public LogScreen(MainActivity a) {
        super(a);
        ScrollView sv = new ScrollView(a);
        LinearLayout col = Ui.col(a);
        sv.addView(col);
        addView(sv, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout head = Ui.col(a);
        head.setBackground(new ContourDrawable(77));
        head.setPadding(T.dpi(T.GUTTER), T.dpi(T.GUTTER), T.dpi(T.GUTTER), T.dpi(T.S3 + 2));
        LinearLayout tr = Ui.row(a);
        tr.addView(Ui.title(a, "دفترچهٔ کوه"), Ui.lpw(1));
        TextView add = Ui.button(a, "+ افزودن دستی", Ui.BTN_OUTLINE);
        add.setMinHeight(T.dpi(48)); add.setPadding(T.dpi(T.S3), T.dpi(T.S1), T.dpi(T.S3), T.dpi(T.S1)); add.setTextSize(T.FS_SMALL);
        add.setOnClickListener(v -> addManual());
        tr.addView(add);
        head.addView(tr);
        LinearLayout sr = Ui.row(a);
        sr.addView(cnt = new Readout(a, "برنامه‌ها", "", 26), Ui.lpw(1));
        sr.addView(ascSum = new Readout(a, "صعود کل", "متر", 26), Ui.lpw(1.3f));
        sr.addView(distSum = new Readout(a, "پیمایش", "کم", 26), Ui.lpw(1.2f));
        head.addView(sr, Ui.lpm(-1, -2, 0, 12, 0, 0));
        high = new Readout(a, "بلندترین نقطه", "متر", 20);
        head.addView(high, Ui.lpm(-1, -2, 0, 6, 0, 0));
        col.addView(head);
        col.addView(new com.sivr.radpa.ui.ContourRule(a), Ui.lpm(-1, T.dpi(7), T.GUTTER, 0, T.GUTTER, 0));
        list = Ui.col(a);
        col.addView(list);
    }
    @Override public void onShow() { reload(); }
    @Override public void onActResume() { if (getVisibility() == VISIBLE) reload(); }

    private void addManual() {
        ContentValues v = new ContentValues();
        long now = System.currentTimeMillis();
        v.put("status", "done"); v.put("start_ms", now); v.put("end_ms", now); v.put("date_ms", now); v.put("created_ms", now); v.put("updated_ms", now);
        long id = Db.get(a).insert("trips", null, v);
        a.startActivity(new Intent(a, TripActivity.class).putExtra("id", id).putExtra("fresh", true));
    }
    private void reload() {
        list.removeAllViews();
        List<Db.Trip> trips = Db.trips(Db.get(a));
        double asc = 0, dist = 0, hi = Double.NaN;
        for (Db.Trip t : trips) { asc += t.ascent; dist += t.distance; if (!Double.isNaN(t.maxEle) && (Double.isNaN(hi) || t.maxEle > hi)) hi = t.maxEle; }
        cnt.set(Fa.d(trips.size())); ascSum.set(Fa.grp(Math.round(asc))); distSum.set(Fa.num(dist / 1000, 0));
        high.set(Double.isNaN(hi) ? "–" : Fa.grp(Math.round(hi)));
        if (trips.isEmpty()) {
            View e = Ui.empty(a, 9, "هنوز برنامه‌ای ثبت نشده", "با شروع ثبت مسیر، برنامه با آمار، پروفایل ارتفاع و نمای سه‌بعدی اینجا ذخیره می‌شود.",
                    "شروع اولین ثبت", () -> a.show(MainActivity.TAB_REC));
            list.addView(e);
            return;
        }
        int off = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
        int i = 0;
        for (Db.Trip t : trips) {
            TripRow r = new TripRow(a, t, off, i++);
            r.setOnClickListener(v -> a.startActivity(new Intent(a, TripActivity.class).putExtra("id", t.id)));
            list.addView(r);
            list.addView(Ui.hair(a));
            loadSpark(r, t.id);
        }
    }
    private void loadSpark(TripRow r, long id) {
        float[] s = SPARK.get(id);
        if (s != null) { r.spark = s; r.invalidate(); return; }
        new Thread(() -> {
            float[] e = new float[48]; int[] n = new int[48];
            int total = 0;
            try (Cursor c = Db.get(a).rawQuery("SELECT COUNT(*) FROM trackpoints WHERE trip_id=? AND ele IS NOT NULL AND acc<=30", new String[]{"" + id})) { if (c.moveToFirst()) total = c.getInt(0); }
            if (total < 4) return;
            try (Cursor c = Db.get(a).rawQuery("SELECT ele FROM trackpoints WHERE trip_id=? AND ele IS NOT NULL AND acc<=30 ORDER BY id", new String[]{"" + id})) {
                int k = 0;
                while (c.moveToNext()) { int b = Math.min(47, k * 48 / total); e[b] += c.getFloat(0); n[b]++; k++; }
            }
            for (int b = 0; b < 48; b++) e[b] = n[b] > 0 ? e[b] / n[b] : (b > 0 ? e[b - 1] : 0);
            SPARK.put(id, e);
            post(() -> { r.spark = e; r.invalidate(); });
        }).start();
    }
    public static void invalidateSpark(long id) { SPARK.remove(id); }

    /** One logbook row, drawn on canvas: contour strip, title, Jalali date, stats, sparkline, difficulty ridges. */
    static final class TripRow extends View {
        final Db.Trip t; final String date; float[] spark; final int seed;
        final Paint title = T.text(16.5f, T.TEXT, T.BOLD), sub = T.text(12, T.MUTED, T.REG), big = T.text(22, T.SAND, T.BOLD), unit = T.text(10.5f, T.SAND, T.MED),
                sp = T.stroke(T.SAND, 1.4f), spFill = new Paint(Paint.ANTI_ALIAS_FLAG), stat = T.text(12.5f, T.TEXT, T.MED), diffOn = T.fill(T.SAND), diffOff = T.stroke(T.INK2, 1);
        Bitmap bg;
        TripRow(Context c, Db.Trip t, int off, int idx) {
            super(c); this.t = t; seed = (int) (t.id * 31 + 7);
            date = Jalali.formatLong(t.dateMs > 0 ? t.dateMs : t.startMs, off);
            Ui.rippleRow(this);
        }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), T.dpi(104)); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { bg = ContourDrawable.render(Math.max(1, w / 3), h, seed, T.BG, 0.8f); }
        @Override protected void onDraw(Canvas c) {
            float W = getWidth(), H = getHeight(), pad = T.dp(20);
            if (bg != null) { // contour strip on the left (end) third, fading
                c.drawBitmap(bg, 0, 0, null);
                Paint f = new Paint(); f.setShader(new LinearGradient(0, 0, bg.getWidth(), 0, T.alpha(T.BG, 0.2f), T.BG, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, bg.getWidth(), H, f);
            }
            title.setTextAlign(Paint.Align.RIGHT); sub.setTextAlign(Paint.Align.RIGHT); stat.setTextAlign(Paint.Align.RIGHT);
            String tt = t.displayTitle();
            float maxW = W * 0.6f;
            if (title.measureText(tt) > maxW) { while (tt.length() > 2 && title.measureText(tt + "…") > maxW) tt = tt.substring(0, tt.length() - 1); tt += "…"; }
            c.drawText(tt, W - pad, T.dp(32), title);
            c.drawText(date, W - pad, T.dp(54), sub);
            String s = Fa.km(t.distance) + " کم   ↑ " + Fa.grp(Math.round(t.ascent)) + " م   " + Fa.durWords(t.totalMs);
            c.drawText(s, W - pad, T.dp(82), stat);
            // big summit altitude at the left
            big.setTextAlign(Paint.Align.LEFT); unit.setTextAlign(Paint.Align.LEFT);
            String hv = Double.isNaN(t.maxEle) ? "–" : Fa.grp(Math.round(t.maxEle));
            c.drawText(hv, pad, T.dp(40), big);
            c.drawText("متر · بلندترین", pad, T.dp(56), unit);
            if (spark != null) {
                float x0 = pad, x1 = pad + T.dp(96), y0 = T.dp(64), y1 = T.dp(90);
                float mn = Float.MAX_VALUE, mx = -Float.MAX_VALUE;
                for (float v : spark) { mn = Math.min(mn, v); mx = Math.max(mx, v); }
                if (mx - mn < 1) mx = mn + 1;
                Path p = new Path(), fp = new Path();
                for (int i = 0; i < spark.length; i++) {
                    float x = x0 + (x1 - x0) * i / (spark.length - 1), y = y1 - (spark[i] - mn) / (mx - mn) * (y1 - y0);
                    if (i == 0) { p.moveTo(x, y); fp.moveTo(x, y1); fp.lineTo(x, y); } else { p.lineTo(x, y); fp.lineTo(x, y); }
                }
                fp.lineTo(x1, y1); fp.close();
                spFill.setShader(new LinearGradient(0, y0, 0, y1, T.alpha(T.SAND, 0.35f), T.alpha(T.SAND, 0), Shader.TileMode.CLAMP));
                c.drawPath(fp, spFill); c.drawPath(p, sp);
            }
            if (t.difficulty > 0) { // tiny ridge steps next to the title
                float r0 = W - pad, base = T.dp(96);
                for (int i = 0; i < 5; i++) {
                    float r = r0 - i * T.dp(9), l = r - T.dp(7), hgt = T.dp(3) + i * T.dp(1.6f);
                    if (i < t.difficulty) c.drawRect(l, base - hgt, r, base, diffOn); else c.drawRect(l, base - hgt, r, base, diffOff);
                }
            }
        }
    }
}

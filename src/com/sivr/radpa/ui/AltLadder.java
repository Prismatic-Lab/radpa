package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.sivr.radpa.core.Fa;

import java.util.ArrayList;
import java.util.List;

/** Horizontal altitude ladder (RTL: low at right → high at left): a ridge silhouette, the summit, and shelters/huts as ticks with labels. */
public class AltLadder extends View {
    private double summit = 0, lo = 0;
    private final List<double[]> marks = new ArrayList<>(); // {ele}
    private final List<String> names = new ArrayList<>();
    private final Paint ridge = T.fill(T.alpha(T.SAND, 0.12f)), ridgeLine = T.stroke(T.SAND, 1.4f), axis = T.stroke(T.INK2, 1), tk = T.stroke(T.GLACIER, 1.6f),
            lab = T.text(10.5f, T.MUTED, T.REG), labHi = T.text(11.5f, T.SAND, T.MED), dot = T.fill(T.GLACIER), top = T.fill(T.ORANGE);
    private final Path path = new Path();
    public AltLadder(Context c) { super(c); }
    public void set(double summitEle, List<String> shelterNames, List<Double> shelterEles) {
        summit = summitEle; marks.clear(); names.clear();
        double mn = summitEle;
        for (int i = 0; i < shelterEles.size(); i++) { double e = shelterEles.get(i); if (Double.isNaN(e)) continue; marks.add(new double[]{e}); names.add(shelterNames.get(i)); mn = Math.min(mn, e); }
        lo = Math.max(0, Math.floor((Math.min(mn, summitEle - 1200) - 300) / 500) * 500);
        invalidate(); requestLayout();
    }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), T.dpi(marks.isEmpty() ? 92 : 128)); }
    @Override protected void onDraw(Canvas c) {
        if (summit <= 0) return;
        float W = getWidth(), H = getHeight(), pl = T.dp(20), pr = T.dp(20), base = H - T.dp(22), topY = T.dp(16);
        double span = Math.max(500, summit - lo);
        // ridge: rises from right (lo) to the summit at the left quarter
        float sx = pl + (W - pl - pr) * 0.18f;
        path.reset(); path.moveTo(W - pr, base);
        int n = 24;
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n;
            float x = (W - pr) - (W - pr - sx) * t;
            double e = lo + (summit - lo) * Math.pow(t, 1.35) + Math.sin(t * 17.0) * span * 0.015 * (1 - t);
            path.lineTo(x, yOf(e, base, topY, span));
        }
        path.lineTo(pl, yOf(lo + (summit - lo) * 0.55, base, topY, span)); path.lineTo(pl, base); path.close();
        c.drawPath(path, ridge);
        c.drawLine(pl, base, W - pr, base, axis);
        lab.setTextAlign(Paint.Align.RIGHT);
        String loS = Fa.grp(Math.round(lo)) + " م";
        c.drawText(loS, W - pr, base + T.dp(15), lab);
        float loLeft = W - pr - lab.measureText(loS) - T.dp(8); // labels below the axis must stay left of the base-altitude label
        // summit
        float sy = yOf(summit, base, topY, span);
        c.drawCircle(sx, sy, T.dp(4), top);
        labHi.setTextAlign(Paint.Align.LEFT);
        c.drawText("قله " + Fa.grp(Math.round(summit)), Math.max(pl, sx - T.dp(30)), Math.max(T.dp(12), sy - T.dp(8)), labHi);
        // shelters: on the ridge line, labels alternate above/below to avoid overlap
        for (int i = 0; i < marks.size(); i++) {
            double e = marks.get(i)[0];
            double t = Math.pow(Math.max(0, Math.min(1, (e - lo) / (summit - lo))), 1 / 1.35);
            float x = (W - pr) - (W - pr - sx) * (float) t, y = yOf(e, base, topY, span);
            c.drawLine(x, y, x, base, tk);
            c.drawCircle(x, y, T.dp(3), dot);
            String s = shorten(names.get(i)) + " " + Fa.grp(Math.round(e));
            lab.setTextAlign(Paint.Align.CENTER);
            float ly = i % 2 == 0 ? y - T.dp(7) : base + T.dp(15);
            float hw = lab.measureText(s) / 2;
            float lx = Math.max(pl + hw, Math.min((i % 2 == 0 ? W - pr : loLeft) - hw, x));
            c.drawText(s, lx, ly, lab);
        }
    }
    private static String shorten(String s) {
        s = s.replace("پناهگاه ", "").replace("جان‌پناه ", "").replace("اردوگاه ", "");
        int k = s.indexOf('('); if (k > 0) s = s.substring(0, k).trim();
        return s.length() > 14 ? s.substring(0, 13) + "…" : s;
    }
    private float yOf(double e, float base, float top, double span) { return (float) (base - (base - top) * (e - lo) / Math.max(1, summit - lo)); }
}

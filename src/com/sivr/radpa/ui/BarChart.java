package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/**
 * Chamfered bar chart (RTL: first value at the right). Bars have Radpa's cut top corner; the highlighted bar is glacier,
 * others sand. Tapping a bar selects it and reports the index.
 */
public class BarChart extends View {
    public interface L { void on(int i); }
    private double[] v = new double[0]; private String[] labels = new String[0], valueLabels = new String[0];
    private int hi = -1, sel = -1; private L l;
    private final Paint bar = T.fill(T.alpha(T.SAND, 0.75f)), barHi = T.fill(T.GLACIER), barSel = T.fill(T.TEXT), base = T.stroke(T.INK2, 1), grid = T.stroke(T.INK, 1),
            lab = T.text(10.5f, T.MUTED, T.MED), val = T.text(10.5f, T.SAND, T.MED), empty = T.text(12, T.MUTED, T.REG);
    private final Path p = new Path();
    public BarChart(Context c) { super(c); }
    public void setListener(L l) { this.l = l; }
    public void set(double[] values, String[] labels, String[] valueLabels, int highlight) { v = values; this.labels = labels; this.valueLabels = valueLabels; hi = highlight; sel = -1; invalidate(); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), T.dpi(190)); }
    private float slot() { return (getWidth() - T.dp(16)) / (float) Math.max(1, v.length); }
    @Override protected void onDraw(Canvas c) {
        float W = getWidth(), H = getHeight(), top = T.dp(22), bot = H - T.dp(26);
        double max = 0; for (double x : v) max = Math.max(max, x);
        c.drawLine(T.dp(8), bot, W - T.dp(8), bot, base);
        for (int k = 1; k <= 3; k++) { float y = bot - (bot - top) * k / 3f; c.drawLine(T.dp(8), y, W - T.dp(8), y, grid); }
        if (max <= 0) { empty.setTextAlign(Paint.Align.CENTER); c.drawText("هنوز داده‌ای نیست", W / 2, (top + bot) / 2, empty); }
        float s = slot(), bw = Math.min(T.dp(28), s * 0.62f), cut = Math.min(bw * 0.4f, T.dp(6));
        lab.setTextAlign(Paint.Align.CENTER); val.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < v.length; i++) {
            float cx = W - T.dp(8) - s * (i + 0.5f);
            if (max > 0 && v[i] > 0) {
                float h = (float) (v[i] / max * (bot - top)); h = Math.max(h, T.dp(2));
                float l0 = cx - bw / 2, r0 = cx + bw / 2, t0 = bot - h;
                p.reset(); p.moveTo(l0, bot); p.lineTo(l0, t0); p.lineTo(r0 - cut, t0); p.lineTo(r0, t0 + Math.min(cut, h)); p.lineTo(r0, bot); p.close();
                c.drawPath(p, i == sel ? barSel : i == hi ? barHi : bar);
                if (valueLabels != null && i < valueLabels.length && (v.length <= 8 || i == sel || i == hi)) c.drawText(valueLabels[i], cx, t0 - T.dp(5), val);
            }
            if (i < labels.length) { lab.setColor(i == sel ? T.TEXT : i == hi ? T.GLACIER : T.MUTED); c.drawText(labels[i], cx, H - T.dp(8), lab); }
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP && v.length > 0) {
            int i = (int) ((getWidth() - T.dp(8) - e.getX()) / slot());
            if (i >= 0 && i < v.length) { sel = i; invalidate(); if (l != null) l.on(i); }
        }
        return true;
    }
}

package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Instrument-panel readout: small sand label, big tabular value, small sand unit (RTL: value at right, unit to its left). */
public class Readout extends View {
    private String label, value = "–", unit = "";
    private final Paint pl, pv, pu;
    private int icon = -1, iconColor = T.SAND;
    public int valueColor = T.TEXT;
    private final float valueDp;
    public boolean center;
    public Readout(Context c, String label, String unit, float valueDp) {
        super(c);
        this.label = label; this.unit = unit; this.valueDp = valueDp;
        pl = T.text(11.5f, T.SAND, T.MED); pl.setAlpha(210);
        pv = T.text(valueDp, T.TEXT, T.BOLD);
        pu = T.text(Math.max(11, valueDp * 0.36f), T.SAND, T.MED);
    }
    public Readout icon(int id, int color) { icon = id; iconColor = color; invalidate(); return this; }
    public void set(String v) { if (!v.equals(value)) { value = v; invalidate(); } }
    public void set(String v, String u) { value = v; unit = u; invalidate(); }
    public void setLabel(String l) { label = l; invalidate(); }
    @Override protected void onMeasure(int w, int h) {
        int hh = (int) (T.dp(18) + pv.getFontSpacing() * 0.95f + getPaddingTop() + getPaddingBottom());
        setMeasuredDimension(MeasureSpec.getSize(w), hh);
    }
    @Override protected void onDraw(Canvas c) {
        pv.setColor(isEnabled() ? valueColor : T.DIM);
        float r = getWidth() - getPaddingRight();
        float top = getPaddingTop();
        float lx = r;
        float vw = pv.measureText(value), uw = unit.isEmpty() ? 0 : pu.measureText(unit) + T.dp(5);
        if (center) { r = (getWidth() + vw + uw) / 2f; lx = (getWidth() + pl.measureText(label) + (icon >= 0 ? T.dp(18) : 0)) / 2f; }
        if (icon >= 0) { Icons.draw(c, icon, lx - T.dp(7), top + T.dp(7.5f), T.dp(14), iconColor, 1.5f); lx -= T.dp(18); }
        pl.setTextAlign(Paint.Align.RIGHT);
        c.drawText(label, lx, top + T.dp(12), pl);
        float base = top + T.dp(16) + pv.getTextSize() * 0.98f;
        pv.setTextAlign(Paint.Align.RIGHT);
        c.drawText(value, r, base, pv);
        if (!unit.isEmpty()) { pu.setTextAlign(Paint.Align.RIGHT); c.drawText(unit, r - vw - T.dp(5), base, pu); }
    }
}

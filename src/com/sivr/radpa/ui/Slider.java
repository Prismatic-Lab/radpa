package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Hairline slider, single value or range (two thumbs). LTR numeric axis (min at left). */
public class Slider extends View {
    public interface L { void on(Slider s, float lo, float hi, boolean fromUser); }
    public float min, max, step, lo, hi; public boolean range;
    private int active = -1; private L l;
    private final Paint track = T.stroke(T.INK2, 2), act = T.stroke(T.SAND, 2.5f), thumb = T.fill(T.SAND), thumbIn = T.fill(T.BG);
    public Slider(Context c, float min, float max, float step, float lo, float hi, boolean range) {
        super(c); this.min = min; this.max = max; this.step = step; this.lo = lo; this.hi = hi; this.range = range;
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
    }
    public void setListener(L l) { this.l = l; }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), T.dpi(48)); }
    private float pad() { return T.dp(14); }
    private float xOf(float v) { return pad() + (v - min) / (max - min) * (getWidth() - 2 * pad()); }
    private float vOf(float x) {
        float v = min + (x - pad()) / (getWidth() - 2 * pad()) * (max - min);
        if (step > 0) v = Math.round((v - min) / step) * step + min;
        return Math.max(min, Math.min(max, v));
    }
    @Override protected void onDraw(Canvas c) {
        float cy = getHeight() / 2f;
        c.drawLine(pad(), cy, getWidth() - pad(), cy, track);
        if (step > 0 && (max - min) / step <= 24) for (float v = min; v <= max + 1e-4; v += step) c.drawLine(xOf(v), cy - T.dp(4), xOf(v), cy + T.dp(4), track);
        float a = range ? xOf(lo) : pad(), b = xOf(range ? hi : lo);
        c.drawLine(a, cy, b, cy, act);
        drawThumb(c, b, cy);
        if (range) drawThumb(c, a, cy);
    }
    private void drawThumb(Canvas c, float x, float cy) {
        float r = T.dp(9);
        android.graphics.Path p = new android.graphics.Path();
        p.moveTo(x, cy - r); p.lineTo(x + r * 0.87f, cy - r / 2); p.lineTo(x + r * 0.87f, cy + r / 2); p.lineTo(x, cy + r); p.lineTo(x - r * 0.87f, cy + r / 2); p.lineTo(x - r * 0.87f, cy - r / 2); p.close();
        c.drawPath(p, thumb);
        c.drawCircle(x, cy, T.dp(2.5f), thumbIn);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                active = (range && Math.abs(x - xOf(lo)) < Math.abs(x - xOf(hi))) ? 0 : 1;
                if (range && Math.abs(xOf(lo) - xOf(hi)) < 2) active = x < xOf(lo) ? 0 : 1;
            case MotionEvent.ACTION_MOVE: {
                float v = vOf(x);
                if (!range) lo = v;
                else if (active == 0) lo = Math.min(v, hi);
                else hi = Math.max(v, lo);
                if (l != null) l.on(this, lo, hi, true);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: active = -1; return true;
        }
        return true;
    }
}

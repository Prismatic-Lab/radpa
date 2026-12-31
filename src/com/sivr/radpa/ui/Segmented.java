package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Hairline segmented control, RTL order (first item at right). */
public class Segmented extends View {
    public interface L { void on(int i); }
    private final String[] items; private int sel; private L l;
    private final Paint frame = T.stroke(T.INK2, 1), selP = T.fill(T.SAND), txt = T.text(T.FS_SMALL, T.SAND, T.MED);
    public Segmented(Context c, String[] items, int sel) { super(c); this.items = items; this.sel = sel; }
    public void setListener(L l) { this.l = l; }
    public int get() { return sel; }
    public void setSel(int i) { sel = i; invalidate(); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), T.dpi(48)); }
    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), sw = w / items.length;
        c.drawRect(1, 1, w - 1, h - 1, frame);
        txt.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < items.length; i++) {
            float r = w - i * sw, lft = r - sw;
            if (i == sel) c.drawPath(chamfer(lft + T.dp(3), T.dp(3), r - T.dp(3), h - T.dp(3)), selP);
            else if (i > 0) c.drawLine(r, T.dp(8), r, h - T.dp(8), frame);
            txt.setColor(i == sel ? T.ON_ACCENT : T.SAND);
            c.drawText(items[i], (lft + r) / 2, h / 2 + txt.getTextSize() * 0.36f, txt);
        }
    }
    private final android.graphics.Path cp = new android.graphics.Path();
    /** selected segment: chamfered like every other Radpa surface (cut top-right / bottom-left) */
    private android.graphics.Path chamfer(float l, float t, float r, float b) {
        float k = T.dp(4); cp.reset();
        cp.moveTo(l, t); cp.lineTo(r - k, t); cp.lineTo(r, t + k); cp.lineTo(r, b); cp.lineTo(l + k, b); cp.lineTo(l, b - k); cp.close();
        return cp;
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) {
            int i = (int) ((getWidth() - e.getX()) / (getWidth() / (float) items.length));
            i = Math.max(0, Math.min(items.length - 1, i));
            if (i != sel) { sel = i; invalidate(); if (l != null) l.on(i); }
        }
        return true;
    }
}

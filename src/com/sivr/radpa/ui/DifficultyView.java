package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/** Difficulty 1–5 drawn as rising ridge steps (RTL: grows to the left). */
public class DifficultyView extends View {
    public interface L { void on(int v); }
    private int value; private L l; public boolean editable = true;
    public static final String[] NAMES = {"تعیین نشده", "آسان", "متوسط", "نسبتاً سخت", "سخت", "بسیار سخت"};
    private final Paint on = T.fill(T.SAND), off = T.stroke(T.INK2, 1.2f), hot = T.fill(T.ORANGE), txt = T.text(12, T.MUTED, T.REG);
    public DifficultyView(Context c, int v) { super(c); value = v; }
    public void setListener(L l) { this.l = l; }
    public int get() { return value; }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), T.dpi(editable ? 64 : 34)); }
    @Override protected void onDraw(Canvas c) {
        float W = getWidth(), bw = editable ? T.dp(30) : T.dp(14), gap = editable ? T.dp(8) : T.dp(4), base = editable ? T.dp(40) : T.dp(28);
        for (int i = 0; i < 5; i++) {
            float r = W - getPaddingRight() - i * (bw + gap), lft = r - bw;
            float hgt = (editable ? T.dp(10) : T.dp(6)) + i * (editable ? T.dp(6.5f) : T.dp(4));
            Path p = new Path();
            p.moveTo(lft, base); p.lineTo(lft, base - hgt + bw * 0.35f); p.lineTo(lft + bw / 2, base - hgt); p.lineTo(r, base - hgt + bw * 0.35f); p.lineTo(r, base); p.close();
            if (i < value) c.drawPath(p, i == 4 ? hot : on); else c.drawPath(p, off);
        }
        if (editable) {
            txt.setTextAlign(Paint.Align.RIGHT);
            c.drawText(NAMES[value], W - getPaddingRight(), base + T.dp(18), txt);
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!editable) return false;
        if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_MOVE || e.getAction() == MotionEvent.ACTION_DOWN) {
            float bw = T.dp(30), gap = T.dp(8);
            int i = (int) ((getWidth() - getPaddingRight() - e.getX()) / (bw + gap)) + 1;
            i = Math.max(0, Math.min(5, i));
            if (e.getX() > getWidth() - getPaddingRight()) i = 0;
            if (i != value) { value = i; invalidate(); if (l != null) l.on(i); }
        }
        return true;
    }
}

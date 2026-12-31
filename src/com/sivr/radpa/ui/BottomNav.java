package com.sivr.radpa.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Custom 5-tab bottom navigation. RTL: tab 0 at the right edge.
 * The centre tab (index 2) is the record button: an orange raised hexagon "summit marker" that pulses while recording.
 */
public class BottomNav extends View {
    public interface L { void on(int tab); }
    public static final String[] LABELS = {"نقشه", "دفترچه", "ثبت", "ایمنی", "بیشتر"};
    private static final int[] ICONS = {Icons.COMPASS, Icons.BOOK, Icons.HEX, Icons.SOS, Icons.TENT};
    private int sel; private L l; private boolean recording; private float pulse;
    private ValueAnimator pulser;
    private final Paint bg = T.fill(T.alpha(T.NAVBAR, T.HC ? 1f : 0.96f)), top = T.stroke(T.INK, 0.8f), lab = T.text(11.5f, T.MUTED, T.MED),
            hex = T.fill(T.ORANGE), hexRing = T.stroke(T.ORANGE, 1.5f), innerRing = T.stroke(T.alpha(T.ON_ACCENT, 0.35f), 1), onHex = T.fill(T.ON_ACCENT), gap = T.fill(T.NAVBAR), selBar = T.fill(T.SAND), shadow = T.fill(T.SHADOW);
    public BottomNav(Context c) { super(c); }
    public void setListener(L l) { this.l = l; }
    public void select(int i) { sel = i; invalidate(); }
    public void setRecording(boolean r) {
        if (r == recording) return;
        recording = r;
        if (r) {
            pulser = ValueAnimator.ofFloat(0, 1).setDuration(1600);
            pulser.setRepeatCount(ValueAnimator.INFINITE); pulser.setInterpolator(new LinearInterpolator());
            pulser.addUpdateListener(a -> { pulse = (float) a.getAnimatedValue(); invalidate(); });
            pulser.start();
        } else if (pulser != null) { pulser.cancel(); pulse = 0; invalidate(); }
    }
    public static int barHeight() { return T.dpi(62); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), barHeight() + T.dpi(18)); }
    private Path hexPath(float cx, float cy, float r) {
        Path p = new Path();
        for (int k = 0; k < 6; k++) {
            double a = -Math.PI / 2 + k * Math.PI / 3;
            float x = (float) (cx + r * Math.cos(a)), y = (float) (cy + r * Math.sin(a));
            if (k == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close(); return p;
    }
    @Override protected void onDraw(Canvas c) {
        float W = getWidth(), H = getHeight(), top0 = H - barHeight();
        float sw = W / 5f;
        c.drawRect(0, top0, W, H, bg);
        c.drawLine(0, top0, W, top0, top);
        lab.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 5; i++) {
            float cx = W - (i + 0.5f) * sw;
            if (i == 2) continue;
            boolean s = i == sel;
            Icons.draw(c, ICONS[i], cx, top0 + T.dp(22), T.dp(23), s ? T.SAND : T.MUTED, s ? 1.8f : 1.5f);
            lab.setColor(s ? T.SAND : T.MUTED);
            c.drawText(LABELS[i], cx, top0 + T.dp(50), lab);
            if (s) c.drawRect(cx - T.dp(10), top0, cx + T.dp(10), top0 + T.dp(2.5f), selBar);
        }
        // raised hexagon
        float cx = W / 2f, cy = top0 + T.dp(10), r = T.dp(31);
        if (recording) {
            hexRing.setAlpha((int) (200 * (1 - pulse)));
            c.drawPath(hexPath(cx, cy, r + T.dp(14) * pulse), hexRing);
        }
        c.drawPath(hexPath(cx, cy + T.dp(2), r), shadow);
        hex.setColor(sel == 2 ? T.ORANGE : T.lerpColor(T.ORANGE, T.BG, 0.12f));
        c.drawPath(hexPath(cx, cy, r + T.dp(3)), gap);
        c.drawPath(hexPath(cx, cy, r), hex);
        c.drawPath(hexPath(cx, cy, r - T.dp(5)), innerRing);
        if (recording) { // REC dot pulses
            float k = 0.75f + 0.25f * (float) Math.sin(pulse * Math.PI * 2);
            c.drawCircle(cx, cy, T.dp(8) * k, onHex);
        } else Icons.draw(c, Icons.PEAK, cx, cy, T.dp(26), T.ON_ACCENT, 2f);
        lab.setColor(sel == 2 ? T.SAND : T.MUTED);
        c.drawText(recording ? "در حال ثبت" : LABELS[2], cx, top0 + T.dp(56), lab);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            float top0 = getHeight() - barHeight();
            if (e.getY() >= top0) return true;
            return Math.abs(e.getX() - getWidth() / 2f) < T.dp(34); // raised hexagon pokes above the bar
        }
        if (e.getAction() == MotionEvent.ACTION_UP) {
            int i = (int) ((getWidth() - e.getX()) / (getWidth() / 5f));
            i = Math.max(0, Math.min(4, i));
            performClick();
            if (l != null) l.on(i);
        }
        return true;
    }
    @Override public boolean performClick() { return super.performClick(); }
}

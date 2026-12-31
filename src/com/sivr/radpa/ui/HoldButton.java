package com.sivr.radpa.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Round press-and-hold button with a progress ring (used for SOS: hold 3 s; and for stopping a recording). */
public class HoldButton extends View {
    public interface L { void onHeld(); }
    private final long holdMs; private final int color; private final String title, sub;
    private long downAt; private float prog; private boolean holding, done; private L l;
    private final Paint fill, ring, ringBg, t1, t2;
    private float idle; private final ValueAnimator idleAnim;
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); idleAnim.start(); }
    @Override protected void onDetachedFromWindow() { idleAnim.cancel(); super.onDetachedFromWindow(); }
    public HoldButton(Context c, long holdMs, int color, String title, String sub) {
        super(c); this.holdMs = holdMs; this.color = color; this.title = title; this.sub = sub;
        fill = T.fill(color); ring = T.stroke(T.TEXT, 5); ring.setStrokeCap(Paint.Cap.BUTT); ringBg = T.stroke(T.alpha(color, 0.35f), 1.2f);
        int on = color == T.ORANGE ? T.ON_ACCENT : T.ON_RED;
        t1 = T.text(34, on, T.BOLD); t2 = T.text(12, T.HC ? on : T.alpha(on, 0.88f), T.MED);
        ValueAnimator a = ValueAnimator.ofFloat(0, 1).setDuration(2600);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.addUpdateListener(x -> { idle = (float) x.getAnimatedValue(); if (!holding && isShown()) invalidate(); });
        idleAnim = a;
    }
    public void setListener(L l) { this.l = l; }
    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - T.dp(14);
        for (int k = 0; k < 3; k++) { // concentric "contour" rings breathing outward
            float f = (idle + k / 3f) % 1f;
            ringBg.setAlpha((int) (120 * (1 - f)));
            c.drawCircle(cx, cy, r + T.dp(2) + f * T.dp(12), ringBg);
        }
        float press = holding ? 0.96f : 1f;
        c.drawCircle(cx, cy, r * press, fill);
        if (prog > 0) c.drawArc(new RectF(cx - r + T.dp(7), cy - r + T.dp(7), cx + r - T.dp(7), cy + r - T.dp(7)), -90, 360 * prog, false, ring);
        t1.setTextAlign(Paint.Align.CENTER); t2.setTextAlign(Paint.Align.CENTER);
        c.drawText(title, cx, cy + T.dp(6), t1);
        c.drawText(holding ? "نگه دارید…" : sub, cx, cy + T.dp(30), t2);
    }
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!holding) return;
            prog = Math.min(1f, (SystemClock.uptimeMillis() - downAt) / (float) holdMs);
            invalidate();
            if (prog >= 1f && !done) {
                done = true; holding = false; prog = 0;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                if (l != null) l.onHeld();
                invalidate();
            } else postOnAnimation(this);
        }
    };
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                holding = true; done = false; downAt = SystemClock.uptimeMillis();
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                postOnAnimation(tick); return true;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                holding = false; prog = 0; invalidate(); return true;
        }
        return true;
    }
}

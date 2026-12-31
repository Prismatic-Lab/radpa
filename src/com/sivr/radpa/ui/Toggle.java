package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Sharp two-state switch (RTL: "on" thumb sits at the left/end). */
public class Toggle extends View {
    public interface L { void on(boolean v); }
    private boolean on; private L l; private float anim;
    private final Paint frame = T.stroke(T.INK2, 1.2f), fillOn = T.fill(T.ORANGE), thumb = T.fill(T.SAND);
    public Toggle(Context c, boolean on) {
        super(c); this.on = on; anim = on ? 1 : 0;
        setOnClickListener(v -> set(!this.on, true));
    }
    public void setListener(L l) { this.l = l; }
    public boolean isOn() { return on; }
    public void set(boolean v, boolean fromUser) {
        on = v; animate().cancel();
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(anim, v ? 1 : 0).setDuration(160);
        a.addUpdateListener(x -> { anim = (float) x.getAnimatedValue(); invalidate(); });
        a.start();
        if (fromUser && l != null) l.on(v);
    }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(T.dpi(56), T.dpi(48)); } // 48dp touch target, 50×30 switch drawn centred
    @Override protected void onDraw(Canvas c) {
        c.save(); c.translate((getWidth() - T.dp(50)) / 2f, (getHeight() - T.dp(30)) / 2f);
        float w = T.dp(50), h = T.dp(30), p = T.dp(2);
        Path r = new Path(); float k = T.dp(5);
        r.moveTo(p + k, p); r.lineTo(w - p, p); r.lineTo(w - p, h - p - k); r.lineTo(w - p - k, h - p); r.lineTo(p, h - p); r.lineTo(p, p + k); r.close();
        fillOn.setAlpha((int) (anim * 255)); c.drawPath(r, fillOn);
        frame.setColor(T.lerpColor(T.INK2, T.ORANGE, anim)); c.drawPath(r, frame);
        float tw = (w - 2 * p) / 2 - T.dp(3);
        float x = (w - p - T.dp(3) - tw) - anim * (w - 2 * p - 2 * T.dp(3) - tw);
        thumb.setColor(T.lerpColor(T.MUTED, T.ON_ACCENT, anim));
        c.drawRect(x, p + T.dp(3), x + tw, h - p - T.dp(3), thumb);
        c.restore();
    }
}

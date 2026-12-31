package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Hairline progress bar with a chamfered fill, filled from the right (RTL). Glacier when complete. */
public class Progress extends View {
    private float v; private final Paint bg = T.fill(T.SURF2), fr = T.stroke(T.INK2, 1), fill = T.fill(T.SAND), done = T.fill(T.GLACIER);
    private final Path p = new Path();
    private final float hDp;
    public Progress(Context c, float heightDp) { super(c); hDp = heightDp; }
    public void set(float f) { v = Math.max(0, Math.min(1, f)); invalidate(); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), T.dpi(hDp)); }
    @Override protected void onDraw(Canvas c) {
        float W = getWidth(), H = getHeight(), cut = Math.min(H * 0.6f, T.dp(5));
        c.drawRect(0, 0, W, H, bg);
        if (v > 0) {
            float l = W - W * v;
            p.reset(); p.moveTo(W, 0); p.lineTo(W, H); p.lineTo(l + cut, H); p.lineTo(l, H - cut); p.lineTo(l, 0); p.close();
            c.drawPath(p, v >= 1 ? done : fill);
        }
        c.drawRect(0.5f, 0.5f, W - 0.5f, H - 0.5f, fr);
    }
}

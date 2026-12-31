package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.sivr.radpa.core.Fa;

/** Day arc: horizon, civil-twilight bands, the sun's path from sunrise to sunset and the sun's position now. Times are local minutes. */
public class SunArcView extends View {
    private double dawn = Double.NaN, rise = Double.NaN, set = Double.NaN, dusk = Double.NaN, now = Double.NaN;
    private final Paint hz = T.stroke(T.INK2, 1.2f), arc = T.stroke(T.SAND, 2f), arcDash = T.stroke(T.alpha(T.SAND, 0.35f), 1.5f), band = T.fill(T.alpha(T.GLACIER, 0.12f)),
            sun = T.fill(T.SAND), sunRing = T.stroke(T.alpha(T.SAND, 0.35f), 6), lab = T.text(11, T.MUTED, T.MED), night = T.fill(T.SHADE);
    private final Path p = new Path();
    public SunArcView(Context c) { super(c); arcDash.setPathEffect(new android.graphics.DashPathEffect(new float[]{T.dp(4), T.dp(4)}, 0)); }
    public void set(double dawn, double rise, double set, double dusk, double now) { this.dawn = dawn; this.rise = rise; this.set = set; this.dusk = dusk; this.now = now; invalidate(); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), T.dpi(170)); }
    /** RTL timeline: 00:00 at the right edge, 24:00 at the left. */
    private float x(double min) { float pad = T.dp(14); return (float) (getWidth() - pad - (getWidth() - 2 * pad) * (min / 1440.0)); }
    @Override protected void onDraw(Canvas c) {
        float H = getHeight(), base = H - T.dp(34), top = T.dp(16);
        if (Double.isNaN(rise) || Double.isNaN(set)) {
            lab.setTextAlign(Paint.Align.CENTER);
            c.drawText("در این تاریخ طلوع یا غروب رخ نمی‌دهد", getWidth() / 2f, H / 2, lab); return;
        }
        // night shading outside civil twilight
        double d0 = Double.isNaN(dawn) ? rise : dawn, d1 = Double.isNaN(dusk) ? set : dusk;
        c.drawRect(x(d0), top, getWidth(), base, night); c.drawRect(0, top, x(d1), base, night);
        c.drawRect(x(rise), top, x(d0), base, band); c.drawRect(x(d1), top, x(set), base, band);
        c.drawLine(T.dp(8), base, getWidth() - T.dp(8), base, hz);
        // sun path: half-sine between rise and set, dashed below horizon
        p.reset();
        float amp = base - top - T.dp(10);
        for (int i = 0; i <= 60; i++) {
            double m = rise + (set - rise) * i / 60.0;
            float y = (float) (base - amp * Math.sin(Math.PI * i / 60.0));
            if (i == 0) p.moveTo(x(m), y); else p.lineTo(x(m), y);
        }
        c.drawPath(p, arc);
        p.reset();
        double nightLen = 1440 - (set - rise);
        for (int i = 0; i <= 40; i++) {
            double m = set + nightLen * i / 40.0;
            float y = (float) (base + T.dp(14) * Math.sin(Math.PI * i / 40.0));
            double mm = m % 1440;
            if (i == 0 || mm < (set + nightLen * (i - 1) / 40.0) % 1440) p.moveTo(x(mm), y); else p.lineTo(x(mm), y);
        }
        c.drawPath(p, arcDash);
        if (!Double.isNaN(now)) {
            float sx = x(now), sy;
            if (now >= rise && now <= set) sy = (float) (base - amp * Math.sin(Math.PI * (now - rise) / (set - rise)));
            else { double t = now > set ? now - set : now + 1440 - set; sy = (float) (base + T.dp(14) * Math.sin(Math.PI * t / nightLen)); }
            c.drawCircle(sx, sy, T.dp(9), sunRing); c.drawCircle(sx, sy, T.dp(6), sun);
        }
        lab.setTextAlign(Paint.Align.CENTER);
        for (int h = 0; h <= 24; h += 6) c.drawText(Fa.d(h), x(h * 60), H - T.dp(10), lab);
    }
}

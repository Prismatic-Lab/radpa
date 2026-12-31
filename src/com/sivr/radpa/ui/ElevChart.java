package com.sivr.radpa.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.sivr.radpa.core.Fa;

/** Elevation profile: smooth filled area (sand → transparent), hairline grid, Persian axis labels, position marker, scrubbing. */
public class ElevChart extends View {
    private float[] d = new float[0], e = new float[0]; private int n;
    private float marker = -1; // distance of current position (m), -1 = none
    private float reveal = 1f, scrub = -1;
    private final Paint grid = T.stroke(T.INK, 0.7f), line = T.stroke(T.SAND, 1.8f), area = new Paint(Paint.ANTI_ALIAS_FLAG),
            lab = T.text(10, T.MUTED, T.REG), mk = T.fill(T.ORANGE), mkLine = T.stroke(T.ORANGE, 1f), tip = T.text(12, T.TEXT, T.MED), tipBg = T.fill(T.alpha(T.BG, 0.9f));
    private final Path path = new Path(), fillPath = new Path();
    public boolean showMarker = true;
    private String empty = "پروفایل ارتفاع پس از چند نقطه نمایش داده می‌شود";
    public ElevChart(Context c) { super(c); }
    public void setEmptyText(String s) { empty = s; }
    /** distances (m) and elevations (m) */
    public void setData(float[] dist, float[] ele, int count, boolean animate) {
        d = dist; e = ele; n = count;
        if (animate) {
            ValueAnimator a = ValueAnimator.ofFloat(0, 1).setDuration(900);
            a.setInterpolator(new DecelerateInterpolator(1.6f));
            a.addUpdateListener(x -> { reveal = (float) x.getAnimatedValue(); invalidate(); });
            a.start();
        } else invalidate();
    }
    public void setMarker(float distM) { marker = distM; invalidate(); }
    @Override protected void onMeasure(int w, int h) {
        int hh = MeasureSpec.getMode(h) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(h) : T.dpi(150);
        setMeasuredDimension(MeasureSpec.getSize(w), hh);
    }
    private static double nice(double range, int ticks) {
        double raw = range / ticks, mag = Math.pow(10, Math.floor(Math.log10(raw))), r = raw / mag;
        double s = r < 1.5 ? 1 : r < 3 ? 2 : r < 7 ? 5 : 10;
        return s * mag;
    }
    @Override protected void onDraw(Canvas c) {
        float W = getWidth(), H = getHeight();
        float padR = T.dp(40), padL = T.dp(8), padT = T.dp(10), padB = T.dp(20);
        float cw = W - padR - padL, ch = H - padT - padB;
        lab.setTextAlign(Paint.Align.CENTER);
        if (n < 2) {
            c.drawLine(padL, padT + ch, padL + cw, padT + ch, grid);
            lab.setColor(T.DIM);
            c.drawText(empty, W / 2, H / 2, lab);
            lab.setColor(T.MUTED);
            return;
        }
        float maxD = Math.max(1, d[n - 1]);
        float mn = Float.MAX_VALUE, mx = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) { mn = Math.min(mn, e[i]); mx = Math.max(mx, e[i]); }
        if (mx - mn < 30) { float mid = (mx + mn) / 2; mn = mid - 15; mx = mid + 15; }
        double st = nice(mx - mn, 3);
        float lo = (float) (Math.floor(mn / st) * st), hi = (float) (Math.ceil(mx / st) * st);
        // grid + y labels (right side for RTL)
        lab.setTextAlign(Paint.Align.LEFT);
        for (double v = lo; v <= hi + 1e-6; v += st) {
            float y = padT + ch - (float) ((v - lo) / (hi - lo)) * ch;
            c.drawLine(padL, y, padL + cw, y, grid);
            c.drawText(Fa.grp(Math.round(v)), padL + cw + T.dp(5), y + T.dp(3.5f), lab);
        }
        // x labels (km)
        double sx = nice(maxD / 1000.0, 4);
        lab.setTextAlign(Paint.Align.CENTER);
        for (double k = 0; k <= maxD / 1000.0 + 1e-9; k += sx) {
            float x = padL + (float) (k * 1000 / maxD) * cw;
            c.drawLine(x, padT + ch, x, padT + ch + T.dp(3), grid);
            c.drawText(Fa.num(k, sx < 1 ? 1 : 0), x, H - T.dp(5), lab);
        }
        lab.setTextAlign(Paint.Align.RIGHT);
        c.drawText("کیلومتر", padL + cw + padR - T.dp(2), H - T.dp(5), lab);
        // smooth path (Catmull-Rom → cubic Bézier), decimated to ~1 point / 2 px
        path.reset();
        int stepI = Math.max(1, n / (int) Math.max(2, cw / T.dp(2)));
        float px = 0, py = 0, ppx = 0, ppy = 0; boolean first = true; int cnt = 0;
        float[] xs = new float[n / stepI + 2], ys = new float[n / stepI + 2];
        for (int i = 0; i < n; i += stepI) { xs[cnt] = padL + d[i] / maxD * cw; ys[cnt] = padT + ch - (e[i] - lo) / (hi - lo) * ch; cnt++; }
        if ((n - 1) % stepI != 0) { xs[cnt] = padL + d[n - 1] / maxD * cw; ys[cnt] = padT + ch - (e[n - 1] - lo) / (hi - lo) * ch; cnt++; }
        path.moveTo(xs[0], ys[0]);
        for (int i = 0; i < cnt - 1; i++) {
            float x0 = xs[Math.max(0, i - 1)], y0 = ys[Math.max(0, i - 1)], x1 = xs[i], y1 = ys[i], x2 = xs[i + 1], y2 = ys[i + 1];
            float x3 = xs[Math.min(cnt - 1, i + 2)], y3 = ys[Math.min(cnt - 1, i + 2)];
            path.cubicTo(x1 + (x2 - x0) / 6, y1 + (y2 - y0) / 6, x2 - (x3 - x1) / 6, y2 - (y3 - y1) / 6, x2, y2);
        }
        fillPath.set(path);
        fillPath.lineTo(xs[cnt - 1], padT + ch); fillPath.lineTo(xs[0], padT + ch); fillPath.close();
        area.setShader(new LinearGradient(0, padT, 0, padT + ch, T.alpha(T.SAND, 0.42f), T.alpha(T.SAND, 0f), Shader.TileMode.CLAMP));
        c.save();
        c.clipRect(0, 0, padL + cw * reveal + 1, H);
        c.drawPath(fillPath, area);
        c.drawPath(path, line);
        c.restore();
        float mdist = scrub >= 0 ? scrub : (showMarker ? marker : -1);
        if (mdist >= 0 && reveal >= 1) {
            int idx = 0; while (idx < n - 1 && d[idx] < mdist) idx++;
            float x = padL + Math.min(1, mdist / maxD) * cw, y = padT + ch - (e[idx] - lo) / (hi - lo) * ch;
            c.drawLine(x, padT, x, padT + ch, mkLine);
            c.drawCircle(x, y, T.dp(4.5f), mk);
            c.drawCircle(x, y, T.dp(8), T.stroke(T.alpha(T.ORANGE, 0.5f), 1));
            if (scrub >= 0) {
                String s = Fa.grp(Math.round(e[idx])) + " م · " + Fa.km(d[idx]) + " کم";
                float tw = tip.measureText(s) + T.dp(12);
                float tx = Math.max(padL, Math.min(x - tw / 2, padL + cw - tw));
                c.drawRect(tx, padT, tx + tw, padT + T.dp(22), tipBg);
                tip.setTextAlign(Paint.Align.CENTER);
                c.drawText(s, tx + tw / 2, padT + T.dp(16), tip);
            }
        }
    }
    @Override public boolean onTouchEvent(MotionEvent ev) {
        if (n < 2) return false;
        float padR = T.dp(40), padL = T.dp(8), cw = getWidth() - padR - padL;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: getParent().requestDisallowInterceptTouchEvent(true);
            case MotionEvent.ACTION_MOVE:
                scrub = Math.max(0, Math.min(1, (ev.getX() - padL) / cw)) * d[n - 1]; invalidate(); return true;
            default: scrub = -1; invalidate(); return true;
        }
    }
}

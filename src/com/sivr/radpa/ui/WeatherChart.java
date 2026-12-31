package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Weather;

import java.util.List;

/**
 * One day, hourly: temperature (text line) and wind-chill (glacier, dashed) on the left scale, gusts as hairline bars and
 * precipitation as glacier bars at the bottom. RTL time axis (00 at right).
 */
public class WeatherChart extends View {
    private List<Weather.Hour> hours; private int offSec;
    private final Paint temp = T.stroke(T.TEXT, 2f), chill = T.stroke(T.GLACIER, 1.6f), gust = T.fill(T.alpha(T.SAND, 0.28f)), wind = T.fill(T.alpha(T.SAND, 0.55f)),
            rain = T.fill(T.alpha(T.GLACIER, 0.7f)), grid = T.stroke(T.INK, 1), zero = T.stroke(T.INK2, 1.2f), lab = T.text(10.5f, T.MUTED, T.MED), labT = T.text(10.5f, T.TEXT, T.MED);
    private final Path p = new Path();
    public WeatherChart(Context c) { super(c); chill.setPathEffect(new DashPathEffect(new float[]{T.dp(5), T.dp(3)}, 0)); }
    public void set(List<Weather.Hour> h, int utcOffsetSec) { hours = h; offSec = utcOffsetSec; invalidate(); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), T.dpi(220)); }
    @Override protected void onDraw(Canvas c) {
        if (hours == null || hours.size() < 2) return;
        float W = getWidth(), H = getHeight(), padR = T.dp(30), padL = T.dp(12), top = T.dp(10), tb = H * 0.58f, wb = H - T.dp(22);
        int n = hours.size();
        double tMin = Double.MAX_VALUE, tMax = -Double.MAX_VALUE, gMax = 30, pMax = 2;
        for (Weather.Hour x : hours) {
            for (double v : new double[]{x.temp, x.chill}) if (!Double.isNaN(v)) { tMin = Math.min(tMin, v); tMax = Math.max(tMax, v); }
            if (!Double.isNaN(x.gust)) gMax = Math.max(gMax, x.gust);
            if (!Double.isNaN(x.precip)) pMax = Math.max(pMax, x.precip);
        }
        if (tMin == Double.MAX_VALUE) return;
        tMin = Math.floor(tMin / 5) * 5; tMax = Math.ceil(tMax / 5) * 5; if (tMax - tMin < 10) tMax = tMin + 10;
        float xw = (W - padR - padL) / (n - 1);
        // temperature grid
        lab.setTextAlign(Paint.Align.LEFT);
        for (double v = tMin; v <= tMax; v += (tMax - tMin) > 30 ? 10 : 5) {
            float y = (float) (tb - (v - tMin) / (tMax - tMin) * (tb - top));
            c.drawLine(padL, y, W - padR, y, v == 0 ? zero : grid);
            c.drawText(Fa.grp(Math.round(v)) + "°", W - padR + T.dp(4), y + T.dp(4), lab);
        }
        // wind & gust bars (lower band)
        float bandTop = tb + T.dp(12);
        for (int i = 0; i < n; i++) {
            Weather.Hour x = hours.get(i);
            float cx = W - padR - i * xw;
            if (!Double.isNaN(x.gust)) { float h = (float) (x.gust / gMax * (wb - bandTop)); c.drawRect(cx - xw * 0.35f, wb - h, cx + xw * 0.35f, wb, gust); }
            if (!Double.isNaN(x.wind)) { float h = (float) (x.wind / gMax * (wb - bandTop)); c.drawRect(cx - xw * 0.2f, wb - h, cx + xw * 0.2f, wb, wind); }
            if (!Double.isNaN(x.precip) && x.precip > 0) { float h = (float) (Math.min(1, x.precip / pMax) * (tb - top) * 0.35f); c.drawRect(cx - xw * 0.3f, tb - h, cx + xw * 0.3f, tb, rain); }
        }
        c.drawText(Fa.grp(Math.round(gMax)), W - padR + T.dp(4), bandTop + T.dp(8), lab);
        // lines
        for (int pass = 0; pass < 2; pass++) {
            p.reset(); boolean started = false;
            for (int i = 0; i < n; i++) {
                double v = pass == 0 ? hours.get(i).chill : hours.get(i).temp;
                if (Double.isNaN(v)) { started = false; continue; }
                float x = W - padR - i * xw, y = (float) (tb - (v - tMin) / (tMax - tMin) * (tb - top));
                if (!started) { p.moveTo(x, y); started = true; } else p.lineTo(x, y);
            }
            c.drawPath(p, pass == 0 ? chill : temp);
        }
        // hour labels
        lab.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            long local = hours.get(i).t + offSec * 1000L;
            int hr = (int) (Math.floorMod(local, 86400000L) / 3600000L);
            if (hr % 3 == 0) c.drawText(Fa.d(hr), W - padR - i * xw, H - T.dp(6), lab);
        }
    }
}

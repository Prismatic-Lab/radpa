package com.sivr.radpa.map;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.sivr.radpa.core.Pt;
import com.sivr.radpa.core.TileMath;
import com.sivr.radpa.ui.ContourDrawable;
import com.sivr.radpa.ui.T;

import java.util.List;

/** Renders a static map preview of a track from cached tiles only (no network); contour pattern where tiles are missing. */
public final class MapThumb {
    private MapThumb() {}
    public static Bitmap render(Context c, List<Pt> pts, int W, int H) {
        Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        cv.drawBitmap(ContourDrawable.render(W, H, 77, T.SURF2, 1f), 0, 0, null);
        if (pts == null || pts.size() < 2) return out;
        double minX = 1, maxX = 0, minY = 1, maxY = 0;
        for (Pt p : pts) { double x = TileMath.x(p.lon), y = TileMath.y(p.lat); minX = Math.min(minX, x); maxX = Math.max(maxX, x); minY = Math.min(minY, y); maxY = Math.max(maxY, y); }
        double pad = 0.18;
        double spanX = Math.max(maxX - minX, 1e-7) * (1 + 2 * pad), spanY = Math.max(maxY - minY, 1e-7) * (1 + 2 * pad);
        double zx = Math.log(W / (spanX * 256)) / Math.log(2), zy = Math.log(H / (spanY * 256)) / Math.log(2);
        double zoom = Math.min(Math.min(zx, zy), 16);
        double cx = (minX + maxX) / 2, cy = (minY + maxY) / 2, scale = 256 * Math.pow(2, zoom);
        TileSource[] sources = {TileSource.current(), TileSource.OTM, TileSource.OSM};
        int tz = (int) Math.max(0, Math.min(17, Math.floor(zoom + 0.3)));
        double ts = 256 * Math.pow(2, zoom - tz);
        int n = 1 << tz;
        int x0 = (int) Math.floor((cx - W / 2.0 / scale) * n), x1 = (int) Math.floor((cx + W / 2.0 / scale) * n);
        int y0 = (int) Math.floor((cy - H / 2.0 / scale) * n), y1 = (int) Math.floor((cy + H / 2.0 / scale) * n);
        Paint tp = new Paint(Paint.FILTER_BITMAP_FLAG);
        if (!T.LIGHT) { ColorMatrix m = new ColorMatrix(); m.setScale(0.9f, 0.9f, 0.88f, 1); tp.setColorFilter(new ColorMatrixColorFilter(m)); }
        TileCache tc = TileCache.get(c);
        if ((long) (x1 - x0 + 1) * (y1 - y0 + 1) <= 64) for (int ty = y0; ty <= y1; ty++) for (int tx = x0; tx <= x1; tx++) {
            byte[] d = null;
            for (TileSource s : sources) { d = tc.read(s.cacheId(), tz, ((tx % n) + n) % n, ty); if (d != null) break; }
            if (d == null) continue;
            Bitmap b = BitmapFactory.decodeByteArray(d, 0, d.length);
            if (b == null) continue;
            float l = (float) (W / 2.0 + (tx / (double) n - cx) * scale), t = (float) (H / 2.0 + (ty / (double) n - cy) * scale);
            cv.drawBitmap(b, null, new RectF(l, t, (float) (l + ts), (float) (t + ts)), tp);
            b.recycle();
        }
        Path path = new Path();
        for (int i = 0; i < pts.size(); i++) {
            Pt p = pts.get(i);
            float x = (float) (W / 2.0 + (TileMath.x(p.lon) - cx) * scale), y = (float) (H / 2.0 + (TileMath.y(p.lat) - cy) * scale);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        cv.drawPath(path, T.stroke(T.alpha(T.BG, 0.8f), 6));
        cv.drawPath(path, T.stroke(T.ORANGE, 3));
        Pt a = pts.get(0), b = pts.get(pts.size() - 1);
        cv.drawCircle((float) (W / 2.0 + (TileMath.x(a.lon) - cx) * scale), (float) (H / 2.0 + (TileMath.y(a.lat) - cy) * scale), T.dp(5), T.fill(T.GLACIER));
        cv.drawCircle((float) (W / 2.0 + (TileMath.x(b.lon) - cx) * scale), (float) (H / 2.0 + (TileMath.y(b.lat) - cy) * scale), T.dp(5), T.fill(T.SAND));
        return out;
    }
}

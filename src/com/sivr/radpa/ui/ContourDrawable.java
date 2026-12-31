package com.sivr.radpa.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

import com.sivr.radpa.core.Contours;

/** Procedural topographic isolines (fBm noise + marching squares), seeded per screen. Fades into the background at the bottom. */
public class ContourDrawable extends Drawable {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private final int seed, bg; private final float strength; private final boolean fade, edges;
    private Bitmap bmp; private final Paint fadeP = new Paint(), edgeP = new Paint();
    public ContourDrawable(int seed) { this(seed, T.BG, 1f, true, false); }
    public ContourDrawable(int seed, int bg, float strength, boolean fade) { this(seed, bg, strength, fade, false); }
    /** @param edges also fade the art out at its left/right ends (empty-state vignettes). */
    public ContourDrawable(int seed, int bg, float strength, boolean fade, boolean edges) { this.seed = seed; this.bg = bg; this.strength = strength; this.fade = fade; this.edges = edges; }

    public static void clearCache() { CACHE.evictAll(); }
    public static Bitmap render(int w, int h, int seed, int bg, float strength) {
        String key = w + "x" + h + ":" + seed + ":" + bg + ":" + strength + ":" + T.GEN;
        Bitmap b = CACHE.get(key);
        if (b != null) return b;
        b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(bg);
        float cell = T.dp(7);
        int gw = (int) Math.ceil(w / cell) + 1, gh = (int) Math.ceil(h / cell) + 1;
        double scale = 0.085 * (3.0 / Math.max(1.5, T.density)) * 1.1;
        double[][] f = Contours.field(gw, gh, scale, seed);
        double mn = 1e9, mx = -1e9;
        for (double[] r : f) for (double v : r) { mn = Math.min(mn, v); mx = Math.max(mx, v); }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
        int levels = 16;
        for (int k = 1; k < levels; k++) {
            double lv = mn + (mx - mn) * k / levels;
            float[] s = Contours.iso(f, lv);
            for (int i = 0; i < s.length; i++) s[i] *= cell;
            boolean index = k % 5 == 0;
            p.setColor(index ? T.TOPO2 : T.TOPO);
            p.setAlpha((int) Math.min(255, 255 * strength * (index ? 0.9f : 0.65f)));
            p.setStrokeWidth(T.dp(index ? 1.1f : 0.7f));
            c.drawLines(s, p);
        }
        CACHE.put(key, b);
        return b;
    }
    @Override protected void onBoundsChange(Rect r) {
        if (r.width() > 0 && r.height() > 0) {
            bmp = render(r.width(), r.height(), seed, bg, strength);
            fadeP.setShader(new LinearGradient(0, r.top + r.height() * 0.45f, 0, r.bottom, T.alpha(bg, 0), bg, Shader.TileMode.CLAMP));
            edgeP.setShader(new LinearGradient(r.left, 0, r.right, 0, new int[]{bg, T.alpha(bg, 0), T.alpha(bg, 0), bg}, new float[]{0f, 0.25f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        }
    }
    @Override public void draw(Canvas c) {
        Rect r = getBounds();
        if (bmp != null) c.drawBitmap(bmp, r.left, r.top, null);
        if (fade) c.drawRect(r, fadeP);
        if (edges) c.drawRect(r, edgeP);
    }
    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}

package com.sivr.radpa.map;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.location.Location;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

import com.sivr.radpa.RecState;
import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Pt;
import com.sivr.radpa.core.TileMath;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;

import java.util.List;

/** Own slippy-tile map: pan, fling, pinch-zoom, two-finger rotate, double-tap zoom, overlays. */
public class MapView extends View implements TileLoader.Callback {
    public interface Listener { void onUserMove(); void onLongPress(double lat, double lon); void onViewChanged(); }
    private double cx = TileMath.x(51.389), cy = TileMath.y(35.6892), zoom = 11;
    private float rot; // degrees, map bearing at top
    private TileSource src = TileSource.OTM;
    private final TileLoader loader;
    private Listener listener;
    private Location pos; private float heading = Float.NaN;
    private boolean follow, headingUp, regionMode, night;
    private List<Pt> route, wpts; private float[] viewLat, viewLon; private int viewN;
    private final Paint tileP = new Paint(Paint.FILTER_BITMAP_FLAG), gridP = T.stroke(T.INK, 0.6f),
            trackP = T.stroke(T.ORANGE, 4), trackCase = T.stroke(T.alpha(T.BG, T.scrim(0.67f)), 7), routeP = T.stroke(T.GLACIER, 4), routeCase = T.stroke(T.alpha(T.BG, T.scrim(0.67f)), 7),
            viewP = T.stroke(T.SAND, 3.5f), accFill = T.fill(T.alpha(T.GLACIER, 0.14f)), accStroke = T.stroke(T.alpha(T.GLACIER, 0.6f), 1),
            posFill = T.fill(T.SAND), posRing = T.fill(T.BG), headP = T.fill(T.alpha(T.SAND, 0.35f)), wptLab = T.text(11, T.TEXT, T.MED),
            wptBg = T.fill(T.alpha(T.BG, 0.8f)), scaleP = T.stroke(T.TEXT, 1.6f), scaleCase = T.stroke(T.alpha(T.BG, 0.8f), 4), scaleT = T.text(10.5f, T.TEXT, T.MED),
            attrT = T.text(9, T.MAP_ATTR_TEXT, T.REG), attrBg = T.fill(T.MAP_ATTR_BG), dim = T.fill(T.alpha(T.BG, 0.6f)), frameP = T.stroke(T.ORANGE, 2),
            northBg = T.fill(T.alpha(T.BG, 0.85f)), northR = T.fill(T.RED), northW = T.fill(T.SAND), northStroke = T.stroke(T.INK2, 1);
    private final Path path = new Path();
    public float bottomInset, topInset;

    public MapView(Context c) {
        super(c);
        loader = TileLoader.get(c);
        loader.callback = this;
        gd = new GestureDetector(c, gl);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        routeP.setPathEffect(null);
    }
    public void setListener(Listener l) { listener = l; }
    public void setSource(TileSource s) { src = s; loader.callback = this; invalidate(); }
    public TileSource source() { return src; }
    /** Inverted "night map" filter; ignored in the light theme so tiles stay normal there. */
    public void setNight(boolean n) {
        n = n && !T.LIGHT;
        night = n;
        if (n) {
            ColorMatrix m = new ColorMatrix(new float[]{-0.85f, 0, 0, 0, 230, 0, -0.85f, 0, 0, 235, 0, 0, -0.85f, 0, 235, 0, 0, 0, 1, 0});
            ColorMatrix hue = new ColorMatrix(); // rotate hue 180° to restore greens/blues after inversion
            float cos = -1f, sin = 0f, lr = 0.213f, lg = 0.715f, lb = 0.072f;
            hue.set(new float[]{lr + cos * (1 - lr) + sin * (-lr), lg + cos * (-lg) + sin * (-lg), lb + cos * (-lb) + sin * (1 - lb), 0, 0,
                    lr + cos * (-lr) + sin * (0.143f), lg + cos * (1 - lg) + sin * (0.140f), lb + cos * (-lb) + sin * (-0.283f), 0, 0,
                    lr + cos * (-lr) + sin * (-(1 - lr)), lg + cos * (-lg) + sin * (lg), lb + cos * (1 - lb) + sin * (lb), 0, 0, 0, 0, 0, 1, 0});
            m.postConcat(hue);
            ColorMatrix sat = new ColorMatrix(); sat.setSaturation(0.75f); m.postConcat(sat);
            tileP.setColorFilter(new ColorMatrixColorFilter(m));
        } else if (T.LIGHT) {
            tileP.setColorFilter(null); // day theme: tiles exactly as published
        } else {
            ColorMatrix m = new ColorMatrix(); m.setScale(0.92f, 0.92f, 0.9f, 1f); // dark theme: take the glare off bright tiles
            tileP.setColorFilter(new ColorMatrixColorFilter(m));
        }
        invalidate();
    }
    public void setPosition(Location l) {
        pos = l;
        if (follow && l != null && !dragging) { cx = TileMath.x(l.getLongitude()); cy = TileMath.y(l.getLatitude()); }
        invalidate();
    }
    public void setHeading(float h) { heading = h; if (headingUp && !Float.isNaN(h) && !regionMode) rot = h; invalidate(); }
    public void setFollow(boolean f) { follow = f; if (f && pos != null) animateTo(pos.getLatitude(), pos.getLongitude(), Math.max(zoom, 14)); }
    public boolean isFollow() { return follow; }
    public void setHeadingUp(boolean h) { headingUp = h; if (!h) animateRot(0); invalidate(); }
    public boolean isHeadingUp() { return headingUp; }
    public void setRoute(List<Pt> r) { route = r; invalidate(); }
    public void setWaypoints(List<Pt> w) { wpts = w; invalidate(); }
    public void setViewTrack(float[] la, float[] lo, int n) { viewLat = la; viewLon = lo; viewN = n; invalidate(); }
    public double lat() { return TileMath.lat(cy); }
    public double lon() { return TileMath.lon(cx); }
    public double zoom() { return zoom; }
    public float rotation() { return rot; }
    public void center(double lat, double lon, double z) { cx = TileMath.x(lon); cy = TileMath.y(lat); zoom = clampZ(z); invalidate(); }
    private double maxZ() { return src.maxZoom + 2; }
    private double clampZ(double z) { return Math.max(2, Math.min(maxZ(), z)); }
    private double scale() { return 256.0 * Math.pow(2, zoom); }

    public void setRegionMode(boolean on) { regionMode = on; if (on) { headingUp = false; animateRot(0); } invalidate(); }
    public RectF frame() {
        float m = T.dp(28);
        return new RectF(m, topInset + T.dp(70), getWidth() - m, getHeight() - bottomInset - T.dp(250));
    }
    /** {north, south, east, west} of the region frame */
    public double[] frameBounds() {
        RectF f = frame();
        double[] a = s2w(f.left, f.top), b = s2w(f.right, f.bottom);
        return new double[]{TileMath.lat(a[1]), TileMath.lat(b[1]), TileMath.lon(b[0]), TileMath.lon(a[0])};
    }

    // ---- transforms ----
    private final float[] tmp = new float[2];
    /** world -> screen in the rotated frame (inside canvas.rotate) */
    private float sx(double wx) { return (float) (getWidth() / 2.0 + (wx - cx) * scale()); }
    private float sy(double wy) { return (float) (getHeight() / 2.0 + (wy - cy) * scale()); }
    /** screen (unrotated touch coords) -> world */
    private double[] s2w(float x, float y) {
        double dx = x - getWidth() / 2.0, dy = y - getHeight() / 2.0;
        double r = Math.toRadians(rot), c = Math.cos(r), s = Math.sin(r);
        double vx = dx * c - dy * s, vy = dx * s + dy * c;
        return new double[]{cx + vx / scale(), cy + vy / scale()};
    }
    private void w2s(double wx, double wy, float[] out) { // world -> touch-screen coords
        double vx = (wx - cx) * scale(), vy = (wy - cy) * scale();
        double r = Math.toRadians(-rot), c = Math.cos(r), s = Math.sin(r);
        out[0] = (float) (getWidth() / 2.0 + vx * c - vy * s); out[1] = (float) (getHeight() / 2.0 + vx * s + vy * c);
    }

    @Override public void onTile() { invalidate(); }

    @Override protected void onDraw(Canvas c) {
        int W = getWidth(), H = getHeight();
        c.drawColor(T.BG);
        loader.beginFrame();
        c.save();
        c.rotate(-rot, W / 2f, H / 2f);
        drawTiles(c, W, H);
        drawLine(c, route, routeCase, routeP);
        if (viewN > 1) drawFloatLine(c, viewLat, viewLon, viewN, trackCase, viewP);
        if (RecState.nPts > 1) drawFloatLine(c, RecState.lat, RecState.lon, RecState.nPts, trackCase, trackP);
        drawWaypoints(c);
        drawPosition(c);
        c.restore();
        if (regionMode) drawRegionFrame(c, W, H);
        drawScale(c, W, H);
        drawNorth(c);
        drawAttribution(c, W, H);
    }
    private void drawTiles(Canvas c, int W, int H) {
        int tz = (int) Math.max(0, Math.min(src.maxZoom, Math.floor(zoom + 0.35)));
        int n = 1 << tz;
        double ts = 256.0 * Math.pow(2, zoom - tz);
        double rad = Math.hypot(W, H) / 2.0 / scale();
        int x0 = (int) Math.floor((cx - rad) * n), x1 = (int) Math.floor((cx + rad) * n);
        int y0 = Math.max(0, (int) Math.floor((cy - rad) * n)), y1 = Math.min(n - 1, (int) Math.floor((cy + rad) * n));
        RectF dst = new RectF(); Rect sr = new Rect();
        for (int ty = y0; ty <= y1; ty++) for (int tx = x0; tx <= x1; tx++) {
            int wx = ((tx % n) + n) % n;
            float left = sx(tx / (double) n), top = sy(ty / (double) n);
            dst.set(left, top, (float) (left + ts), (float) (top + ts));
            Bitmap b = loader.get(src, tz, wx, ty);
            if (b != null) { c.drawBitmap(b, null, dst, tileP); continue; }
            // parent fallback
            boolean drawn = false;
            for (int k = 1; k <= 5 && tz - k >= 0 && !drawn; k++) {
                Bitmap p = loader.peek(src.cacheId(), tz - k, wx >> k, ty >> k);
                if (p != null) {
                    int sub = 256 >> k, ox = (wx & ((1 << k) - 1)) * sub, oy = (ty & ((1 << k) - 1)) * sub;
                    sr.set(ox, oy, ox + sub, oy + sub);
                    c.drawBitmap(p, sr, dst, tileP); drawn = true;
                }
            }
            if (!drawn) { c.drawRect(dst, gridP); }
        }
    }
    private void drawLine(Canvas c, List<Pt> pts, Paint cas, Paint p) {
        if (pts == null || pts.size() < 2) return;
        path.reset();
        float lx = 0, ly = 0;
        for (int i = 0; i < pts.size(); i++) {
            Pt q = pts.get(i);
            float x = sx(TileMath.x(q.lon)), y = sy(TileMath.y(q.lat));
            if (i == 0) path.moveTo(x, y);
            else if (Math.abs(x - lx) + Math.abs(y - ly) > 1.5f || i == pts.size() - 1) path.lineTo(x, y); else continue;
            lx = x; ly = y;
        }
        c.drawPath(path, cas); c.drawPath(path, p);
    }
    private void drawFloatLine(Canvas c, float[] la, float[] lo, int n, Paint cas, Paint p) {
        path.reset();
        float lx = 0, ly = 0;
        for (int i = 0; i < n; i++) {
            float x = sx(TileMath.x(lo[i])), y = sy(TileMath.y(la[i]));
            if (i == 0) path.moveTo(x, y);
            else if (Math.abs(x - lx) + Math.abs(y - ly) > 1.5f || i == n - 1) path.lineTo(x, y); else continue;
            lx = x; ly = y;
        }
        c.drawPath(path, cas); c.drawPath(path, p);
    }
    private void drawWaypoints(Canvas c) {
        if (wpts == null) return;
        for (Pt w : wpts) {
            float x = sx(TileMath.x(w.lon)), y = sy(TileMath.y(w.lat));
            c.save(); c.rotate(rot, x, y);
            c.drawCircle(x, y - T.dp(12), T.dp(12), wptBg);
            Icons.draw(c, Icons.wpt(w.kind), x, y - T.dp(12), T.dp(16), Icons.wptColor(w.kind), 1.6f);
            c.drawCircle(x, y, T.dp(2.5f), posFill);
            if (w.name != null && zoom >= 13) {
                wptLab.setTextAlign(Paint.Align.CENTER);
                float tw = wptLab.measureText(w.name);
                c.drawRect(x - tw / 2 - T.dp(4), y + T.dp(4), x + tw / 2 + T.dp(4), y + T.dp(20), wptBg);
                c.drawText(w.name, x, y + T.dp(16), wptLab);
            }
            c.restore();
        }
    }
    private void drawPosition(Canvas c) {
        if (pos == null) return;
        float x = sx(TileMath.x(pos.getLongitude())), y = sy(TileMath.y(pos.getLatitude()));
        float accPx = (float) (pos.getAccuracy() / TileMath.mpp(pos.getLatitude(), zoom));
        if (accPx > T.dp(8)) { c.drawCircle(x, y, accPx, accFill); c.drawCircle(x, y, accPx, accStroke); }
        float hd = !Float.isNaN(heading) ? heading : (pos.hasBearing() && pos.getSpeed() > 0.7f ? pos.getBearing() : Float.NaN);
        if (!Float.isNaN(hd)) {
            c.save(); c.rotate(hd, x, y);
            Path w = new Path(); w.moveTo(x, y); w.lineTo(x - T.dp(16), y - T.dp(40)); w.quadTo(x, y - T.dp(48), x + T.dp(16), y - T.dp(40)); w.close();
            c.drawPath(w, headP);
            c.restore();
        }
        c.drawCircle(x, y, T.dp(10), posRing);
        posFill.setColor(RecState.status == RecState.REC ? T.ORANGE : T.SAND);
        c.drawCircle(x, y, T.dp(7), posFill);
        posFill.setColor(T.SAND);
    }
    private void drawRegionFrame(Canvas c, int W, int H) {
        RectF f = frame();
        c.drawRect(0, 0, W, f.top, dim); c.drawRect(0, f.bottom, W, H, dim);
        c.drawRect(0, f.top, f.left, f.bottom, dim); c.drawRect(f.right, f.top, W, f.bottom, dim);
        c.drawRect(f, frameP);
        float k = T.dp(16);
        Paint cp = T.stroke(T.ORANGE, 4);
        c.drawLine(f.left, f.top, f.left + k, f.top, cp); c.drawLine(f.left, f.top, f.left, f.top + k, cp);
        c.drawLine(f.right, f.top, f.right - k, f.top, cp); c.drawLine(f.right, f.top, f.right, f.top + k, cp);
        c.drawLine(f.left, f.bottom, f.left + k, f.bottom, cp); c.drawLine(f.left, f.bottom, f.left, f.bottom - k, cp);
        c.drawLine(f.right, f.bottom, f.right - k, f.bottom, cp); c.drawLine(f.right, f.bottom, f.right, f.bottom - k, cp);
    }
    private void drawScale(Canvas c, int W, int H) {
        double mpp = TileMath.mpp(lat(), zoom);
        double maxM = mpp * W * 0.28;
        double mag = Math.pow(10, Math.floor(Math.log10(maxM)));
        double v = maxM / mag >= 5 ? 5 * mag : maxM / mag >= 2 ? 2 * mag : mag;
        float len = (float) (v / mpp);
        float x0 = T.dp(14), y = H - bottomInset - T.dp(30);
        String s = v >= 1000 ? Fa.num(v / 1000, v >= 10000 || v % 1000 == 0 ? 0 : 1) + " کیلومتر" : Fa.d((long) v) + " متر";
        c.drawLine(x0, y, x0 + len, y, scaleCase); c.drawLine(x0, y - T.dp(5), x0, y, scaleCase); c.drawLine(x0 + len, y - T.dp(5), x0 + len, y, scaleCase);
        c.drawLine(x0, y, x0 + len, y, scaleP); c.drawLine(x0, y - T.dp(5), x0, y, scaleP); c.drawLine(x0 + len, y - T.dp(5), x0 + len, y, scaleP);
        scaleT.setTextAlign(Paint.Align.LEFT);
        scaleT.setShadowLayer(T.dp(2), 0, 0, T.BG);
        c.drawText(s, x0, y - T.dp(8), scaleT);
    }
    private RectF northRect = new RectF();
    private void drawNorth(Canvas c) {
        float r = T.dp(19), x = T.dp(14) + r, y = topInset + T.dp(14) + r;
        northRect.set(x - r, y - r, x + r, y + r);
        c.drawCircle(x, y, r, northBg); c.drawCircle(x, y, r, northStroke);
        c.save(); c.rotate(-rot, x, y);
        Path a = new Path(); a.moveTo(x, y - r * 0.72f); a.lineTo(x + r * 0.28f, y); a.lineTo(x - r * 0.28f, y); a.close();
        Path b = new Path(); b.moveTo(x, y + r * 0.72f); b.lineTo(x + r * 0.28f, y); b.lineTo(x - r * 0.28f, y); b.close();
        c.drawPath(a, northR); c.drawPath(b, northW);
        c.restore();
    }
    private void drawAttribution(Canvas c, int W, int H) {
        String a = src.attribution;
        attrT.setTextAlign(Paint.Align.LEFT);
        float tw = attrT.measureText(a);
        float y = H - bottomInset - T.dp(4);
        c.drawRect(0, y - T.dp(12), tw + T.dp(10), y + T.dp(3), attrBg);
        c.drawText(a, T.dp(5), y - T.dp(1), attrT);
    }

    // ---- animation ----
    private ValueAnimator anim;
    public void animateTo(double lat, double lon, double z) {
        if (anim != null) anim.cancel();
        final double fx = cx, fy = cy, fz = zoom, tx = TileMath.x(lon), ty = TileMath.y(lat), tzz = clampZ(z);
        anim = ValueAnimator.ofFloat(0, 1).setDuration(450);
        anim.setInterpolator(new DecelerateInterpolator(1.5f));
        anim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            cx = fx + (tx - fx) * t; cy = fy + (ty - fy) * t; zoom = fz + (tzz - fz) * t; invalidate();
        });
        anim.start();
    }
    private void animateRot(float to) {
        final float from = rot; final float d = ((to - from + 540) % 360) - 180;
        ValueAnimator a = ValueAnimator.ofFloat(0, 1).setDuration(300);
        a.addUpdateListener(x -> { rot = (from + d * (float) x.getAnimatedValue() + 360) % 360; invalidate(); });
        a.start();
    }
    public void zoomBy(double dz) { zoomAround(getWidth() / 2f, getHeight() / 2f, dz, true); }
    private void zoomAround(float fx, float fy, double dz, boolean animate) {
        if (animate) {
            final double start = zoom, target = clampZ(zoom + dz);
            ValueAnimator a = ValueAnimator.ofFloat(0, 1).setDuration(250);
            a.setInterpolator(new DecelerateInterpolator());
            final double[] last = {start};
            a.addUpdateListener(x -> {
                double z = start + (target - start) * (float) x.getAnimatedValue();
                zoomAround(fx, fy, z - last[0], false); last[0] = z;
            });
            a.start();
            return;
        }
        double[] w0 = s2w(fx, fy);
        zoom = clampZ(zoom + dz);
        double[] w1 = s2w(fx, fy);
        cx += w0[0] - w1[0]; cy += w0[1] - w1[1];
        invalidate();
        if (listener != null) listener.onViewChanged();
    }

    // ---- touch ----
    private final GestureDetector gd; private final int slop;
    private VelocityTracker vt;
    private boolean dragging, multi, rotating;
    private float lastX, lastY, downX, downY, lastSpan, lastAngle, rotAccum, lastFx, lastFy;
    private final GestureDetector.SimpleOnGestureListener gl = new GestureDetector.SimpleOnGestureListener() {
        @Override public boolean onDoubleTap(MotionEvent e) { zoomAround(e.getX(), e.getY(), 1, true); return true; }
        @Override public void onLongPress(MotionEvent e) {
            if (dragging || multi || regionMode) return;
            double[] w = s2w(e.getX(), e.getY());
            if (listener != null) listener.onLongPress(TileMath.lat(w[1]), TileMath.lon(w[0]));
        }
        @Override public boolean onSingleTapConfirmed(MotionEvent e) {
            if (northRect.contains(e.getX(), e.getY())) { headingUp = false; animateRot(0); if (listener != null) listener.onViewChanged(); return true; }
            return false;
        }
    };
    private void userMoved() { if (follow) { follow = false; } if (listener != null) listener.onUserMove(); }
    private void panBy(float dx, float dy) {
        double r = Math.toRadians(rot), c = Math.cos(r), s = Math.sin(r);
        double vx = dx * c - dy * s, vy = dx * s + dy * c;
        cx -= vx / scale(); cy -= vy / scale();
        cy = Math.max(0, Math.min(1, cy));
        cx = ((cx % 1) + 1) % 1;
    }
    private Runnable flinger;
    @Override public boolean onTouchEvent(MotionEvent e) {
        gd.onTouchEvent(e);
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (flinger != null) { removeCallbacks(flinger); flinger = null; }
                if (anim != null) anim.cancel();
                downX = lastX = e.getX(); downY = lastY = e.getY(); dragging = false; multi = false;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (e.getPointerCount() == 2) {
                    multi = true; rotating = false; rotAccum = 0;
                    lastSpan = span(e); lastAngle = angle(e); lastFx = (e.getX(0) + e.getX(1)) / 2; lastFy = (e.getY(0) + e.getY(1)) / 2;
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (multi && e.getPointerCount() >= 2) {
                    float sp = span(e), an = angle(e), fx = (e.getX(0) + e.getX(1)) / 2, fy = (e.getY(0) + e.getY(1)) / 2;
                    if (lastSpan > 10 && sp > 10) zoomAround(fx, fy, Math.log(sp / lastSpan) / Math.log(2), false);
                    float da = an - lastAngle; if (da > 180) da -= 360; if (da < -180) da += 360;
                    if (!regionMode && !headingUp) {
                        rotAccum += da;
                        if (!rotating && Math.abs(rotAccum) > 14) rotating = true;
                        if (rotating) rot = (rot - da + 360) % 360;
                    }
                    panBy(fx - lastFx, fy - lastFy);
                    lastSpan = sp; lastAngle = an; lastFx = fx; lastFy = fy;
                    dragging = true; userMoved(); invalidate();
                } else if (!multi) {
                    float dx = e.getX() - lastX, dy = e.getY() - lastY;
                    if (!dragging && Math.hypot(e.getX() - downX, e.getY() - downY) > slop) { dragging = true; userMoved(); }
                    if (dragging) { panBy(dx, dy); invalidate(); if (listener != null) listener.onViewChanged(); }
                    lastX = e.getX(); lastY = e.getY();
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (e.getPointerCount() == 2) { // continue as single-finger pan with the remaining pointer
                    int keep = e.getActionIndex() == 0 ? 1 : 0;
                    lastX = e.getX(keep); lastY = e.getY(keep);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging && !multi) {
                    vt.computeCurrentVelocity(1000);
                    final float[] v = {vt.getXVelocity(), vt.getYVelocity()};
                    if (Math.hypot(v[0], v[1]) > 600) {
                        final long[] lt = {System.nanoTime()};
                        flinger = new Runnable() {
                            @Override public void run() {
                                long now = System.nanoTime(); float dt = (now - lt[0]) / 1e9f; lt[0] = now;
                                panBy(v[0] * dt, v[1] * dt);
                                float k = (float) Math.exp(-dt * 3.2);
                                v[0] *= k; v[1] *= k;
                                invalidate();
                                if (Math.hypot(v[0], v[1]) > 30) postOnAnimation(this); else { flinger = null; if (listener != null) listener.onViewChanged(); }
                            }
                        };
                        postOnAnimation(flinger);
                    }
                }
                dragging = false; multi = false;
                vt.recycle(); vt = null;
                if (listener != null) listener.onViewChanged();
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false; multi = false; if (vt != null) { vt.recycle(); vt = null; }
                return true;
        }
        return true;
    }
    private static float span(MotionEvent e) { return (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)); }
    private static float angle(MotionEvent e) { return (float) Math.toDegrees(Math.atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0))); }
}

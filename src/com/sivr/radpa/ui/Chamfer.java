package com.sivr.radpa.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Sharp panel with chamfered (cut) corners: the Radpa surface shape. */
public class Chamfer extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float cut;
    private final boolean[] corners; // tr, br, bl, tl
    public Chamfer(int fillColor, int strokeColor, float strokeDp, float cutDp) { this(fillColor, strokeColor, strokeDp, cutDp, new boolean[]{true, false, true, false}); }
    public Chamfer(int fillColor, int strokeColor, float strokeDp, float cutDp, boolean[] corners) {
        fill.setColor(fillColor);
        stroke.setStyle(Paint.Style.STROKE); stroke.setColor(strokeColor); stroke.setStrokeWidth(strokeDp <= 0 ? 0 : T.line(strokeDp));
        cut = T.dp(cutDp); this.corners = corners;
    }
    public void setFill(int c) { fill.setColor(c); invalidateSelf(); }
    public void setStroke(int c) { stroke.setColor(c); invalidateSelf(); }
    @Override protected void onBoundsChange(Rect b) {
        float h = stroke.getStrokeWidth() / 2f;
        float l = b.left + h, t = b.top + h, r = b.right - h, bo = b.bottom - h;
        float c = Math.min(cut, Math.min(b.width(), b.height()) / 3f);
        path.reset();
        path.moveTo(l + (corners[3] ? c : 0), t);
        path.lineTo(r - (corners[0] ? c : 0), t);
        if (corners[0]) path.lineTo(r, t + c);
        path.lineTo(r, bo - (corners[1] ? c : 0));
        if (corners[1]) path.lineTo(r - c, bo);
        path.lineTo(l + (corners[2] ? c : 0), bo);
        if (corners[2]) path.lineTo(l, bo - c);
        path.lineTo(l, t + (corners[3] ? c : 0));
        path.close();
    }
    @Override public void draw(Canvas c) {
        if (Color_alpha(fill.getColor()) > 0) c.drawPath(path, fill);
        if (stroke.getStrokeWidth() > 0 && Color_alpha(stroke.getColor()) > 0) c.drawPath(path, stroke);
    }
    private static int Color_alpha(int c) { return c >>> 24; }
    @Override public void getOutline(Outline o) {
        try { if (android.os.Build.VERSION.SDK_INT >= 30) o.setPath(path); else o.setConvexPath(path); } catch (Throwable t) { o.setRect(getBounds()); }
    }
    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}

package com.sivr.radpa.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Dialog sheet: chamfered SURF panel with a faint contour band across its top edge (a page torn from the field notebook). */
public class DialogBg extends Drawable {
    private final Chamfer base = new Chamfer(T.SURF, 0, 0, T.R_XL), edge = new Chamfer(0, T.INK2, 1f, T.R_XL);
    private final Paint fade = new Paint();
    private final Path clip = new Path();
    private Bitmap band; private int bandH;
    @Override protected void onBoundsChange(Rect r) {
        base.setBounds(r); edge.setBounds(r);
        bandH = Math.min(r.height(), T.dpi(64));
        if (r.width() > 0 && bandH > 0) {
            band = ContourDrawable.render(r.width(), bandH, 7713, T.SURF, T.HC ? 0.7f : 1f);
            fade.setShader(new LinearGradient(0, r.top, 0, r.top + bandH, T.alpha(T.SURF, 0.15f), T.SURF, Shader.TileMode.CLAMP));
        }
        float c = Math.min(T.dp(T.R_XL), Math.min(r.width(), r.height()) / 3f);
        clip.reset(); // same cut corners as Chamfer's default (top-right, bottom-left)
        clip.moveTo(r.left, r.top); clip.lineTo(r.right - c, r.top); clip.lineTo(r.right, r.top + c); clip.lineTo(r.right, r.bottom);
        clip.lineTo(r.left + c, r.bottom); clip.lineTo(r.left, r.bottom - c); clip.close();
    }
    @Override public void draw(Canvas c) {
        Rect r = getBounds();
        base.draw(c);
        if (band != null) {
            c.save(); c.clipPath(clip);
            c.drawBitmap(band, r.left, r.top, null);
            c.drawRect(r.left, r.top, r.right, r.top + bandH, fade);
            c.restore();
        }
        edge.draw(c);
    }
    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}

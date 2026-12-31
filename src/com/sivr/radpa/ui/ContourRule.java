package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/**
 * Section divider drawn as two neighbouring contour lines: an index line (INK2) and a fainter isoline that
 * ripple gently and fade toward the end (left, in RTL). Deterministic per width — no randomness between frames.
 */
public class ContourRule extends View {
    private final Paint a = new Paint(Paint.ANTI_ALIAS_FLAG), b = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path pa = new Path(), pb = new Path();
    public ContourRule(Context c) {
        super(c);
        a.setStyle(Paint.Style.STROKE); b.setStyle(Paint.Style.STROKE);
        a.setStrokeWidth(T.line(0.9f)); b.setStrokeWidth(T.line(0.6f));
        a.setStrokeCap(Paint.Cap.ROUND); b.setStrokeCap(Paint.Cap.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        pa.reset(); pb.reset();
        float y0 = T.dp(1.5f), y1 = h - T.dp(1.5f), amp = T.dp(1.1f);
        int n = Math.max(8, w / T.dpi(6));
        for (int i = 0; i <= n; i++) {
            float x = w - (float) i / n * w, t = (float) i / n;
            // gentle terrain-like wobble, growing toward the far end
            float wob = (float) (Math.sin(t * 9.3) * 0.6 + Math.sin(t * 23.1 + 1.3) * 0.4) * amp * (0.3f + t);
            float ya = y0 + wob, yb = y1 + wob * 1.4f;
            if (i == 0) { pa.moveTo(x, ya); pb.moveTo(x, yb); } else { pa.lineTo(x, ya); pb.lineTo(x, yb); }
        }
        int ia = T.HC ? T.INK2 : T.lerpColor(T.INK, T.INK2, 0.8f), ib = T.INK;
        a.setShader(new LinearGradient(w, 0, 0, 0, new int[]{ia, ia, T.alpha(ia, 0)}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        b.setShader(new LinearGradient(w, 0, 0, 0, new int[]{ib, T.alpha(ib, 0)}, new float[]{0.15f, 0.8f}, Shader.TileMode.CLAMP));
    }
    @Override protected void onDraw(Canvas c) { c.drawPath(pa, a); c.drawPath(pb, b); }
}

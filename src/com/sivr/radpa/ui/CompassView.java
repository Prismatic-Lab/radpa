package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.sivr.radpa.core.Fa;

/**
 * Field-compass dial: the card rotates with the heading under a fixed lubber line. Optional target bearing (glacier marker +
 * centre arrow) and locked bearing (sand marker). North is alpine red; signal orange is not used here.
 */
public class CompassView extends View {
    private float heading = Float.NaN, target = Float.NaN, locked = Float.NaN;
    private final Paint ring = T.stroke(T.INK2, 1.2f), tick = T.stroke(T.MUTED, 1.2f), tickBig = T.stroke(T.SAND, 2f), num = T.text(12.5f, T.SAND, T.MED),
            card = T.text(15, T.TEXT, T.BOLD), north = T.text(17, T.RED, T.BOLD), lubber = T.fill(T.TEXT), tgt = T.fill(T.GLACIER), lock = T.fill(T.SAND),
            arrowF = T.fill(T.alpha(T.GLACIER, 0.9f)), arrowS = T.stroke(T.GLACIER, 1.5f), center = T.text(40, T.TEXT, T.BOLD), sub = T.text(12, T.MUTED, T.REG),
            disc = T.fill(T.SURF2), cross = T.stroke(T.INK, 1);
    private final Path p = new Path();
    private String centerSub = "";
    public CompassView(Context c) { super(c); }
    public void set(float heading, float target, float locked, String sub) { this.heading = heading; this.target = target; this.locked = locked; centerSub = sub == null ? "" : sub; invalidate(); }
    @Override protected void onMeasure(int w, int h) { int s = MeasureSpec.getSize(w); setMeasuredDimension(s, (int) (s * 0.95f)); }
    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2 + T.dp(6), R = Math.min(w, h) / 2 - T.dp(26);
        float hd = Float.isNaN(heading) ? 0 : heading;
        c.drawCircle(cx, cy, R + T.dp(10), disc);
        c.drawCircle(cx, cy, R + T.dp(10), ring);
        c.drawCircle(cx, cy, R * 0.62f, ring);
        c.drawLine(cx - R * 0.5f, cy, cx + R * 0.5f, cy, cross); c.drawLine(cx, cy - R * 0.5f, cx, cy + R * 0.5f, cross);
        c.save();
        c.rotate(-hd, cx, cy);
        num.setTextAlign(Paint.Align.CENTER); card.setTextAlign(Paint.Align.CENTER); north.setTextAlign(Paint.Align.CENTER);
        for (int d = 0; d < 360; d += 5) {
            boolean big = d % 30 == 0;
            c.save(); c.rotate(d, cx, cy);
            c.drawLine(cx, cy - R, cx, cy - R + T.dp(big ? 14 : d % 10 == 0 ? 9 : 5), big ? tickBig : tick);
            if (d % 90 == 0) {
                String lab = d == 0 ? "ش" : d == 90 ? "خ" : d == 180 ? "ج" : "ب";
                c.drawText(lab, cx, cy - R + T.dp(34), d == 0 ? north : card);
            } else if (big) c.drawText(Fa.d(d), cx, cy - R + T.dp(30), num);
            c.restore();
        }
        if (!Float.isNaN(locked)) { c.save(); c.rotate(locked, cx, cy); tri(c, cx, cy - R - T.dp(2), T.dp(9), lock, false); c.restore(); }
        if (!Float.isNaN(target)) { c.save(); c.rotate(target, cx, cy); tri(c, cx, cy - R - T.dp(2), T.dp(11), tgt, false); c.restore(); }
        c.restore();
        // lubber line (fixed, top)
        tri(c, cx, cy - R - T.dp(14), T.dp(10), lubber, true);
        if (!Float.isNaN(target) && !Float.isNaN(heading)) {
            float rel = target - heading;
            c.save(); c.rotate(rel, cx, cy);
            float L = R * 0.5f;
            p.reset(); p.moveTo(cx, cy - L); p.lineTo(cx + L * 0.28f, cy + L * 0.35f); p.lineTo(cx, cy + L * 0.18f); p.lineTo(cx - L * 0.28f, cy + L * 0.35f); p.close();
            c.drawPath(p, arrowF); c.drawPath(p, arrowS);
            c.restore();
        } else {
            center.setTextAlign(Paint.Align.CENTER);
            c.drawText(Float.isNaN(heading) ? "–" : Fa.grp(Math.round(hd) % 360) + "°", cx, cy + center.getTextSize() * 0.35f, center);
        }
        sub.setTextAlign(Paint.Align.CENTER);
        if (!centerSub.isEmpty()) c.drawText(centerSub, cx, cy + R * 0.62f - T.dp(12), sub); // inside the inner ring: clear of the rotating dial numerals
    }
    /** triangle pointing toward the centre (down) when down=true, otherwise pointing outward */
    private void tri(Canvas c, float x, float y, float s, Paint pt, boolean down) {
        p.reset();
        if (down) { p.moveTo(x, y + s); p.lineTo(x - s * 0.7f, y - s * 0.2f); p.lineTo(x + s * 0.7f, y - s * 0.2f); }
        else { p.moveTo(x, y - s); p.lineTo(x - s * 0.7f, y + s * 0.2f); p.lineTo(x + s * 0.7f, y + s * 0.2f); }
        p.close(); c.drawPath(p, pt);
    }
}

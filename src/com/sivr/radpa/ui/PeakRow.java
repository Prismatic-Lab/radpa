package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Peaks;

/** Peaks-library row drawn on canvas: names at right, elevation bar (chamfered, filled from the right, ticks every 1000 m), big elevation at left. */
public class PeakRow extends View {
    public static final double MAX_ELE = 5700;
    private final Peaks.Peak p;
    private boolean done;
    private final Paint title = T.text(16, T.TEXT, T.BOLD), sub = T.text(11.5f, T.MUTED, T.REG), big = T.text(20, T.SAND, T.BOLD), unit = T.text(10, T.SAND, T.MED),
            barBg = T.fill(T.SURF2), bar = T.fill(T.alpha(T.SAND, 0.75f)), barHi = T.fill(T.GLACIER), tick = T.stroke(T.BG, 1), frame = T.stroke(T.INK2, 0.8f),
            badge = T.text(10.5f, T.GLACIER, T.MED);
    private final Path path = new Path();
    public PeakRow(Context c, Peaks.Peak p, boolean done) {
        super(c); this.p = p; this.done = done;
        Ui.rippleRow(this);
        setContentDescription(p.fa + " " + com.sivr.radpa.core.Fa.grp(Math.round(p.ele)) + " متر");
    }
    public void setDone(boolean d) { done = d; invalidate(); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), T.dpi(84)); }
    @Override protected void onDraw(Canvas c) {
        float W = getWidth(), pad = T.dp(20);
        title.setTextAlign(Paint.Align.RIGHT); sub.setTextAlign(Paint.Align.RIGHT); badge.setTextAlign(Paint.Align.RIGHT);
        float tx = W - pad;
        if (done) { Icons.draw(c, Icons.CHECK, tx - T.dp(8), T.dp(23), T.dp(16), T.GLACIER, 2.2f); tx -= T.dp(22); }
        String tt = p.fa;
        float maxW = W * 0.55f;
        if (title.measureText(tt) > maxW) { while (tt.length() > 2 && title.measureText(tt + "…") > maxW) tt = tt.substring(0, tt.length() - 1); tt += "…"; }
        c.drawText(tt, tx, T.dp(29), title);
        c.drawText(p.en + " · " + p.province, W - pad, T.dp(48), sub);
        // elevation bar
        float bl = pad + T.dp(84), br = W - pad, by0 = T.dp(60), by1 = T.dp(68);
        c.drawRect(bl, by0, br, by1, barBg);
        float f = (float) Math.min(1, p.ele / MAX_ELE), x = br - (br - bl) * f, cut = T.dp(4);
        path.reset(); path.moveTo(br, by0); path.lineTo(br, by1); path.lineTo(x + cut, by1); path.lineTo(x, by1 - cut); path.lineTo(x, by0); path.close();
        c.drawPath(path, p.ele >= 4000 ? barHi : bar);
        for (int k = 1000; k < MAX_ELE; k += 1000) { float tx2 = br - (br - bl) * (float) (k / MAX_ELE); c.drawLine(tx2, by0, tx2, by1, tick); }
        c.drawRect(bl, by0, br, by1, frame);
        // big elevation at left
        big.setTextAlign(Paint.Align.LEFT); unit.setTextAlign(Paint.Align.LEFT);
        c.drawText(Fa.grp(Math.round(p.ele)), pad, T.dp(36), big);
        c.drawText(p.disputed() ? "متر · ≈" : "متر", pad, T.dp(52), unit);
        if (done) { badge.setTextAlign(Paint.Align.LEFT); c.drawText("فتح شده", pad, T.dp(70), badge); }
    }
}

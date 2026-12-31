package com.sivr.radpa.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

public class IconView extends View {
    public int icon, color = T.SAND; public float stroke = 1.6f, scale = 1f;
    public IconView(Context c, int icon) { super(c); this.icon = icon; }
    public IconView(Context c, int icon, int color) { this(c, icon); this.color = color; }
    public void set(int icon, int color) { this.icon = icon; this.color = color; invalidate(); }
    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(), getHeight() - getPaddingTop() - getPaddingBottom()) * scale;
        Icons.draw(c, icon, getWidth() / 2f, getHeight() / 2f, s, isEnabled() ? color : T.DIM, stroke);
    }
}

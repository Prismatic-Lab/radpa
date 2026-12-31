package android.graphics.drawable;
import android.graphics.*;
public abstract class Drawable { private final Rect b = new Rect();
 public void setBounds(int l, int t, int r, int bo) { b.set(l, t, r, bo); onBoundsChange(b); } public void setBounds(Rect r) { setBounds(r.left, r.top, r.right, r.bottom); }
 public final Rect getBounds() { return b; } protected void onBoundsChange(Rect r) {} public void invalidateSelf() {}
 public abstract void draw(Canvas c); public abstract void setAlpha(int a); public abstract void setColorFilter(ColorFilter f); public abstract int getOpacity();
 public void getOutline(Outline o) {} public int getIntrinsicWidth() { return -1; } public int getIntrinsicHeight() { return -1; } }

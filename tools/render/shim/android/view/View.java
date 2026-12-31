package android.view;
import android.content.Context; import android.graphics.Canvas; import android.graphics.drawable.Drawable;
public class View { public static final int LAYOUT_DIRECTION_RTL = 1, LAYOUT_DIRECTION_LTR = 0, IMPORTANT_FOR_ACCESSIBILITY_NO = 2, VISIBLE=0, GONE=8, INVISIBLE=4;
 public interface OnClickListener { void onClick(View v); } public interface OnLongClickListener { boolean onLongClick(View v); }
 private final Context ctx; private int w, h, pl, pt, pr, pb, mw, mh; private boolean enabled = true; protected Drawable bg;
 public View(Context c) { ctx = c; } public Context getContext() { return ctx; }
 public static class MeasureSpec { public static final int EXACTLY = 1 << 30, AT_MOST = 2 << 30, UNSPECIFIED = 0; public static int makeMeasureSpec(int s, int m) { return (s & 0x3FFFFFFF) | m; } public static int getSize(int s) { return s & 0x3FFFFFFF; } public static int getMode(int s) { return s & 0xC0000000; } }
 protected void onMeasure(int ws, int hs) { setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs)); }
 protected final void setMeasuredDimension(int a, int b) { mw = a; mh = b; } public int getMeasuredWidth() { return mw; } public int getMeasuredHeight() { return mh; }
 public void measure(int ws, int hs) { onMeasure(ws, hs); }
 public void layout(int l, int t, int r, int b) { int ow = w, oh = h; w = r - l; h = b - t; if (w != ow || h != oh) onSizeChanged(w, h, ow, oh); }
 protected void onSizeChanged(int w, int h, int ow, int oh) {} protected void onDraw(Canvas c) {} public void draw(Canvas c) { if (bg != null) { bg.setBounds(0, 0, w, h); bg.draw(c); } onDraw(c); }
 public int getWidth() { return w; } public int getHeight() { return h; }
 public void setPadding(int a, int b, int c, int d) { pl = a; pt = b; pr = c; pb = d; } public int getPaddingLeft() { return pl; } public int getPaddingTop() { return pt; } public int getPaddingRight() { return pr; } public int getPaddingBottom() { return pb; }
 public int getPaddingStart(){return pr;} public int getPaddingEnd(){return pl;}
 public void invalidate() {} public void postInvalidate() {} public void postInvalidateOnAnimation() {} public void requestLayout() {} public boolean isEnabled() { return enabled; } public void setEnabled(boolean e) { enabled = e; }
 public void setOnClickListener(OnClickListener l) {} public void setOnLongClickListener(OnLongClickListener l) {} public boolean performClick() { return true; } public boolean onTouchEvent(MotionEvent e) { return false; }
 public void setLayoutDirection(int d) {} public int getLayoutDirection() { return 1; } public void setImportantForAccessibility(int m) {} public void setContentDescription(CharSequence s) {}
 public void setBackground(Drawable d) { bg = d; } public void setClickable(boolean b) {} public void setFocusable(boolean b) {} public void setHapticFeedbackEnabled(boolean b){} public boolean performHapticFeedback(int k){return true;}
 public boolean post(Runnable r) { return true; } public boolean postDelayed(Runnable r, long d) { return true; } public boolean removeCallbacks(Runnable r) { return true; }
 public ViewPropertyAnimator animate() { return new ViewPropertyAnimator(); } public void setAlpha(float a) {} public float getAlpha(){return 1;} public void setRotation(float r) {} public void setElevation(float e){} public void setLayerType(int t, Object p){}
 public void getParent_() {} public void setMinimumHeight(int h){} public void setMinimumWidth(int w){} public void setVisibility(int v){} public boolean isPressed(){return false;} public void setPressed(boolean p){}
 public ViewParent getParent() { return new ViewParent(); } public static class ViewParent { public void requestDisallowInterceptTouchEvent(boolean b) {} }
 protected void onAttachedToWindow() {} protected void onDetachedFromWindow() {} public boolean isShown() { return true; } public void postOnAnimation(Runnable r) {}
 public static class ViewPropertyAnimator { public ViewPropertyAnimator cancel() { return this; } public void start(){} }
}

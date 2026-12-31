package android.animation;
public class ValueAnimator { public static final int INFINITE = -1; private float end; private AnimatorUpdateListener l; private float val;
 public interface AnimatorUpdateListener { void onAnimationUpdate(ValueAnimator a); }
 public static ValueAnimator ofFloat(float... v) { ValueAnimator a = new ValueAnimator(); a.end = v[v.length - 1]; return a; }
 public ValueAnimator setDuration(long d) { return this; } public void setRepeatCount(int n) {} public void setInterpolator(Object i) {} public void setRepeatMode(int m){}
 public void addUpdateListener(AnimatorUpdateListener l) { this.l = l; } public void start() { val = end; if (l != null) l.onAnimationUpdate(this); } public void cancel() {} public void end(){}
 public Object getAnimatedValue() { return val; } public float getAnimatedFraction(){return 1;} public boolean isRunning(){return false;} }

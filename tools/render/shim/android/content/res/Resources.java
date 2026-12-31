package android.content.res;
public class Resources { public Configuration getConfiguration() { Configuration c = new Configuration(); c.uiMode = android.content.Context.uiMode; return c; }
 public android.util.DisplayMetrics getDisplayMetrics() { android.util.DisplayMetrics d = new android.util.DisplayMetrics(); d.density = android.content.Context.density; return d; } }

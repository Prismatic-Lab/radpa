package android.content;
public class Context { public static final int MODE_PRIVATE = 0; public static int uiMode = 0x21; public static float density = 2f;
 private static final SharedPreferences SP = new SharedPreferences();
 public Context getApplicationContext() { return this; } public SharedPreferences getSharedPreferences(String n, int m) { return SP; }
 public android.content.res.Resources getResources() { return new android.content.res.Resources(); } public android.content.res.AssetManager getAssets() { return new android.content.res.AssetManager(); } }

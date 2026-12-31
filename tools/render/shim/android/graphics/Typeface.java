package android.graphics;
public class Typeface {
    public final java.awt.Font font;
    public Typeface(java.awt.Font f) { font = f; }
    public static Typeface DEFAULT = new Typeface(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 10));
    public static Typeface DEFAULT_BOLD = new Typeface(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 10));
    public static Typeface load(String file) { try { return new Typeface(java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new java.io.File(file))); } catch (Exception e) { throw new RuntimeException(e); } }
    public static Typeface createFromAsset(android.content.res.AssetManager a, String p) { return load("/workspace/work/radpa/assets/" + p); }
}

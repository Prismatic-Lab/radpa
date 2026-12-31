package android.graphics;
public class LinearGradient extends Shader {
    public LinearGradient(float x0, float y0, float x1, float y1, int c0, int c1, TileMode m) { this(x0, y0, x1, y1, new int[]{c0, c1}, null, m); }
    public LinearGradient(float x0, float y0, float x1, float y1, int[] cs, float[] pos, TileMode m) {
        if (pos == null) { pos = new float[cs.length]; for (int i = 0; i < cs.length; i++) pos[i] = cs.length == 1 ? 0 : i / (float) (cs.length - 1); }
        java.awt.Color[] ac = new java.awt.Color[cs.length]; for (int i = 0; i < cs.length; i++) ac[i] = new java.awt.Color(cs[i], true);
        // AWT needs strictly increasing fractions and distinct points
        float[] p2 = pos.clone(); for (int i = 1; i < p2.length; i++) if (p2[i] <= p2[i - 1]) p2[i] = Math.min(1f, p2[i - 1] + 1e-4f);
        if (x0 == x1 && y0 == y1) y1 += 0.01f;
        awt = new java.awt.LinearGradientPaint(x0, y0, x1, y1, p2, ac);
    }
}

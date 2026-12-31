package android.graphics;
import java.awt.*; import java.awt.font.*;
public class Paint { public static final int ANTI_ALIAS_FLAG = 1, FILTER_BITMAP_FLAG = 2, SUBPIXEL_TEXT_FLAG = 128, DITHER_FLAG = 4;
 public enum Style { FILL, STROKE, FILL_AND_STROKE } public enum Cap { BUTT, ROUND, SQUARE } public enum Join { MITER, ROUND, BEVEL } public enum Align { LEFT, CENTER, RIGHT }
 public int color = 0xFF000000; public Style style = Style.FILL; public float sw = 0, ts = 12, ls = 0; public Cap cap = Cap.BUTT; public Join join = Join.MITER; public Align align = Align.LEFT;
 public Typeface tf = Typeface.DEFAULT; public Shader shader; public PathEffect pe; public float shR; public int shC;
 public Paint() {} public Paint(int f) {} public Paint(Paint o) { color=o.color; style=o.style; sw=o.sw; ts=o.ts; cap=o.cap; join=o.join; align=o.align; tf=o.tf; shader=o.shader; pe=o.pe; ls=o.ls; }
 public void setColor(int c) { color = c; } public int getColor() { return color; }
 public void setAlpha(int a) { color = (color & 0xFFFFFF) | (Math.max(0, Math.min(255, a)) << 24); } public int getAlpha() { return color >>> 24; }
 public void setARGB(int a,int r,int g,int b){color=(a<<24)|(r<<16)|(g<<8)|b;}
 public void setStyle(Style s) { style = s; } public Style getStyle() { return style; } public void setStrokeWidth(float w) { sw = w; } public float getStrokeWidth() { return sw; }
 public void setStrokeCap(Cap c) { cap = c; } public void setStrokeJoin(Join j) { join = j; } public void setTextSize(float s) { ts = s; } public float getTextSize() { return ts; }
 public void setTypeface(Typeface t) { tf = t == null ? Typeface.DEFAULT : t; } public Typeface getTypeface(){return tf;} public void setTextAlign(Align a) { align = a; } public Align getTextAlign(){return align;}
 public void setFontFeatureSettings(String s) {} public void setLetterSpacing(float l) { ls = l; } public void setAntiAlias(boolean b) {} public void setFilterBitmap(boolean b) {} public void setDither(boolean b){}
 public Shader setShader(Shader s) { shader = s; return s; } public PathEffect setPathEffect(PathEffect p) { pe = p; return p; } public ColorFilter setColorFilter(ColorFilter f) { return f; }
 public void setShadowLayer(float r, float dx, float dy, int c) { shR = r; shC = c; } public void clearShadowLayer() { shR = 0; } public void setFakeBoldText(boolean b){} public void setUnderlineText(boolean b){}
 public Font font() { return tf.font.deriveFont(ts); }
 static final FontRenderContext FRC = new FontRenderContext(null, true, true);
 public float measureText(String s) { if (s == null || s.isEmpty()) return 0; return (float) new TextLayout(s, font(), FRC).getAdvance(); }
 public float measureText(String s, int a, int b) { return measureText(s.substring(a, b)); }
 public static class FontMetrics { public float ascent, descent, top, bottom, leading; }
 public FontMetrics getFontMetrics() { LineMetrics m = font().getLineMetrics("ابc", FRC); FontMetrics f = new FontMetrics(); f.ascent = -m.getAscent(); f.descent = m.getDescent(); f.top = f.ascent * 1.1f; f.bottom = f.descent * 1.1f; f.leading = m.getLeading(); return f; }
 public float getFontMetrics(FontMetrics f) { FontMetrics m = getFontMetrics(); if (f != null) { f.ascent=m.ascent; f.descent=m.descent; f.top=m.top; f.bottom=m.bottom; } return m.descent - m.ascent + m.leading; }
 public float getFontSpacing() { FontMetrics m = getFontMetrics(); return m.descent - m.ascent + m.leading; }
 public float ascent() { return getFontMetrics().ascent; } public float descent() { return getFontMetrics().descent; }
 public void getTextBounds(String s, int a, int b, Rect r) { java.awt.geom.Rectangle2D bb = new TextLayout(s.substring(a, b).isEmpty() ? " " : s.substring(a, b), font(), FRC).getBounds(); r.set((int) bb.getX(), (int) bb.getY(), (int) (bb.getX() + bb.getWidth()), (int) (bb.getY() + bb.getHeight())); }
 public int breakText(String s, boolean fwd, float max, float[] w) { int n = 0; while (n < s.length() && measureText(s.substring(0, n + 1)) <= max) n++; return n; }
}

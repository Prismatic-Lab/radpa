package android.graphics;
import java.awt.*; import java.awt.geom.*; import java.awt.font.*; import java.util.ArrayDeque;
public class Canvas { public final Graphics2D g; private final int w, h; private final ArrayDeque<Object[]> st = new ArrayDeque<>();
 public Canvas(Bitmap b) { this(b.img.createGraphics(), b.getWidth(), b.getHeight()); }
 public Canvas(Graphics2D g, int w, int h) { this.g = g; this.w = w; this.h = h;
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
   g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON); }
 public int getWidth() { return w; } public int getHeight() { return h; }
 public int save() { st.push(new Object[]{g.getTransform(), g.getClip()}); return st.size(); }
 public void restore() { Object[] o = st.pop(); g.setTransform((AffineTransform) o[0]); g.setClip((Shape) o[1]); }
 public void restoreToCount(int n) { while (st.size() >= n && !st.isEmpty()) restore(); }
 public void translate(float x, float y) { g.translate(x, y); } public void scale(float x, float y) { g.scale(x, y); } public void scale(float x, float y, float px, float py) { g.translate(px, py); g.scale(x, y); g.translate(-px, -py); }
 public void rotate(float d) { g.rotate(Math.toRadians(d)); } public void rotate(float d, float x, float y) { g.rotate(Math.toRadians(d), x, y); }
 public boolean clipRect(float l, float t, float r, float b) { g.clip(new Rectangle2D.Float(l, t, r - l, b - t)); return true; } public boolean clipRect(RectF r) { return clipRect(r.left, r.top, r.right, r.bottom); }
 public boolean clipRect(Rect r) { return clipRect(r.left, r.top, r.right, r.bottom); } public boolean clipRect(int l,int t,int r,int b){return clipRect((float)l,(float)t,(float)r,(float)b);}
 public boolean clipPath(Path p) { g.clip(p.p); return true; }
 private java.awt.Color col(Paint p) { return new java.awt.Color(p.color, true); }
 private void prep(Paint p) {
   if (p.shader != null) { java.awt.Paint sp = p.shader.awt; g.setPaint(sp); int a = p.color >>> 24; g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a / 255f)); } else { g.setPaint(col(p)); g.setComposite(AlphaComposite.SrcOver); }
   float[] dash = p.pe instanceof DashPathEffect ? ((DashPathEffect) p.pe).iv : null;
   g.setStroke(new BasicStroke(Math.max(0.01f, p.sw == 0 ? 1 : p.sw), p.cap == Paint.Cap.ROUND ? BasicStroke.CAP_ROUND : p.cap == Paint.Cap.SQUARE ? BasicStroke.CAP_SQUARE : BasicStroke.CAP_BUTT,
     p.join == Paint.Join.ROUND ? BasicStroke.JOIN_ROUND : p.join == Paint.Join.BEVEL ? BasicStroke.JOIN_BEVEL : BasicStroke.JOIN_MITER, 10f, dash, dash == null ? 0 : ((DashPathEffect) p.pe).ph));
 }
 private void shape(Shape s, Paint p) { prep(p); if (p.style != Paint.Style.STROKE) g.fill(s); if (p.style != Paint.Style.FILL) g.draw(s); g.setComposite(AlphaComposite.SrcOver); }
 public void drawPath(Path path, Paint p) { shape(path.p, p); }
 public void drawRect(float l, float t, float r, float b, Paint p) { shape(new Rectangle2D.Float(l, t, r - l, b - t), p); } public void drawRect(RectF r, Paint p) { drawRect(r.left, r.top, r.right, r.bottom, p); } public void drawRect(Rect r, Paint p) { drawRect(r.left, r.top, r.right, r.bottom, p); }
 public void drawRoundRect(RectF r, float rx, float ry, Paint p) { shape(new RoundRectangle2D.Float(r.left, r.top, r.width(), r.height(), rx * 2, ry * 2), p); }
 public void drawRoundRect(float l,float t,float r,float b,float rx,float ry,Paint p){drawRoundRect(new RectF(l,t,r,b),rx,ry,p);}
 public void drawCircle(float x, float y, float r, Paint p) { shape(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r), p); }
 public void drawOval(RectF r, Paint p) { shape(new Ellipse2D.Float(r.left, r.top, r.width(), r.height()), p); }
 public void drawArc(RectF r, float start, float sweep, boolean center, Paint p) { shape(new Arc2D.Float(r.left, r.top, r.width(), r.height(), -start, -sweep, center ? Arc2D.PIE : Arc2D.OPEN), p); }
 public void drawLine(float a, float b, float c, float d, Paint p) { Paint q = new Paint(p); q.style = Paint.Style.STROKE; shape(new Line2D.Float(a, b, c, d), q); }
 public void drawLines(float[] v, Paint p) { drawLines(v, 0, v.length, p); }
 public void drawLines(float[] v, int off, int n, Paint p) { Path2D.Float pp = new Path2D.Float(); for (int i = off; i + 3 < off + n; i += 4) { pp.moveTo(v[i], v[i + 1]); pp.lineTo(v[i + 2], v[i + 3]); } Paint q = new Paint(p); q.style = Paint.Style.STROKE; shape(pp, q); }
 public void drawPoint(float x, float y, Paint p) { drawCircle(x, y, Math.max(0.5f, p.sw / 2), p); }
 public void drawColor(int c) { Composite o = g.getComposite(); g.setComposite(AlphaComposite.SrcOver); g.setPaint(new java.awt.Color(c, true)); AffineTransform t = g.getTransform(); g.setTransform(new AffineTransform()); g.fillRect(0, 0, w, h); g.setTransform(t); g.setComposite(o); }
 public void drawARGB(int a,int r,int gg,int b){drawColor((a<<24)|(r<<16)|(gg<<8)|b);}
 public void drawBitmap(Bitmap b, float x, float y, Paint p) { g.setComposite(AlphaComposite.SrcOver); g.drawImage(b.img, (int) x, (int) y, null); }
 public void drawBitmap(Bitmap b, Rect src, RectF dst, Paint p) { g.drawImage(b.img, (int) dst.left, (int) dst.top, (int) dst.right, (int) dst.bottom, src == null ? 0 : src.left, src == null ? 0 : src.top, src == null ? b.getWidth() : src.right, src == null ? b.getHeight() : src.bottom, null); }
 public void drawBitmap(Bitmap b, Rect src, Rect dst, Paint p) { drawBitmap(b, src, new RectF(dst.left, dst.top, dst.right, dst.bottom), p); }
 public void drawText(String s, float x, float y, Paint p) {
   if (s == null || s.isEmpty()) return; Font f = p.font(); TextLayout tl = new TextLayout(s, f, Paint.FRC); float adv = tl.getAdvance();
   float dx = p.align == Paint.Align.CENTER ? -adv / 2 : p.align == Paint.Align.RIGHT ? -adv : 0;
   if (p.shR > 0) { g.setPaint(new java.awt.Color(p.shC, true)); for (int k = -1; k <= 1; k++) for (int j = -1; j <= 1; j++) tl.draw(g, x + dx + k, y + j); }
   prep(p); if (p.style == Paint.Style.STROKE) { Shape o = tl.getOutline(AffineTransform.getTranslateInstance(x + dx, y)); g.draw(o); } else tl.draw(g, x + dx, y); g.setComposite(AlphaComposite.SrcOver);
 }
 public void drawText(String s, int a, int b, float x, float y, Paint p) { drawText(s.substring(a, b), x, y, p); }
 public void drawTextOnPath(String s, Path path, float h, float v, Paint p) {}
 public void concat(Object m) {}
}

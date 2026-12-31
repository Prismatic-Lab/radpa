package android.graphics;
import java.awt.geom.*;
public class Path { public enum Direction { CW, CCW } public enum FillType { WINDING, EVEN_ODD }
 public Path2D.Float p = new Path2D.Float(Path2D.WIND_NON_ZERO); private float lx, ly; private boolean started;
 public Path() {} public Path(Path o) { p = (Path2D.Float) o.p.clone(); }
 public void reset() { p.reset(); started = false; } public void set(Path o) { p = (Path2D.Float) o.p.clone(); started = true; } public void rewind() { reset(); }
 public void moveTo(float x, float y) { p.moveTo(x, y); lx = x; ly = y; started = true; }
 public void lineTo(float x, float y) { if (!started) moveTo(0, 0); p.lineTo(x, y); lx = x; ly = y; }
 public void rLineTo(float dx, float dy) { lineTo(lx + dx, ly + dy); } public void rMoveTo(float dx, float dy) { moveTo(lx + dx, ly + dy); }
 public void quadTo(float a, float b, float x, float y) { if (!started) moveTo(0,0); p.quadTo(a, b, x, y); lx = x; ly = y; }
 public void cubicTo(float a, float b, float c, float d, float x, float y) { if (!started) moveTo(0,0); p.curveTo(a, b, c, d, x, y); lx = x; ly = y; }
 public void close() { p.closePath(); }
 public void addCircle(float x, float y, float r, Direction d) { p.append(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r), false); }
 public void addOval(RectF o, Direction d) { p.append(new Ellipse2D.Float(o.left, o.top, o.width(), o.height()), false); }
 public void addRect(float l, float t, float r, float b, Direction d) { p.append(new Rectangle2D.Float(l, t, r - l, b - t), false); }
 public void addRect(RectF o, Direction d) { addRect(o.left, o.top, o.right, o.bottom, d); }
 public void addRoundRect(RectF o, float rx, float ry, Direction d) { p.append(new RoundRectangle2D.Float(o.left, o.top, o.width(), o.height(), rx*2, ry*2), false); }
 public void addArc(RectF o, float start, float sweep) { p.append(new Arc2D.Float(o.left, o.top, o.width(), o.height(), -start, -sweep, Arc2D.OPEN), false); }
 public void arcTo(RectF o, float start, float sweep, boolean force) { p.append(new Arc2D.Float(o.left, o.top, o.width(), o.height(), -start, -sweep, Arc2D.OPEN), !force && started); started = true; Point2D c = p.getCurrentPoint(); if (c != null) { lx = (float) c.getX(); ly = (float) c.getY(); } }
 public void arcTo(RectF o, float start, float sweep) { arcTo(o, start, sweep, false); }
 public void addPath(Path o) { p.append(o.p, false); }
 public void offset(float dx, float dy) { p.transform(AffineTransform.getTranslateInstance(dx, dy)); }
 public void setFillType(FillType f) { p.setWindingRule(f == FillType.EVEN_ODD ? Path2D.WIND_EVEN_ODD : Path2D.WIND_NON_ZERO); }
 public boolean isEmpty() { return p.getCurrentPoint() == null; }
}

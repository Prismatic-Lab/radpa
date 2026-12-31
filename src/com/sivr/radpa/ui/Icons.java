package com.sivr.radpa.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Radpa's own icon set, drawn with Path on a 24-unit grid (stroke icons, a few filled accents). */
public final class Icons {
    private Icons() {}
    public static final int PEAK = 0, BOOT = 1, COMPASS = 2, FLAG = 3, TENT = 4, SPRING = 5, SHELTER = 6, SOS = 7, LAYERS = 8, DOWNLOAD = 9,
            LOCATE = 10, PLAY = 11, PAUSE = 12, STOP = 13, PHONE = 14, SMS = 15, TORCH = 16, WHISTLE = 17, CLOCK = 18, PLUS = 19,
            CLOSE = 20, CHECK = 21, TRASH = 22, SHARE = 23, CUBE = 24, GEAR = 25, ROUTE = 26, CAMERA = 27, IMAGE = 28, USER = 29,
            BATTERY = 30, HEX = 31, SUN = 32, UP = 33, DOWN = 34, MINUS = 35, CHEVRON = 36, EXPORT = 37, PIN = 38, BOOK = 39, COPY = 40, SCREEN = 41,
            DANGER = 42, EYE = 43, CHART = 44, LIST = 45, CLOUD = 46, HEART = 47, NAV = 48, ALTI = 49, DAWN = 50, LOCK = 51;
    private static final int N = 52;
    private static final Path[] S = new Path[N], F = new Path[N];
    /** waypoint kind (core.WptKind id) → icon */
    public static int wpt(String kind) {
        if (kind == null) return FLAG;
        switch (kind) { case "spring": return SPRING; case "shelter": return SHELTER; case "camp": return TENT; case "danger": return DANGER; case "view": return EYE; case "peak": return PEAK; default: return FLAG; }
    }
    public static int wptColor(String kind) {
        if ("spring".equals(kind)) return T.GLACIER;
        if ("danger".equals(kind)) return T.RED;
        return T.SAND;
    }

    private static Path p() { return new Path(); }
    private static void circle(Path p, float x, float y, float r) { p.addCircle(x, y, r, Path.Direction.CW); }
    private static void line(Path p, float x1, float y1, float x2, float y2) { p.moveTo(x1, y1); p.lineTo(x2, y2); }
    private static void poly(Path p, boolean close, float... v) { p.moveTo(v[0], v[1]); for (int i = 2; i < v.length; i += 2) p.lineTo(v[i], v[i + 1]); if (close) p.close(); }

    private static synchronized void build() {
        if (S[0] != null) return;
        Path s, f;
        s = p(); poly(s, true, 2, 20, 9, 8.5f, 12, 13, 15, 6, 22, 20); poly(s, false, 13.2f, 9.2f, 14.2f, 10.4f, 15, 9.4f, 15.8f, 10.4f, 16.8f, 9.2f); S[PEAK] = s;
        s = p(); poly(s, true, 6, 3, 12, 3, 12, 10.5f, 18.5f, 13, 20, 15, 20, 19, 4, 19, 4, 15, 6, 13); line(s, 7.5f, 6.5f, 12, 6.5f); line(s, 7.5f, 9.5f, 12, 9.5f); line(s, 4, 16.5f, 20, 16.5f); S[BOOT] = s;
        s = p(); circle(s, 12, 12, 9); poly(s, true, 12, 5.5f, 14, 12, 12, 18.5f, 10, 12); S[COMPASS] = s;
        f = p(); poly(f, true, 12, 5.5f, 14, 12, 10, 12); F[COMPASS] = f;
        s = p(); line(s, 6, 21, 6, 3); poly(s, false, 6, 4, 18, 4, 15, 8, 18, 12, 6, 12); S[FLAG] = s;
        s = p(); poly(s, true, 2, 20, 12, 4.5f, 22, 20); poly(s, false, 9, 20, 12, 13.5f, 15, 20); poly(s, false, 10.3f, 2.2f, 12, 4.5f, 13.7f, 2.2f); S[TENT] = s;
        s = p(); s.moveTo(12, 3); s.cubicTo(12, 3, 18, 10, 18, 14); s.cubicTo(18, 17.3f, 15.3f, 20, 12, 20); s.cubicTo(8.7f, 20, 6, 17.3f, 6, 14); s.cubicTo(6, 10, 12, 3, 12, 3); s.close();
        s.moveTo(9, 15); s.quadTo(10.5f, 13.8f, 12, 15); s.quadTo(13.5f, 16.2f, 15, 15); S[SPRING] = s;
        s = p(); poly(s, false, 2.5f, 11.5f, 12, 4, 21.5f, 11.5f); poly(s, false, 5, 10, 5, 20, 19, 20, 19, 10); poly(s, false, 10, 20, 10, 14, 14, 14, 14, 20); S[SHELTER] = s;
        s = p(); circle(s, 12, 12, 9); circle(s, 12, 12, 4); line(s, 9.2f, 9.2f, 5.6f, 5.6f); line(s, 14.8f, 9.2f, 18.4f, 5.6f); line(s, 9.2f, 14.8f, 5.6f, 18.4f); line(s, 14.8f, 14.8f, 18.4f, 18.4f); S[SOS] = s;
        s = p(); poly(s, true, 12, 3.5f, 21, 8.5f, 12, 13.5f, 3, 8.5f); poly(s, false, 3, 12.5f, 12, 17.5f, 21, 12.5f); poly(s, false, 3, 16.5f, 12, 21.5f, 21, 16.5f); S[LAYERS] = s;
        s = p(); line(s, 12, 3, 12, 15); poly(s, false, 7, 10, 12, 15, 17, 10); poly(s, false, 4, 17, 4, 21, 20, 21, 20, 17); S[DOWNLOAD] = s;
        s = p(); circle(s, 12, 12, 6.5f); line(s, 12, 2, 12, 5.5f); line(s, 12, 18.5f, 12, 22); line(s, 2, 12, 5.5f, 12); line(s, 18.5f, 12, 22, 12); S[LOCATE] = s;
        f = p(); circle(f, 12, 12, 2); F[LOCATE] = f;
        s = p(); S[PLAY] = s; f = p(); poly(f, true, 8, 5, 19, 12, 8, 19); F[PLAY] = f;
        s = p(); S[PAUSE] = s; f = p(); f.addRect(6.5f, 5, 10, 19, Path.Direction.CW); f.addRect(14, 5, 17.5f, 19, Path.Direction.CW); F[PAUSE] = f;
        s = p(); S[STOP] = s; f = p(); f.addRect(6, 6, 18, 18, Path.Direction.CW); F[STOP] = f;
        s = p(); s.moveTo(6, 3); s.lineTo(9, 3); s.lineTo(10.5f, 7.5f); s.lineTo(8.5f, 9); s.cubicTo(9.6f, 11.6f, 12.4f, 14.4f, 15, 15.5f); s.lineTo(16.5f, 13.5f); s.lineTo(21, 15); s.lineTo(21, 18);
        s.cubicTo(21, 19.7f, 19.7f, 21, 18, 21); s.cubicTo(10, 21, 3, 14, 3, 6); s.cubicTo(3, 4.3f, 4.3f, 3, 6, 3); s.close(); S[PHONE] = s;
        s = p(); poly(s, true, 3.5f, 5, 20.5f, 5, 20.5f, 16, 10, 16, 6, 20, 6, 16, 3.5f, 16); line(s, 7, 9, 17, 9); line(s, 7, 12, 14, 12); S[SMS] = s;
        s = p(); poly(s, true, 8, 3, 16, 3, 16, 7, 14, 11, 14, 21, 10, 21, 10, 11, 8, 7); line(s, 8, 7, 16, 7); line(s, 12, 14, 12, 16); S[TORCH] = s;
        s = p(); circle(s, 9, 14.5f, 5.5f); poly(s, false, 12.5f, 10.2f, 12.5f, 8.5f, 21, 8.5f, 21, 12.2f, 14.4f, 12.2f); circle(s, 9, 14.5f, 1.6f); S[WHISTLE] = s;
        s = p(); circle(s, 12, 12, 9); poly(s, false, 12, 6.5f, 12, 12, 15.5f, 14.5f); S[CLOCK] = s;
        s = p(); line(s, 12, 5, 12, 19); line(s, 5, 12, 19, 12); S[PLUS] = s;
        s = p(); line(s, 5, 12, 19, 12); S[MINUS] = s;
        s = p(); line(s, 6, 6, 18, 18); line(s, 18, 6, 6, 18); S[CLOSE] = s;
        s = p(); poly(s, false, 4.5f, 12.5f, 9.5f, 17.5f, 19.5f, 6.5f); S[CHECK] = s;
        s = p(); line(s, 4, 6, 20, 6); poly(s, false, 9, 6, 9, 3, 15, 3, 15, 6); poly(s, false, 6, 6, 7, 21, 17, 21, 18, 6); line(s, 10, 10, 10, 17); line(s, 14, 10, 14, 17); S[TRASH] = s;
        s = p(); circle(s, 18, 5.5f, 2.5f); circle(s, 6, 12, 2.5f); circle(s, 18, 18.5f, 2.5f); line(s, 8.2f, 10.8f, 15.8f, 6.7f); line(s, 8.2f, 13.2f, 15.8f, 17.3f); S[SHARE] = s;
        s = p(); poly(s, true, 12, 2.5f, 20.5f, 7, 20.5f, 17, 12, 21.5f, 3.5f, 17, 3.5f, 7); poly(s, false, 3.5f, 7, 12, 11.5f, 20.5f, 7); line(s, 12, 11.5f, 12, 21.5f); S[CUBE] = s;
        s = p(); circle(s, 12, 12, 3.2f); for (int k = 0; k < 8; k++) { double a = k * Math.PI / 4; s.moveTo((float) (12 + 6 * Math.cos(a)), (float) (12 + 6 * Math.sin(a))); s.lineTo((float) (12 + 9 * Math.cos(a)), (float) (12 + 9 * Math.sin(a))); }
        circle(s, 12, 12, 6); S[GEAR] = s;
        s = p(); s.moveTo(6, 18.5f); s.cubicTo(6, 11, 18, 13, 18, 5.5f); circle(s, 6, 19.5f, 1.8f); circle(s, 18, 4.5f, 1.8f); S[ROUTE] = s;
        s = p(); poly(s, true, 3, 8, 7.5f, 8, 9, 5, 15, 5, 16.5f, 8, 21, 8, 21, 19, 3, 19); circle(s, 12, 13.2f, 3.6f); S[CAMERA] = s;
        s = p(); s.addRect(3, 4.5f, 21, 19.5f, Path.Direction.CW); poly(s, false, 3, 17, 9, 11, 13, 15, 15.5f, 12.5f, 21, 17.5f); circle(s, 16, 8.5f, 1.6f); S[IMAGE] = s;
        s = p(); circle(s, 12, 8, 4); s.moveTo(4, 21); s.cubicTo(4, 16, 8, 14, 12, 14); s.cubicTo(16, 14, 20, 16, 20, 21); S[USER] = s;
        s = p(); s.addRect(2.5f, 7, 19.5f, 17, Path.Direction.CW); line(s, 21.5f, 10.5f, 21.5f, 13.5f); poly(s, false, 12, 8.8f, 9, 12.4f, 12.5f, 12.4f, 10.5f, 15.4f); S[BATTERY] = s;
        s = p(); for (int k = 0; k < 6; k++) { double a = Math.PI / 6 + k * Math.PI / 3; float x = (float) (12 + 9.5 * Math.cos(a)), y = (float) (12 + 9.5 * Math.sin(a)); if (k == 0) s.moveTo(x, y); else s.lineTo(x, y); } s.close(); S[HEX] = s;
        f = p(); circle(f, 12, 12, 3.5f); F[HEX] = f;
        s = p(); s.moveTo(6.5f, 16); s.arcTo(new RectF(6.5f, 10.5f, 17.5f, 21.5f), 180, 180); line(s, 2.5f, 16, 21.5f, 16); line(s, 12, 4, 12, 7); line(s, 4.5f, 8.5f, 6.6f, 10.6f); line(s, 19.5f, 8.5f, 17.4f, 10.6f); line(s, 6, 19.5f, 18, 19.5f); S[SUN] = s;
        s = p(); line(s, 12, 20, 12, 4.5f); poly(s, false, 6, 10.5f, 12, 4.5f, 18, 10.5f); S[UP] = s;
        s = p(); line(s, 12, 4, 12, 19.5f); poly(s, false, 6, 13.5f, 12, 19.5f, 18, 13.5f); S[DOWN] = s;
        s = p(); poly(s, false, 15, 5, 8, 12, 15, 19); S[CHEVRON] = s;
        s = p(); line(s, 12, 15, 12, 3); poly(s, false, 7, 8, 12, 3, 17, 8); poly(s, false, 4, 14, 4, 21, 20, 21, 20, 14); S[EXPORT] = s;
        s = p(); s.moveTo(12, 21.5f); s.cubicTo(12, 21.5f, 5, 14.5f, 5, 9.5f); s.cubicTo(5, 5.6f, 8.1f, 2.5f, 12, 2.5f); s.cubicTo(15.9f, 2.5f, 19, 5.6f, 19, 9.5f); s.cubicTo(19, 14.5f, 12, 21.5f, 12, 21.5f); s.close(); circle(s, 12, 9.5f, 2.6f); S[PIN] = s;
        s = p(); poly(s, true, 5, 3, 18, 3, 18, 21, 5, 21); line(s, 8, 3, 8, 21); line(s, 11, 8, 15.5f, 8); line(s, 11, 11, 15.5f, 11); S[BOOK] = s;
        s = p(); s.addRect(8, 8, 20, 20, Path.Direction.CW); poly(s, false, 16, 8, 16, 4, 4, 4, 4, 16, 8, 16); S[COPY] = s;
        s = p(); s.addRect(6, 2.5f, 18, 21.5f, Path.Direction.CW); line(s, 10.5f, 18.5f, 13.5f, 18.5f); S[SCREEN] = s;
        s = p(); poly(s, true, 12, 3, 22, 20, 2, 20); line(s, 12, 9, 12, 13.8f); S[DANGER] = s;
        f = p(); circle(f, 12, 16.8f, 1.15f); F[DANGER] = f;
        s = p(); s.moveTo(2, 12); s.quadTo(12, 3, 22, 12); s.quadTo(12, 21, 2, 12); s.close(); circle(s, 12, 12, 3.2f); S[EYE] = s;
        f = p(); circle(f, 12, 12, 1.3f); F[EYE] = f;
        s = p(); line(s, 3.5f, 20.5f, 20.5f, 20.5f); s.addRect(5.5f, 12, 8.5f, 20.5f, Path.Direction.CW); s.addRect(10.5f, 6, 13.5f, 20.5f, Path.Direction.CW); s.addRect(15.5f, 9.5f, 18.5f, 20.5f, Path.Direction.CW); S[CHART] = s;
        s = p(); poly(s, false, 3.5f, 6.5f, 5.2f, 8.2f, 8, 5); line(s, 10.5f, 6.5f, 20.5f, 6.5f); poly(s, false, 3.5f, 12.5f, 5.2f, 14.2f, 8, 11); line(s, 10.5f, 12.5f, 20.5f, 12.5f);
        s.addRect(3.8f, 16.5f, 7.6f, 20.3f, Path.Direction.CW); line(s, 10.5f, 18.5f, 20.5f, 18.5f); S[LIST] = s;
        s = p(); s.moveTo(7, 16); s.cubicTo(3.3f, 16, 3.3f, 10.3f, 7.4f, 10.4f); s.cubicTo(8.4f, 6, 14.8f, 5.6f, 16.2f, 9.8f); s.cubicTo(20.4f, 9.8f, 21, 16, 17, 16); s.close();
        line(s, 4.5f, 19.5f, 13.5f, 19.5f); line(s, 9, 22, 19.5f, 22); S[CLOUD] = s;
        s = p(); s.moveTo(12, 20.5f); s.cubicTo(4, 15, 2.3f, 10.5f, 4.4f, 7.4f); s.cubicTo(6.5f, 4.3f, 10.5f, 4.8f, 12, 7.9f); s.cubicTo(13.5f, 4.8f, 17.5f, 4.3f, 19.6f, 7.4f); s.cubicTo(21.7f, 10.5f, 20, 15, 12, 20.5f); s.close();
        poly(s, false, 6.5f, 12, 9, 12, 10.4f, 9.6f, 12.6f, 14.4f, 14, 12, 17.5f, 12); S[HEART] = s;
        s = p(); poly(s, true, 12, 2.5f, 19.5f, 20.5f, 12, 16.2f, 4.5f, 20.5f); S[NAV] = s;
        f = p(); poly(f, true, 12, 2.5f, 12, 16.2f, 4.5f, 20.5f); F[NAV] = f;
        s = p(); circle(s, 12, 12, 9); line(s, 12, 12, 16.2f, 7.2f); line(s, 5.2f, 15.5f, 6.8f, 14.6f); line(s, 18.8f, 15.5f, 17.2f, 14.6f); line(s, 12, 4.8f, 12, 6.3f);
        poly(s, false, 8, 18.5f, 10.4f, 16, 12, 17.4f, 13.6f, 15.6f, 16, 18.5f); S[ALTI] = s;
        f = p(); circle(f, 12, 12, 1.4f); F[ALTI] = f;
        s = p(); line(s, 2.5f, 17.5f, 21.5f, 17.5f); s.moveTo(7, 17.5f); s.arcTo(new RectF(7, 12.5f, 17, 22.5f), 180, 180); line(s, 12, 3, 12, 9.5f); poly(s, false, 9.3f, 5.7f, 12, 3, 14.7f, 5.7f);
        line(s, 4.6f, 11.6f, 6.2f, 13.2f); line(s, 19.4f, 11.6f, 17.8f, 13.2f); S[DAWN] = s;
        s = p(); s.addRect(5.5f, 11, 18.5f, 20.5f, Path.Direction.CW); s.moveTo(8.5f, 11); s.lineTo(8.5f, 8); s.cubicTo(8.5f, 3.4f, 15.5f, 3.4f, 15.5f, 8); s.lineTo(15.5f, 11); line(s, 12, 14.5f, 12, 17); S[LOCK] = s;
    }
    private static final Paint SP = new Paint(Paint.ANTI_ALIAS_FLAG), FP = new Paint(Paint.ANTI_ALIAS_FLAG);
    static {
        SP.setStyle(Paint.Style.STROKE); SP.setStrokeCap(Paint.Cap.ROUND); SP.setStrokeJoin(Paint.Join.ROUND);
        FP.setStyle(Paint.Style.FILL);
    }
    /** Draws icon id centered at (cx,cy) with the given size in px. */
    public static void draw(Canvas c, int id, float cx, float cy, float size, int color, float strokeDp) {
        build();
        float k = size / 24f;
        c.save();
        c.translate(cx - size / 2, cy - size / 2);
        c.scale(k, k);
        SP.setColor(color); SP.setStrokeWidth(T.dp(strokeDp) * (T.HC ? 1.25f : 1f) / k);
        FP.setColor(color);
        if (S[id] != null) c.drawPath(S[id], SP);
        if (F[id] != null) c.drawPath(F[id], FP);
        c.restore();
    }
}

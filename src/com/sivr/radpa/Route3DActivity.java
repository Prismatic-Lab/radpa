package com.sivr.radpa;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Geo;
import com.sivr.radpa.core.Pt;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Segmented;
import com.sivr.radpa.ui.Slider;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Toggle;
import com.sivr.radpa.ui.Ui;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.List;

import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;
import javax.microedition.khronos.opengles.GL10;

/** End-of-trip 3D route: line-only polyline over a ground grid, drop lines, elevation exaggeration, drag/pinch, auto-spin. GLES 2.0. */
public class Route3DActivity extends BaseAct {
    private GLView gl;
    private R3 r;
    private TextView exagL;
    private float minE, maxE; private double lenM;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        long id = getIntent().getLongExtra("id", 0);
        Db.Trip t = Db.trip(Db.get(this), id);
        List<Pt> pts = Db.points(Db.get(this), id, 30);
        if (pts.size() < 2) { Ui.toast(this, "مسیر کافی نیست"); finish(); return; }
        r = new R3();
        prepare(pts);
        FrameLayout root = new FrameLayout(this);
        gl = new GLView(this);
        root.addView(gl, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = Ui.row(this);
        top.setPadding(T.dpi(8), T.dpi(8), T.dpi(16), T.dpi(8));
        top.addView(backButton(), new LinearLayout.LayoutParams(T.dpi(48), T.dpi(48)));
        LinearLayout tc = Ui.col(this);
        tc.addView(Ui.text(this, t == null ? "نمای سه‌بعدی" : t.displayTitle(), T.FS_H1, T.TEXT, T.BOLD));
        tc.addView(Ui.muted(this, Fa.km(lenM) + " کم · " + Fa.grp(Math.round(minE)) + " تا " + Fa.grp(Math.round(maxE)) + " متر"));
        top.addView(tc, Ui.lpw(1));
        root.addView(top, Ui.flp(-1, -2, Gravity.TOP));

        LinearLayout panel = Ui.col(this);
        panel.setBackground(new Chamfer(T.alpha(T.BG, 0.88f), T.INK2, 1, T.R_L));
        panel.setPadding(T.dpi(16), T.dpi(10), T.dpi(16), T.dpi(12));
        Legend legend = new Legend(this);
        panel.addView(legend, Ui.lpm(-1, T.dpi(30), 0, 0, 0, 4));
        exagL = Ui.text(this, "", T.FS_CAPTION, T.SAND, T.MED);
        panel.addView(exagL);
        Slider ex = new Slider(this, 1, 5, 0.25f, 1.5f, 1.5f, false);
        ex.setListener((s, lo, hi, u) -> { setExag(lo); });
        panel.addView(ex);
        LinearLayout row = Ui.row(this);
        Segmented mode = new Segmented(this, new String[]{"رنگ: ارتفاع", "رنگ: شیب"}, 0);
        mode.setListener(i -> { r.mode = i; legend.mode = i; legend.invalidate(); gl.queueEvent(() -> r.dirty = true); });
        row.addView(mode, Ui.lpw(1));
        TextView sl = Ui.text(this, "چرخش", T.FS_CAPTION, T.SAND, T.MED); sl.setPadding(T.dpi(12), 0, T.dpi(6), 0);
        row.addView(sl);
        Toggle spin = new Toggle(this, true);
        spin.setListener(on -> r.spin = on);
        row.addView(spin);
        panel.addView(row, Ui.lpm(-1, -2, 0, 6, 0, 0));
        FrameLayout.LayoutParams pp = Ui.flp(-1, -2, Gravity.BOTTOM);
        pp.setMargins(T.dpi(10), 0, T.dpi(10), T.dpi(12));
        root.addView(panel, pp);
        setExag(1.5f);
        setRoot(root);
    }
    private void setExag(float v) {
        exagL.setText("اغراق ارتفاع ×" + Fa.num(v, 2));
        if (gl != null) gl.queueEvent(() -> { r.exag = v; r.dirty = true; });
        else r.exag = v;
    }
    private void prepare(List<Pt> src) {
        int step = Math.max(1, src.size() / 3000);
        int n = (src.size() + step - 1) / step;
        double[] la = new double[n], lo = new double[n], el = new double[n];
        int k = 0; boolean anyEle = false;
        for (int i = 0; i < src.size() && k < n; i += step) { Pt p = src.get(i); la[k] = p.lat; lo[k] = p.lon; el[k] = p.ele; if (!Double.isNaN(p.ele)) anyEle = true; k++; }
        n = k;
        // fill gaps & smooth elevation
        double last = Double.NaN;
        for (int i = 0; i < n; i++) { if (Double.isNaN(el[i])) el[i] = Double.isNaN(last) ? 0 : last; else last = el[i]; }
        if (!anyEle) for (int i = 0; i < n; i++) el[i] = 0;
        double[] sm = new double[n];
        for (int i = 0; i < n; i++) { double s = 0; int c = 0; for (int j = Math.max(0, i - 4); j <= Math.min(n - 1, i + 4); j++) { s += el[j]; c++; } sm[i] = s / c; }
        double lat0 = 0, lon0 = 0; for (int i = 0; i < n; i++) { lat0 += la[i]; lon0 += lo[i]; } lat0 /= n; lon0 /= n;
        double kx = Math.cos(Math.toRadians(lat0)) * 111320, ky = 110540;
        float[] x = new float[n], z = new float[n], e = new float[n], dist = new float[n];
        double minX = 1e18, maxX = -1e18, minZ = 1e18, maxZ = -1e18; minE = Float.MAX_VALUE; maxE = -Float.MAX_VALUE;
        double cum = 0;
        for (int i = 0; i < n; i++) {
            x[i] = (float) ((lo[i] - lon0) * kx); z[i] = (float) (-(la[i] - lat0) * ky); e[i] = (float) sm[i];
            if (i > 0) cum += Geo.dist(la[i - 1], lo[i - 1], la[i], lo[i]);
            dist[i] = (float) cum;
            minX = Math.min(minX, x[i]); maxX = Math.max(maxX, x[i]); minZ = Math.min(minZ, z[i]); maxZ = Math.max(maxZ, z[i]);
            minE = Math.min(minE, e[i]); maxE = Math.max(maxE, e[i]);
        }
        lenM = cum;
        double ext = Math.max(Math.max(maxX - minX, maxZ - minZ), 50);
        float s = (float) (2.0 / ext), cx = (float) ((minX + maxX) / 2), cz = (float) ((minZ + maxZ) / 2);
        for (int i = 0; i < n; i++) { x[i] = (x[i] - cx) * s; z[i] = (z[i] - cz) * s; }
        // slope (grade) over ~60 m window
        float[] slope = new float[n];
        for (int i = 0; i < n; i++) {
            int a = i, b = i;
            while (a > 0 && dist[i] - dist[a] < 30) a--;
            while (b < n - 1 && dist[b] - dist[i] < 30) b++;
            float dd = dist[b] - dist[a];
            slope[i] = dd > 5 ? Math.abs(e[b] - e[a]) / dd : 0;
        }
        r.n = n; r.x = x; r.z = z; r.e = e; r.slope = slope; r.scale = s; r.minE = minE; r.maxE = maxE;
        r.halfX = (float) ((maxX - minX) / 2 * s); r.halfZ = (float) ((maxZ - minZ) / 2 * s);
    }

    @Override protected void onResume() { super.onResume(); if (gl != null) gl.onResume(); }
    @Override protected void onPause() { super.onPause(); if (gl != null) gl.onPause(); }

    static int colorElev(float t) {
        return t < 0.5f ? T.lerpColor(T.GLACIER, T.SAND, t * 2) : T.lerpColor(T.SAND, T.ORANGE, (t - 0.5f) * 2);
    }
    static int colorSlope(float g) { // grade 0..0.45
        float t = Math.min(1, g / 0.45f);
        if (t < 0.33f) return T.lerpColor(T.GLACIER, T.SAND, t / 0.33f);
        if (t < 0.66f) return T.lerpColor(T.SAND, T.ORANGE, (t - 0.33f) / 0.33f);
        return T.lerpColor(T.ORANGE, T.RED, (t - 0.66f) / 0.34f);
    }

    final class Legend extends View {
        int mode;
        final Paint g = new Paint(), lab = T.text(10.5f, T.MUTED, T.REG);
        Legend(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            float W = getWidth(), y = T.dp(6), h = T.dp(6);
            int[] cols = mode == 0 ? new int[]{T.GLACIER, T.SAND, T.ORANGE} : new int[]{T.GLACIER, T.SAND, T.ORANGE, T.RED};
            g.setShader(new LinearGradient(0, 0, W, 0, cols, null, Shader.TileMode.CLAMP));
            c.drawRect(0, y, W, y + h, g);
            lab.setTextAlign(Paint.Align.LEFT);
            c.drawText(mode == 0 ? Fa.grp(Math.round(minE)) + " م" : "هموار", 0, y + h + T.dp(13), lab);
            lab.setTextAlign(Paint.Align.RIGHT);
            c.drawText(mode == 0 ? Fa.grp(Math.round(maxE)) + " م" : "شیب ۴۵٪+", W, y + h + T.dp(13), lab);
        }
    }

    final class GLView extends GLSurfaceView {
        final ScaleGestureDetector sg;
        float lx, ly; boolean drag;
        GLView(Context c) {
            super(c);
            setEGLContextClientVersion(2);
            setEGLConfigChooser(new Chooser());
            setRenderer(r);
            setRenderMode(RENDERMODE_CONTINUOUSLY);
            sg = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector d) {
                    final float f = d.getScaleFactor();
                    queueEvent(() -> r.dist = Math.max(1.1f, Math.min(9f, r.dist / f)));
                    return true;
                }
            });
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            sg.onTouchEvent(e);
            r.lastTouch = SystemClock.uptimeMillis();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: lx = e.getX(); ly = e.getY(); drag = true; break;
                case MotionEvent.ACTION_POINTER_DOWN: drag = false; break;
                case MotionEvent.ACTION_MOVE:
                    if (drag && e.getPointerCount() == 1) {
                        final float dx = e.getX() - lx, dy = e.getY() - ly;
                        queueEvent(() -> { r.yaw -= dx * 0.35f; r.pitch = Math.max(4, Math.min(88, r.pitch + dy * 0.25f)); });
                    }
                    lx = e.getX(); ly = e.getY(); break;
                case MotionEvent.ACTION_UP: drag = false; break;
            }
            return true;
        }
    }
    static final class Chooser implements GLSurfaceView.EGLConfigChooser {
        @Override public EGLConfig chooseConfig(EGL10 egl, EGLDisplay d) {
            int[][] tries = {
                    {EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, 4, EGL10.EGL_NONE},
                    {EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE},
                    {EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE}};
            for (int[] a : tries) {
                int[] num = new int[1]; EGLConfig[] cfg = new EGLConfig[1];
                if (egl.eglChooseConfig(d, a, cfg, 1, num) && num[0] > 0) return cfg[0];
            }
            throw new IllegalArgumentException("no EGL config");
        }
    }

    /** Renderer. All fields touched from the GL thread (via queueEvent) except initial setup. */
    static final class R3 implements GLSurfaceView.Renderer {
        int n; float[] x, z, e, slope; float scale, minE, maxE, halfX, halfZ;
        volatile float exag = 1.5f; volatile int mode; volatile boolean spin = true, dirty = true;
        float yaw = 35, pitch = 32, dist = 3.3f; long lastTouch, lastFrame;
        int prog, aPos, aCol, uMVP, uPt, uRound;
        FloatBuffer line, shadow, curtain, drops, grid, marks; int nDrops, nGrid, nCurtain;
        float lineW = 3;
        final float[] proj = new float[16], view = new float[16], mvp = new float[16];
        float midY;

        static final String VS = "uniform mat4 uMVP; uniform float uPt; attribute vec3 aPos; attribute vec4 aCol; varying vec4 vCol;" +
                "void main(){ gl_Position = uMVP*vec4(aPos,1.0); gl_PointSize = uPt; vCol = aCol; }";
        /** "r,g,b" GLSL literal of a palette colour: marker centres follow the theme background (instance field, so a theme switch is picked up). */
        static String glc(int c) { return String.format(java.util.Locale.US, "%.3f,%.3f,%.3f", ((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f); }
        final String FS = "precision mediump float; varying vec4 vCol; uniform float uRound;" +
                "void main(){ if(uRound>0.5){ vec2 c = gl_PointCoord-vec2(0.5); float d = dot(c,c); if(d>0.25) discard; if(d<0.07) { gl_FragColor = vec4(" + glc(T.BG) + ",1.0); return; } } gl_FragColor = vCol; }";

        private static int sh(int type, String s) { int h = GLES20.glCreateShader(type); GLES20.glShaderSource(h, s); GLES20.glCompileShader(h); return h; }
        @Override public void onSurfaceCreated(GL10 g, EGLConfig c) {
            prog = GLES20.glCreateProgram();
            GLES20.glAttachShader(prog, sh(GLES20.GL_VERTEX_SHADER, VS));
            GLES20.glAttachShader(prog, sh(GLES20.GL_FRAGMENT_SHADER, FS));
            GLES20.glLinkProgram(prog);
            aPos = GLES20.glGetAttribLocation(prog, "aPos"); aCol = GLES20.glGetAttribLocation(prog, "aCol");
            uMVP = GLES20.glGetUniformLocation(prog, "uMVP"); uPt = GLES20.glGetUniformLocation(prog, "uPt"); uRound = GLES20.glGetUniformLocation(prog, "uRound");
            float[] rng = new float[2];
            GLES20.glGetFloatv(GLES20.GL_ALIASED_LINE_WIDTH_RANGE, rng, 0);
            lineW = Math.max(1, Math.min(rng[1], T.density * 1.4f));
            GLES20.glClearColor(((T.BG >> 16) & 255) / 255f, ((T.BG >> 8) & 255) / 255f, (T.BG & 255) / 255f, 1);
            dirty = true; lastFrame = SystemClock.uptimeMillis();
        }
        @Override public void onSurfaceChanged(GL10 g, int w, int h) {
            GLES20.glViewport(0, 0, w, h);
            Matrix.perspectiveM(proj, 0, 38, w / (float) Math.max(1, h), 0.05f, 60);
        }
        private static FloatBuffer fb(float[] a, int len) {
            FloatBuffer b = ByteBuffer.allocateDirect(Math.max(4, len * 4)).order(ByteOrder.nativeOrder()).asFloatBuffer();
            b.put(a, 0, len); b.position(0); return b;
        }
        private int put(float[] a, int o, float px, float py, float pz, int col, float alpha) {
            a[o] = px; a[o + 1] = py; a[o + 2] = pz;
            a[o + 3] = ((col >> 16) & 255) / 255f; a[o + 4] = ((col >> 8) & 255) / 255f; a[o + 5] = (col & 255) / 255f; a[o + 6] = alpha;
            return o + 7;
        }
        private void build() {
            dirty = false;
            float range = Math.max(1, maxE - minE);
            float[] y = new float[n];
            for (int i = 0; i < n; i++) y[i] = (e[i] - minE) * scale * exag + 0.004f;
            midY = (range * scale * exag) / 2f;
            float[] L = new float[n * 7], S = new float[n * 7], C = new float[n * 14];
            int o = 0, os = 0, oc = 0;
            for (int i = 0; i < n; i++) {
                int col = mode == 0 ? colorElev((e[i] - minE) / range) : colorSlope(slope[i]);
                o = put(L, o, x[i], y[i], z[i], col, 1f);
                os = put(S, os, x[i], 0.001f, z[i], T.INK2, 0.9f);
                oc = put(C, oc, x[i], y[i], z[i], col, 0.16f);
                oc = put(C, oc, x[i], 0f, z[i], col, 0.0f);
            }
            line = fb(L, o); shadow = fb(S, os); curtain = fb(C, oc); nCurtain = n * 2;
            int every = Math.max(1, n / 36);
            nDrops = 0;
            float[] D = new float[(n / every + 2) * 14]; int od = 0;
            for (int i = 0; i < n; i += every) { od = put(D, od, x[i], y[i], z[i], T.GLACIER, 0.55f); od = put(D, od, x[i], 0, z[i], T.GLACIER, 0.05f); nDrops += 2; }
            drops = fb(D, od);
            // ground grid: square around the track
            float half = Math.max(halfX, halfZ) * 1.15f + 0.05f; int div = 12;
            float[] G = new float[(div + 1) * 4 * 7]; int og = 0; nGrid = 0;
            for (int k = 0; k <= div; k++) {
                float p = -half + 2 * half * k / div;
                boolean edge = k == 0 || k == div;
                int col = edge ? T.INK2 : T.INK; float al = edge ? 1f : 0.85f;
                og = put(G, og, p, 0, -half, col, al); og = put(G, og, p, 0, half, col, al);
                og = put(G, og, -half, 0, p, col, al); og = put(G, og, half, 0, p, col, al);
                nGrid += 4;
            }
            grid = fb(G, og);
            int imax = 0; for (int i = 1; i < n; i++) if (e[i] > e[imax]) imax = i;
            float[] M = new float[3 * 7]; int om = 0;
            om = put(M, om, x[0], y[0], z[0], T.GLACIER, 1); om = put(M, om, x[n - 1], y[n - 1], z[n - 1], T.SAND, 1); om = put(M, om, x[imax], y[imax], z[imax], T.ORANGE, 1);
            marks = fb(M, om);
        }
        private void draw(FloatBuffer b, int mode, int count) {
            b.position(0);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 28, b);
            b.position(3);
            GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, 28, b);
            GLES20.glDrawArrays(mode, 0, count);
        }
        @Override public void onDrawFrame(GL10 g) {
            long now = SystemClock.uptimeMillis();
            float dt = Math.min(0.1f, (now - lastFrame) / 1000f); lastFrame = now;
            if (dirty) build();
            if (spin && now - lastTouch > 3500) yaw += dt * 9f;
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
            float ex = (float) (dist * Math.cos(pr) * Math.sin(yr)), ey = (float) (dist * Math.sin(pr)) + midY * 0.6f, ez = (float) (dist * Math.cos(pr) * Math.cos(yr));
            Matrix.setLookAtM(view, 0, ex, ey, ez, 0, midY * 0.6f, 0, 0, 1, 0);
            Matrix.multiplyMM(mvp, 0, proj, 0, view, 0);
            GLES20.glUseProgram(prog);
            GLES20.glUniformMatrix4fv(uMVP, 1, false, mvp, 0);
            GLES20.glUniform1f(uRound, 0); GLES20.glUniform1f(uPt, 1);
            GLES20.glEnableVertexAttribArray(aPos); GLES20.glEnableVertexAttribArray(aCol);
            GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            GLES20.glLineWidth(1);
            draw(grid, GLES20.GL_LINES, nGrid);
            GLES20.glLineWidth(lineW * 0.8f);
            draw(shadow, GLES20.GL_LINE_STRIP, n);
            GLES20.glLineWidth(1);
            GLES20.glDepthMask(false);
            draw(curtain, GLES20.GL_TRIANGLE_STRIP, nCurtain);
            draw(drops, GLES20.GL_LINES, nDrops);
            GLES20.glDepthMask(true);
            GLES20.glLineWidth(lineW);
            draw(line, GLES20.GL_LINE_STRIP, n);
            GLES20.glUniform1f(uRound, 1); GLES20.glUniform1f(uPt, T.density * 9);
            GLES20.glDisable(GLES20.GL_DEPTH_TEST);
            draw(marks, GLES20.GL_POINTS, 3);
        }
    }
}

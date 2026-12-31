package com.sivr.radpa.core;

/** Procedural "topographic" isolines: fBm value noise + marching squares. Pure Java, deterministic per seed. */
public final class Contours {
    private Contours() {}
    private static double hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0x7fffffff) / (double) 0x7fffffff;
    }
    private static double sm(double t) { return t * t * (3 - 2 * t); }
    public static double noise(double x, double y, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        double xf = x - xi, yf = y - yi;
        double a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed), c = hash(xi, yi + 1, seed), d = hash(xi + 1, yi + 1, seed);
        double u = sm(xf), v = sm(yf);
        return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
    }
    public static double fbm(double x, double y, int seed) {
        double s = 0, amp = 0.5, f = 1;
        for (int o = 0; o < 4; o++) { s += amp * noise(x * f, y * f, seed + o * 31); f *= 2.03; amp *= 0.5; }
        return s;
    }
    /** Height field (gw+1) x (gh+1) sampled on a grid. */
    public static double[][] field(int gw, int gh, double scale, int seed) {
        double[][] f = new double[gh + 1][gw + 1];
        for (int j = 0; j <= gh; j++) for (int i = 0; i <= gw; i++) f[j][i] = fbm(i * scale, j * scale, seed);
        return f;
    }
    /**
     * Marching squares for one level. Returns segments as flat array x1,y1,x2,y2 in grid units.
     */
    public static float[] iso(double[][] f, double level) {
        int gh = f.length - 1, gw = f[0].length - 1;
        float[] out = new float[256]; int n = 0;
        for (int j = 0; j < gh; j++) for (int i = 0; i < gw; i++) {
            double a = f[j][i], b = f[j][i + 1], c = f[j + 1][i + 1], d = f[j + 1][i];
            int idx = (a > level ? 8 : 0) | (b > level ? 4 : 0) | (c > level ? 2 : 0) | (d > level ? 1 : 0);
            if (idx == 0 || idx == 15) continue;
            float tx = (float) (i + lerp(a, b, level)), ty = j;          // top
            float rx = i + 1, ry = (float) (j + lerp(b, c, level));      // right
            float bx = (float) (i + lerp(d, c, level)), by = j + 1;      // bottom
            float lx = i, ly = (float) (j + lerp(a, d, level));          // left
            float[] s;
            switch (idx) {
                case 1: case 14: s = new float[]{lx, ly, bx, by}; break;
                case 2: case 13: s = new float[]{bx, by, rx, ry}; break;
                case 3: case 12: s = new float[]{lx, ly, rx, ry}; break;
                case 4: case 11: s = new float[]{tx, ty, rx, ry}; break;
                case 5: s = new float[]{lx, ly, tx, ty, bx, by, rx, ry}; break;
                case 6: case 9: s = new float[]{tx, ty, bx, by}; break;
                case 7: case 8: s = new float[]{lx, ly, tx, ty}; break;
                case 10: s = new float[]{tx, ty, rx, ry, lx, ly, bx, by}; break;
                default: s = new float[0];
            }
            if (n + s.length > out.length) out = java.util.Arrays.copyOf(out, out.length * 2 + s.length);
            System.arraycopy(s, 0, out, n, s.length); n += s.length;
        }
        return java.util.Arrays.copyOf(out, n);
    }
    private static double lerp(double a, double b, double level) {
        double d = b - a; if (Math.abs(d) < 1e-12) return 0.5;
        double t = (level - a) / d; return t < 0 ? 0 : (t > 1 ? 1 : t);
    }
}

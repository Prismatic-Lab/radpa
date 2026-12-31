package com.sivr.radpa.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * Radpa visual identity: "topographic field notebook" — at night (dark) or by day (paper), each with a high-contrast variant.
 * Every colour in the app comes from the fields below; {@link #apply(Context)} fills them from one of four palettes.
 * Fields are deliberately NOT final (no compile-time inlining): views read them when they are built, and a theme change recreates activities.
 */
public final class T {
    private T() {}
    // ---- palette roles (set by apply) ----
    public static int BG;       // page: basalt / paper
    public static int SURF;     // raised panel, tile, dialog
    public static int SURF2;    // inset field, track of a bar
    public static int INK;      // hairlines, dividers
    public static int INK2;     // control borders, index lines
    public static int TOPO, TOPO2; // decorative contour lines (kept subtle so text over them stays readable)
    public static int SAND;     // labels, icons, selected chips (ridge sand / sepia ink)
    public static int GLACIER;  // positive, route, water
    public static int ORANGE;   // signal accent, record, primary buttons
    public static int RED;      // danger, SOS
    public static int TEXT;     // body text
    public static int MUTED;    // secondary text
    public static int DIM;      // tertiary / disabled / hints
    public static int ON_ACCENT;// text on ORANGE (and on SAND)
    public static int ON_RED;   // text on RED
    public static int NAVBAR;   // system navigation bar / bottom nav base
    public static int SHADOW;   // drop shadow under raised marks
    public static int ALARM_BG; // full-screen alarm backgrounds (fall, return time)
    public static int SHADE;    // night band on the sun arc, inactive chart areas
    /** Map attribution chip: always dark text on a light chip (sits on raster tiles, theme-independent). */
    public static final int MAP_ATTR_BG = 0xB3F2EEE4, MAP_ATTR_TEXT = 0xFF2A2A2A;

    // ---- theme state ----
    public static final int MODE_DARK = 0, MODE_LIGHT = 1, MODE_AUTO = 2;
    public static final String PREF_MODE = "theme_mode", PREF_HC = "theme_hc";
    public static boolean LIGHT, HC;
    /** Line-weight multiplier: 1 normally, thicker in high contrast. */
    public static float LINE = 1f;
    /** Changes whenever the effective palette changes; activities compare it on resume and recreate. */
    public static int GEN;
    private static int key = -1;

    // ---- type scale (sp) ----
    public static final float FS_MICRO = 10.5f, FS_LABEL = 11.5f, FS_CAPTION = 12.5f, FS_SMALL = 13f, FS_BODY = 14f, FS_ROW = 15f,
            FS_H2 = 16f, FS_H1 = 18f, FS_TITLE = 22f, FS_DISPLAY = 28f;
    // ---- spacing scale (dp): 4-pt grid, 20 = screen gutter ----
    public static final int S1 = 4, S2 = 8, S3 = 12, S4 = 16, GUTTER = 20, S6 = 24, S7 = 32;
    // ---- chamfer cuts (dp) ----
    public static final float R_S = 5, R_M = 7, R_L = 10, R_XL = 12;

    public static Typeface REG = Typeface.DEFAULT, MED = Typeface.DEFAULT, BOLD = Typeface.DEFAULT_BOLD;
    /** Tabular readout face: Vazirmatn with tabular figures (set as font feature on paints/text views). */
    public static float density = 3f;

    public static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
        try {
            REG = Typeface.createFromAsset(c.getAssets(), "fonts/Vazirmatn-Regular.ttf");
            MED = Typeface.createFromAsset(c.getAssets(), "fonts/Vazirmatn-Medium.ttf");
            BOLD = Typeface.createFromAsset(c.getAssets(), "fonts/Vazirmatn-Bold.ttf");
        } catch (Exception ignored) {}
        apply(c);
    }
    public static int mode(Context c) { return sp(c).getInt(PREF_MODE, MODE_DARK); }
    public static boolean hc(Context c) { return sp(c).getBoolean(PREF_HC, false); }
    private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("radpa", Context.MODE_PRIVATE); }
    public static void setTheme(Context c, int mode, boolean hc) {
        sp(c).edit().putInt(PREF_MODE, mode).putBoolean(PREF_HC, hc).apply();
        apply(c);
    }
    public static boolean systemDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
    /** Resolves mode (dark / light / system) + high contrast into the palette. Returns true when the palette changed. */
    public static boolean apply(Context c) {
        int m = mode(c);
        boolean light = m == MODE_LIGHT || (m == MODE_AUTO && !systemDark(c));
        boolean hc = hc(c);
        int k = (light ? 1 : 0) | (hc ? 2 : 0);
        if (k == key) return false;
        key = k; LIGHT = light; HC = hc; LINE = hc ? 1.5f : 1f; GEN++;
        if (!light && !hc) {        // night notebook
            BG = 0xFF0F1418; SURF = 0xFF1A2228; SURF2 = 0xFF141B20; INK = 0xFF26343B; INK2 = 0xFF3A4D56; TOPO = 0xFF26343B; TOPO2 = 0xFF34464E;
            SAND = 0xFFD9C9A3; GLACIER = 0xFF9FD3C7; ORANGE = 0xFFFF6A2B; RED = 0xFFF0565B;
            TEXT = 0xFFEAE4D6; MUTED = 0xFF9AA5A3; DIM = 0xFF6F7F84; ON_ACCENT = 0xFF0F1418; ON_RED = 0xFF140A0A;
            NAVBAR = 0xFF0B0F12; SHADOW = 0x66000000; ALARM_BG = 0xFF1A0E0F; SHADE = 0x40000000;
        } else if (light && !hc) {  // day notebook: warm paper, sepia/ink
            BG = 0xFFF1E8D4; SURF = 0xFFFAF4E6; SURF2 = 0xFFE8DDC5; INK = 0xFFD5C6A5; INK2 = 0xFFB09C74; TOPO = 0xFFDDCFB0; TOPO2 = 0xFFCBB892;
            SAND = 0xFF6A4A1E; GLACIER = 0xFF1D6A60; ORANGE = 0xFFB3410E; RED = 0xFFB0261E;
            TEXT = 0xFF231E15; MUTED = 0xFF5A5141; DIM = 0xFF7D7260; ON_ACCENT = 0xFFFBF6EA; ON_RED = 0xFFFFFFFF;
            NAVBAR = 0xFFE8DDC5; SHADOW = 0x33000000; ALARM_BG = 0xFFFBE3DF; SHADE = 0x14231E15;
        } else if (!light) {        // high contrast, dark
            BG = 0xFF000000; SURF = 0xFF0C0C0C; SURF2 = 0xFF060606; INK = 0xFF6E6E6E; INK2 = 0xFFB4B4B4; TOPO = 0xFF242424; TOPO2 = 0xFF383838;
            SAND = 0xFFFFE3A0; GLACIER = 0xFF8CF2DF; ORANGE = 0xFFFF8A4C; RED = 0xFFFF7A7A;
            TEXT = 0xFFFFFFFF; MUTED = 0xFFE0E0E0; DIM = 0xFFBDBDBD; ON_ACCENT = 0xFF000000; ON_RED = 0xFF000000;
            NAVBAR = 0xFF000000; SHADOW = 0x99000000; ALARM_BG = 0xFF1A0000; SHADE = 0x1AFFFFFF;
        } else {                    // high contrast, light
            BG = 0xFFFFFFFF; SURF = 0xFFFFFFFF; SURF2 = 0xFFF0F0F0; INK = 0xFF8A8A8A; INK2 = 0xFF2B2B2B; TOPO = 0xFFE6E6E6; TOPO2 = 0xFFD2D2D2;
            SAND = 0xFF3D2600; GLACIER = 0xFF00473F; ORANGE = 0xFF8F2E00; RED = 0xFF8E0C0C;
            TEXT = 0xFF000000; MUTED = 0xFF262626; DIM = 0xFF4A4A4A; ON_ACCENT = 0xFFFFFFFF; ON_RED = 0xFFFFFFFF;
            NAVBAR = 0xFFFFFFFF; SHADOW = 0x40000000; ALARM_BG = 0xFFFFFFFF; SHADE = 0x14000000;
        }
        return true;
    }
    /** Short Persian name of the current combination, for settings rows. */
    public static String describe() { return (LIGHT ? "روشن" : "تیره") + (HC ? " · کنتراست بالا" : ""); }

    public static float dp(float v) { return v * density; }
    public static int dpi(float v) { return Math.round(v * density); }
    /** Stroke width in px for a hairline of wDp, thickened in high contrast; never below 1 px. */
    public static float line(float wDp) { return Math.max(1f, wDp * LINE * density); }
    public static int alpha(int color, float a) { return (color & 0x00FFFFFF) | (Math.round(a * 255) << 24); }
    public static Paint text(float sizeDp, int color, Typeface tf) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTextSize(dp(sizeDp)); p.setColor(color); p.setTypeface(tf);
        try { p.setFontFeatureSettings("'tnum'"); } catch (Throwable ignored) {}
        return p;
    }
    public static Paint stroke(int color, float wDp) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE); p.setColor(color); p.setStrokeWidth(dp(wDp) * LINE);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }
    public static Paint fill(int color) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(color); return p; }
    public static int lerpColor(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = a >>> 24;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = b >>> 24;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }
    /** Alpha for translucent overlays: slightly more opaque in high contrast so text over the map stays crisp. */
    public static float scrim(float a) { return HC ? Math.min(1f, a + 0.1f) : a; }
}

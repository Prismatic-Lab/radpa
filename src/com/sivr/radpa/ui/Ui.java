package com.sivr.radpa.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Small programmatic view kit with the Radpa look. */
public final class Ui {
    private Ui() {}
    public static final int MP = ViewGroup.LayoutParams.MATCH_PARENT, WC = ViewGroup.LayoutParams.WRAP_CONTENT;

    public static TextView text(Context c, String s, float sp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); t.setTextColor(color); t.setTypeface(tf);
        t.setIncludeFontPadding(true); t.setLineSpacing(0, 1.15f);
        t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        try { t.setFontFeatureSettings("'tnum'"); } catch (Throwable ignored) {}
        return t;
    }
    public static TextView title(Context c, String s) { return text(c, s, T.FS_TITLE, T.TEXT, T.BOLD); }
    public static TextView h2(Context c, String s) { return text(c, s, T.FS_H2, T.SAND, T.MED); }
    public static TextView body(Context c, String s) { return text(c, s, T.FS_BODY, T.TEXT, T.REG); }
    public static TextView muted(Context c, String s) { return text(c, s, T.FS_CAPTION, T.MUTED, T.REG); }
    /** Small instrument label: sand, letter-spaced. */
    public static TextView label(Context c, String s) { TextView t = text(c, s, T.FS_LABEL, T.SAND, T.MED); t.setLetterSpacing(0.02f); if (!T.HC) t.setAlpha(0.9f); return t; }

    public static View hair(Context c) {
        View v = new View(c); v.setBackgroundColor(T.INK);
        v.setLayoutParams(new LinearLayout.LayoutParams(MP, Math.round(T.line(0.7f))));
        return v;
    }
    public static View vhair(Context c) {
        View v = new View(c); v.setBackgroundColor(T.INK);
        v.setLayoutParams(new LinearLayout.LayoutParams(Math.round(T.line(0.7f)), MP));
        return v;
    }
    public static View space(Context c, float dp) { View v = new View(c); v.setLayoutParams(new LinearLayout.LayoutParams(1, T.dpi(dp))); return v; }

    public static LinearLayout col(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); return l;
    }
    public static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    public static LinearLayout.LayoutParams lpw(float weight) { return new LinearLayout.LayoutParams(0, WC, weight); }
    public static LinearLayout.LayoutParams lpm(int w, int h, float l, float t, float r, float b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h); p.setMargins(T.dpi(l), T.dpi(t), T.dpi(r), T.dpi(b)); return p;
    }
    public static FrameLayout.LayoutParams flp(int w, int h, int gravity) { return new FrameLayout.LayoutParams(w, h, gravity); }

    public static final int BTN_OUTLINE = 0, BTN_FILL = 1, BTN_ACCENT = 2, BTN_DANGER = 3, BTN_GHOST = 4;
    public static TextView button(Context c, String s, int style) {
        TextView t = text(c, s, T.FS_ROW, T.TEXT, T.MED);
        t.setGravity(Gravity.CENTER);
        t.setPadding(T.dpi(T.S4), T.dpi(10), T.dpi(T.S4), T.dpi(10));
        t.setMinHeight(T.dpi(48));
        int fill, stroke, txt;
        switch (style) {
            case BTN_FILL: fill = T.SURF; stroke = T.INK2; txt = T.TEXT; break;
            case BTN_ACCENT: fill = T.ORANGE; stroke = 0; txt = T.ON_ACCENT; break;
            case BTN_DANGER: fill = T.RED; stroke = 0; txt = T.ON_RED; break;
            case BTN_GHOST: fill = 0; stroke = 0; txt = T.SAND; break;
            default: fill = 0; stroke = T.INK2; txt = T.SAND; break;
        }
        t.setTextColor(txt);
        Chamfer bg = new Chamfer(fill, stroke, stroke == 0 ? 0 : 1f, T.R_M);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple(style == BTN_ACCENT || style == BTN_DANGER)), bg, new Chamfer(0xFFFFFFFF, 0, 0, T.R_M)));
        t.setClickable(true); t.setFocusable(true);
        press(t);
        return t;
    }
    /** Square icon button (map controls etc.) */
    public static IconView iconButton(Context c, int icon, int color) {
        IconView v = new IconView(c, icon, color);
        int pad = T.dpi(12);
        v.setPadding(pad, pad, pad, pad);
        Chamfer bg = new Chamfer(T.alpha(T.SURF, T.scrim(0.9f)), T.INK2, 1f, T.R_S + 1);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple(false)), bg, new Chamfer(0xFFFFFFFF, 0, 0, T.R_S + 1)));
        v.setMinimumWidth(T.dpi(48)); v.setMinimumHeight(T.dpi(48));
        v.setClickable(true); v.setFocusable(true);
        v.setElevation(T.dp(2));
        return v;
    }
    public static void rippleRow(View v) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple(false)), null, new ColorDrawable(0xFFFFFFFF)));
        v.setClickable(true); v.setFocusable(true);
    }
    public static EditText edit(Context c, String hint, String value, boolean multiline) {
        EditText e = new EditText(c);
        e.setHint(hint); e.setText(value == null ? "" : value);
        e.setTextColor(T.TEXT); e.setHintTextColor(T.DIM); e.setTypeface(T.REG);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, T.FS_ROW);
        e.setMinHeight(T.dpi(48));
        e.setHighlightColor(T.alpha(T.ORANGE, 0.3f));
        e.setGravity(Gravity.START | (multiline ? Gravity.TOP : Gravity.CENTER_VERTICAL));
        e.setTextDirection(View.TEXT_DIRECTION_RTL);
        e.setBackground(field());
        e.setPadding(T.dpi(T.S3), T.dpi(10), T.dpi(T.S3), T.dpi(10));
        if (multiline) { e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES); e.setMinLines(3); }
        else e.setSingleLine(true);
        try { if (android.os.Build.VERSION.SDK_INT >= 29) e.setTextCursorDrawable(new ColorDrawable(T.ORANGE) { @Override public int getIntrinsicWidth() { return T.dpi(2); } }); } catch (Throwable ignored) {}
        return e;
    }
    /** Themed in-window notice (chamfered panel above the bottom bar); falls back to a system toast when no live activity is at hand. */
    public static void toast(Context c, String s) {
        if (!(c instanceof Activity) || ((Activity) c).isFinishing() || ((Activity) c).isDestroyed()) { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); return; }
        final Activity a = (Activity) c;
        final ViewGroup host = a.findViewById(android.R.id.content);
        if (host == null || !(host instanceof FrameLayout)) { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); return; }
        View old = host.findViewWithTag("radpa_snack");
        if (old != null) host.removeView(old);
        LinearLayout bar = row(a);
        bar.setTag("radpa_snack");
        bar.setPadding(T.dpi(T.S4), T.dpi(T.S3), T.dpi(T.S4), T.dpi(T.S3));
        bar.setBackground(new Chamfer(T.LIGHT ? T.TEXT : T.SURF, T.LIGHT ? 0 : T.INK2, T.LIGHT ? 0 : 1, T.R_L));
        bar.setElevation(T.dp(6));
        View tick = new View(a); tick.setBackgroundColor(T.ORANGE);
        bar.addView(tick, lpm(T.dpi(3), T.dpi(18), 10, 0, 0, 0));
        TextView t = text(a, s, T.FS_BODY, T.LIGHT ? T.BG : T.TEXT, T.MED);
        bar.addView(t, lpw(1));
        bar.setOnClickListener(v -> host.removeView(bar));
        int bottom = T.dpi(84);
        try { // keep clear of the navigation bar when the window draws behind it (edge-to-edge on Android 15+)
            android.view.WindowInsets wi = host.getRootWindowInsets();
            View decor = a.getWindow().getDecorView();
            if (wi != null) {
                int[] loc = new int[2]; host.getLocationInWindow(loc);
                int overlap = (loc[1] + host.getHeight()) - (decor.getHeight() - wi.getSystemWindowInsetBottom());
                if (overlap > 0) bottom += overlap;
            }
        } catch (Throwable ignored) {}
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(MP, WC, Gravity.BOTTOM);
        lp.setMargins(T.dpi(T.S4), 0, T.dpi(T.S4), bottom);
        host.addView(bar, lp);
        bar.setAlpha(0); bar.setTranslationY(T.dp(16));
        bar.animate().alpha(1).translationY(0).setDuration(180).start();
        long life = Math.min(6000, 2200 + s.length() * 45L);
        bar.postDelayed(() -> bar.animate().alpha(0).translationY(T.dp(10)).setDuration(160).withEndAction(() -> host.removeView(bar)).start(), life);
        // a toast followed immediately by finish(): hand the message to the system so it is not lost with the window
        bar.post(() -> { if (a.isFinishing() || a.isDestroyed()) { host.removeView(bar); Toast.makeText(a.getApplicationContext(), s, Toast.LENGTH_LONG).show(); } });
    }
    /** Ripple colour for the current palette (on accent fills use the on-accent ink). */
    public static int ripple(boolean onAccent) {
        if (onAccent) return T.alpha(T.ON_ACCENT, 0.22f);
        return T.alpha(T.SAND, T.LIGHT ? 0.16f : 0.18f);
    }
    /** Subtle press feedback for buttons: sink 2% while pressed. */
    public static void press(View v) {
        v.setOnTouchListener((view, e) -> {
            int act = e.getActionMasked();
            if (act == android.view.MotionEvent.ACTION_DOWN && view.isEnabled()) view.animate().scaleX(0.98f).scaleY(0.98f).setDuration(70).start();
            else if (act == android.view.MotionEvent.ACTION_UP || act == android.view.MotionEvent.ACTION_CANCEL) view.animate().scaleX(1).scaleY(1).setDuration(120).start();
            return false;
        });
    }
    /** Input field background: inset surface, border turns accent when focused. */
    public static android.graphics.drawable.Drawable field() {
        android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, new Chamfer(T.SURF2, T.ORANGE, 1.2f, T.R_S));
        sl.addState(new int[0], new Chamfer(T.SURF2, T.HC ? T.INK2 : T.INK, 1f, T.R_S));
        return sl;
    }

    /** Notebook section header: sand label with a short index tick, followed by a contour rule (two isolines that fade toward the end). */
    public static View section(Context c, String s) {
        LinearLayout l = col(c);
        l.setPadding(T.dpi(T.GUTTER), T.dpi(T.S6), T.dpi(T.GUTTER), T.dpi(T.S1 + 2));
        LinearLayout r = row(c);
        View tick = new View(c); tick.setBackgroundColor(T.ORANGE);
        r.addView(tick, lpm(T.dpi(3), T.dpi(11), 8, 0, 0, 0));
        TextView t = label(c, s);
        r.addView(t, lpw(1));
        l.addView(r);
        View h = new ContourRule(c);
        l.addView(h, lpm(MP, T.dpi(7), 0, 6, 0, 0));
        return l;
    }

    /** A list row: icon at right, title + subtitle, optional trailing view at left. */
    public static LinearLayout listRow(Context c, int icon, String title, String sub, View trailing) {
        LinearLayout r = row(c);
        r.setPadding(T.dpi(T.GUTTER), T.dpi(T.S3), T.dpi(T.GUTTER), T.dpi(T.S3));
        r.setMinimumHeight(T.dpi(60));
        if (icon >= 0) {
            IconView iv = new IconView(c, icon, T.SAND);
            r.addView(iv, lpm(T.dpi(24), T.dpi(24), 14, 0, 0, 0));
            iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        LinearLayout tx = col(c);
        TextView tt = text(c, title, T.FS_ROW, T.TEXT, T.MED); tx.addView(tt);
        if (sub != null) { TextView st = muted(c, sub); tx.addView(st); }
        r.addView(tx, lpw(1));
        if (trailing != null) r.addView(trailing);
        rippleRow(r);
        return r;
    }

    public interface Act { void run(Dialog d); }
    /** Radpa-styled dialog. Buttons: pairs of (label, action) — action may be null to just dismiss. */
    public static Dialog dialog(Activity a, String title, View body, Object... buttons) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = col(a);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(new DialogBg());
        root.setPadding(T.dpi(T.GUTTER), T.dpi(T.GUTTER), T.dpi(T.GUTTER), T.dpi(T.S3));
        if (title != null) {
            LinearLayout tr = row(a);
            View tick = new View(a); tick.setBackgroundColor(T.ORANGE);
            tr.addView(tick, lpm(T.dpi(3), T.dpi(18), 10, 0, 0, 0));
            TextView t = text(a, title, T.FS_H1, T.TEXT, T.BOLD); tr.addView(t, lpw(1));
            root.addView(tr); root.addView(space(a, T.S3));
        }
        if (body != null) {
            ScrollView sv = new ScrollView(a);
            sv.addView(body);
            root.addView(sv, new LinearLayout.LayoutParams(MP, 0, 1f));
            ((LinearLayout.LayoutParams) sv.getLayoutParams()).height = WC;
            ((LinearLayout.LayoutParams) sv.getLayoutParams()).weight = 0;
        }
        if (buttons.length > 0) {
            LinearLayout br = row(a);
            br.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            br.setPadding(0, T.dpi(T.S4), 0, 0);
            for (int i = 0; i < buttons.length; i += 2) {
                String lab = (String) buttons[i];
                final Act act = (Act) buttons[i + 1];
                TextView b = button(a, lab, i == 0 ? (lab.startsWith("!") ? BTN_DANGER : BTN_ACCENT) : BTN_GHOST);
                if (lab.startsWith("!")) b.setText(lab.substring(1));
                b.setOnClickListener(v -> { if (act != null) act.run(d); else d.dismiss(); });
                LinearLayout.LayoutParams p = lpm(WC, WC, 6, 0, 0, 0);
                br.addView(b, p);
            }
            root.addView(br);
        }
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.9f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(T.LIGHT ? 0.45f : 0.7f);
            w.setWindowAnimations(android.R.style.Animation_Dialog);
        }
        d.show();
        return d;
    }
    public static void confirm(Activity a, String title, String msg, String yes, Runnable onYes) {
        dialog(a, title, body(a, msg), yes, (Act) d -> { d.dismiss(); onYes.run(); }, "انصراف", null);
    }

    // ---- Phase 3 helpers: consistent empty states, filter chips, notes ----
    /** Consistent empty state: contour art, bold title, muted explanation, optional accent button. */
    public static View empty(Context c, int seed, String title, String sub, String btn, Runnable act) {
        LinearLayout e = col(c);
        e.setPadding(T.dpi(T.S7), T.dpi(T.S7), T.dpi(T.S7), T.dpi(T.S7));
        View art = new View(c);
        art.setBackground(new ContourDrawable(seed, T.BG, 1.4f, false, true));
        e.addView(art, lpm(MP, T.dpi(110), 0, 0, 0, 14));
        TextView t = text(c, title, T.FS_H1, T.TEXT, T.BOLD); t.setGravity(Gravity.CENTER); e.addView(t);
        if (sub != null) { TextView s = muted(c, sub); s.setGravity(Gravity.CENTER); s.setPadding(0, T.dpi(4), 0, 0); e.addView(s); }
        if (btn != null && act != null) {
            TextView b = button(c, btn, BTN_ACCENT);
            b.setOnClickListener(v -> act.run());
            e.addView(b, lpm(MP, WC, 30, 18, 30, 0));
        }
        return e;
    }
    /** Selectable filter chip (sand fill when selected). */
    public static LinearLayout chip(Context c, String label, boolean sel, int icon, int iconColor) {
        LinearLayout ch = row(c);
        ch.setPadding(T.dpi(icon >= 0 ? 10 : 12), T.dpi(6), T.dpi(12), T.dpi(6));
        ch.setMinimumHeight(T.dpi(48)); // 48dp touch target; the chamfered chip itself is drawn 40dp tall
        ch.setBackground(new android.graphics.drawable.InsetDrawable(new RippleDrawable(ColorStateList.valueOf(ripple(sel)),
                new Chamfer(sel ? T.SAND : 0, sel ? 0 : T.INK2, sel ? 0 : 1, T.R_S), new Chamfer(0xFFFFFFFF, 0, 0, T.R_S)), 0, T.dpi(4), 0, T.dpi(4)));
        ch.setFocusable(true);
        if (icon >= 0) ch.addView(new IconView(c, icon, sel ? T.ON_ACCENT : iconColor), new LinearLayout.LayoutParams(T.dpi(18), T.dpi(18)));
        TextView t = text(c, label, T.FS_SMALL, sel ? T.ON_ACCENT : T.SAND, T.MED);
        t.setPadding(icon >= 0 ? T.dpi(5) : 0, 0, 0, 0);
        ch.addView(t);
        ch.setClickable(true);
        return ch;
    }
    /** Boxed note with an icon (warnings, disclaimers). */
    public static View note(Context c, int icon, int color, String text) {
        LinearLayout r = row(c);
        r.setGravity(Gravity.TOP);
        r.setPadding(T.dpi(12), T.dpi(10), T.dpi(12), T.dpi(10));
        r.setBackground(new Chamfer(T.alpha(color, T.LIGHT ? 0.07f : 0.08f), T.HC ? color : T.alpha(color, 0.5f), 1, T.R_S + 1));
        r.addView(new IconView(c, icon, color), lpm(T.dpi(20), T.dpi(20), 10, 2, 0, 0));
        TextView t = text(c, text, T.FS_CAPTION, T.TEXT, T.REG);
        r.addView(t, lpw(1));
        return r;
    }
    /** Horizontal two-button row (RTL: first at right). */
    public static LinearLayout pair(Context c, View a, View b) {
        LinearLayout r = row(c);
        r.addView(a, lpw(1));
        View gap = new View(c); r.addView(gap, new LinearLayout.LayoutParams(T.dpi(T.S3 - 2), 1));
        r.addView(b, lpw(1));
        return r;
    }
}

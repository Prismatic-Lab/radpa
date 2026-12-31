package com.sivr.radpa;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.SparseArray;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sivr.radpa.ui.ContourDrawable;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/** Common activity plumbing: RTL root, window colours, insets, permission & activity-result callbacks. */
public abstract class BaseAct extends Activity {
    public interface Result { void on(int code, Intent data); }
    private final SparseArray<Result> results = new SparseArray<>();
    private final SparseArray<Runnable[]> perms = new SparseArray<>();
    private int nextReq = 100;

    private int themeGen;
    @Override protected void onCreate(Bundle b) {
        T.apply(this); // re-evaluates "follow system" before any view is built
        setTheme(T.LIGHT ? R.style.RadpaLight : R.style.Radpa);
        themeGen = T.GEN;
        super.onCreate(b);
        Window w = getWindow();
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(T.BG));
        w.getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        barColors();
    }
    /** Status/navigation bar colours and icon tint for the current palette. */
    protected void barColors() { barColors(T.BG, T.NAVBAR, T.LIGHT); }
    @SuppressWarnings("deprecation")
    protected void barColors(int status, int nav, boolean lightIcons) {
        Window w = getWindow();
        w.setStatusBarColor(status);
        w.setNavigationBarColor(nav);
        if (Build.VERSION.SDK_INT >= 28) w.setNavigationBarDividerColor(T.LIGHT ? T.INK : 0);
        if (Build.VERSION.SDK_INT >= 30) {
            android.view.WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                int m = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                c.setSystemBarsAppearance(lightIcons ? m : 0, m);
            }
        } else {
            int f = w.getDecorView().getSystemUiVisibility();
            int m = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            w.getDecorView().setSystemUiVisibility(lightIcons ? (f | m) : (f & ~m));
        }
    }
    @Override protected void onResume() {
        super.onResume();
        // a theme change elsewhere (or the system switching dark mode while we were in the back stack) → rebuild with the new palette
        if (T.apply(this) || themeGen != T.GEN) recreate();
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c); // MainActivity handles uiMode itself (configChanges): follow the system theme live
        if (T.apply(this) || themeGen != T.GEN) recreate();
    }
    /** Applies a new theme choice app-wide: this activity rebuilds now, the ones behind it when they resume. */
    public void applyTheme(int mode, boolean hc) {
        T.setTheme(this, mode, hc);
        if (themeGen != T.GEN) {
            com.sivr.radpa.ui.ContourDrawable.clearCache();
            recreate();
        }
    }
    /** Sets content with system-bar insets applied as padding. */
    protected void setRoot(View v) {
        FrameLayout f = new FrameLayout(this);
        f.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        f.setBackgroundColor(T.BG);
        f.addView(v, new FrameLayout.LayoutParams(-1, -1));
        f.setOnApplyWindowInsetsListener((view, ins) -> {
            int top = ins.getSystemWindowInsetTop(), bot = ins.getSystemWindowInsetBottom();
            view.setPadding(ins.getSystemWindowInsetLeft(), top, ins.getSystemWindowInsetRight(), bot);
            return ins.consumeSystemWindowInsets();
        });
        setContentView(f);
    }
    public void startForResult(Intent i, Result r) {
        int code = nextReq++;
        results.put(code, r);
        try { startActivityForResult(i, code); } catch (Exception e) { results.remove(code); Ui.toast(this, "برنامه‌ای برای این کار پیدا نشد"); }
    }
    @Override protected void onActivityResult(int req, int res, Intent data) {
        Result r = results.get(req);
        if (r != null) { results.remove(req); r.on(res, data); }
        else super.onActivityResult(req, res, data);
    }
    public boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    /** Requests permissions; runs ok if all granted, else denied (may be null). */
    public void withPerms(String[] ps, Runnable ok, Runnable denied) {
        boolean all = true;
        for (String p : ps) if (!has(p)) all = false;
        if (all) { ok.run(); return; }
        int code = nextReq++;
        perms.put(code, new Runnable[]{ok, denied});
        requestPermissions(ps, code);
    }
    @Override public void onRequestPermissionsResult(int req, String[] p, int[] g) {
        Runnable[] r = perms.get(req);
        if (r == null) return;
        perms.remove(req);
        boolean all = g.length > 0;
        for (int x : g) if (x != PackageManager.PERMISSION_GRANTED) all = false;
        if (all) r[0].run(); else if (r[1] != null) r[1].run();
    }

    /** Header back button: 48dp target, chevron pointing right (RTL "back"), ripple, spoken label. */
    public IconView backButton() {
        IconView back = new IconView(this, Icons.CHEVRON, T.SAND);
        back.setRotation(180); // the chevron glyph points left; RTL back points right
        back.setPadding(T.dpi(T.S3), T.dpi(T.S3), T.dpi(T.S3), T.dpi(T.S3));
        back.setOnClickListener(v -> finish());
        back.setContentDescription("بازگشت");
        back.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Ui.ripple(false)), null, null));
        back.setClickable(true); back.setFocusable(true);
        return back;
    }
    /** Standard secondary-screen scaffold: contour header with back chevron + title, scrollable body. */
    protected LinearLayout scaffold(String title, String subtitle, int seed) {
        LinearLayout root = Ui.col(this);
        FrameLayout head = new FrameLayout(this);
        head.setBackground(new ContourDrawable(seed));
        LinearLayout hl = Ui.col(this);
        hl.setPadding(T.dpi(T.S3), T.dpi(T.S1), T.dpi(T.GUTTER), T.dpi(T.S4 + 2));
        LinearLayout br = Ui.row(this);
        br.addView(backButton(), new LinearLayout.LayoutParams(T.dpi(48), T.dpi(48)));
        hl.addView(br);
        TextView t = Ui.title(this, title);
        t.setPadding(T.dpi(T.GUTTER - T.S3), 0, 0, 0);
        hl.addView(t);
        if (subtitle != null) { TextView st = Ui.muted(this, subtitle); st.setPadding(T.dpi(T.GUTTER - T.S3), T.dpi(2), 0, 0); hl.addView(st); }
        head.addView(hl);
        root.addView(head);
        View rule = new com.sivr.radpa.ui.ContourRule(this);
        root.addView(rule, Ui.lpm(-1, T.dpi(7), T.GUTTER, 0, T.GUTTER, 0));
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout body = Ui.col(this);
        body.setPadding(0, 0, 0, T.dpi(32));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setRoot(root);
        return body;
    }
}

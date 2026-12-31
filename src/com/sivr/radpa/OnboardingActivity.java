package com.sivr.radpa;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.ContourDrawable;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/** First-run walkthrough (5 pages): what Radpa does, location, notifications + battery, safety, offline maps & peaks. Re-openable from About. */
public class OnboardingActivity extends BaseAct {
    private int page;
    private FrameLayout stage;
    private LinearLayout dots;
    private TextView next, back;
    static final Object[][] PAGES = {
            {Icons.PEAK, "به ردپا خوش آمدید", "دفترچهٔ کوهنوردی آفلاین شما: نقشهٔ توپوگرافی بدون اینترنت، ثبت مسیر با صفحهٔ خاموش، دفترچهٔ برنامه‌ها با عکس و نمودار ارتفاع، ابزارهای کوه و ایمنی.\n\nهمهٔ داده‌ها فقط روی گوشی خودتان می‌ماند؛ نه حساب کاربری لازم است، نه آماری ارسال می‌شود.", null},
            {Icons.LOCATE, "موقعیت مکانی", "ردپا برای نمایش جای شما روی نقشه، ثبت مسیر و پیامک اضطراری به موقعیت دقیق (GPS) نیاز دارد.\n\nبرای ثبت با صفحهٔ خاموش، هنگام اولین ثبت، «همیشه مجاز» را انتخاب کنید. فاصلهٔ به‌روزرسانی GPS (۱، ۵ یا ۱۰ ثانیه) در «بیشتر» قابل تغییر است.", "loc"},
            {Icons.BATTERY, "اعلان‌ها و باتری", "اعلان‌ها وضعیت ثبت، هشدار خروج از مسیر، زمان بازگشت و یادآوری تمرین را نشان می‌دهند.\n\nگوشی‌های Realme برنامه‌های پس‌زمینه را می‌بندند؛ در راهنمای باتری، بهینه‌سازی را برای ردپا خاموش و «اجرای خودکار» را روشن کنید.", "notif"},
            {Icons.SOS, "ایمنی", "در زبانهٔ «ایمنی» مخاطبان اضطراری را اضافه کنید. با نگه داشتن دکمهٔ SOS، پیامکی با مختصات برایشان فرستاده می‌شود. زمان بازگشت، تشخیص سقوط، چراغ‌قوهٔ مورس و سوت هم آنجاست.\n\nردپا جایگزین تجربه، نقشهٔ کاغذی، قطب‌نما و آموزش ایمنی نیست. در موقعیت اضطراری با ۱۱۲ (هلال احمر) یا ۱۱۵ تماس بگیرید.", null},
            {Icons.DOWNLOAD, "آفلاین در کوه", "پیش از رفتن، نقشهٔ منطقه را از «نقشه ← دانلود» ذخیره کنید؛ در کوه آنتن نیست.\n\nدر «بیشتر» کتابخانهٔ قله‌های ایران با ارتفاع، مسیرها و پناهگاه‌ها، هوای کوهستان، برنامهٔ تمرین، هزینه‌ها و پشتیبان‌گیری در انتظار شماست.", null}};

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = Ui.col(this);
        stage = new FrameLayout(this);
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
        dots = Ui.row(this);
        dots.setGravity(Gravity.CENTER);
        dots.setPadding(0, T.dpi(8), 0, T.dpi(8));
        root.addView(dots);
        LinearLayout nav = Ui.row(this);
        nav.setPadding(T.dpi(16), T.dpi(4), T.dpi(16), T.dpi(16));
        next = Ui.button(this, "بعدی", Ui.BTN_ACCENT);
        back = Ui.button(this, "رد شدن", Ui.BTN_GHOST);
        next.setOnClickListener(v -> { if (page < PAGES.length - 1) show(page + 1); else done(false); });
        back.setOnClickListener(v -> { if (page == 0) done(false); else show(page - 1); });
        nav.addView(next, Ui.lpw(1.4f)); nav.addView(new View(this), new LinearLayout.LayoutParams(T.dpi(10), 1)); nav.addView(back, Ui.lpw(1));
        root.addView(nav);
        setRoot(root);
        show(0);
    }
    @Override public void onBackPressed() { if (page > 0) show(page - 1); else super.onBackPressed(); }
    private void show(int p) {
        page = p;
        stage.removeAllViews();
        Object[] pg = PAGES[p];
        ScrollView sv = new ScrollView(this);
        LinearLayout c = Ui.col(this);
        sv.addView(c);
        View art = new View(this);
        art.setBackground(new ContourDrawable(4100 + p * 37));
        FrameLayout hero = new FrameLayout(this);
        hero.addView(art, new FrameLayout.LayoutParams(-1, -1));
        IconView iv = new IconView(this, (Integer) pg[0], T.SAND);
        iv.stroke = 1.6f;
        iv.setPadding(T.dpi(18), T.dpi(18), T.dpi(18), T.dpi(18));
        iv.setBackground(new Chamfer(T.alpha(T.BG, 0.85f), T.INK2, 1, T.R_XL));
        hero.addView(iv, new FrameLayout.LayoutParams(T.dpi(96), T.dpi(96), Gravity.CENTER));
        c.addView(hero, new LinearLayout.LayoutParams(-1, T.dpi(230)));
        TextView step = Ui.label(this, "گام " + Fa.d(p + 1) + " از " + Fa.d(PAGES.length));
        step.setPadding(T.dpi(24), T.dpi(18), T.dpi(24), 0);
        c.addView(step);
        TextView t = Ui.text(this, (String) pg[1], 24, T.TEXT, T.BOLD);
        t.setPadding(T.dpi(24), T.dpi(4), T.dpi(24), T.dpi(8));
        c.addView(t);
        TextView bd = Ui.text(this, (String) pg[2], T.FS_ROW, T.TEXT, T.REG);
        bd.setLineSpacing(0, 1.35f);
        bd.setPadding(T.dpi(24), 0, T.dpi(24), T.dpi(8));
        c.addView(bd);
        String act = (String) pg[3];
        if ("loc".equals(act)) {
            boolean ok = has(Manifest.permission.ACCESS_FINE_LOCATION);
            TextView b = Ui.button(this, ok ? "مجوز موقعیت داده شده ✓" : "اجازهٔ دسترسی به موقعیت", ok ? Ui.BTN_FILL : Ui.BTN_OUTLINE);
            b.setOnClickListener(v -> withPerms(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    () -> show(page), () -> Ui.toast(this, "بعداً هم می‌توانید از تنظیمات گوشی اجازه دهید")));
            c.addView(b, Ui.lpm(-1, -2, 24, 8, 24, 8));
        } else if ("notif".equals(act)) {
            boolean ok = Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS);
            TextView b = Ui.button(this, ok ? "مجوز اعلان داده شده ✓" : "اجازهٔ اعلان‌ها", ok ? Ui.BTN_FILL : Ui.BTN_OUTLINE);
            if (Build.VERSION.SDK_INT >= 33) b.setOnClickListener(v -> withPerms(new String[]{Manifest.permission.POST_NOTIFICATIONS}, () -> show(page), null));
            c.addView(b, Ui.lpm(-1, -2, 24, 8, 24, 4));
            TextView g = Ui.button(this, "راهنمای باتری Realme", Ui.BTN_GHOST);
            g.setOnClickListener(v -> startActivity(new Intent(this, BatteryGuideActivity.class)));
            c.addView(g, Ui.lpm(-1, -2, 24, 0, 24, 8));
        }
        stage.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        dots.removeAllViews();
        for (int i = 0; i < PAGES.length; i++) {
            View d = new View(this);
            d.setBackground(new Chamfer(i == p ? T.ORANGE : T.INK2, 0, 0, T.R_S));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(T.dpi(i == p ? 22 : 8), T.dpi(8)); lp.setMargins(T.dpi(4), 0, T.dpi(4), 0);
            dots.addView(d, lp);
        }
        next.setText(p == PAGES.length - 1 ? "شروع" : "بعدی");
        back.setText(p == 0 ? "رد شدن" : "قبلی");
    }
    private void done(boolean x) {
        Prefs.put(Prefs.ONBOARDED, true);
        finish();
    }
}

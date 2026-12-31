package com.sivr.radpa;

import android.Manifest;
import android.content.Intent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.map.TileCache;
import com.sivr.radpa.map.TileLoader;
import com.sivr.radpa.map.TileSource;
import com.sivr.radpa.ui.ContourDrawable;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Slider;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Toggle;
import com.sivr.radpa.ui.Ui;

/** Settings & tools. Units are fixed metric. */
public class MoreScreen extends Screen {
    private final TextView srcSub, cacheSub;
    public MoreScreen(MainActivity a) {
        super(a);
        ScrollView sv = new ScrollView(a);
        sv.setId(0x00A1D001); // fixed id → scroll position survives the recreate after a theme switch
        LinearLayout col = Ui.col(a);
        sv.addView(col);
        addView(sv, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout head = Ui.col(a);
        head.setBackground(new ContourDrawable(5609));
        head.setPadding(T.dpi(T.GUTTER), T.dpi(T.GUTTER), T.dpi(T.GUTTER), T.dpi(T.S4));
        head.addView(Ui.title(a, "بیشتر"));
        head.addView(Ui.muted(a, "ابزارهای کوه، تنظیمات، نقشه‌های آفلاین و مسیرها"));
        col.addView(head);

        col.addView(Ui.section(a, "ابزارها"));
        col.addView(toolGrid(new Object[][]{
                {Icons.CHART, "آمار و رکوردها", "ماه و سال شمسی، قله‌ها", StatsActivity.class},
                {Icons.LIST, "فهرست تجهیزات", "الگوهای آماده و تیک", ChecklistsActivity.class},
                {Icons.COMPASS, "قطب‌نما", "شمال واقعی، قفل جهت", CompassActivity.class},
                {Icons.ALTI, "ارتفاع‌سنج", "فشارسنج یا GPS", AltimeterActivity.class},
                {Icons.DAWN, "طلوع و غروب", "گرگ‌ومیش و روشنایی", SunActivity.class},
                {Icons.PIN, "نقاط نشانه", "چشمه، پناهگاه، کمپ…", WaypointsActivity.class},
                {Icons.CLOUD, "هوای کوهستان", "باد، سرما، یخبندان", WeatherActivity.class},
                {Icons.HEART, "سلامت", "قدم و ضربان قلب", HealthActivity.class},
                {Icons.PEAK, "قله‌های ایران", "ارتفاع، مسیر، پناهگاه", PeaksActivity.class},
                {Icons.BOOT, "برنامهٔ تمرین", "آمادگی برای قلهٔ هدف", TrainingActivity.class},
                {Icons.HEX, "هزینه‌ها", "تومان، ماه و سال", BudgetActivity.class},
                {Icons.EXPORT, "پشتیبان‌گیری", "خروجی و بازیابی ‎.radpa", BackupActivity.class}}));

        col.addView(Ui.section(a, "ظاهر"));
        int mode = T.mode(a);
        com.sivr.radpa.ui.Segmented themeSeg = new com.sivr.radpa.ui.Segmented(a, new String[]{"تیره", "روشن", "خودکار (سیستم)"},
                mode == T.MODE_LIGHT ? 1 : mode == T.MODE_AUTO ? 2 : 0);
        themeSeg.setContentDescription("پوستهٔ برنامه");
        col.addView(themeSeg, Ui.lpm(-1, -2, T.S4, T.S2, T.S4, T.S1));
        TextView themeNote = Ui.muted(a, "تیره برای شب و حفظ دید در تاریکی؛ روشن (کاغذی) برای آفتاب تند روز. «خودکار» از حالت تیرهٔ گوشی پیروی می‌کند.");
        themeNote.setPadding(T.dpi(T.GUTTER), T.dpi(2), T.dpi(T.GUTTER), T.dpi(T.S1));
        col.addView(themeNote);
        Toggle hcT = new Toggle(a, T.hc(a));
        hcT.setContentDescription("کنتراست بالا");
        col.addView(Ui.listRow(a, Icons.EYE, "کنتراست بالا", "متن و خطوط پررنگ‌تر، زمینهٔ سیاه یا سفید خالص", hcT));
        themeSeg.setListener(i -> a.applyTheme(i == 1 ? T.MODE_LIGHT : i == 2 ? T.MODE_AUTO : T.MODE_DARK, hcT.isOn()));
        hcT.setListener(on -> hcT.postDelayed(() -> a.applyTheme(T.mode(a), on), 170)); // let the switch finish its slide first

        col.addView(Ui.section(a, "نقشه"));
        LinearLayout src = Ui.listRow(a, Icons.LAYERS, "منبع نقشه", "", null);
        srcSub = (TextView) ((LinearLayout) src.getChildAt(1)).getChildAt(1);
        src.setOnClickListener(v -> { a.show(MainActivity.TAB_MAP); });
        col.addView(src);
        LinearLayout reg = Ui.listRow(a, Icons.DOWNLOAD, "مناطق آفلاین", "مدیریت، توقف/ادامه و حذف دانلودها", null);
        reg.setOnClickListener(v -> a.startActivity(new Intent(a, RegionsActivity.class)));
        col.addView(reg);
        LinearLayout cache = Ui.listRow(a, Icons.TRASH, "پاک کردن حافظهٔ مرور", "", null);
        cacheSub = (TextView) ((LinearLayout) cache.getChildAt(1)).getChildAt(1);
        cache.setOnClickListener(v -> Ui.confirm(a, "پاک کردن حافظهٔ مرور", "کاشی‌هایی که هنگام مرور ذخیره شده‌اند پاک می‌شوند. مناطق دانلودشده دست‌نخورده می‌مانند.", "!پاک کن", () -> {
            new Thread(() -> { TileCache.get(a).clearBrowse(); TileLoader.get(a).clearMemory(); post(this::refresh); }).start();
        }));
        col.addView(cache);

        col.addView(Ui.section(a, "مسیرها (GPX)"));
        LinearLayout routes = Ui.listRow(a, Icons.ROUTE, "مسیرهای وارداتی", "انتخاب مسیر برای دنبال کردن، حذف", null);
        routes.setOnClickListener(v -> a.startActivity(new Intent(a, RoutesActivity.class)));
        col.addView(routes);
        LinearLayout imp = Ui.listRow(a, Icons.EXPORT, "وارد کردن فایل GPX", "از حافظهٔ گوشی، تلگرام، Wikiloc و…", null);
        imp.setOnClickListener(v -> openGpx(a));
        col.addView(imp);

        col.addView(Ui.section(a, "هشدار خروج از مسیر"));
        int om = Prefs.i(Prefs.OFF_M, 50), os = Prefs.i(Prefs.OFF_S, 30);
        TextView omL = Ui.body(a, ""); omL.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), 0);
        Slider omS = new Slider(a, 20, 200, 10, om, om, false);
        TextView osL = Ui.body(a, ""); osL.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), 0);
        Slider osS = new Slider(a, 10, 120, 10, os, os, false);
        omL.setText("فاصلهٔ هشدار: " + Fa.d(om) + " متر"); osL.setText("مدت خروج پیش از هشدار: " + Fa.d(os) + " ثانیه");
        omS.setListener((s, lo, hi, u) -> { int v = Math.round(lo); Prefs.put(Prefs.OFF_M, v); omL.setText("فاصلهٔ هشدار: " + Fa.d(v) + " متر"); });
        osS.setListener((s, lo, hi, u) -> { int v = Math.round(lo); Prefs.put(Prefs.OFF_S, v); osL.setText("مدت خروج پیش از هشدار: " + Fa.d(v) + " ثانیه"); });
        col.addView(omL); col.addView(omS, Ui.lpm(-1, -2, 12, 0, 12, 0)); col.addView(osL); col.addView(osS, Ui.lpm(-1, -2, 12, 0, 12, 0));

        col.addView(Ui.section(a, "ایمنی"));
        int gm = Prefs.i(Prefs.GRACE_MIN, 30);
        TextView gL = Ui.body(a, "مهلت پاسخ پس از زمان بازگشت: " + Fa.d(gm) + " دقیقه"); gL.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), 0);
        Slider gS = new Slider(a, 10, 120, 5, gm, gm, false);
        gS.setListener((s, lo, hi, u) -> { int v = Math.round(lo); Prefs.put(Prefs.GRACE_MIN, v); gL.setText("مهلت پاسخ پس از زمان بازگشت: " + Fa.d(v) + " دقیقه"); });
        col.addView(gL); col.addView(gS, Ui.lpm(-1, -2, 12, 0, 12, 0));
        Toggle direct = new Toggle(a, Prefs.b(Prefs.DIRECT_CALL, false));
        LinearLayout dr = Ui.listRow(a, Icons.PHONE, "تماس مستقیم با ۱۱۲/۱۱۵", "بدون نمایش صفحه‌کلید شماره‌گیر (نیازمند مجوز تماس)", direct);
        direct.setListener(on -> {
            if (on) a.withPerms(new String[]{Manifest.permission.CALL_PHONE}, () -> Prefs.put(Prefs.DIRECT_CALL, true), () -> { direct.set(false, false); Prefs.put(Prefs.DIRECT_CALL, false); });
            else Prefs.put(Prefs.DIRECT_CALL, false);
        });
        col.addView(dr);

        col.addView(Ui.section(a, "تشخیص سقوط و بی‌حرکتی"));
        Toggle fall = new Toggle(a, Prefs.b(FallMonitor.ON, true));
        col.addView(Ui.listRow(a, Icons.SOS, "فعال هنگام ثبت مسیر", "پس از ضربهٔ شدید یا بی‌حرکتی، «خوبی؟» با آژیر؛ بی‌پاسخ ← پیامک SOS", fall));
        Toggle fImp = new Toggle(a, Prefs.b(FallMonitor.IMPACT, true));
        LinearLayout ir = Ui.listRow(a, -1, "ضربه / سقوط", "شتاب بیش از ~۳g و سپس بی‌حرکتی ۱۵ ثانیه‌ای", fImp);
        col.addView(ir);
        Toggle fIdle = new Toggle(a, Prefs.b(FallMonitor.IDLE, true));
        LinearLayout idr = Ui.listRow(a, -1, "بی‌حرکتی طولانی", "نه جابه‌جایی GPS و نه حرکت بدن", fIdle);
        col.addView(idr);
        int im = Prefs.i(FallMonitor.IDLE_MIN, 10);
        TextView imL = Ui.body(a, "مدت بی‌حرکتی پیش از هشدار: " + Fa.d(im) + " دقیقه"); imL.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), 0);
        Slider imS = new Slider(a, 5, 60, 5, im, im, false);
        imS.setListener((s2, lo, hi, u) -> { int v = Math.round(lo); Prefs.put(FallMonitor.IDLE_MIN, v); imL.setText("مدت بی‌حرکتی پیش از هشدار: " + Fa.d(v) + " دقیقه"); FallMonitor.settingsChanged(); });
        col.addView(imL); col.addView(imS, Ui.lpm(-1, -2, 12, 0, 12, 0));
        TextView fNote = Ui.muted(a, "هنگام استراحت طولانی، ثبت را «توقف موقت» کنید تا هشدار بی‌حرکتی نیاید. هشدار ۶۰ ثانیه فرصت پاسخ می‌دهد.");
        fNote.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(4));
        col.addView(fNote);
        TextView fTest = Ui.button(a, "آزمایش هشدار «خوبی؟» (بدون پیامک)", Ui.BTN_OUTLINE);
        fTest.setOnClickListener(v -> FallMonitor.INSTANCE.alert(com.sivr.radpa.core.FallLogic.IMPACT, true));
        col.addView(fTest, Ui.lpm(-1, -2, 16, 4, 16, 4));
        Runnable fUpd = () -> { boolean on = fall.isOn(); ir.setAlpha(on ? 1 : 0.4f); idr.setAlpha(on ? 1 : 0.4f); fImp.setEnabled(on); fIdle.setEnabled(on); };
        fall.setListener(on -> { Prefs.put(FallMonitor.ON, on); fUpd.run(); FallMonitor.settingsChanged(); });
        fImp.setListener(on -> { Prefs.put(FallMonitor.IMPACT, on); FallMonitor.settingsChanged(); });
        fIdle.setListener(on -> { Prefs.put(FallMonitor.IDLE, on); FallMonitor.settingsChanged(); });
        fUpd.run();

        col.addView(Ui.section(a, "باتری و اجرای پس‌زمینه"));
        LinearLayout bat = Ui.listRow(a, Icons.BATTERY, "راهنمای باتری Realme", "تا ثبت مسیر با صفحهٔ خاموش قطع نشود", null);
        bat.setOnClickListener(v -> a.startActivity(new Intent(a, BatteryGuideActivity.class)));
        col.addView(bat);

        col.addView(Ui.section(a, "GPS"));
        int gs = Prefs.i(LocationHub.GPS_SEC, 1);
        com.sivr.radpa.ui.Segmented gseg = new com.sivr.radpa.ui.Segmented(a, new String[]{"هر ۱ ثانیه", "هر ۵ ثانیه", "هر ۱۰ ثانیه"}, gs == 10 ? 2 : gs == 5 ? 1 : 0);
        TextView gNote = Ui.muted(a, "");
        Runnable gUpd = () -> { int g = Prefs.i(LocationHub.GPS_SEC, 1);
            gNote.setText(g == 1 ? "دقیق‌ترین مسیر، مصرف باتری بیشتر (پیش‌فرض)." : g == 5 ? "تعادل دقت و باتری؛ برای برنامه‌های طولانی مناسب است." : "کم‌مصرف‌ترین؛ پیچ‌های تند مسیر کمی صاف‌تر ثبت می‌شوند."); };
        gseg.setListener(i -> { Prefs.put(LocationHub.GPS_SEC, i == 2 ? 10 : i == 1 ? 5 : 1); gUpd.run(); LocationHub.get(a).restart(); });
        gUpd.run();
        col.addView(gseg, Ui.lpm(-1, -2, 16, 6, 16, 2));
        gNote.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(4));
        col.addView(gNote);

        col.addView(Ui.section(a, "واحدها"));
        LinearLayout units = Ui.listRow(a, Icons.GEAR, "متریک", "متر، کیلومتر، کیلومتر بر ساعت (ثابت)", null);
        units.setClickable(false);
        col.addView(units);

        col.addView(Ui.section(a, "دربارهٔ ردپا"));
        LinearLayout ab = Ui.listRow(a, Icons.BOOK, "دربارهٔ ردپا " + Fa.d(BuildInfo.VERSION_NAME.replace('.', '٫')), "منابع، مجوزها، حریم خصوصی، راهنمای شروع", null);
        ab.setOnClickListener(v -> a.startActivity(new Intent(a, AboutActivity.class)));
        col.addView(ab);
        TextView about = Ui.muted(a, "دادهٔ نقشه © OpenStreetMap contributors (ODbL) · OpenTopoMap (CC-BY-SA) · هوا: Open-Meteo (CC BY ۴٫۰) · قلم وزیرمتن (SIL OFL ۱٫۱).\n" +
                "هشدار: ردپا جایگزین تجربه، نقشهٔ کاغذی، قطب‌نما و آموزش ایمنی کوهستان نیست.");
        about.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(40));
        col.addView(about);
    }
    /** Two-column grid of chamfered tool tiles: {icon, title, subtitle, Activity class}. */
    private View toolGrid(Object[][] tools) {
        LinearLayout g = Ui.col(a);
        g.setPadding(T.dpi(14), T.dpi(6), T.dpi(14), T.dpi(4));
        for (int i = 0; i < tools.length; i += 2) {
            LinearLayout r = Ui.row(a);
            for (int k = i; k < i + 2; k++) {
                LinearLayout.LayoutParams lp = Ui.lpw(1); lp.setMargins(T.dpi(4), T.dpi(4), T.dpi(4), T.dpi(4));
                if (k >= tools.length) { r.addView(new View(a), lp); continue; }
                Object[] t = tools[k];
                LinearLayout tile = Ui.col(a);
                tile.setPadding(T.dpi(T.S3 + 2), T.dpi(T.S3 + 2), T.dpi(T.S3 + 2), T.dpi(T.S3));
                tile.setMinimumHeight(T.dpi(104));
                tile.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Ui.ripple(false)),
                        new com.sivr.radpa.ui.Chamfer(T.SURF, T.INK2, 1, T.R_L), new com.sivr.radpa.ui.Chamfer(0xFFFFFFFF, 0, 0, T.R_L)));
                com.sivr.radpa.ui.IconView iv = new com.sivr.radpa.ui.IconView(a, (Integer) t[0], T.SAND);
                iv.stroke = 1.7f;
                LinearLayout ir = Ui.row(a);
                ir.addView(iv, new LinearLayout.LayoutParams(T.dpi(30), T.dpi(30)));
                tile.addView(ir);
                TextView tt = Ui.text(a, (String) t[1], T.FS_ROW, T.TEXT, T.MED); tt.setPadding(0, T.dpi(8), 0, 0);
                tile.addView(tt);
                TextView st = Ui.text(a, (String) t[2], T.FS_LABEL, T.MUTED, T.REG); st.setSingleLine(true); st.setEllipsize(android.text.TextUtils.TruncateAt.END);
                tile.addView(st);
                final Class<?> cls = (Class<?>) t[3];
                tile.setClickable(true); tile.setFocusable(true);
                tile.setOnClickListener(v -> a.startActivity(new Intent(a, cls)));
                r.addView(tile, lp);
            }
            g.addView(r);
        }
        return g;
    }
    public static void openGpx(BaseAct a) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/gpx+xml", "application/xml", "text/xml", "application/octet-stream", "text/plain"});
        a.startForResult(i, (code, data) -> {
            if (code != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return;
            Intent m = new Intent(a, MainActivity.class).setAction(Intent.ACTION_VIEW).setData(data.getData())
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(m);
        });
    }
    private void refresh() {
        srcSub.setText(TileSource.current().name);
        new Thread(() -> {
            long b = TileCache.get(a).bytes(false), p = TileCache.get(a).bytes(true);
            post(() -> cacheSub.setText("مرور: " + Fa.num(b / 1048576.0, 1) + " مگابایت · مناطق: " + Fa.num(p / 1048576.0, 1) + " مگابایت"));
        }).start();
    }
    @Override public void onShow() { refresh(); }
}

import android.content.Context;
import android.graphics.*;
import android.view.View;
import com.sivr.radpa.ui.*;
import com.sivr.radpa.core.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.io.File;

/** Headless render of Radpa's real custom Views / drawables (via an AWT-backed android.graphics shim) in all four palettes. */
public class Harness {
    static Context ctx = new Context();
    static float D = 2f; // Realme C67 5G: 720×1604, ~xhdpi
    static int W = 720;
    static Paint P(float sp, int col, Typeface tf) { return T.text(sp, col, tf); }
    static float y;
    static Canvas c;

    static void place(View v, int x, int top, int w, int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST));
        int mh = h > 0 && v.getMeasuredHeight() == 0 ? h : v.getMeasuredHeight();
        if (h > 0 && mh > h) mh = h;
        v.layout(x, top, x + v.getMeasuredWidth(), top + mh);
        c.save(); c.translate(x, top); v.draw(c); c.restore();
        y = top + mh;
    }
    static void textR(String s, float x, float base, Paint p) { p.setTextAlign(Paint.Align.RIGHT); c.drawText(s, x, base, p); }
    static void section(String s) {
        y += T.dp(24);
        Paint tick = T.fill(T.ORANGE);
        float r = W - T.dp(20);
        c.drawRect(r - T.dp(3), y + T.dp(4), r, y + T.dp(15), tick);
        Paint l = P(T.FS_LABEL, T.SAND, T.MED); if (!T.HC) l.setAlpha(230);
        textR(s, r - T.dp(11), y + T.dp(14), l);
        y += T.dp(20);
        place(new ContourRule(ctx), T.dpi(20), (int) y, W - T.dpi(40), T.dpi(7));
        y += T.dp(4);
    }
    static void row(int icon, String title, String sub, View trailing) {
        float top = y, h = T.dp(64), r = W - T.dp(20);
        Icons.draw(c, icon, r - T.dp(12), top + h / 2, T.dp(24), T.SAND, 1.6f);
        textR(title, r - T.dp(38), top + T.dp(28), P(T.FS_ROW, T.TEXT, T.MED));
        textR(sub, r - T.dp(38), top + T.dp(48), P(T.FS_CAPTION, T.MUTED, T.REG));
        if (trailing != null) place(trailing, T.dpi(14), (int) (top + (h - T.dp(48)) / 2), T.dpi(56), T.dpi(48));
        y = top + h;
    }
    static void button(String s, int style, float l, float t, float w) {
        int fill, stroke, txt;
        switch (style) { case 1: fill = T.SURF; stroke = T.INK2; txt = T.TEXT; break; case 2: fill = T.ORANGE; stroke = 0; txt = T.ON_ACCENT; break;
            case 3: fill = T.RED; stroke = 0; txt = T.ON_RED; break; case 4: fill = 0; stroke = 0; txt = T.SAND; break; default: fill = 0; stroke = T.INK2; txt = T.SAND; }
        Chamfer ch = new Chamfer(fill, stroke, stroke == 0 ? 0 : 1f, T.R_M);
        ch.setBounds((int) l, (int) t, (int) (l + w), (int) (t + T.dp(48))); ch.draw(c);
        Paint p = P(T.FS_ROW, txt, T.MED); p.setTextAlign(Paint.Align.CENTER);
        c.drawText(s, l + w / 2, t + T.dp(30), p);
    }
    static void note(int icon, int color, String s) {
        float l = T.dp(16), r = W - T.dp(16), t = y + T.dp(8), h = T.dp(46);
        Chamfer ch = new Chamfer(T.alpha(color, T.LIGHT ? 0.07f : 0.08f), T.HC ? color : T.alpha(color, 0.5f), 1, T.R_S + 1);
        ch.setBounds((int) l, (int) t, (int) r, (int) (t + h)); ch.draw(c);
        Icons.draw(c, icon, r - T.dp(22), t + h / 2, T.dp(20), color, 1.6f);
        textR(s, r - T.dp(42), t + T.dp(28), P(T.FS_CAPTION, T.TEXT, T.REG));
        y = t + h;
    }
    static Bitmap screen1(String name) {
        int H = T.dpi(960);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); c = new Canvas(b);
        c.drawColor(T.BG);
        ContourDrawable cd = new ContourDrawable(5609); cd.setBounds(0, 0, W, T.dpi(132)); cd.draw(c);
        Icons.draw(c, Icons.CHEVRON, 0, 0, 0, 0, 1); // warm
        c.save(); c.rotate(180, W - T.dp(36), T.dp(28)); Icons.draw(c, Icons.CHEVRON, W - T.dp(36), T.dp(28), T.dp(24), T.SAND, 1.6f); c.restore();
        textR("آمار و رکوردها", W - T.dp(20), T.dp(84), P(T.FS_TITLE, T.TEXT, T.BOLD));
        textR("ماه و سال شمسی، رکوردها و قله‌ها · " + name, W - T.dp(20), T.dp(108), P(T.FS_CAPTION, T.MUTED, T.REG));
        y = T.dp(124);
        place(new ContourRule(ctx), T.dpi(20), (int) y, W - T.dpi(40), T.dpi(7));
        // readouts
        y += T.dp(10);
        Readout r1 = new Readout(ctx, "مسافت", "کیلومتر", 34), r2 = new Readout(ctx, "صعود", "متر", 34), r3 = new Readout(ctx, "زمان حرکت", "", 34);
        r1.set(Fa.km(12840)); r2.set(Fa.grp(1460)); r3.set(Fa.dur(4 * 3600000L + 12 * 60000L));
        r2.icon(Icons.UP, T.GLACIER);
        float top = y, cw = (W - T.dp(40)) / 3f;
        place(r1, (int) (W - T.dp(20) - cw), (int) top, (int) cw, 0);
        place(r2, (int) (W - T.dp(20) - 2 * cw), (int) top, (int) cw, 0);
        place(r3, (int) (T.dp(20)), (int) top, (int) cw, 0);
        section("نمودار ارتفاع");
        ElevChart ec = new ElevChart(ctx);
        int n = 160; float[] dd = new float[n], ee = new float[n];
        for (int i = 0; i < n; i++) { dd[i] = i * 80; ee[i] = (float) (1800 + 1400 * Math.sin(i / (double) n * Math.PI) + 60 * Math.sin(i * 0.4)); }
        ec.setData(dd, ee, n, false); ec.setMarker(6400);
        place(ec, T.dpi(16), (int) y + T.dpi(6), W - T.dpi(32), T.dpi(180));
        section("ظاهر");
        Segmented seg = new Segmented(ctx, new String[]{"تیره", "روشن", "خودکار (سیستم)"}, T.LIGHT ? 1 : 0);
        place(seg, T.dpi(16), (int) y + T.dpi(8), W - T.dpi(32), 0);
        row(Icons.EYE, "کنتراست بالا", "متن و خطوط پررنگ‌تر، زمینهٔ سیاه یا سفید خالص", new Toggle(ctx, T.HC));
        row(Icons.SOS, "فعال هنگام ثبت مسیر", "ضربهٔ شدید یا بی‌حرکتی ← «خوبی؟» با آژیر", new Toggle(ctx, false));
        Paint body = P(T.FS_BODY, T.TEXT, T.REG); textR("فاصلهٔ هشدار: " + Fa.d(50) + " متر", W - T.dp(20), y + T.dp(18), body); y += T.dp(24);
        place(new Slider(ctx, 20, 200, 10, 50, 50, false), T.dpi(12), (int) y, W - T.dpi(24), 0);
        Progress pr = new Progress(ctx, 8); pr.set(0.62f); place(pr, T.dpi(20), (int) y + T.dpi(8), W - T.dpi(40), 0);
        note(Icons.DANGER, T.ORANGE, "اطلاعات راهنماست؛ قبل از برنامه از هلال احمر بپرسید.");
        y += T.dp(12);
        float bw = (W - T.dp(42)) / 2f;
        button("ذخیره", 2, W - T.dp(16) - bw, y, bw); button("انصراف", 0, T.dp(16), y, bw); y += T.dp(56);
        button("حذف برنامه", 3, W - T.dp(16) - bw, y, bw); button("بعداً", 4, T.dp(16), y, bw); y += T.dp(56);
        BottomNav nav = new BottomNav(ctx); nav.select(4);
        place(nav, 0, H - T.dpi(80), W, 0);
        return b;
    }
    static Bitmap screen2(String name) {
        int H = T.dpi(1500);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); c = new Canvas(b);
        c.drawColor(T.BG);
        // tool tiles
        float tw = (W - T.dp(36)) / 2f, th = T.dp(104);
        String[][] tiles = {{"قله‌های ایران", "ارتفاع، مسیر، پناهگاه"}, {"برنامهٔ تمرین", "آمادگی برای قلهٔ هدف"}};
        int[] ic = {Icons.PEAK, Icons.BOOT};
        for (int i = 0; i < 2; i++) {
            float r = W - T.dp(14) - i * (tw + T.dp(8)), l = r - tw, t = T.dp(16);
            Chamfer ch = new Chamfer(T.SURF, T.INK2, 1, T.R_L); ch.setBounds((int) l, (int) t, (int) r, (int) (t + th)); ch.draw(c);
            Icons.draw(c, ic[i], r - T.dp(29), t + T.dp(29), T.dp(30), T.SAND, 1.7f);
            textR(tiles[i][0], r - T.dp(14), t + T.dp(70), P(T.FS_ROW, T.TEXT, T.MED));
            textR(tiles[i][1], r - T.dp(14), t + T.dp(90), P(T.FS_LABEL, T.MUTED, T.REG));
        }
        y = T.dp(130);
        // chips
        float x = W - T.dp(16);
        String[] chips = {"همه", "چشمه", "پناهگاه", "خطر"};
        for (int i = 0; i < chips.length; i++) {
            Paint tp = P(T.FS_SMALL, i == 0 ? T.ON_ACCENT : T.SAND, T.MED);
            float w = tp.measureText(chips[i]) + T.dp(24);
            Chamfer ch = new Chamfer(i == 0 ? T.SAND : 0, i == 0 ? 0 : T.INK2, i == 0 ? 0 : 1, T.R_S); ch.setBounds((int) (x - w), (int) y, (int) x, (int) (y + T.dp(40))); ch.draw(c);
            textR(chips[i], x - T.dp(12), y + T.dp(25), tp); x -= w + T.dp(6);
        }
        y += T.dp(52);
        // dialog mock
        float dl = T.dp(18), dr = W - T.dp(18), dt = y, dh = T.dp(170);
        DialogBg dbg = new DialogBg(); dbg.setBounds((int) dl, (int) dt, (int) dr, (int) (dt + dh)); dbg.draw(c);
        c.drawRect(dr - T.dp(23), dt + T.dp(24), dr - T.dp(20), dt + T.dp(42), T.fill(T.ORANGE));
        textR("پاک کردن حافظهٔ مرور", dr - T.dp(33), dt + T.dp(40), P(T.FS_H1, T.TEXT, T.BOLD));
        textR("کاشی‌های ذخیره‌شده هنگام مرور پاک می‌شوند.", dr - T.dp(20), dt + T.dp(78), P(T.FS_BODY, T.TEXT, T.REG));
        button("پاک کن", 3, dl + T.dp(20) + T.dp(96), dt + T.dp(104), T.dp(110)); button("انصراف", 4, dl + T.dp(14), dt + T.dp(104), T.dp(96));
        y = dt + dh + T.dp(10);
        // snack mock
        Chamfer sn = new Chamfer(T.LIGHT ? T.TEXT : T.SURF, T.LIGHT ? 0 : T.INK2, T.LIGHT ? 0 : 1, T.R_L);
        sn.setBounds(T.dpi(16), (int) y, W - T.dpi(16), (int) (y + T.dp(48))); sn.draw(c);
        c.drawRect(W - T.dp(32), y + T.dp(15), W - T.dp(29), y + T.dp(33), T.fill(T.ORANGE));
        textR("مسیر در دفترچه ذخیره شد", W - T.dp(42), y + T.dp(30), P(T.FS_BODY, T.LIGHT ? T.BG : T.TEXT, T.MED));
        y += T.dp(60);
        // compass + sun arc side by side
        CompassView cv = new CompassView(ctx); cv.set(37, 120, Float.NaN, "۱٫۲ کیلومتر");
        place(cv, T.dpi(40), (int) y, W - T.dpi(80), 0);
        y += T.dp(10);
        SunArcView sa = new SunArcView(ctx); sa.set(5.9 * 60, 6.4 * 60, 17.0 * 60, 17.5 * 60, 10.5 * 60);
        place(sa, T.dpi(16), (int) y + T.dpi(8), W - T.dpi(32), 0);
        AltLadder al = new AltLadder(ctx); al.set(5610, Arrays.asList("بارگاه سوم", "گوسفندسرا"), Arrays.asList(4220.0, 3020.0));
        place(al, T.dpi(16), (int) y + T.dpi(8), W - T.dpi(32), 0);
        y += T.dp(10);
        BarChart bc = new BarChart(ctx);
        double[] v = {12, 0, 34, 22, 8, 41, 18, 27, 0, 15, 30, 9}; String[] lab = new String[12], vl = new String[12];
        for (int i = 0; i < 12; i++) { lab[i] = Jalali.MONTHS[i].substring(0, Math.min(3, Jalali.MONTHS[i].length())); vl[i] = Fa.d((long) v[i]); }
        bc.set(v, lab, vl, 5);
        place(bc, T.dpi(12), (int) y, W - T.dpi(24), 0);
        DifficultyView dv = new DifficultyView(ctx, 3); place(dv, T.dpi(20), (int) y + T.dpi(6), W - T.dpi(40), 0);
        // icon sheet
        y += T.dp(8);
        int per = 13; float cell = (W - T.dp(16)) / per;
        for (int i = 0; i < 52; i++) {
            int rr = i / per, cc = i % per;
            Icons.draw(c, i, W - T.dp(8) - (cc + 0.5f) * cell, y + rr * T.dp(36) + T.dp(18), T.dp(22), i == Icons.SOS || i == Icons.DANGER ? T.RED : T.SAND, 1.6f);
        }
        y += 4 * T.dp(36) + T.dp(8);
        HoldButton hb = new HoldButton(ctx, 3000, T.RED, "SOS", "۳ ثانیه نگه دارید");
        place(hb, W / 2 - T.dpi(80), (int) y, T.dpi(160), T.dpi(160));
        return b;
    }
    public static void main(String[] a) throws Exception {
        Context.density = D;
        T.REG = Typeface.load("/workspace/work/radpa/assets/fonts/Vazirmatn-Regular.ttf");
        T.MED = Typeface.load("/workspace/work/radpa/assets/fonts/Vazirmatn-Medium.ttf");
        T.BOLD = Typeface.load("/workspace/work/radpa/assets/fonts/Vazirmatn-Bold.ttf");
        T.density = D;
        String out = a.length > 0 ? a[0] : ".";
        Object[][] combos = {{T.MODE_DARK, false, "dark"}, {T.MODE_LIGHT, false, "light"}, {T.MODE_DARK, true, "hc-dark"}, {T.MODE_LIGHT, true, "hc-light"}};
        for (Object[] k : combos) {
            T.setTheme(ctx, (Integer) k[0], (Boolean) k[1]);
            ContourDrawable.clearCache();
            ImageIO.write(screen1((String) k[2]).img, "png", new File(out, "s1-" + k[2] + ".png"));
            ImageIO.write(screen2((String) k[2]).img, "png", new File(out, "s2-" + k[2] + ".png"));
            System.out.println("rendered " + k[2] + " BG=" + Integer.toHexString(T.BG));
        }
        // auto mode follows system uiMode
        Context.uiMode = 0x11; T.setTheme(ctx, T.MODE_AUTO, false); System.out.println("auto+system light -> LIGHT=" + T.LIGHT);
        Context.uiMode = 0x21; T.apply(ctx); System.out.println("auto+system dark -> LIGHT=" + T.LIGHT);
    }
}

package com.sivr.radpa;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/** About: version, credits & licences (OSM, OpenTopoMap, SRTM, Open-Meteo, Wikipedia, Vazirmatn OFL), privacy, disclaimer. */
public class AboutActivity extends BaseAct {
    static final String[][] CREDITS = {
            {"دادهٔ نقشه: OpenStreetMap", "© OpenStreetMap contributors · مجوز ODbL", "https://www.openstreetmap.org/copyright"},
            {"سبک نقشهٔ توپو: OpenTopoMap", "© OpenTopoMap · CC-BY-SA؛ دادهٔ ارتفاعی SRTM", "https://opentopomap.org/about"},
            {"پیش‌بینی هوا: Open-Meteo", "Open-Meteo.com · مجوز CC BY ۴٫۰", "https://open-meteo.com/en/license"},
            {"قلم وزیرمتن", "© صابر راستی‌کردار · مجوز SIL Open Font License ۱٫۱", "https://github.com/rastikerdar/vazirmatn"},
            {"کتابخانهٔ قله‌ها", "ویکی‌پدیا (CC BY-SA)، OpenStreetMap (ODbL)، ویکی‌داده (CC0)", "https://fa.wikipedia.org/"},
    };
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String ver = BuildInfo.VERSION_NAME;
        long code = BuildInfo.VERSION_CODE;
        try { android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0); ver = pi.versionName; code = pi.getLongVersionCode(); } catch (Exception ignored) {}
        LinearLayout body = scaffold("دربارهٔ ردپا", "نسخهٔ " + Fa.d(ver.replace('.', '٫')) + " (" + Fa.d(code) + ") · فاز ۳ · پوسته‌های روز و شب", 1405);
        TextView intro = Ui.body(this, "ردپا دفترچهٔ کوهنوردی آفلاین و فارسی است: نقشهٔ توپوگرافی، ثبت مسیر، دفترچه، ابزارهای کوه، کتابخانهٔ قله‌های ایران، برنامهٔ تمرین، هزینه‌ها و ایمنی.");
        intro.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(4));
        body.addView(intro);
        body.addView(Ui.section(this, "منابع و مجوزها"));
        for (String[] c : CREDITS) {
            LinearLayout r = Ui.listRow(this, Icons.BOOK, c[0], c[1], null);
            r.setOnClickListener(v -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(c[2]))); } catch (Exception e) { Ui.toast(this, "مرورگری پیدا نشد"); } });
            body.addView(r);
            body.addView(Ui.hair(this));
        }
        body.addView(Ui.section(this, "حریم خصوصی"));
        TextView pv = Ui.muted(this, "بدون حساب کاربری و بدون آمار یا تبلیغات. مسیرها، عکس‌ها، مخاطبان و هزینه‌ها فقط روی گوشی شما ذخیره می‌شوند. اینترنت فقط برای دریافت کاشی‌های نقشه و پیش‌بینی هوا استفاده می‌شود (مختصات تقریبی مکانِ پیش‌بینی به Open-Meteo فرستاده می‌شود). پیامک‌های ایمنی فقط به مخاطبانی که خودتان انتخاب کرده‌اید می‌روند.");
        pv.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(4));
        body.addView(pv);
        body.addView(Ui.section(this, "هشدار"));
        body.addView(Ui.note(this, Icons.DANGER, T.ORANGE, "ردپا جایگزین تجربه، نقشهٔ کاغذی، قطب‌نما و آموزش ایمنی کوهستان نیست. اطلاعات قله‌ها و هوا راهنماست؛ پیش از برنامه از منابع محلی و هلال احمر بپرسید. اضطرار: ۱۱۲ · اورژانس: ۱۱۵."), Ui.lpm(-1, -2, 16, 6, 16, 6));
        TextView ob = Ui.button(this, "نمایش دوبارهٔ راهنمای شروع", Ui.BTN_OUTLINE);
        ob.setOnClickListener(v -> startActivity(new Intent(this, OnboardingActivity.class)));
        body.addView(ob, Ui.lpm(-1, -2, 16, 14, 16, 4));
        TextView pk = Ui.muted(this, "com.sivr.radpa · Android ۸ به بالا · ساخته‌شده بدون کتابخانهٔ جانبی");
        pk.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(10));
        body.addView(pk);
    }
}

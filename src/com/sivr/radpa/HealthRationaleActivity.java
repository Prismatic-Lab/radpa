package com.sivr.radpa;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/** Privacy policy / permission rationale required by Health Connect (ACTION_SHOW_PERMISSIONS_RATIONALE and VIEW_PERMISSION_USAGE). */
public class HealthRationaleActivity extends BaseAct {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("ردپا و داده‌های سلامت", "چرا ردپا به Health Connect دسترسی می‌خواهد", 5151);
        String[] ps = {
                "• خواندن «قدم‌ها»، «ضربان قلب» و «مسافت» فقط برای بازهٔ زمانی هر برنامهٔ ثبت‌شده، تا در صفحهٔ آن برنامه در دفترچه نمایش داده شود.",
                "• نوشتن «فعالیت ورزشی» فقط وقتی خودتان بزنید (یا ثبت خودکار را روشن کنید): هر برنامه به‌صورت یک جلسهٔ «کوهپیمایی» با زمان شروع و پایان ذخیره می‌شود.",
                "• هیچ دادهٔ سلامتی از گوشی خارج نمی‌شود: ردپا سرور ندارد، تبلیغات ندارد و داده‌ها را با کسی به اشتراک نمی‌گذارد. همه‌چیز در پایگاه دادهٔ محلی برنامه می‌ماند.",
                "• هر زمان بخواهید می‌توانید از تنظیمات Health Connect مجوزهای ردپا را لغو کنید؛ داده‌های قبلاً خوانده‌شده با حذف برنامه از دفترچه پاک می‌شوند."};
        for (String p : ps) { TextView t = Ui.body(this, p); t.setPadding(T.dpi(20), T.dpi(8), T.dpi(20), T.dpi(4)); body.addView(t); }
    }
}

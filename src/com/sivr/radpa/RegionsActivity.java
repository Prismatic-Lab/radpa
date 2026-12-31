package com.sivr.radpa;

import android.database.Cursor;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.map.DownloadService;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/** Offline regions: progress, pause/resume, delete. */
public class RegionsActivity extends BaseAct {
    private LinearLayout list;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("مناطق آفلاین", "نقشه‌های دانلودشده برای استفاده بدون اینترنت", 1717);
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(16), T.dpi(8), T.dpi(16), T.dpi(8));
        TextView pause = Ui.button(this, "توقف همه", Ui.BTN_OUTLINE);
        pause.setOnClickListener(v -> { DownloadService.pauseAll(this); reload(); });
        TextView resume = Ui.button(this, "ادامهٔ دانلودها", Ui.BTN_FILL);
        resume.setOnClickListener(v -> {
            Db.get(this).execSQL("UPDATE regions SET status='queued' WHERE status IN ('paused','partial')");
            DownloadService.start(this); reload();
        });
        r.addView(resume, Ui.lpw(1)); r.addView(Ui.space(this, 1), new LinearLayout.LayoutParams(T.dpi(10), 1)); r.addView(pause, Ui.lpw(1));
        body.addView(r);
        TextView hint = Ui.muted(this, "برای افزودن منطقه: نقشه ← دکمهٔ دانلود. دانلود با سرعت محدود انجام می‌شود تا به سرورهای داوطلبانهٔ نقشه فشار نیاید.");
        hint.setPadding(T.dpi(20), 0, T.dpi(20), T.dpi(8));
        body.addView(hint);
        body.addView(Ui.hair(this));
        list = Ui.col(this);
        body.addView(list);
        reload();
    }
    private void reload() {
        list.removeAllViews();
        try (Cursor c = Db.get(this).rawQuery("SELECT id,name,zmin,zmax,total,done,failed,bytes,status FROM regions ORDER BY id DESC", null)) {
            if (c.getCount() == 0) { TextView e = Ui.muted(this, "هنوز منطقه‌ای دانلود نشده است."); e.setPadding(T.dpi(20), T.dpi(20), T.dpi(20), T.dpi(20)); list.addView(e); }
            while (c.moveToNext()) {
                long id = c.getLong(0); String nm = c.getString(1); long total = c.getLong(4), done = c.getLong(5), failed = c.getLong(6), bytes = c.getLong(7);
                String st = c.getString(8);
                String sts = "done".equals(st) ? "کامل" : "running".equals(st) ? "در حال دانلود" : "queued".equals(st) ? "در صف" : "paused".equals(st) ? "متوقف" : "partial".equals(st) ? "ناقص (" + Fa.grp(failed) + " خطا)" : st;
                int pct = total > 0 ? (int) (done * 100 / total) : 0;
                String sub = "بزرگ‌نمایی " + Fa.d(c.getInt(2)) + "–" + Fa.d(c.getInt(3)) + " · " + Fa.grp(done) + "/" + Fa.grp(total) + " کاشی (" + Fa.d(pct) + "٪) · " +
                        Fa.num(bytes / 1048576.0, 1) + " مگابایت · " + sts;
                LinearLayout row = Ui.listRow(this, "done".equals(st) ? Icons.CHECK : Icons.DOWNLOAD, c.getString(1), sub, null);
                row.setOnClickListener(v -> Ui.confirm(this, "حذف منطقه", "منطقهٔ «" + nm + "» و کاشی‌های اختصاصی آن حذف شوند؟", "!حذف", () -> {
                    if (DownloadService.currentRegion == id) DownloadService.pauseAll(this);
                    new Thread(() -> { DownloadService.deleteRegion(this, id); runOnUiThread(this::reload); }).start();
                }));
                list.addView(row);
                list.addView(Ui.hair(this));
            }
        }
    }
    @Override protected void onResume() { super.onResume(); DownloadService.onProgress = this::reload; reload(); }
    @Override protected void onPause() { super.onPause(); DownloadService.onProgress = null; }
}

package com.sivr.radpa;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/** Imported GPX routes: follow / stop following / delete / import. */
public class RoutesActivity extends BaseAct {
    private LinearLayout list;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("مسیرها", "مسیر GPX را دنبال کنید؛ هنگام ثبت، خروج از مسیر هشدار داده می‌شود", 4242);
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(16), T.dpi(8), T.dpi(16), T.dpi(8));
        TextView imp = Ui.button(this, "وارد کردن GPX", Ui.BTN_ACCENT);
        imp.setOnClickListener(v -> MoreScreen.openGpx(this));
        TextView stop = Ui.button(this, "توقف دنبال کردن", Ui.BTN_OUTLINE);
        stop.setOnClickListener(v -> { Prefs.put(Prefs.ROUTE, 0L); RecordService.routeChanged(this); RecState.offRoute = Double.NaN; RecState.remaining = Double.NaN; RecState.routeId = 0; reload(); });
        r.addView(imp, Ui.lpw(1)); r.addView(Ui.space(this, 1), new LinearLayout.LayoutParams(T.dpi(10), 1)); r.addView(stop, Ui.lpw(1));
        body.addView(r);
        body.addView(Ui.hair(this));
        list = Ui.col(this);
        body.addView(list);
        reload();
    }
    private void reload() {
        list.removeAllViews();
        long active = Prefs.l(Prefs.ROUTE, 0);
        try (Cursor c = Db.get(this).rawQuery("SELECT id,name,length_m,ascent_m,n_points FROM routes ORDER BY id DESC", null)) {
            if (c.getCount() == 0) { TextView e = Ui.muted(this, "هنوز مسیری وارد نشده. فایل GPX را از اینجا یا با «باز کردن با ردپا» از تلگرام/فایل‌منیجر وارد کنید."); e.setPadding(T.dpi(20), T.dpi(20), T.dpi(20), T.dpi(20)); list.addView(e); }
            while (c.moveToNext()) {
                long id = c.getLong(0);
                String sub = Fa.km(c.getDouble(2)) + " کم · صعود ~" + Fa.grp(Math.round(c.getDouble(3))) + " م" + (id == active ? " · در حال دنبال کردن" : "");
                LinearLayout row = Ui.listRow(this, id == active ? Icons.FLAG : Icons.ROUTE, c.getString(1), sub, null);
                row.setOnClickListener(v -> Ui.dialog(this, c2(id), Ui.body(this, "این مسیر را روی نقشه دنبال می‌کنید یا حذف شود؟"),
                        "دنبال کردن", (Ui.Act) d -> {
                            d.dismiss();
                            startActivity(new Intent(this, MainActivity.class).putExtra("follow_route", id).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP));
                            finish();
                        },
                        "!حذف", (Ui.Act) d -> {
                            d.dismiss();
                            Db.get(this).delete("route_points", "route_id=?", new String[]{"" + id});
                            Db.get(this).delete("waypoints", "route_id=?", new String[]{"" + id});
                            Db.get(this).delete("routes", "id=?", new String[]{"" + id});
                            if (Prefs.l(Prefs.ROUTE, 0) == id) { Prefs.put(Prefs.ROUTE, 0L); RecordService.routeChanged(this); }
                            reload();
                        }));
                if (id == active) row.setBackgroundColor(T.alpha(T.GLACIER, 0.06f));
                list.addView(row);
                list.addView(Ui.hair(this));
            }
        }
    }
    private String c2(long id) {
        try (Cursor c = Db.get(this).rawQuery("SELECT name FROM routes WHERE id=?", new String[]{"" + id})) { return c.moveToFirst() ? c.getString(0) : "مسیر"; }
    }
}

package com.sivr.radpa;

import android.content.ClipData;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Geo;
import com.sivr.radpa.core.WptKind;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Waypoint manager: list by type with live distance/bearing, add at current position, GPX import/export. */
public class WaypointsActivity extends BaseAct implements LocationHub.Listener {
    private LinearLayout list, filters;
    private String filter; // null = all
    private final List<Object[]> rows = new ArrayList<>(); // {Db.Wpt, TextView sub}
    private boolean sortByDist = true;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("نقاط نشانه", "چشمه، پناهگاه، جای کمپ، خطر و دید — با فاصله و جهت از شما", 3131);
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(16), T.dpi(8), T.dpi(16), T.dpi(4));
        TextView add = Ui.button(this, "+ نقطه در موقعیت فعلی", Ui.BTN_FILL);
        add.setOnClickListener(v -> addHere());
        r.addView(add, Ui.lpw(1));
        body.addView(r);
        LinearLayout r2 = Ui.row(this);
        r2.setPadding(T.dpi(16), T.dpi(4), T.dpi(16), T.dpi(4));
        TextView imp = Ui.button(this, "وارد کردن GPX", Ui.BTN_OUTLINE);
        imp.setOnClickListener(v -> importGpx());
        TextView exp = Ui.button(this, "خروجی GPX", Ui.BTN_OUTLINE);
        exp.setOnClickListener(v -> exportGpx());
        r2.addView(imp, Ui.lpw(1)); r2.addView(Ui.space(this, 1), new LinearLayout.LayoutParams(T.dpi(10), 1)); r2.addView(exp, Ui.lpw(1));
        body.addView(r2);
        HorizontalScrollView hs = new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false);
        filters = Ui.row(this);
        filters.setPadding(T.dpi(14), T.dpi(10), T.dpi(14), T.dpi(8));
        hs.addView(filters);
        body.addView(hs);
        body.addView(Ui.hair(this));
        list = Ui.col(this);
        body.addView(list);
        buildFilters();
        reload();
    }
    private void buildFilters() {
        filters.removeAllViews();
        for (int i = -1; i < WptKind.IDS.length; i++) {
            final String k = i < 0 ? null : WptKind.IDS[i];
            boolean sel = (k == null && filter == null) || (k != null && k.equals(filter));
            LinearLayout c = Ui.chip(this, k == null ? "همه" : WptKind.fa(k), sel, k == null ? -1 : Icons.wpt(k), k == null ? 0 : Icons.wptColor(k));
            c.setOnClickListener(v -> { filter = k; buildFilters(); reload(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.setMargins(T.dpi(3), 0, T.dpi(3), 0);
            filters.addView(c, lp);
        }
    }
    private void reload() {
        list.removeAllViews(); rows.clear();
        List<Db.Wpt> ws = filter == null ? Db.wpts(Db.get(this), null, null)
                : filter.equals("other") ? Db.wpts(Db.get(this), "kind IS NULL OR kind NOT IN ('spring','shelter','camp','danger','view')", null)
                : Db.wpts(Db.get(this), "kind=?", new String[]{filter});
        Location me = LocationHub.get(this).last();
        if (me != null && sortByDist) {
            final double la = me.getLatitude(), lo = me.getLongitude();
            Collections.sort(ws, (x, y) -> Double.compare(Geo.dist(la, lo, x.lat, x.lon), Geo.dist(la, lo, y.lat, y.lon)));
        }
        if (ws.isEmpty()) {
            TextView e = Ui.muted(this, "نقطه‌ای نیست. روی نقشه انگشت را نگه دارید، یا «نقطه در موقعیت فعلی» را بزنید. نقاط GPX وارداتی هم اینجا دیده می‌شوند.");
            e.setPadding(T.dpi(20), T.dpi(20), T.dpi(20), T.dpi(20));
            list.addView(e);
        }
        for (Db.Wpt w : ws) {
            View2 v = row(w, me);
            list.addView(v.row);
            list.addView(Ui.hair(this));
            rows.add(new Object[]{w, v.sub});
        }
    }
    private static final class View2 { LinearLayout row; TextView sub; }
    private View2 row(Db.Wpt w, Location me) {
        View2 r = new View2();
        LinearLayout row = Ui.row(this);
        row.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(10));
        row.setMinimumHeight(T.dpi(64));
        FrameIcon fi = new FrameIcon(w.kind);
        row.addView(fi.v, Ui.lpm(T.dpi(40), T.dpi(40), 12, 0, 0, 0));
        LinearLayout tx = Ui.col(this);
        tx.addView(Ui.text(this, w.name == null ? WptKind.fa(w.kind) : w.name, T.FS_ROW, T.TEXT, T.MED));
        r.sub = Ui.muted(this, sub(w, me));
        tx.addView(r.sub);
        row.addView(tx, Ui.lpw(1));
        if (w.photo != null && new File(w.photo).exists()) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP); iv.setBackground(new Chamfer(T.SURF, T.INK2, 1, T.R_S)); iv.setClipToOutline(true);
            iv.setImageBitmap(BitmapFactory.decodeFile(Waypoints.thumb(w.photo)));
            row.addView(iv, Ui.lpm(T.dpi(44), T.dpi(44), 0, 0, 8, 0));
        }
        Ui.rippleRow(row);
        row.setOnClickListener(v -> Waypoints.detail(this, w, this::reload));
        r.row = row;
        return r;
    }
    private final class FrameIcon {
        final IconView v;
        FrameIcon(String kind) {
            v = new IconView(WaypointsActivity.this, Icons.wpt(kind), Icons.wptColor(kind));
            v.setPadding(T.dpi(8), T.dpi(8), T.dpi(8), T.dpi(8));
            v.setBackground(new Chamfer(T.SURF, T.INK2, 1, T.R_S));
        }
    }
    private String sub(Db.Wpt w, Location me) {
        StringBuilder s = new StringBuilder(WptKind.fa(w.kind));
        String db = Waypoints.distBearing(me, w.lat, w.lon);
        if (db != null) s.append(" · ").append(db);
        if (!Double.isNaN(w.ele)) s.append(" · ").append(Fa.grp(Math.round(w.ele))).append(" م");
        if (w.tripId > 0) s.append(" · برنامهٔ ثبت‌شده"); else if (w.routeId > 0) s.append(" · از مسیر وارداتی");
        return s.toString();
    }
    private void addHere() {
        a(() -> {
            LocationHub.get(this).freshFix(15000, l -> {
                if (l == null) { Ui.toast(this, "موقعیتی در دسترس نیست؛ بیرون بروید یا GPS را روشن کنید"); return; }
                if (l.getAccuracy() > 50) Ui.toast(this, "دقت GPS پایین است (±" + Fa.grp(Math.round(l.getAccuracy())) + " م)");
                Waypoints.edit(this, null, l.getLatitude(), l.getLongitude(), l.hasAltitude() ? l.getAltitude() : Double.NaN, id -> reload());
            });
            Ui.toast(this, "در حال گرفتن موقعیت…");
        });
    }
    private void a(Runnable r) {
        withPerms(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, r, () -> Ui.toast(this, "مجوز موقعیت لازم است"));
    }
    private void importGpx() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/gpx+xml", "application/xml", "text/xml", "application/octet-stream", "text/plain"});
        startForResult(i, (code, data) -> {
            if (code != RESULT_OK || data == null || data.getData() == null) return;
            Uri u = data.getData();
            new Thread(() -> {
                int n = Waypoints.importGpx(this, u);
                runOnUiThread(() -> { Ui.toast(this, n < 0 ? "خطا در خواندن فایل" : n == 0 ? "نقطهٔ نشانه‌ای (wpt) در فایل نبود" : Fa.d(n) + " نقطه وارد شد"); reload(); });
            }).start();
        });
    }
    private void exportGpx() {
        List<Db.Wpt> ws = new ArrayList<>();
        for (Object[] o : rows) ws.add((Db.Wpt) o[0]);
        if (ws.isEmpty()) { Ui.toast(this, "نقطه‌ای برای خروجی نیست"); return; }
        try {
            File f = Waypoints.exportGpx(this, ws);
            Uri u = Provider.uri(f);
            Intent s = new Intent(Intent.ACTION_SEND).setType("application/gpx+xml").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            s.setClipData(ClipData.newRawUri("gpx", u));
            startActivity(Intent.createChooser(s, Fa.d(ws.size()) + " نقطهٔ نشانه"));
        } catch (Exception e) { Ui.toast(this, "ساخت فایل ممکن نشد"); }
    }
    @Override protected void onResume() {
        super.onResume();
        LocationHub h = LocationHub.get(this);
        h.addListener(this);
        if (h.hasPermission()) h.acquire("wpts");
    }
    @Override protected void onPause() { super.onPause(); LocationHub h = LocationHub.get(this); h.removeListener(this); h.release("wpts"); }
    private long lastUpd;
    @Override public void onFix(Location l) {
        long now = System.currentTimeMillis();
        if (now - lastUpd < 2000) return;
        lastUpd = now;
        for (Object[] o : rows) ((TextView) o[1]).setText(sub((Db.Wpt) o[0], l));
    }
}

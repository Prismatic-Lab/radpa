package com.sivr.radpa;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Intent;
import android.location.Location;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Geo;
import com.sivr.radpa.core.Pt;
import com.sivr.radpa.core.TileMath;
import com.sivr.radpa.map.DownloadService;
import com.sivr.radpa.map.MapView;
import com.sivr.radpa.map.TileSource;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Segmented;
import com.sivr.radpa.ui.Slider;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Toggle;
import com.sivr.radpa.ui.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MapScreen extends Screen implements LocationHub.Listener, LocationHub.HeadingListener, RecState.Listener {
    private final MapView map;
    private final TextView strip;
    private final IconView locate;
    private LinearLayout regionPanel;
    private double[] rLat, rLon, rCum;
    private boolean shown;
    /** Hand-off: waypoint id to centre on when the map is next shown. */
    public static long focusWpt;
    /** Phase 3: a library peak / shelter to show (not stored as a waypoint) */
    public static Pt focusPt;

    public MapScreen(MainActivity a) {
        super(a);
        map = new MapView(a);
        map.setSource(TileSource.current());
        map.setNight(Prefs.b("map_night", false));
        double lat = Prefs.dbl(Prefs.MAP_LAT, 35.95), lon = Prefs.dbl(Prefs.MAP_LON, 52.11), z = Prefs.dbl(Prefs.MAP_Z, 11);
        map.center(lat, lon, z);
        map.bottomInset = T.dp(22);
        addView(map, new FrameLayout.LayoutParams(-1, -1));
        map.setListener(new MapView.Listener() {
            @Override public void onUserMove() { updateLocateIcon(); }
            @Override public void onLongPress(double la, double lo) { pointSheet(la, lo); }
            @Override public void onViewChanged() { if (regionPanel != null) updateRegionStats(); }
        });

        strip = Ui.text(a, "", T.FS_SMALL, T.TEXT, T.MED);
        strip.setBackground(new Chamfer(T.alpha(T.BG, 0.9f), T.INK2, 1, T.R_S));
        strip.setPadding(T.dpi(12), T.dpi(8), T.dpi(12), T.dpi(8));
        strip.setVisibility(GONE);
        FrameLayout.LayoutParams sp = Ui.flp(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        sp.topMargin = T.dpi(14);
        addView(strip, sp);

        LinearLayout topCol = Ui.col(a);
        topCol.addView(ctl(Icons.LAYERS, v -> layers()));
        topCol.addView(ctl(Icons.ROUTE, v -> a.startActivity(new Intent(a, RoutesActivity.class))));
        topCol.addView(ctl(Icons.DOWNLOAD, v -> startRegion()));
        FrameLayout.LayoutParams tp = Ui.flp(-2, -2, Gravity.TOP | Gravity.START);
        tp.topMargin = T.dpi(14); tp.setMarginStart(T.dpi(14));
        addView(topCol, tp);

        LinearLayout botCol = Ui.col(a);
        botCol.addView(ctl(Icons.PLUS, v -> map.zoomBy(1)));
        botCol.addView(ctl(Icons.MINUS, v -> map.zoomBy(-1)));
        locate = ctl(Icons.LOCATE, v -> onLocate());
        botCol.addView(locate);
        FrameLayout.LayoutParams bp = Ui.flp(-2, -2, Gravity.BOTTOM | Gravity.START);
        bp.bottomMargin = T.dpi(40); bp.setMarginStart(T.dpi(14));
        addView(botCol, bp);
        routeChanged(false);
    }
    private IconView ctl(int icon, OnClickListener l) {
        IconView v = Ui.iconButton(a, icon, T.SAND);
        v.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(T.dpi(48), T.dpi(48));
        p.bottomMargin = T.dpi(8);
        v.setLayoutParams(p);
        return v;
    }
    private void updateLocateIcon() {
        if (map.isHeadingUp()) locate.set(Icons.COMPASS, T.ORANGE);
        else locate.set(Icons.LOCATE, map.isFollow() ? T.ORANGE : T.SAND);
    }
    private void onLocate() {
        a.withPerms(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, () -> {
            LocationHub.get(a).acquire("map");
            if (!LocationHub.get(a).gpsEnabled()) Ui.toast(a, "GPS خاموش است؛ موقعیت مکانی گوشی را روشن کنید");
            if (!map.isFollow()) { map.setFollow(true); if (LocationHub.get(a).last() == null) Ui.toast(a, "در انتظار سیگنال GPS…"); }
            else if (!map.isHeadingUp()) { map.setHeadingUp(true); LocationHub.get(a).addHeadingListener(this); }
            else { map.setHeadingUp(false); }
            updateLocateIcon();
        }, () -> Ui.toast(a, "بدون مجوز موقعیت، نمایش مکان شما ممکن نیست"));
    }

    public void routeChanged(boolean zoomTo) {
        long id = Prefs.l(Prefs.ROUTE, 0);
        rLat = null;
        if (id <= 0) { map.setRoute(null); refreshWaypoints(); updateStrip(); return; }
        List<Pt> pts = Db.routePoints(Db.get(a), id);
        map.setRoute(pts);
        refreshWaypoints();
        if (pts.size() >= 2) {
            rLat = new double[pts.size()]; rLon = new double[pts.size()];
            for (int i = 0; i < pts.size(); i++) { rLat[i] = pts.get(i).lat; rLon[i] = pts.get(i).lon; }
            rCum = Geo.cumulative(rLat, rLon);
            if (zoomTo) fit(pts);
        } else if (zoomTo && !pts.isEmpty()) map.animateTo(pts.get(0).lat, pts.get(0).lon, 14);
        updateStrip();
    }
    /** Followed route's points + current trip's points + all standalone waypoints (Phase 2 manager). */
    public void refreshWaypoints() {
        List<Pt> w = new ArrayList<>();
        long rid = Prefs.l(Prefs.ROUTE, 0);
        if (rid > 0) w.addAll(Db.waypoints(Db.get(a), "route_id=?", new String[]{"" + rid}));
        if (RecState.status != RecState.IDLE && RecState.tripId > 0) w.addAll(Db.waypoints(Db.get(a), "trip_id=?", new String[]{"" + RecState.tripId}));
        w.addAll(Db.waypoints(Db.get(a), "route_id IS NULL AND trip_id IS NULL", null));
        map.setWaypoints(w);
    }
    private void fit(List<Pt> pts) {
        if (map.getWidth() == 0) { post(() -> fit(pts)); return; }
        double n = -90, s = 90, e = -180, w = 180;
        for (Pt p : pts) { n = Math.max(n, p.lat); s = Math.min(s, p.lat); e = Math.max(e, p.lon); w = Math.min(w, p.lon); }
        double spanX = Math.max(1e-6, TileMath.x(e) - TileMath.x(w)), spanY = Math.max(1e-6, TileMath.y(s) - TileMath.y(n));
        int W = Math.max(1, map.getWidth()), H = Math.max(1, map.getHeight());
        double z = Math.min(Math.log(W * 0.75 / (spanX * 256)) / Math.log(2), Math.log(H * 0.7 / (spanY * 256)) / Math.log(2));
        map.setFollow(false);
        map.animateTo((n + s) / 2, (e + w) / 2, Math.min(16, z));
        updateLocateIcon();
    }
    private void updateStrip() {
        StringBuilder b = new StringBuilder();
        if (RecState.status != RecState.IDLE) b.append(RecState.status == RecState.PAUSED ? "متوقف · " : "● ").append(Fa.km(RecState.stats.distance)).append(" کم · ↑ ")
                .append(Fa.grp(Math.round(RecState.stats.ascent))).append(" م");
        Location l = LocationHub.get(a).last();
        if (rLat != null) {
            double rem, off;
            if (RecState.status != RecState.IDLE && !Double.isNaN(RecState.remaining)) { rem = RecState.remaining; off = RecState.offRoute; }
            else if (l != null) { Geo.Proj p = Geo.toPolyline(l.getLatitude(), l.getLongitude(), rLat, rLon, rCum); rem = rCum[rCum.length - 1] - p.along; off = p.dist; }
            else { rem = rCum[rCum.length - 1]; off = Double.NaN; }
            if (b.length() > 0) b.append("   ");
            b.append("باقی‌مانده ").append(Fa.km(rem)).append(" کم");
            if (!Double.isNaN(off) && off > Prefs.i(Prefs.OFF_M, 50)) b.append(" · خارج از مسیر ").append(Fa.grp(Math.round(off))).append(" م");
        }
        strip.setText(b.toString());
        strip.setVisibility(b.length() == 0 || regionPanel != null ? GONE : VISIBLE);
        boolean off = RecState.offAlert;
        strip.setTextColor(off ? T.ORANGE : T.TEXT);
    }

    @Override public void onShow() {
        shown = true;
        LocationHub hub = LocationHub.get(a);
        hub.addListener(this);
        if (hub.hasPermission()) hub.acquire("map");
        if (map.isHeadingUp()) hub.addHeadingListener(this);
        map.setPosition(hub.last());
        map.setSource(TileSource.current());
        RecState.add(this);
        updateStrip();
        refreshWaypoints();
        if (focusWpt > 0) {
            Db.Wpt fw = Db.wpt(Db.get(a), focusWpt);
            focusWpt = 0;
            if (fw != null) {
                refreshWaypoints();
                if (fw.tripId > 0 || fw.routeId > 0) { List<Pt> w = new ArrayList<>(); w.add(fw.pt()); w.addAll(Db.waypoints(Db.get(a), "route_id IS NULL AND trip_id IS NULL", null)); map.setWaypoints(w); }
                map.setFollow(false); updateLocateIcon();
                post(() -> map.animateTo(fw.lat, fw.lon, Math.max(map.zoom(), 15)));
            }
        }
        if (focusPt != null) {
            Pt fp = focusPt; focusPt = null;
            List<Pt> w = new ArrayList<>(); w.add(fp); w.addAll(Db.waypoints(Db.get(a), "route_id IS NULL AND trip_id IS NULL", null));
            map.setWaypoints(w);
            map.setFollow(false); updateLocateIcon();
            post(() -> map.animateTo(fp.lat, fp.lon, Math.max(Math.min(map.zoom(), 14), 13)));
        }
        long vt = TripActivity.MapShow.trip;
        if (vt > 0) {
            TripActivity.MapShow.trip = 0;
            List<Pt> p = Db.points(Db.get(a), vt, 30);
            float[] la = new float[p.size()], lo = new float[p.size()];
            for (int i = 0; i < p.size(); i++) { la[i] = (float) p.get(i).lat; lo[i] = (float) p.get(i).lon; }
            map.setViewTrack(la, lo, p.size());
            map.setWaypoints(Db.waypoints(Db.get(a), "trip_id=?", new String[]{"" + vt}));
            if (p.size() > 1) post(() -> fit(p));
        }
    }
    @Override public void onHide() {
        shown = false;
        LocationHub hub = LocationHub.get(a);
        hub.removeListener(this); hub.release("map"); hub.removeHeadingListener(this);
        RecState.remove(this);
        saveView();
    }
    @Override public void onActResume() { if (shown) onShow(); }
    @Override public void onActPause() { if (shown) { LocationHub hub = LocationHub.get(a); hub.release("map"); hub.removeHeadingListener(this); saveView(); } }
    private void saveView() { Prefs.put(Prefs.MAP_LAT, map.lat()); Prefs.put(Prefs.MAP_LON, map.lon()); Prefs.put(Prefs.MAP_Z, map.zoom()); }
    @Override public void onFix(Location l) { map.setPosition(l); updateStrip(); }
    @Override public void onHeading(float deg) { map.setHeading(deg); }
    @Override public void onRecUpdate() { map.invalidate(); updateStrip(); }

    // ---- layers ----
    private void layers() {
        LinearLayout l = Ui.col(a);
        l.addView(Ui.label(a, "منبع نقشه"));
        String cur = Prefs.s(Prefs.MAP_SRC, "otm");
        Segmented seg = new Segmented(a, new String[]{"توپو", "OSM", "سفارشی"}, "osm".equals(cur) ? 1 : "custom".equals(cur) ? 2 : 0);
        l.addView(seg, Ui.lpm(-1, -2, 0, 6, 0, 10));
        EditText url = Ui.edit(a, "https://…/{z}/{x}/{y}.png", Prefs.s(Prefs.CUSTOM_URL, ""), false);
        url.setTextDirection(View.TEXT_DIRECTION_LTR);
        url.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        url.setTextSize(T.FS_SMALL);
        l.addView(Ui.muted(a, "قالب آدرس سفارشی ({z} {x} {y} و اختیاری {s}):"));
        l.addView(url, Ui.lpm(-1, -2, 0, 4, 0, 12));
        Toggle night = new Toggle(a, Prefs.b("map_night", false));
        l.addView(toggleRow("نقشهٔ شب (تیره)", night));
        if (T.LIGHT) { night.setEnabled(false); night.setAlpha(0.5f); l.addView(Ui.muted(a, "در پوستهٔ روشن، کاشی‌های نقشه بدون فیلتر نمایش داده می‌شوند؛ نقشهٔ شب فقط در پوستهٔ تیره اعمال می‌شود.")); }
        Toggle off = new Toggle(a, Prefs.b(Prefs.OFFLINE_ONLY, false));
        l.addView(toggleRow("فقط آفلاین (بدون مصرف اینترنت)", off));
        l.addView(Ui.muted(a, "OSM استاندارد فقط برای مرور است؛ طبق سیاست آن، دانلود انبوه منطقه فقط از OpenTopoMap یا منبع سفارشی انجام می‌شود."));
        Ui.dialog(a, "لایه‌های نقشه", l, "اعمال", (Ui.Act) d -> {
            String u = url.getText().toString().trim();
            int s = seg.get();
            if (s == 2 && !u.contains("{z}")) { Ui.toast(a, "آدرس سفارشی باید {z}، {x} و {y} داشته باشد"); return; }
            Prefs.put(Prefs.CUSTOM_URL, u);
            Prefs.put(Prefs.MAP_SRC, s == 1 ? "osm" : s == 2 ? "custom" : "otm");
            Prefs.put("map_night", night.isOn());
            Prefs.put(Prefs.OFFLINE_ONLY, off.isOn());
            map.setSource(TileSource.current());
            map.setNight(night.isOn());
            d.dismiss();
        }, "انصراف", null);
    }
    private View toggleRow(String label, Toggle t) {
        LinearLayout r = Ui.row(a);
        r.setPadding(0, T.dpi(6), 0, T.dpi(6));
        r.addView(Ui.body(a, label), Ui.lpw(1));
        r.addView(t);
        return r;
    }

    // ---- long-press point sheet ----
    private void pointSheet(double lat, double lon) {
        LinearLayout l = Ui.col(a);
        TextView c1 = Ui.text(a, Fa.d(String.format(Locale.US, "%.5f, %.5f", lat, lon)), T.FS_H1, T.TEXT, T.BOLD);
        l.addView(c1);
        l.addView(Ui.muted(a, Geo.dms(lat, true) + "  " + Geo.dms(lon, false)));
        Location me = LocationHub.get(a).last();
        if (me != null) {
            double d = Geo.dist(me.getLatitude(), me.getLongitude(), lat, lon);
            double br = Geo.bearing(me.getLatitude(), me.getLongitude(), lat, lon);
            l.addView(Ui.body(a, "فاصله از شما: " + (d >= 1000 ? Fa.km(d) + " کیلومتر" : Fa.grp(Math.round(d)) + " متر") + " · سمت " + Fa.grp(Math.round(br)) + "°"));
        }
        Ui.dialog(a, "نقطهٔ انتخاب‌شده", l, "ذخیره به‌عنوان نشانه", (Ui.Act) dlg -> {
            dlg.dismiss();
            Waypoints.edit(a, null, lat, lon, Double.NaN, id -> refreshWaypoints());
        }, "کپی مختصات", (Ui.Act) dlg -> {
            ClipboardManager cm = a.getSystemService(ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText("coords", String.format(Locale.US, "%.6f, %.6f", lat, lon)));
            Ui.toast(a, "کپی شد"); dlg.dismiss();
        });
    }

    // ---- region download ----
    private Slider zs; private TextView regionStats; private EditText regionName;
    private void startRegion() {
        if (regionPanel != null) return;
        TileSource src = TileSource.current();
        if (!src.allowBulk) {
            Ui.confirm(a, "دانلود از OSM مجاز نیست", "سیاست استفادهٔ OpenStreetMap دانلود انبوه کاشی‌ها را ممنوع می‌کند. منبع به OpenTopoMap (با خطوط تراز) تغییر کند؟", "تغییر به توپو", () -> {
                Prefs.put(Prefs.MAP_SRC, "otm"); map.setSource(TileSource.OTM); startRegion();
            });
            return;
        }
        map.setRegionMode(true);
        regionPanel = Ui.col(a);
        regionPanel.setBackground(new Chamfer(T.alpha(T.SURF, 0.97f), T.INK2, 1, T.R_L));
        regionPanel.setPadding(T.dpi(18), T.dpi(14), T.dpi(18), T.dpi(12));
        regionPanel.setClickable(true);
        regionPanel.addView(Ui.text(a, "دانلود منطقه برای استفادهٔ آفلاین", T.FS_H2, T.TEXT, T.BOLD));
        regionPanel.addView(Ui.muted(a, "نقشه را جابه‌جا و بزرگ‌نمایی کنید تا منطقه داخل کادر نارنجی قرار گیرد."));
        int cz = (int) Math.floor(map.zoom());
        int lo = Math.max(8, Math.min(cz, src.maxZoom - 2)), hi = Math.min(src.maxZoom, Math.max(lo + 2, 15));
        zs = new Slider(a, 6, src.maxZoom, 1, lo, hi, true);
        zs.setListener((s, l, h, u) -> updateRegionStats());
        regionPanel.addView(zs, Ui.lpm(-1, -2, 0, 6, 0, 0));
        regionStats = Ui.text(a, "", T.FS_SMALL, T.SAND, T.MED);
        regionPanel.addView(regionStats);
        regionName = Ui.edit(a, "نام منطقه (مثلاً دماوند – جبههٔ جنوبی)", "", false);
        regionPanel.addView(regionName, Ui.lpm(-1, -2, 0, 8, 0, 4));
        LinearLayout br = Ui.row(a);
        TextView go = Ui.button(a, "شروع دانلود", Ui.BTN_ACCENT);
        TextView cancel = Ui.button(a, "انصراف", Ui.BTN_GHOST);
        br.addView(go, Ui.lpw(1)); br.addView(cancel);
        regionPanel.addView(br, Ui.lpm(-1, -2, 0, 6, 0, 0));
        go.setOnClickListener(v -> doDownload());
        cancel.setOnClickListener(v -> endRegion());
        FrameLayout.LayoutParams p = Ui.flp(-1, -2, Gravity.BOTTOM);
        p.setMargins(T.dpi(10), 0, T.dpi(10), T.dpi(26));
        addView(regionPanel, p);
        updateRegionStats();
        updateStrip();
    }
    private long regionTiles() {
        double[] b = map.frameBounds();
        return TileMath.count(b[0], b[1], b[2], b[3], Math.round(zs.lo), Math.round(zs.hi));
    }
    private void updateRegionStats() {
        if (regionStats == null) return;
        long n = regionTiles();
        double mb = n * 0.026; // OpenTopoMap tiles average ~20–30 KB
        String s = "بزرگ‌نمایی " + Fa.grp(Math.round(zs.lo)) + " تا " + Fa.grp(Math.round(zs.hi)) + " · " + Fa.grp(n) + " کاشی · حدود " + Fa.num(mb, mb < 10 ? 1 : 0) + " مگابایت";
        if (n > 60000) s += "\nبیش از حد بزرگ است (حداکثر ۶۰٬۰۰۰ کاشی)؛ منطقه یا بزرگ‌نمایی را کم کنید.";
        regionStats.setText(s);
        regionStats.setTextColor(n > 60000 ? T.ORANGE : T.SAND);
    }
    private void doDownload() {
        long n = regionTiles();
        if (n > 60000) { Ui.toast(a, "منطقه بیش از حد بزرگ است"); return; }
        double[] b = map.frameBounds();
        TileSource src = TileSource.current();
        ContentValues v = new ContentValues();
        String nm = regionName.getText().toString().trim();
        v.put("name", nm.isEmpty() ? "منطقهٔ " + Fa.d(String.format(Locale.US, "%.2f، %.2f", (b[0] + b[1]) / 2, (b[2] + b[3]) / 2)) : nm);
        v.put("src", src.id); v.put("url", src.url);
        v.put("north", b[0]); v.put("south", b[1]); v.put("east", b[2]); v.put("west", b[3]);
        v.put("zmin", Math.round(zs.lo)); v.put("zmax", Math.round(zs.hi)); v.put("total", n); v.put("status", "queued"); v.put("created_ms", System.currentTimeMillis());
        Db.get(a).insert("regions", null, v);
        DownloadService.start(a);
        endRegion();
        Ui.toast(a, "دانلود شروع شد — پیشرفت در «بیشتر ← مناطق آفلاین»");
        a.startActivity(new Intent(a, RegionsActivity.class));
    }
    private void endRegion() {
        if (regionPanel != null) removeView(regionPanel);
        regionPanel = null; regionStats = null;
        map.setRegionMode(false);
        updateStrip();
    }
}

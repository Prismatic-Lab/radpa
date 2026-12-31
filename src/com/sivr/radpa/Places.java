package com.sivr.radpa;

import android.database.Cursor;
import android.location.Location;
import android.widget.LinearLayout;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Geo;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.core.WptKind;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

/** Location chooser shared by the sun and weather tools: current position, a waypoint, or a logbook trip's high point. */
public final class Places {
    private Places() {}
    public static final class Place {
        public String name; public double lat, lon, ele = Double.NaN;
        public Place(String n, double la, double lo, double e) { name = n; lat = la; lon = lo; ele = e; }
    }
    public interface Cb { void on(Place p); }
    /** Phase 3: a place handed over by another screen (peak library): extras name, lat, lon, ele */
    public static android.content.Intent put(android.content.Intent i, String name, double lat, double lon, double ele) {
        return i.putExtra("place_name", name).putExtra("place_lat", lat).putExtra("place_lon", lon).putExtra("place_ele", ele);
    }
    public static Place fromIntent(android.content.Intent i) {
        if (i == null || !i.hasExtra("place_lat")) return null;
        return new Place(i.getStringExtra("place_name"), i.getDoubleExtra("place_lat", 0), i.getDoubleExtra("place_lon", 0), i.getDoubleExtra("place_ele", Double.NaN));
    }

    public static void current(BaseAct a, Cb cb) {
        a.withPerms(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, () -> {
            Location last = LocationHub.get(a).bestLastKnown();
            if (last != null) cb.on(new Place("موقعیت فعلی", last.getLatitude(), last.getLongitude(), last.hasAltitude() ? last.getAltitude() : Double.NaN));
            LocationHub.get(a).freshFix(20000, l -> {
                if (l != null) cb.on(new Place("موقعیت فعلی", l.getLatitude(), l.getLongitude(), l.hasAltitude() ? l.getAltitude() : Double.NaN));
                else if (last == null) Ui.toast(a, "موقعیتی در دسترس نیست");
            });
        }, () -> Ui.toast(a, "مجوز موقعیت لازم است"));
    }
    public static void waypoint(BaseAct a, Cb cb) {
        List<Db.Wpt> ws = Db.wpts(Db.get(a), null, null);
        if (ws.isEmpty()) { Ui.toast(a, "نقطهٔ نشانه‌ای ندارید"); return; }
        Location me = LocationHub.get(a).last();
        if (me != null) { final double la = me.getLatitude(), lo = me.getLongitude(); Collections.sort(ws, (x, y) -> Double.compare(Geo.dist(la, lo, x.lat, x.lon), Geo.dist(la, lo, y.lat, y.lon))); }
        LinearLayout l = Ui.col(a);
        final android.app.Dialog[] dd = new android.app.Dialog[1];
        for (Db.Wpt w : ws) {
            String nm = w.name == null ? WptKind.fa(w.kind) : w.name;
            LinearLayout r = Ui.listRow(a, Icons.wpt(w.kind), nm, WptKind.fa(w.kind) + (Double.isNaN(w.ele) ? "" : " · " + Fa.grp(Math.round(w.ele)) + " م"), null);
            r.setPadding(T.dpi(4), T.dpi(8), T.dpi(4), T.dpi(8));
            r.setOnClickListener(v -> { dd[0].dismiss(); cb.on(new Place(nm, w.lat, w.lon, w.ele)); });
            l.addView(r);
        }
        dd[0] = Ui.dialog(a, "انتخاب نقطهٔ نشانه", l, "بستن", null);
    }
    public static void trip(BaseAct a, Cb cb) {
        List<Db.Trip> ts = Db.trips(Db.get(a));
        LinearLayout l = Ui.col(a);
        final android.app.Dialog[] dd = new android.app.Dialog[1];
        int off = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
        int n = 0;
        for (Db.Trip t : ts) {
            Place p = highPoint(a, t);
            if (p == null) continue;
            n++;
            LinearLayout r = Ui.listRow(a, Icons.PEAK, t.displayTitle(), Jalali.format(t.dateMs > 0 ? t.dateMs : t.startMs, off) + (Double.isNaN(p.ele) ? "" : " · " + Fa.grp(Math.round(p.ele)) + " م"), null);
            r.setPadding(T.dpi(4), T.dpi(8), T.dpi(4), T.dpi(8));
            r.setOnClickListener(v -> { dd[0].dismiss(); cb.on(p); });
            l.addView(r);
        }
        if (n == 0) { Ui.toast(a, "برنامهٔ ثبت‌شده با مسیر GPS در دفترچه نیست"); return; }
        dd[0] = Ui.dialog(a, "برنامه‌های دفترچه (بلندترین نقطه)", l, "بستن", null);
    }
    /** Highest recorded point of a trip (its summit), or its first point. */
    public static Place highPoint(BaseAct a, Db.Trip t) {
        try (Cursor c = Db.get(a).rawQuery("SELECT lat,lon,ele FROM trackpoints WHERE trip_id=? ORDER BY CASE WHEN ele IS NULL THEN 1 ELSE 0 END, ele DESC LIMIT 1", new String[]{"" + t.id})) {
            if (c.moveToFirst()) return new Place(t.displayTitle(), c.getDouble(0), c.getDouble(1), c.isNull(2) ? Double.NaN : c.getDouble(2));
        }
        return null;
    }
    /** Chooser dialog: current / waypoint / trip */
    public static void choose(BaseAct a, Cb cb) {
        LinearLayout l = Ui.col(a);
        final android.app.Dialog[] dd = new android.app.Dialog[1];
        LinearLayout r1 = Ui.listRow(a, Icons.LOCATE, "موقعیت فعلی", "از GPS", null);
        LinearLayout r2 = Ui.listRow(a, Icons.PIN, "نقطهٔ نشانه", "چشمه، پناهگاه، قله‌ای که علامت زده‌اید…", null);
        LinearLayout r3 = Ui.listRow(a, Icons.PEAK, "برنامهٔ دفترچه", "بلندترین نقطهٔ یک برنامهٔ ثبت‌شده", null);
        for (LinearLayout r : new LinearLayout[]{r1, r2, r3}) { r.setPadding(T.dpi(4), T.dpi(8), T.dpi(4), T.dpi(8)); l.addView(r); }
        r1.setOnClickListener(v -> { dd[0].dismiss(); current(a, cb); });
        r2.setOnClickListener(v -> { dd[0].dismiss(); waypoint(a, cb); });
        r3.setOnClickListener(v -> { dd[0].dismiss(); trip(a, cb); });
        dd[0] = Ui.dialog(a, "مکان", l, "بستن", null);
    }
}

package com.sivr.radpa;

import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.location.Location;
import android.net.Uri;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Geo;
import com.sivr.radpa.core.Gpx;
import com.sivr.radpa.core.Pt;
import com.sivr.radpa.core.WptKind;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.io.File;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Waypoint editor / detail dialogs shared by the map, the waypoint manager and the record screen. */
public final class Waypoints {
    private Waypoints() {}
    public interface Saved { void on(long id); }

    /** Kind picker: a row of chamfered chips with Radpa's own icons. */
    public static final class KindPicker extends LinearLayout {
        private int sel; private final List<LinearLayout> chips = new ArrayList<>();
        public KindPicker(BaseAct a, String kind) {
            super(a);
            setOrientation(HORIZONTAL); setLayoutDirection(LAYOUT_DIRECTION_RTL);
            sel = WptKind.index(kind);
            for (int i = 0; i < WptKind.IDS.length; i++) {
                final int k = i;
                LinearLayout c = Ui.col(a);
                c.setGravity(Gravity.CENTER);
                c.setPadding(T.dpi(4), T.dpi(8), T.dpi(4), T.dpi(6));
                IconView iv = new IconView(a, Icons.wpt(WptKind.IDS[i]), Icons.wptColor(WptKind.IDS[i]));
                c.addView(iv, new LayoutParams(T.dpi(26), T.dpi(26)));
                TextView t = Ui.text(a, WptKind.FA[i], T.FS_LABEL, T.TEXT, T.MED); t.setGravity(Gravity.CENTER); t.setSingleLine(true);
                c.addView(t);
                c.setOnClickListener(v -> { sel = k; paint(); });
                LayoutParams lp = new LayoutParams(T.dpi(62), -2); lp.setMargins(T.dpi(3), 0, T.dpi(3), 0);
                addView(c, lp); chips.add(c);
            }
            paint();
        }
        private void paint() { for (int i = 0; i < chips.size(); i++) chips.get(i).setBackground(new Chamfer(i == sel ? T.alpha(T.SAND, 0.14f) : T.SURF2, i == sel ? T.SAND : T.INK, 1, T.R_S)); }
        public String kind() { return WptKind.IDS[sel]; }
    }

    /** Opens the editor. w == null → new waypoint at (lat, lon, ele). Attached to the recording trip if one is running. */
    public static void edit(BaseAct a, Db.Wpt w, double lat, double lon, double ele, Saved cb) {
        final boolean fresh = w == null;
        final Db.Wpt x = fresh ? new Db.Wpt() : w;
        if (fresh) { x.lat = lat; x.lon = lon; x.ele = ele; x.kind = "other"; x.t = System.currentTimeMillis(); }
        LinearLayout l = Ui.col(a);
        l.addView(Ui.muted(a, Fa.d(String.format(Locale.US, "%.5f, %.5f", x.lat, x.lon))));
        l.addView(Ui.label(a, "نوع"));
        HorizontalScrollView hs = new HorizontalScrollView(a); hs.setHorizontalScrollBarEnabled(false);
        KindPicker kp = new KindPicker(a, x.kind);
        hs.addView(kp);
        l.addView(hs, Ui.lpm(-1, -2, 0, 4, 0, 10));
        l.addView(Ui.label(a, "نام"));
        EditText name = Ui.edit(a, "مثلاً چشمهٔ پیازچال", x.name, false);
        l.addView(name, Ui.lpm(-1, -2, 0, 4, 0, 8));
        l.addView(Ui.label(a, "ارتفاع (متر)"));
        EditText alt = Ui.edit(a, "اختیاری", Double.isNaN(x.ele) ? "" : Fa.grp(Math.round(x.ele)), false);
        alt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        l.addView(alt, Ui.lpm(-1, -2, 0, 4, 0, 8));
        l.addView(Ui.label(a, "یادداشت"));
        EditText note = Ui.edit(a, "دبی آب، ظرفیت پناهگاه، مسیر دسترسی…", x.note, true);
        note.setMinLines(2);
        l.addView(note, Ui.lpm(-1, -2, 0, 4, 0, 8));
        ImageView img = new ImageView(a);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setBackground(new Chamfer(T.SURF2, T.INK2, 1, T.R_S)); img.setClipToOutline(true);
        final String[] photo = {x.photo};
        Runnable showImg = () -> {
            if (photo[0] == null) { img.setVisibility(View.GONE); return; }
            img.setVisibility(View.VISIBLE);
            img.setImageBitmap(BitmapFactory.decodeFile(thumb(photo[0])));
        };
        l.addView(img, Ui.lpm(-1, T.dpi(140), 0, 4, 0, 4));
        showImg.run();
        LinearLayout pr = Ui.row(a);
        TextView gal = Ui.button(a, "عکس از گالری", Ui.BTN_OUTLINE);
        TextView cam = Ui.button(a, "دوربین", Ui.BTN_OUTLINE);
        TextView rm = Ui.button(a, "حذف عکس", Ui.BTN_GHOST);
        pr.addView(gal, Ui.lpw(1)); pr.addView(cam, Ui.lpw(1)); pr.addView(rm);
        l.addView(pr);
        rm.setOnClickListener(v -> { photo[0] = null; showImg.run(); });
        gal.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
            a.startForResult(i, (code, data) -> {
                if (code != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return;
                Uri u = data.getData();
                new Thread(() -> { String[] f = Photos.saveImage(a, u, "wp"); a.runOnUiThread(() -> { if (f != null) { photo[0] = f[0]; showImg.run(); } else Ui.toast(a, "عکس خوانده نشد"); }); }).start();
            });
        });
        cam.setOnClickListener(v -> {
            File cf = new File(Photos.dir(a), "cam_" + System.currentTimeMillis() + ".jpg");
            Uri u = Provider.uri(cf);
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, u);
            i.setClipData(ClipData.newRawUri("output", u));
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startForResult(i, (code, data) -> {
                if (code != android.app.Activity.RESULT_OK || !cf.exists() || cf.length() == 0) { cf.delete(); return; }
                new Thread(() -> { String[] f = Photos.saveImage(a, Uri.fromFile(cf), "wp"); cf.delete(); a.runOnUiThread(() -> { if (f != null) { photo[0] = f[0]; showImg.run(); } }); }).start();
            });
        });
        Ui.dialog(a, fresh ? "نقطهٔ نشانهٔ جدید" : "ویرایش نقطه", l, "ذخیره", (Ui.Act) d -> {
            String nm = name.getText().toString().trim();
            String k = kp.kind();
            ContentValues v = new ContentValues();
            v.put("name", nm.isEmpty() ? WptKind.fa(k) : nm);
            v.put("kind", k);
            v.put("note", note.getText().toString().trim());
            String as = Fa.ascii(alt.getText().toString()).trim();
            try { if (as.isEmpty()) v.putNull("ele"); else v.put("ele", Double.parseDouble(as)); } catch (Exception e) { Ui.toast(a, "ارتفاع معتبر نیست"); return; }
            if (photo[0] == null) v.putNull("photo"); else v.put("photo", photo[0]);
            if (x.photo != null && !x.photo.equals(photo[0])) deletePhoto(x.photo);
            long id;
            if (fresh) {
                v.put("lat", x.lat); v.put("lon", x.lon); v.put("t", x.t);
                if (RecState.status != RecState.IDLE && RecState.tripId > 0) v.put("trip_id", RecState.tripId);
                id = Db.get(a).insert("waypoints", null, v);
            } else { Db.get(a).update("waypoints", v, "id=?", new String[]{"" + x.id}); id = x.id; }
            d.dismiss();
            if (cb != null) cb.on(id);
        }, "انصراف", null);
    }
    public static String thumb(String photo) { if (photo == null) return null; String t = photo.replace(".jpg", "_t.jpg"); return new File(t).exists() ? t : photo; }
    static void deletePhoto(String p) { if (p == null) return; new File(p).delete(); new File(p.replace(".jpg", "_t.jpg")).delete(); }
    public static void delete(BaseAct a, Db.Wpt w) { deletePhoto(w.photo); Db.get(a).delete("waypoints", "id=?", new String[]{"" + w.id}); }

    /** "320 م · سمت ۴۵°" from the current fix, or null. */
    public static String distBearing(Location me, double lat, double lon) {
        if (me == null) return null;
        double d = Geo.dist(me.getLatitude(), me.getLongitude(), lat, lon), b = Geo.bearing(me.getLatitude(), me.getLongitude(), lat, lon);
        return (d >= 1000 ? Fa.km(d) + " کم" : Fa.grp(Math.round(d)) + " م") + " · سمت " + Fa.grp(Math.round(b)) + "°";
    }

    /** Detail sheet: photo, note, coordinates; navigate / show on map / edit / delete. */
    public static void detail(BaseAct a, Db.Wpt w, Runnable changed) {
        LinearLayout l = Ui.col(a);
        if (w.photo != null && new File(w.photo).exists()) {
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP); iv.setBackground(new Chamfer(T.SURF2, T.INK2, 1, T.R_S)); iv.setClipToOutline(true);
            iv.setImageBitmap(BitmapFactory.decodeFile(thumb(w.photo)));
            l.addView(iv, Ui.lpm(-1, T.dpi(170), 0, 0, 0, 8));
        }
        LinearLayout kr = Ui.row(a);
        kr.addView(new IconView(a, Icons.wpt(w.kind), Icons.wptColor(w.kind)), new LinearLayout.LayoutParams(T.dpi(22), T.dpi(22)));
        TextView kt = Ui.text(a, WptKind.fa(w.kind) + (Double.isNaN(w.ele) ? "" : " · ارتفاع " + Fa.grp(Math.round(w.ele)) + " م"), T.FS_SMALL, T.SAND, T.MED);
        kt.setPadding(T.dpi(8), 0, 0, 0); kr.addView(kt);
        l.addView(kr);
        l.addView(Ui.text(a, Fa.d(String.format(Locale.US, "%.5f, %.5f", w.lat, w.lon)), T.FS_ROW, T.TEXT, T.MED));
        l.addView(Ui.muted(a, Geo.dms(w.lat, true) + "  " + Geo.dms(w.lon, false)));
        String db = distBearing(LocationHub.get(a).last(), w.lat, w.lon);
        if (db != null) l.addView(Ui.body(a, "از شما: " + db));
        if (w.note != null && !w.note.isEmpty()) { TextView n = Ui.body(a, w.note); n.setPadding(0, T.dpi(8), 0, 0); l.addView(n); }
        final android.app.Dialog[] dd = new android.app.Dialog[1];
        LinearLayout more = Ui.row(a);
        more.setPadding(0, T.dpi(14), 0, 0);
        TextView map = Ui.button(a, "روی نقشه", Ui.BTN_OUTLINE);
        TextView ed = Ui.button(a, "ویرایش", Ui.BTN_OUTLINE);
        TextView del = Ui.button(a, "حذف", Ui.BTN_GHOST); del.setTextColor(T.RED);
        more.addView(map, Ui.lpw(1)); more.addView(ed, Ui.lpw(1)); more.addView(del);
        l.addView(more);
        map.setOnClickListener(v -> { dd[0].dismiss(); showOnMap(a, w); });
        ed.setOnClickListener(v -> { dd[0].dismiss(); edit(a, w, 0, 0, 0, id -> { if (changed != null) changed.run(); }); });
        del.setOnClickListener(v -> { dd[0].dismiss(); Ui.confirm(a, "حذف نقطه", "«" + w.name + "» حذف شود؟", "!حذف", () -> { delete(a, w); if (changed != null) changed.run(); }); });
        dd[0] = Ui.dialog(a, w.name == null ? WptKind.fa(w.kind) : w.name, l,
                "مسیریابی به این نقطه", (Ui.Act) d -> { d.dismiss(); a.startActivity(new Intent(a, CompassActivity.class).putExtra("wpt", w.id)); },
                "بستن", null);
    }
    public static void showOnMap(BaseAct a, Db.Wpt w) {
        MapScreen.focusWpt = w.id;
        a.startActivity(new Intent(a, MainActivity.class).putExtra("tab", MainActivity.TAB_MAP).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }

    // ---- GPX ----
    /** Imports <wpt> elements of a GPX file as standalone waypoints. @return count, or -1 on error */
    public static int importGpx(BaseAct a, Uri u) {
        try (InputStream in = a.getContentResolver().openInputStream(u)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[65536]; int n; long tot = 0;
            while ((n = in.read(buf)) > 0) { bo.write(buf, 0, n); tot += n; if (tot > 30L * 1024 * 1024) return -1; }
            Gpx.Data d = Gpx.parse(new String(bo.toByteArray(), StandardCharsets.UTF_8));
            int c = 0;
            for (Pt p : d.waypoints) {
                if (Double.isNaN(p.lat) || Double.isNaN(p.lon)) continue;
                ContentValues v = new ContentValues();
                v.put("name", p.name == null ? WptKind.fa(p.kind) : p.name); v.put("kind", p.kind); v.put("note", p.desc);
                v.put("lat", p.lat); v.put("lon", p.lon); if (!Double.isNaN(p.ele)) v.put("ele", p.ele);
                v.put("t", p.t > 0 ? p.t : System.currentTimeMillis());
                Db.get(a).insert("waypoints", null, v); c++;
            }
            return c;
        } catch (Exception e) { return -1; }
    }
    public static File exportGpx(BaseAct a, List<Db.Wpt> ws) throws Exception {
        List<Pt> pts = new ArrayList<>();
        for (Db.Wpt w : ws) pts.add(w.pt());
        File dir = new File(a.getFilesDir(), "share"); dir.mkdirs();
        File f = new File(dir, "radpa_waypoints.gpx");
        try (java.io.OutputStream o = new java.io.FileOutputStream(f)) { o.write(Gpx.write("نقاط نشانهٔ ردپا", null, new ArrayList<>(), pts).getBytes(StandardCharsets.UTF_8)); }
        return f;
    }
}

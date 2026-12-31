package com.sivr.radpa;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Geo;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.core.Pt;
import com.sivr.radpa.map.MapThumb;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.DifficultyView;
import com.sivr.radpa.ui.ElevChart;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Readout;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/** Logbook entry: peak name, Jalali date, companions, notes, difficulty, photos, stats, elevation chart, map preview, 3D, GPX. */
public class TripActivity extends BaseAct {
    private long id;
    private Db.Trip t;
    private EditText title, comp, notes;
    private DifficultyView diff;
    private TextView dateTv;
    private long dateMs;
    private ElevChart chart;
    private ImageView thumb;
    private LinearLayout photoStrip;
    private List<Pt> pts = new ArrayList<>();
    private boolean deleted;
    private File camFile;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        id = getIntent().getLongExtra("id", 0);
        t = Db.trip(Db.get(this), id);
        if (t == null) { finish(); return; }
        int off = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
        dateMs = t.dateMs > 0 ? t.dateMs : t.startMs;
        LinearLayout body = scaffold(t.displayTitle(), Jalali.formatLong(dateMs, off), (int) (id * 13 + 3));

        LinearLayout f = Ui.col(this);
        f.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), 0);
        f.addView(Ui.label(this, "نام قله / برنامه"));
        title = Ui.edit(this, "مثلاً قله توچال از دربند", t.title, false);
        title.setTextSize(18); title.setTypeface(T.BOLD);
        f.addView(title, Ui.lpm(-1, -2, 0, 4, 0, 10));
        f.addView(Ui.label(this, "تاریخ (شمسی)"));
        dateTv = Ui.button(this, Jalali.formatLong(dateMs, off), Ui.BTN_OUTLINE);
        dateTv.setOnClickListener(v -> Pickers.jalaliDate(this, dateMs, ms -> { dateMs = ms; dateTv.setText(Jalali.formatLong(ms, off)); }));
        f.addView(dateTv, Ui.lpm(-1, -2, 0, 4, 0, 6));
        body.addView(f);

        // stats
        body.addView(Ui.section(this, "آمار"));
        body.addView(statRow(new Readout(this, "مسافت", "کیلومتر", 30), Fa.km(t.distance), new Readout(this, "زمان کل", "", 30), Fa.dur(t.totalMs)));
        body.addView(Ui.hair(this));
        body.addView(statRow(new Readout(this, "صعود", "متر", 30).icon(Icons.UP, T.GLACIER), Fa.grp(Math.round(t.ascent)),
                new Readout(this, "فرود", "متر", 30).icon(Icons.DOWN, T.GLACIER), Fa.grp(Math.round(t.descent))));
        body.addView(Ui.hair(this));
        body.addView(statRow(new Readout(this, "بلندترین نقطه", "متر", 30).icon(Icons.PEAK, T.SAND), Double.isNaN(t.maxEle) ? "–" : Fa.grp(Math.round(t.maxEle)),
                new Readout(this, "زمان حرکت", "", 30), Fa.dur(t.movingMs)));
        body.addView(Ui.hair(this));
        double avg = t.movingMs > 0 ? t.distance / (t.movingMs / 1000.0) * 3.6 : 0;
        double vam = t.movingMs > 0 ? t.ascent / (t.movingMs / 3600000.0) : 0;
        body.addView(statRow(new Readout(this, "سرعت میانگین", "کم/س", 24), Fa.num(avg, 1), new Readout(this, "نرخ صعود", "م/ساعت", 24), Fa.grp(Math.round(vam))));

        body.addView(Ui.section(this, "سلامت"));
        healthBox = Ui.col(this);
        body.addView(healthBox);
        buildHealth();

        body.addView(Ui.section(this, "پروفایل ارتفاع"));
        chart = new ElevChart(this);
        chart.showMarker = false;
        chart.setEmptyText("داده‌ای برای پروفایل ارتفاع نیست");
        body.addView(chart, Ui.lpm(-1, T.dpi(170), 12, 0, 12, 0));

        body.addView(Ui.section(this, "نقشه"));
        thumb = new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setBackground(new Chamfer(T.SURF2, T.INK2, 1, T.R_M));
        thumb.setClipToOutline(true);
        body.addView(thumb, Ui.lpm(-1, T.dpi(200), 20, 4, 20, 0));
        TextView mapNote = Ui.muted(this, "پیش‌نمایش از کاشی‌های ذخیره‌شده ساخته می‌شود (بدون اینترنت).");
        mapNote.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), 0);
        body.addView(mapNote);

        LinearLayout acts = Ui.row(this);
        acts.setPadding(T.dpi(16), T.dpi(12), T.dpi(16), 0);
        TextView v3d = Ui.button(this, "نمای سه‌بعدی", Ui.BTN_ACCENT);
        v3d.setOnClickListener(v -> {
            if (pts.size() < 2) { Ui.toast(this, "مسیر ثبت‌شده‌ای برای نمای سه‌بعدی نیست"); return; }
            startActivity(new Intent(this, Route3DActivity.class).putExtra("id", id));
        });
        TextView gpx = Ui.button(this, "ذخیرهٔ GPX", Ui.BTN_FILL);
        gpx.setOnClickListener(v -> exportGpx());
        TextView share = Ui.button(this, "اشتراک", Ui.BTN_OUTLINE);
        share.setOnClickListener(v -> shareGpx());
        acts.addView(v3d, Ui.lpw(1.2f)); acts.addView(sp()); acts.addView(gpx, Ui.lpw(1)); acts.addView(sp()); acts.addView(share, Ui.lpw(0.9f));
        body.addView(acts);

        body.addView(Ui.section(this, "سختی"));
        diff = new DifficultyView(this, t.difficulty);
        diff.setPadding(0, 0, T.dpi(20), 0);
        body.addView(diff);

        body.addView(Ui.section(this, "همنوردان"));
        comp = Ui.edit(this, "نام همراهان، با ویرگول جدا کنید", t.companions, false);
        body.addView(comp, Ui.lpm(-1, -2, 20, 4, 20, 0));

        body.addView(Ui.section(this, "یادداشت"));
        notes = Ui.edit(this, "وضعیت مسیر، برف، آب، پناهگاه، نکته‌ها…", t.notes, true);
        body.addView(notes, Ui.lpm(-1, -2, 20, 4, 20, 0));

        body.addView(Ui.section(this, "فهرست تجهیزات"));
        gearBox = Ui.col(this);
        body.addView(gearBox);

        body.addView(Ui.section(this, "هزینه‌ها"));
        expBox = Ui.col(this);
        body.addView(expBox);

        body.addView(Ui.section(this, "عکس‌ها"));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        photoStrip = Ui.row(this);
        photoStrip.setPadding(T.dpi(16), T.dpi(4), T.dpi(16), T.dpi(4));
        hs.addView(photoStrip);
        body.addView(hs);
        LinearLayout pa = Ui.row(this);
        pa.setPadding(T.dpi(16), T.dpi(6), T.dpi(16), 0);
        TextView gal = Ui.button(this, "از گالری", Ui.BTN_FILL);
        gal.setOnClickListener(v -> pickPhotos());
        TextView cam = Ui.button(this, "دوربین", Ui.BTN_OUTLINE);
        cam.setOnClickListener(v -> camera());
        pa.addView(gal, Ui.lpw(1)); pa.addView(sp()); pa.addView(cam, Ui.lpw(1));
        body.addView(pa);

        body.addView(Ui.space(this, 26));
        TextView del = Ui.button(this, "حذف این برنامه", Ui.BTN_GHOST);
        del.setTextColor(T.RED);
        del.setOnClickListener(v -> Ui.confirm(this, "حذف برنامه", "این برنامه همراه با مسیر و عکس‌هایش برای همیشه حذف شود؟", "!حذف", this::deleteTrip));
        body.addView(del, Ui.lpm(-1, -2, 20, 0, 20, 0));

        loadPhotos();
        loadTrack();
    }
    private LinearLayout healthBox, gearBox, expBox;
    @Override protected void onResume() { super.onResume(); if (gearBox != null) buildGear(); if (expBox != null) buildExpenses(); }
    /** Phase 3: small expenses section (linked via expenses.trip_id). */
    private void buildExpenses() {
        expBox.removeAllViews();
        java.util.List<com.sivr.radpa.core.Money.Expense> ex = Db.expenses(Db.get(this), "trip_id=?", new String[]{"" + id});
        boolean rial = Expenses.rial();
        if (!ex.isEmpty()) {
            TextView tot = Ui.text(this, "جمع: " + com.sivr.radpa.core.Money.format(com.sivr.radpa.core.Money.total(ex), rial) + " · " + Fa.d(ex.size()) + " قلم", T.FS_BODY, T.SAND, T.MED);
            tot.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(2));
            expBox.addView(tot);
        }
        for (int i = 0; i < Math.min(8, ex.size()); i++) {
            com.sivr.radpa.core.Money.Expense e = ex.get(i);
            LinearLayout r = Expenses.row(this, e, false);
            r.setOnClickListener(v -> Expenses.edit(this, e, id, this::buildExpenses));
            r.setOnLongClickListener(v -> { Ui.confirm(this, "حذف هزینه", "این هزینه حذف شود؟", "!حذف", () -> { Expenses.delete(this, e.id); buildExpenses(); }); return true; });
            expBox.addView(r);
        }
        LinearLayout acts = Ui.row(this);
        TextView add = Ui.button(this, "+ افزودن هزینه", Ui.BTN_GHOST);
        add.setOnClickListener(v -> Expenses.edit(this, null, id, this::buildExpenses));
        acts.addView(add, Ui.lpw(1));
        if (ex.size() > 8) {
            TextView all = Ui.button(this, "همه در «هزینه‌ها»", Ui.BTN_GHOST);
            all.setOnClickListener(v -> startActivity(new Intent(this, BudgetActivity.class)));
            acts.addView(all, Ui.lpw(1));
        }
        expBox.addView(acts, Ui.lpm(-1, -2, 16, 0, 16, 0));
    }
    private void buildGear() {
        gearBox.removeAllViews();
        for (Checklists.List1 l : Checklists.lists(this, "l.trip_id=?", new String[]{"" + id})) {
            LinearLayout row = Ui.listRow(this, Icons.LIST, l.name, Fa.d(l.done) + " از " + Fa.d(l.total) + " قلم تیک خورده", null);
            com.sivr.radpa.ui.Progress p = new com.sivr.radpa.ui.Progress(this, 5); p.set(l.total == 0 ? 0 : l.done / (float) l.total);
            ((LinearLayout) row.getChildAt(1)).addView(p, Ui.lpm(-1, -2, 0, 6, 0, 0));
            row.setOnClickListener(v -> startActivity(new Intent(this, ChecklistActivity.class).putExtra("id", l.id)));
            gearBox.addView(row);
        }
        TextView att = Ui.button(this, "پیوست فهرست تجهیزات", Ui.BTN_GHOST);
        att.setOnClickListener(v -> attachChecklist());
        gearBox.addView(att, Ui.lpm(-1, -2, 16, 0, 16, 0));
    }
    private void attachChecklist() {
        java.util.List<Checklists.List1> ls = Checklists.lists(this, null, null);
        if (ls.isEmpty()) { Ui.toast(this, "ابتدا در «بیشتر ← فهرست تجهیزات» یک فهرست بسازید"); startActivity(new Intent(this, ChecklistsActivity.class)); return; }
        LinearLayout l = Ui.col(this);
        final Dialog[] dd = new Dialog[1];
        for (Checklists.List1 c : ls) {
            LinearLayout r = Ui.listRow(this, Icons.LIST, c.name, Fa.d(c.done) + "/" + Fa.d(c.total) + (c.tripId == id ? " · پیوست همین برنامه" : c.tripId > 0 ? " · پیوست برنامهٔ دیگر" : ""), null);
            r.setPadding(T.dpi(4), T.dpi(8), T.dpi(4), T.dpi(8));
            r.setOnClickListener(v -> {
                ContentValues cv = new ContentValues(); cv.put("trip_id", id);
                Db.get(this).update("checklists", cv, "id=?", new String[]{"" + c.id});
                dd[0].dismiss(); buildGear();
            });
            l.addView(r);
        }
        dd[0] = Ui.dialog(this, "پیوست فهرست", l, "بستن", null);
    }
    private void buildHealth() {
        healthBox.removeAllViews();
        t = Db.trip(Db.get(this), id);
        boolean hasWindow = t.endMs > t.startMs + 60000;
        Readout st = new Readout(this, t.stepsSrc == null ? "قدم" : "hc".equals(t.stepsSrc) ? "قدم (Health Connect)" : "قدم (حسگر گوشی)", "", 26).icon(Icons.BOOT, T.SAND);
        Readout hr = new Readout(this, "ضربان میانگین", "در دقیقه", 26).icon(Icons.HEART, T.SAND);
        healthBox.addView(statRow(st, t.steps > 0 ? Fa.grp(t.steps) : "–", hr, Double.isNaN(t.hrAvg) ? "–" : Fa.grp(Math.round(t.hrAvg))));
        if (!Double.isNaN(t.hrMax)) {
            TextView mm = Ui.muted(this, "ضربان: کمینه " + Fa.grp(Math.round(t.hrMin)) + " · بیشینه " + Fa.grp(Math.round(t.hrMax)));
            mm.setPadding(T.dpi(20), 0, T.dpi(20), T.dpi(4)); healthBox.addView(mm);
        }
        if (!Health.available(this)) {
            TextView n = Ui.muted(this, android.os.Build.VERSION.SDK_INT < 34 ? "Health Connect از اندروید ۱۴ در دسترس است؛ قدم‌ها از حسگر گوشی (در صورت مجوز) شمرده می‌شود." : "Health Connect در این گوشی فعال نیست.");
            n.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(4)); healthBox.addView(n);
            return;
        }
        if (!hasWindow) { TextView n = Ui.muted(this, "برای برنامهٔ دستی (بدون زمان شروع و پایان) دادهٔ سلامت خوانده نمی‌شود."); n.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(4)); healthBox.addView(n); return; }
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(16), T.dpi(4), T.dpi(16), T.dpi(2));
        TextView rd = Ui.button(this, "خواندن از Health Connect", Ui.BTN_OUTLINE);
        rd.setOnClickListener(v -> withPerms(new String[]{Health.READ_STEPS, Health.READ_HR, Health.READ_DIST}, this::readHealth, () -> {
            if (Health.canRead(this)) readHealth(); else Ui.toast(this, "مجوز خواندن داده نشد — «بیشتر ← سلامت»");
        }));
        TextView wr = Ui.button(this, t.hcWritten ? "ثبت شد ✓" : "ثبت در Health Connect", Ui.BTN_OUTLINE);
        wr.setOnClickListener(v -> withPerms(new String[]{Health.WRITE_EX}, this::writeHealth, () -> Ui.toast(this, "مجوز ثبت فعالیت داده نشد")));
        r.addView(rd, Ui.lpw(1)); r.addView(sp()); r.addView(wr, Ui.lpw(1));
        healthBox.addView(r);
        if (t.steps <= 0 && Double.isNaN(t.hrAvg) && Health.canRead(this) && !autoRead) { autoRead = true; readHealth(); }
    }
    private boolean autoRead;
    private void readHealth() {
        Health.read(this, t.startMs, t.endMs, r -> {
            if (r.error != null) { Ui.toast(this, "خواندن ناموفق بود"); return; }
            Health.store(this, id, r);
            if (r.steps <= 0 && Double.isNaN(r.hrAvg)) Ui.toast(this, "در این بازهٔ زمانی دادهٔ قدم یا ضربان در Health Connect نبود");
            buildHealth();
        });
    }
    private void writeHealth() {
        save();
        Db.Trip cur = Db.trip(Db.get(this), id);
        Health.writeSession(this, cur, r -> {
            if (r.error != null) { Ui.toast(this, "ثبت ناموفق بود"); return; }
            Health.markWritten(this, id); Ui.toast(this, "به‌عنوان کوهپیمایی در Health Connect ثبت شد"); buildHealth();
        });
    }
    private View sp() { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(T.dpi(8), 1)); return v; }
    private View statRow(Readout a, String av, Readout b, String bv) {
        a.set(av); b.set(bv);
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(10));
        r.addView(a, Ui.lpw(1));
        View h = Ui.vhair(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Math.round(T.line(0.7f)), -1); p.setMargins(T.dpi(12), 0, T.dpi(12), 0);
        r.addView(h, p);
        r.addView(b, Ui.lpw(1));
        return r;
    }
    private void loadTrack() {
        new Thread(() -> {
            List<Pt> p = Db.points(Db.get(this), id, 30);
            // profile: cumulative distance + light smoothing
            int n = p.size();
            float[] d = new float[n], e = new float[n]; int k = 0; double acc = 0; double sm = Double.NaN;
            for (int i = 0; i < n; i++) {
                if (i > 0) acc += Geo.dist(p.get(i - 1).lat, p.get(i - 1).lon, p.get(i).lat, p.get(i).lon);
                double el = p.get(i).ele;
                if (Double.isNaN(el)) continue;
                sm = Double.isNaN(sm) ? el : sm + 0.25 * (el - sm);
                d[k] = (float) acc; e[k] = (float) sm; k++;
            }
            final int fk = k;
            int W = getResources().getDisplayMetrics().widthPixels - T.dpi(40);
            Bitmap tb = MapThumb.render(this, p, Math.max(200, W), T.dpi(200));
            runOnUiThread(() -> {
                pts = p;
                chart.setData(d, e, fk, true);
                thumb.setImageBitmap(tb);
                thumb.setOnClickListener(v -> {
                    if (pts.size() < 2) return;
                    MapShow.trip = id;
                    startActivity(new Intent(this, MainActivity.class).putExtra("tab", MainActivity.TAB_MAP).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP));
                });
            });
        }).start();
    }
    private void loadPhotos() {
        photoStrip.removeAllViews();
        try (Cursor c = Db.get(this).rawQuery("SELECT id,path,thumb FROM photos WHERE trip_id=? ORDER BY t", new String[]{"" + id})) {
            while (c.moveToNext()) {
                long pid = c.getLong(0); String path = c.getString(1), th = c.getString(2);
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackground(new Chamfer(T.SURF, T.INK2, 1, T.R_S)); iv.setClipToOutline(true);
                Bitmap bm = BitmapFactory.decodeFile(th != null ? th : path);
                iv.setImageBitmap(bm);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(T.dpi(110), T.dpi(110)); lp.setMargins(T.dpi(4), 0, T.dpi(4), 0);
                iv.setOnClickListener(v -> viewPhoto(path));
                iv.setOnLongClickListener(v -> {
                    Ui.confirm(this, "حذف عکس", "این عکس حذف شود؟", "!حذف", () -> {
                        Db.get(this).delete("photos", "id=?", new String[]{"" + pid});
                        new File(path).delete(); if (th != null) new File(th).delete();
                        loadPhotos();
                    });
                    return true;
                });
                photoStrip.addView(iv, lp);
            }
        }
        if (photoStrip.getChildCount() == 0) {
            TextView e = Ui.muted(this, "عکسی اضافه نشده — قله، مسیر و هم‌نوردان را ثبت کنید.");
            photoStrip.addView(e);
        }
    }
    private void viewPhoto(String path) {
        Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setBackgroundColor(0xFF000000);
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 1;
        iv.setImageBitmap(BitmapFactory.decodeFile(path, o));
        iv.setOnClickListener(v -> d.dismiss());
        d.setContentView(iv);
        Window w = d.getWindow(); if (w != null) w.setBackgroundDrawable(new ColorDrawable(0xFF000000));
        d.show();
    }
    private void pickPhotos() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*"); i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startForResult(i, (code, data) -> {
            if (code != RESULT_OK || data == null) return;
            List<Uri> us = new ArrayList<>();
            ClipData cd = data.getClipData();
            if (cd != null) for (int k = 0; k < cd.getItemCount(); k++) us.add(cd.getItemAt(k).getUri());
            else if (data.getData() != null) us.add(data.getData());
            importPhotos(us);
        });
    }
    private void camera() {
        camFile = new File(Photos.dir(this), "cam_" + System.currentTimeMillis() + ".jpg");
        Uri u = Provider.uri(camFile);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT, u);
        i.setClipData(ClipData.newRawUri("output", u));
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startForResult(i, (code, data) -> {
            if (code == RESULT_OK && camFile.exists() && camFile.length() > 0) {
                final File f = camFile;
                List<Uri> l = new ArrayList<>(); l.add(Uri.fromFile(f));
                importPhotos(l, f);
            } else if (camFile != null) camFile.delete();
        });
    }
    private void importPhotos(List<Uri> us) { importPhotos(us, null); }
    private void importPhotos(List<Uri> us, File deleteAfter) {
        Ui.toast(this, "در حال افزودن عکس…");
        new Thread(() -> {
            int ok = 0;
            for (Uri u : us) if (Photos.importUri(this, id, u)) ok++;
            if (deleteAfter != null) deleteAfter.delete();
            final int fo = ok;
            runOnUiThread(() -> { loadPhotos(); if (fo < us.size()) Ui.toast(this, "برخی عکس‌ها خوانده نشدند"); });
        }).start();
    }
    private void exportGpx() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/gpx+xml");
        save();
        i.putExtra(Intent.EXTRA_TITLE, GpxIO.fileName(this, id));
        startForResult(i, (code, data) -> {
            if (code != RESULT_OK || data == null || data.getData() == null) return;
            Ui.toast(this, GpxIO.writeTo(this, id, data.getData()) ? "فایل GPX ذخیره شد" : "ذخیره ناموفق بود");
        });
    }
    private void shareGpx() {
        save();
        try {
            File f = GpxIO.shareFile(this, id);
            Uri u = Provider.uri(f);
            Intent s = new Intent(Intent.ACTION_SEND).setType("application/gpx+xml").putExtra(Intent.EXTRA_STREAM, u)
                    .putExtra(Intent.EXTRA_TEXT, shareText()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            s.setClipData(ClipData.newRawUri("gpx", u));
            startActivity(Intent.createChooser(s, "اشتراک برنامه"));
        } catch (Exception e) { Ui.toast(this, "ساخت فایل ممکن نشد"); }
    }
    private String shareText() {
        int off = TimeZone.getDefault().getOffset(dateMs) / 60000;
        return title.getText().toString().trim() + " — " + Jalali.format(dateMs, off) + "\n" + Fa.km(t.distance) + " کیلومتر · صعود " + Fa.grp(Math.round(t.ascent)) +
                " متر" + (Double.isNaN(t.maxEle) ? "" : " · بلندترین نقطه " + Fa.grp(Math.round(t.maxEle)) + " متر") + "\nثبت‌شده با ردپا";
    }
    private void deleteTrip() {
        deleted = true;
        new Thread(() -> {
            try (Cursor c = Db.get(this).rawQuery("SELECT path,thumb FROM photos WHERE trip_id=?", new String[]{"" + id})) {
                while (c.moveToNext()) { new File(c.getString(0)).delete(); if (c.getString(1) != null) new File(c.getString(1)).delete(); }
            }
            String[] a = {"" + id};
            Db.get(this).delete("photos", "trip_id=?", a);
            Db.get(this).delete("trackpoints", "trip_id=?", a);
            for (Db.Wpt w : Db.wpts(Db.get(this), "trip_id=?", a)) Waypoints.deletePhoto(w.photo);
            Db.get(this).delete("waypoints", "trip_id=?", a);
            Db.get(this).execSQL("UPDATE checklists SET trip_id=NULL WHERE trip_id=?", new Object[]{id});
            Db.get(this).execSQL("UPDATE expenses SET trip_id=NULL WHERE trip_id=?", new Object[]{id});
            Db.get(this).execSQL("UPDATE peak_log SET trip_id=NULL WHERE trip_id=?", new Object[]{id});
            Db.get(this).delete("trips", "id=?", a);
        }).start();
        finish();
    }
    private void save() {
        if (deleted || t == null) return;
        ContentValues v = new ContentValues();
        v.put("title", title.getText().toString().trim());
        v.put("companions", comp.getText().toString().trim());
        v.put("notes", notes.getText().toString().trim());
        v.put("difficulty", diff.get());
        v.put("date_ms", dateMs);
        v.put("updated_ms", System.currentTimeMillis());
        Db.get(this).update("trips", v, "id=?", new String[]{"" + id});
    }
    @Override protected void onPause() { super.onPause(); save(); }

    /** Hand-off for "show this trip on the main map". */
    public static final class MapShow { public static long trip; }
}

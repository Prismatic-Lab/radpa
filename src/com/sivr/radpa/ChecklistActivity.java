package com.sivr.radpa;

import android.content.ContentValues;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Progress;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** One checklist: items grouped by category; tap = tick, long-press = edit/delete; add items and categories; reset; attach to a trip. */
public class ChecklistActivity extends BaseAct {
    private long id;
    private LinearLayout box;
    private TextView count, attach;
    private Progress prog;
    private TextView titleTv;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        id = getIntent().getLongExtra("id", 0);
        Checklists.List1 l = Checklists.list(this, id);
        if (l == null) { finish(); return; }
        LinearLayout body = scaffold(l.name, "تیک بزنید؛ برای ویرایش یا حذف، روی قلم نگه دارید", (int) (id * 7 + 11));
        titleTv = findTitle(body);
        LinearLayout pr = Ui.row(this);
        pr.setPadding(T.dpi(20), T.dpi(8), T.dpi(20), T.dpi(4));
        count = Ui.text(this, "", T.FS_TITLE, T.TEXT, T.BOLD);
        pr.addView(count, Ui.lpw(1));
        body.addView(pr);
        prog = new Progress(this, 8);
        body.addView(prog, Ui.lpm(-1, -2, 20, 2, 20, 8));
        attach = Ui.muted(this, "");
        attach.setPadding(T.dpi(20), 0, T.dpi(20), T.dpi(4));
        body.addView(attach);
        LinearLayout br = Ui.row(this);
        br.setPadding(T.dpi(16), T.dpi(6), T.dpi(16), T.dpi(6));
        TextView reset = Ui.button(this, "صفر کردن تیک‌ها", Ui.BTN_OUTLINE);
        reset.setOnClickListener(v -> Ui.confirm(this, "صفر کردن", "همهٔ تیک‌ها برداشته شود؟ (برای برنامهٔ بعدی)", "صفر کن", () -> {
            ContentValues cv = new ContentValues(); cv.put("done", 0);
            Db.get(this).update("checklist_items", cv, "list_id=?", new String[]{"" + id}); Checklists.touch(this, id); reload();
        }));
        TextView att = Ui.button(this, "پیوست به برنامه", Ui.BTN_OUTLINE);
        att.setOnClickListener(v -> chooseTrip());
        br.addView(reset, Ui.lpw(1)); br.addView(Ui.space(this, 1), new LinearLayout.LayoutParams(T.dpi(10), 1)); br.addView(att, Ui.lpw(1));
        body.addView(br);
        box = Ui.col(this);
        body.addView(box);
        LinearLayout br2 = Ui.row(this);
        br2.setPadding(T.dpi(16), T.dpi(14), T.dpi(16), 0);
        TextView addCat = Ui.button(this, "+ دستهٔ جدید", Ui.BTN_FILL);
        addCat.setOnClickListener(v -> addItem(null));
        TextView ren = Ui.button(this, "تغییر نام", Ui.BTN_GHOST);
        ren.setOnClickListener(v -> rename());
        TextView del = Ui.button(this, "حذف فهرست", Ui.BTN_GHOST); del.setTextColor(T.RED);
        del.setOnClickListener(v -> Ui.confirm(this, "حذف فهرست", "این فهرست برای همیشه حذف شود؟", "!حذف", () -> { Checklists.delete(this, id); finish(); }));
        br2.addView(addCat, Ui.lpw(1)); br2.addView(ren); br2.addView(del);
        body.addView(br2);
        reload();
    }
    private TextView findTitle(LinearLayout body) {
        try {
            LinearLayout root = (LinearLayout) ((android.widget.ScrollView) body.getParent()).getParent();
            android.widget.FrameLayout head = (android.widget.FrameLayout) root.getChildAt(0);
            return (TextView) ((LinearLayout) head.getChildAt(0)).getChildAt(1);
        } catch (Exception e) { return null; }
    }
    private void reload() {
        Checklists.List1 l = Checklists.list(this, id);
        if (l == null) return;
        if (titleTv != null) titleTv.setText(l.name);
        count.setText(Fa.d(l.done) + " از " + Fa.d(l.total) + (l.total > 0 && l.done == l.total ? "  — آماده‌اید ✓" : ""));
        count.setTextColor(l.total > 0 && l.done == l.total ? T.GLACIER : T.TEXT);
        prog.set(l.total == 0 ? 0 : l.done / (float) l.total);
        if (l.tripId > 0) {
            Db.Trip t = Db.trip(Db.get(this), l.tripId);
            int off = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
            attach.setText(t == null ? "پیوست به برنامه‌ای که حذف شده" : "پیوست به: " + t.displayTitle() + " · " + Jalali.format(t.dateMs > 0 ? t.dateMs : t.startMs, off));
        } else attach.setText("به برنامه‌ای پیوست نشده");
        box.removeAllViews();
        Map<String, List<Checklists.Item>> cats = new LinkedHashMap<>();
        for (Checklists.Item i : Checklists.items(this, id)) {
            String c = i.cat == null || i.cat.isEmpty() ? "سایر" : i.cat;
            List<Checklists.Item> li = cats.get(c); if (li == null) { li = new ArrayList<>(); cats.put(c, li); }
            li.add(i);
        }
        if (cats.isEmpty()) { TextView e = Ui.muted(this, "فهرست خالی است؛ «+ دستهٔ جدید» را بزنید."); e.setPadding(T.dpi(20), T.dpi(12), T.dpi(20), 0); box.addView(e); }
        for (Map.Entry<String, List<Checklists.Item>> e : cats.entrySet()) {
            int d = 0; for (Checklists.Item i : e.getValue()) if (i.done) d++;
            box.addView(Ui.section(this, e.getKey() + "  ·  " + Fa.d(d) + "/" + Fa.d(e.getValue().size())));
            for (Checklists.Item i : e.getValue()) box.addView(itemRow(i));
            TextView add = Ui.text(this, "+ افزودن به «" + e.getKey() + "»", T.FS_SMALL, T.SAND, T.MED);
            add.setPadding(T.dpi(20), T.dpi(8), T.dpi(20), T.dpi(8));
            Ui.rippleRow(add);
            final String cat = e.getKey();
            add.setOnClickListener(v -> addItem(cat));
            box.addView(add);
        }
    }
    private LinearLayout itemRow(Checklists.Item i) {
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(20), T.dpi(8), T.dpi(20), T.dpi(8));
        r.setMinimumHeight(T.dpi(52));
        IconView chk = new IconView(this, Icons.CHECK, i.done ? T.ON_ACCENT : 0);
        chk.setPadding(T.dpi(3), T.dpi(3), T.dpi(3), T.dpi(3));
        chk.stroke = 2.2f;
        chk.setBackground(new Chamfer(i.done ? T.GLACIER : 0, i.done ? 0 : T.INK2, i.done ? 0 : 1.4f, T.R_S));
        r.addView(chk, Ui.lpm(T.dpi(26), T.dpi(26), 14, 0, 0, 0));
        TextView t = Ui.text(this, i.text, T.FS_ROW, i.done ? T.MUTED : T.TEXT, T.REG);
        if (i.done) t.setPaintFlags(t.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        r.addView(t, Ui.lpw(1));
        Ui.rippleRow(r);
        r.setOnClickListener(v -> {
            ContentValues cv = new ContentValues(); cv.put("done", i.done ? 0 : 1);
            Db.get(this).update("checklist_items", cv, "id=?", new String[]{"" + i.id});
            Checklists.touch(this, id);
            r.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            reload();
        });
        r.setOnLongClickListener(v -> { editItem(i); return true; });
        return r;
    }
    private void editItem(Checklists.Item i) {
        LinearLayout l = Ui.col(this);
        EditText t = Ui.edit(this, "قلم", i.text, false);
        EditText c = Ui.edit(this, "دسته", i.cat, false);
        l.addView(t); l.addView(c, Ui.lpm(-1, -2, 0, 8, 0, 0));
        Ui.dialog(this, "ویرایش قلم", l, "ذخیره", (Ui.Act) d -> {
            String s = t.getText().toString().trim();
            if (s.isEmpty()) { Ui.toast(this, "متن خالی است"); return; }
            ContentValues cv = new ContentValues(); cv.put("text", s); cv.put("cat", c.getText().toString().trim());
            Db.get(this).update("checklist_items", cv, "id=?", new String[]{"" + i.id});
            Checklists.touch(this, id); d.dismiss(); reload();
        }, "!حذف", (Ui.Act) d -> { Db.get(this).delete("checklist_items", "id=?", new String[]{"" + i.id}); Checklists.touch(this, id); d.dismiss(); reload(); });
    }
    private void addItem(String cat) {
        LinearLayout l = Ui.col(this);
        EditText c = Ui.edit(this, "دسته (مثلاً پوشاک)", cat, false);
        EditText t = Ui.edit(this, "قلم جدید", "", false);
        if (cat == null) l.addView(c);
        l.addView(t, Ui.lpm(-1, -2, 0, 8, 0, 0));
        Ui.dialog(this, cat == null ? "دستهٔ جدید" : "افزودن به «" + cat + "»", l, "افزودن", (Ui.Act) d -> {
            String s = t.getText().toString().trim(), cs = c.getText().toString().trim();
            if (s.isEmpty()) { Ui.toast(this, "متن خالی است"); return; }
            int max = 0;
            try (android.database.Cursor cu = Db.get(this).rawQuery("SELECT COALESCE(MAX(sort),0) FROM checklist_items WHERE list_id=?" + (cat != null ? " AND cat=?" : ""), cat != null ? new String[]{"" + id, cat} : new String[]{"" + id})) { if (cu.moveToFirst()) max = cu.getInt(0); }
            if (cat != null) { // make room right after the category's last item
                Db.get(this).execSQL("UPDATE checklist_items SET sort=sort+1 WHERE list_id=? AND sort>?", new Object[]{id, max});
            }
            ContentValues cv = new ContentValues();
            cv.put("list_id", id); cv.put("cat", cat != null ? cat : (cs.isEmpty() ? "سایر" : cs)); cv.put("text", s); cv.put("sort", max + 1);
            Db.get(this).insert("checklist_items", null, cv);
            Checklists.touch(this, id); d.dismiss(); reload();
        }, "انصراف", null);
    }
    private void rename() {
        Checklists.List1 l = Checklists.list(this, id);
        EditText e = Ui.edit(this, "نام فهرست", l.name, false);
        Ui.dialog(this, "تغییر نام", e, "ذخیره", (Ui.Act) d -> {
            String n = e.getText().toString().trim(); if (n.isEmpty()) return;
            ContentValues cv = new ContentValues(); cv.put("name", n); Db.get(this).update("checklists", cv, "id=?", new String[]{"" + id});
            d.dismiss(); reload();
        }, "انصراف", null);
    }
    private void chooseTrip() {
        LinearLayout l = Ui.col(this);
        final android.app.Dialog[] dd = new android.app.Dialog[1];
        int off = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
        LinearLayout none = Ui.listRow(this, Icons.CLOSE, "بدون پیوست", null, null);
        none.setOnClickListener(v -> { setTrip(0); dd[0].dismiss(); });
        l.addView(none);
        Db.Trip act = Db.activeTrip(Db.get(this));
        List<Db.Trip> ts = new ArrayList<>();
        if (act != null) ts.add(act);
        ts.addAll(Db.trips(Db.get(this)));
        for (Db.Trip t : ts) {
            LinearLayout r = Ui.listRow(this, Icons.PEAK, t.displayTitle() + (t == act ? " (در حال ثبت)" : ""), Jalali.format(t.dateMs > 0 ? t.dateMs : t.startMs, off), null);
            r.setPadding(T.dpi(4), T.dpi(8), T.dpi(4), T.dpi(8));
            r.setOnClickListener(v -> { setTrip(t.id); dd[0].dismiss(); });
            l.addView(r);
        }
        dd[0] = Ui.dialog(this, "پیوست به برنامه", l, "بستن", null);
    }
    private void setTrip(long tid) {
        ContentValues cv = new ContentValues();
        if (tid > 0) cv.put("trip_id", tid); else cv.putNull("trip_id");
        Db.get(this).update("checklists", cv, "id=?", new String[]{"" + id});
        reload();
    }
}

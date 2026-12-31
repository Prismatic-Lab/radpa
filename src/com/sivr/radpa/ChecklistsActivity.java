package com.sivr.radpa;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Progress;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.List;

/** Gear checklists: the user's lists with progress, and ready Persian templates to start from. */
public class ChecklistsActivity extends BaseAct {
    private LinearLayout mine;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("فهرست تجهیزات", "پیش از حرکت تیک بزنید؛ از الگو بسازید و به برنامه پیوست کنید", 2020);
        body.addView(Ui.section(this, "فهرست‌های من"));
        mine = Ui.col(this);
        body.addView(mine);
        body.addView(Ui.section(this, "ساخت از الگو"));
        for (com.sivr.radpa.core.Checklists.Template t : com.sivr.radpa.core.Checklists.TEMPLATES) {
            LinearLayout card = Ui.row(this);
            card.setPadding(T.dpi(14), T.dpi(12), T.dpi(14), T.dpi(12));
            card.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(T.alpha(T.SAND, 0.15f)),
                    new Chamfer(T.SURF, T.INK2, 1, T.R_L), new Chamfer(0xFFFFFFFF, 0, 0, T.R_L)));
            int icon = "winter".equals(t.id) ? Icons.PEAK : "multi".equals(t.id) ? Icons.TENT : "damavand".equals(t.id) ? Icons.FLAG : Icons.BOOT;
            card.addView(new IconView(this, icon, T.SAND), Ui.lpm(T.dpi(28), T.dpi(28), 12, 0, 0, 0));
            LinearLayout tx = Ui.col(this);
            tx.addView(Ui.text(this, t.name, T.FS_ROW, T.TEXT, T.MED));
            tx.addView(Ui.muted(this, t.desc + " · " + Fa.d(t.itemCount()) + " قلم در " + Fa.d(t.cats.length) + " دسته"));
            card.addView(tx, Ui.lpw(1));
            card.setClickable(true);
            card.setOnClickListener(v -> create(t));
            body.addView(card, Ui.lpm(-1, -2, 16, 5, 16, 5));
        }
        TextView blank = Ui.button(this, "+ فهرست خالی", Ui.BTN_OUTLINE);
        blank.setOnClickListener(v -> create(null));
        body.addView(blank, Ui.lpm(-1, -2, 16, 8, 16, 0));
        TextView note = Ui.muted(this, "الگوها پیشنهادی‌اند؛ هر قلم را می‌توانید ویرایش یا حذف کنید. داروهای ارتفاع را فقط با نظر پزشک مصرف کنید.");
        note.setPadding(T.dpi(20), T.dpi(12), T.dpi(20), T.dpi(10));
        body.addView(note);
    }
    @Override protected void onResume() { super.onResume(); reload(); }
    private void reload() {
        mine.removeAllViews();
        List<Checklists.List1> ls = Checklists.lists(this, null, null);
        if (ls.isEmpty()) { TextView e = Ui.muted(this, "هنوز فهرستی نساخته‌اید. از یکی از الگوهای زیر شروع کنید."); e.setPadding(T.dpi(20), T.dpi(8), T.dpi(20), T.dpi(8)); mine.addView(e); }
        for (Checklists.List1 l : ls) {
            String trip = null;
            if (l.tripId > 0) { Db.Trip t = Db.trip(Db.get(this), l.tripId); if (t != null) trip = t.displayTitle(); }
            LinearLayout row = Ui.listRow(this, Icons.LIST, l.name, Fa.d(l.done) + " از " + Fa.d(l.total) + (trip == null ? "" : " · پیوست: " + trip), null);
            LinearLayout tx = (LinearLayout) row.getChildAt(1);
            Progress p = new Progress(this, 5); p.set(l.total == 0 ? 0 : l.done / (float) l.total);
            tx.addView(p, Ui.lpm(-1, -2, 0, 6, 0, 0));
            row.setOnClickListener(v -> startActivity(new Intent(this, ChecklistActivity.class).putExtra("id", l.id)));
            mine.addView(row);
            mine.addView(Ui.hair(this));
        }
    }
    private void create(com.sivr.radpa.core.Checklists.Template t) {
        EditText e = Ui.edit(this, "نام فهرست", t == null ? "" : t.name, false);
        Ui.dialog(this, t == null ? "فهرست خالی" : "فهرست از الگوی «" + t.name + "»", e, "ساختن", (Ui.Act) d -> {
            String n = e.getText().toString().trim();
            long id = Checklists.create(this, n.isEmpty() ? (t == null ? "فهرست من" : t.name) : n, t);
            d.dismiss();
            startActivity(new Intent(this, ChecklistActivity.class).putExtra("id", id));
        }, "انصراف", null);
    }
}

package com.sivr.radpa;

import android.app.Dialog;
import android.content.ContentValues;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.core.Money;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Toggle;
import com.sivr.radpa.ui.Ui;

import java.util.List;
import java.util.TimeZone;

/** Expense editor dialog + DB writes, shared by BudgetActivity and the trip page. Amounts are stored in Toman. */
public final class Expenses {
    private Expenses() {}
    public static final String P_RIAL = "money_rial";
    public static boolean rial() { return Prefs.b(P_RIAL, false); }
    public static int off() { return TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000; }

    public static void delete(BaseAct a, long id) { Db.get(a).delete("expenses", "id=?", new String[]{"" + id}); }

    /** e == null → new expense (tripId preset when > 0). */
    public static void edit(BaseAct a, Money.Expense e, long tripId, Runnable onSaved) {
        final Money.Expense x = e != null ? e : new Money.Expense(System.currentTimeMillis(), 0, tripId > 0 ? "transport" : "other");
        if (e == null) x.tripId = tripId;
        final boolean rial = rial();
        final String[] cat = {x.cat == null ? "other" : x.cat};
        final long[] when = {x.t > 0 ? x.t : System.currentTimeMillis()};
        final long[] trip = {x.tripId};
        LinearLayout l = Ui.col(a);
        l.addView(Ui.label(a, "مبلغ (" + Money.unit(rial) + ")"));
        EditText amt = Ui.edit(a, rial ? "مثلاً ۲۵۰۰۰۰۰" : "مثلاً ۲۵۰٬۰۰۰", x.toman > 0 ? Long.toString(rial ? x.toman * 10 : x.toman) : "", false);
        amt.setInputType(InputType.TYPE_CLASS_NUMBER);
        amt.setTextSize(20); amt.setTypeface(T.BOLD);
        l.addView(amt, Ui.lpm(-1, -2, 0, 4, 0, 2));
        TextView words = Ui.muted(a, "");
        l.addView(words);
        // digits stay as typed (numeric keyboards reject «٬»); the grouped Persian value is echoed below
        Runnable echo = () -> {
            long tm = Money.parse(amt.getText().toString(), rial);
            words.setText(tm > 0 ? Money.format(tm, rial) + " · ≈ " + Money.compact(tm, false) + " تومان" : "");
        };
        amt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { echo.run(); }
        });
        echo.run();

        l.addView(Ui.space(a, 10));
        l.addView(Ui.label(a, "دسته"));
        HorizontalScrollView hs = new HorizontalScrollView(a); hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.row(a);
        hs.addView(chips);
        l.addView(hs, Ui.lpm(-1, -2, 0, 4, 0, 4));
        Runnable[] build = new Runnable[1];
        build[0] = () -> {
            chips.removeAllViews();
            for (int i = 0; i < Money.CATS.length; i++) {
                final String id = Money.CATS[i];
                LinearLayout c = Ui.chip(a, Money.CATS_FA[i], id.equals(cat[0]), -1, 0);
                c.setOnClickListener(v -> { cat[0] = id; build[0].run(); });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.setMargins(T.dpi(3), 0, T.dpi(3), 0);
                chips.addView(c, lp);
            }
        };
        build[0].run();

        EditText note = Ui.edit(a, "شرح (مثلاً بلیت اتوبوس، هزینهٔ پناهگاه)", x.note, false);
        l.addView(note, Ui.lpm(-1, -2, 0, 8, 0, 4));

        LinearLayout dr = Ui.listRow(a, Icons.CLOCK, Jalali.formatLong(when[0], off()), "تاریخ هزینه", null);
        dr.setPadding(T.dpi(2), T.dpi(6), T.dpi(2), T.dpi(6));
        TextView dT = (TextView) ((LinearLayout) dr.getChildAt(1)).getChildAt(0);
        dr.setOnClickListener(v -> Pickers.jalaliDate(a, when[0], ms -> { when[0] = ms; dT.setText(Jalali.formatLong(ms, off())); }));
        l.addView(dr);

        LinearLayout tr = Ui.listRow(a, Icons.BOOK, tripName(a, trip[0]), "برنامهٔ دفترچه (اختیاری)", null);
        tr.setPadding(T.dpi(2), T.dpi(6), T.dpi(2), T.dpi(6));
        TextView tT = (TextView) ((LinearLayout) tr.getChildAt(1)).getChildAt(0);
        tr.setOnClickListener(v -> pickTrip(a, id -> { trip[0] = id; tT.setText(tripName(a, id)); }));
        l.addView(tr);

        Toggle gear = new Toggle(a, x.gear);
        LinearLayout gr = Ui.listRow(a, Icons.LIST, "خرید وسیله", "در جمع «وسایل» جدا حساب می‌شود", gear);
        gr.setPadding(T.dpi(2), T.dpi(6), T.dpi(2), T.dpi(6));
        l.addView(gr);
        EditText gname = Ui.edit(a, "نام وسیله (مثلاً کفش، باتوم)", x.gearName, false);
        gname.setVisibility(x.gear ? android.view.View.VISIBLE : android.view.View.GONE);
        l.addView(gname, Ui.lpm(-1, -2, 0, 2, 0, 2));
        gear.setListener(on -> { gname.setVisibility(on ? android.view.View.VISIBLE : android.view.View.GONE); if (on) cat[0] = "gear"; build[0].run(); });

        Ui.dialog(a, e == null ? "هزینهٔ تازه" : "ویرایش هزینه", l, "ذخیره", (Ui.Act) d -> {
            long tm = Money.parse(amt.getText().toString(), rial);
            if (tm <= 0) { Ui.toast(a, "مبلغ را بنویسید"); return; }
            ContentValues v = new ContentValues();
            v.put("t", when[0]); v.put("amount", tm); v.put("cat", cat[0]); v.put("note", note.getText().toString().trim());
            if (trip[0] > 0) v.put("trip_id", trip[0]); else v.putNull("trip_id");
            v.put("gear", gear.isOn() ? 1 : 0); v.put("gear_name", gear.isOn() ? gname.getText().toString().trim() : null);
            if (e == null) { v.put("created_ms", System.currentTimeMillis()); Db.get(a).insert("expenses", null, v); }
            else Db.get(a).update("expenses", v, "id=?", new String[]{"" + e.id});
            d.dismiss();
            if (onSaved != null) onSaved.run();
        }, "انصراف", null);
    }
    static String tripName(BaseAct a, long id) {
        if (id <= 0) return "بدون برنامه";
        Db.Trip t = Db.trip(Db.get(a), id);
        return t == null ? "بدون برنامه" : t.displayTitle();
    }
    interface TripCb { void on(long id); }
    static void pickTrip(BaseAct a, TripCb cb) {
        LinearLayout l = Ui.col(a);
        final Dialog[] dd = new Dialog[1];
        LinearLayout none = Ui.listRow(a, Icons.CLOSE, "بدون برنامه", null, null);
        none.setOnClickListener(v -> { dd[0].dismiss(); cb.on(0); });
        l.addView(none);
        List<Db.Trip> ts = Db.trips(Db.get(a));
        for (int i = 0; i < Math.min(60, ts.size()); i++) {
            Db.Trip t = ts.get(i);
            LinearLayout r = Ui.listRow(a, Icons.PEAK, t.displayTitle(), Jalali.format(t.dateMs > 0 ? t.dateMs : t.startMs, off()), null);
            r.setPadding(T.dpi(4), T.dpi(8), T.dpi(4), T.dpi(8));
            r.setOnClickListener(v -> { dd[0].dismiss(); cb.on(t.id); });
            l.addView(r);
        }
        dd[0] = Ui.dialog(a, "پیوند به برنامه", l, "بستن", null);
    }
    /** compact list row for an expense */
    public static LinearLayout row(BaseAct a, Money.Expense e, boolean showTrip) {
        String sub = Jalali.format(e.t, off()) + " · " + Money.catFa(e.cat) + (e.gear && e.gearName != null && !e.gearName.isEmpty() ? " · " + e.gearName : "")
                + (showTrip && e.tripId > 0 ? " · " + tripName(a, e.tripId) : "");
        TextView amt = Ui.text(a, Money.format(e.toman, rial()), T.FS_BODY, T.SAND, T.BOLD);
        String title = e.note == null || e.note.isEmpty() ? Money.catFa(e.cat) : e.note;
        return Ui.listRow(a, catIcon(e.cat), title, sub, amt);
    }
    public static int catIcon(String c) {
        switch (c == null ? "" : c) {
            case "transport": return Icons.ROUTE; case "food": return Icons.SPRING; case "lodging": return Icons.SHELTER;
            case "gear": return Icons.BOOT; case "permit": return Icons.BOOK; default: return Icons.HEX;
        }
    }
}

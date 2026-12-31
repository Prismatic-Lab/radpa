package com.sivr.radpa;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.core.Money;
import com.sivr.radpa.ui.BarChart;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Progress;
import com.sivr.radpa.ui.Readout;
import com.sivr.radpa.ui.Segmented;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.List;

/** Mountain budget: Toman (optional Rial display) with Persian digits and «٬» separators; month/year/all totals, categories, 6-month chart, list. */
public class BudgetActivity extends BaseAct {
    private LinearLayout box;
    private int filter = -1; // category index or -1

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout body = scaffold("هزینه‌های کوه", "رفت‌وآمد، غذا، پناهگاه، وسایل و مجوز · تومان", 3691);
        Segmented unit = new Segmented(this, new String[]{"تومان", "ریال"}, Expenses.rial() ? 1 : 0);
        unit.setListener(i -> { Prefs.put(Expenses.P_RIAL, i == 1); render(); });
        body.addView(unit, Ui.lpm(-1, -2, 16, 8, 16, 2));
        TextView add = Ui.button(this, "+ هزینهٔ تازه", Ui.BTN_ACCENT);
        add.setOnClickListener(v -> Expenses.edit(this, null, 0, this::render));
        body.addView(add, Ui.lpm(-1, -2, 16, 8, 16, 4));
        box = Ui.col(this);
        body.addView(box);
    }
    @Override protected void onResume() { super.onResume(); render(); }

    private void render() {
        box.removeAllViews();
        boolean rial = Expenses.rial();
        int off = Expenses.off();
        long now = System.currentTimeMillis();
        List<Money.Expense> all = Db.expenses(Db.get(this), null, null);
        int[] j = Jalali.fromMillis(now, off);
        long month = Money.inMonth(all, j[0], j[1], off), year = Money.inYear(all, j[0], off), total = Money.total(all);

        LinearLayout r1 = Ui.row(this);
        r1.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(2));
        Readout m = new Readout(this, "این ماه · " + Jalali.MONTHS[j[1] - 1], Money.unit(rial), 24); m.set(Money.number(month, rial));
        Readout y = new Readout(this, "سال " + Fa.d(j[0]), Money.unit(rial), 24); y.set(Money.number(year, rial));
        r1.addView(m, Ui.lpw(1)); r1.addView(y, Ui.lpw(1));
        box.addView(r1);
        TextView tot = Ui.muted(this, "جمع کل: " + Money.format(total, rial) + " · وسایل: " + Money.format(Money.gearTotal(all), rial) + " · " + Fa.d(all.size()) + " قلم");
        tot.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(4));
        box.addView(tot);

        if (all.isEmpty()) {
            box.addView(Ui.empty(this, 77, "هنوز هزینه‌ای ثبت نشده", "هزینهٔ رفت‌وآمد، غذا، پناهگاه یا خرید وسایل را بنویسید؛ می‌توانید هر هزینه را به برنامه‌ای در دفترچه پیوند دهید.", null, null));
            return;
        }

        box.addView(Ui.section(this, "۶ ماه اخیر"));
        long[][] lm = Money.lastMonths(all, off, now, 6);
        double[] v = new double[lm.length]; String[] lab = new String[lm.length], vl = new String[lm.length];
        for (int i = 0; i < lm.length; i++) {
            v[i] = lm[i][2]; lab[i] = StatsActivity.MON_SHORT[(int) lm[i][1] - 1];
            vl[i] = lm[i][2] > 0 ? Money.compact(lm[i][2], rial) : "";
        }
        BarChart ch = new BarChart(this);
        ch.set(v, lab, vl, lm.length - 1);
        box.addView(ch, Ui.lpm(-1, -2, 12, 4, 12, 0));

        box.addView(Ui.section(this, "بر اساس دسته (کل)"));
        long[] bc = Money.byCategory(all);
        long max = 1; for (long x : bc) max = Math.max(max, x);
        for (int i = 0; i < Money.CATS.length; i++) {
            if (bc[i] == 0) continue;
            final int fi = i;
            LinearLayout row = Ui.listRow(this, Expenses.catIcon(Money.CATS[i]), Money.CATS_FA[i] + (filter == i ? " ✓" : ""),
                    Money.format(bc[i], rial) + " · " + Fa.grp(Math.round(bc[i] * 100.0 / Math.max(1, total))) + "٪", null);
            Progress p = new Progress(this, 4); p.set(bc[i] / (float) max);
            ((LinearLayout) row.getChildAt(1)).addView(p, Ui.lpm(-1, -2, 0, 5, 0, 0));
            row.setMinimumHeight(T.dpi(54));
            row.setOnClickListener(vw -> { filter = filter == fi ? -1 : fi; render(); });
            box.addView(row);
        }

        box.addView(Ui.section(this, filter < 0 ? "همهٔ هزینه‌ها" : "هزینه‌های «" + Money.CATS_FA[filter] + "»"));
        int shown = 0;
        for (Money.Expense e : all) {
            if (filter >= 0 && Money.catIndex(e.cat) != filter) continue;
            LinearLayout row = Expenses.row(this, e, true);
            row.setOnClickListener(vw -> Expenses.edit(this, e, 0, this::render));
            row.setOnLongClickListener(vw -> { Ui.confirm(this, "حذف هزینه", "«" + (e.note == null || e.note.isEmpty() ? Money.catFa(e.cat) : e.note) + "» به مبلغ " + Money.format(e.toman, rial) + " حذف شود؟", "!حذف", () -> { Expenses.delete(this, e.id); render(); }); return true; });
            box.addView(row);
            box.addView(Ui.hair(this));
            if (++shown >= 300) break;
        }
        TextView hint = Ui.muted(this, "برای ویرایش روی هزینه بزنید؛ برای حذف نگه دارید. مبالغ به تومان ذخیره می‌شوند و نمایش ریالی فقط ×۱۰ است.");
        hint.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(10));
        box.addView(hint);
    }
}

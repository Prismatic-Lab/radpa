package com.sivr.radpa;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Peaks;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.PeakRow;
import com.sivr.radpa.ui.Progress;
import com.sivr.radpa.ui.Segmented;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

import java.util.List;
import java.util.Map;

/** Iran peaks library: searchable list with elevation bars, province filter, sort, conquered marks. */
public class PeaksActivity extends BaseAct {
    private Peaks.Library lib;
    private String province, query = "";
    private Segmented sort;
    private LinearLayout chips, list;
    private TextView count, doneTv;
    private Progress doneBar;
    private Map<Integer, long[]> log;
    /** when set (from training), tapping a peak returns its id instead of opening it */
    private boolean pick;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        pick = getIntent().getBooleanExtra("pick", false);
        lib = PeakLib.get(this);
        LinearLayout body = scaffold(pick ? "انتخاب قلهٔ هدف" : "کتابخانهٔ قله‌های ایران",
                Fa.d(lib.peaks.size()) + " قله و منطقهٔ کوهنوردی · آفلاین", 4810);
        body.addView(Ui.note(this, Icons.DANGER, T.SAND, lib.disclaimer + (lib.checked == null ? "" : " (آخرین بررسی منابع: " + Fa.d(lib.checked) + ")")), Ui.lpm(-1, -2, 16, 8, 16, 4));
        if (!pick) {
            LinearLayout dr = Ui.col(this);
            dr.setPadding(T.dpi(20), T.dpi(10), T.dpi(20), T.dpi(2));
            doneTv = Ui.text(this, "", T.FS_SMALL, T.TEXT, T.MED);
            dr.addView(doneTv);
            doneBar = new Progress(this, 6);
            dr.addView(doneBar, Ui.lpm(-1, -2, 0, 6, 0, 0));
            body.addView(dr);
        }
        EditText search = Ui.edit(this, "جست‌وجو: نام قله، انگلیسی یا استان", "", false);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b2, int c) {}
            @Override public void afterTextChanged(Editable s) { query = s.toString(); reload(); }
        });
        body.addView(search, Ui.lpm(-1, -2, 16, 10, 16, 4));
        sort = new Segmented(this, new String[]{"بلندترین", "الفبایی"}, 0);
        sort.setListener(i -> reload());
        body.addView(sort, Ui.lpm(-1, -2, 16, 6, 16, 2));
        HorizontalScrollView hs = new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false);
        chips = Ui.row(this);
        chips.setPadding(T.dpi(14), T.dpi(8), T.dpi(14), T.dpi(6));
        hs.addView(chips);
        body.addView(hs);
        count = Ui.muted(this, "");
        count.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(4));
        body.addView(count);
        body.addView(Ui.hair(this));
        list = Ui.col(this);
        body.addView(list);
        TextView lic = Ui.muted(this, "منابع: ویکی‌پدیا (CC BY-SA)، OpenStreetMap (ODbL)" + (lib.peaks.isEmpty() ? "" : "؛ ارتفاع و مختصات هر قله با چند منبع مقایسه شده و اختلاف‌ها در صفحهٔ قله آمده است."));
        lic.setPadding(T.dpi(20), T.dpi(14), T.dpi(20), T.dpi(10));
        body.addView(lic);
        buildChips();
    }
    @Override protected void onResume() { super.onResume(); log = PeakLib.log(this); reload(); }
    private void buildChips() {
        chips.removeAllViews();
        List<String> provs = Peaks.provinces(lib.peaks);
        provs.add(0, null);
        for (String pr : provs) {
            boolean sel = pr == null ? province == null : pr.equals(province);
            LinearLayout c = Ui.chip(this, pr == null ? "همهٔ استان‌ها" : pr, sel, -1, 0);
            c.setOnClickListener(v -> { province = pr; buildChips(); reload(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.setMargins(T.dpi(3), 0, T.dpi(3), 0);
            chips.addView(c, lp);
        }
    }
    private void reload() {
        if (list == null || log == null) return;
        list.removeAllViews();
        List<Peaks.Peak> ps = Peaks.filter(lib.peaks, query, province, sort.get() == 0 ? Peaks.SORT_ELE : Peaks.SORT_NAME);
        count.setText(Fa.d(ps.size()) + " نتیجه");
        if (doneTv != null) {
            int d = 0; for (Peaks.Peak p : lib.peaks) if (log.containsKey(p.id)) d++;
            doneTv.setText("فتح‌شده: " + Fa.d(d) + " از " + Fa.d(lib.peaks.size()));
            doneBar.set(lib.peaks.isEmpty() ? 0 : d / (float) lib.peaks.size());
        }
        if (lib.peaks.isEmpty()) { list.addView(Ui.empty(this, 48, "کتابخانه بارگذاری نشد", "فایل دادهٔ قله‌ها در برنامه پیدا نشد؛ برنامه را دوباره نصب کنید.", null, null)); return; }
        if (ps.isEmpty()) { list.addView(Ui.empty(this, 49, "قله‌ای پیدا نشد", "عبارت دیگری را امتحان کنید یا فیلتر استان را بردارید.", "پاک کردن فیلترها", () -> { province = null; buildChips(); query = ""; recreate(); })); return; }
        for (Peaks.Peak p : ps) {
            PeakRow r = new PeakRow(this, p, log.containsKey(p.id));
            r.setOnClickListener(v -> {
                if (pick) { setResult(RESULT_OK, new Intent().putExtra("peak_id", p.id)); finish(); }
                else startActivity(new Intent(this, PeakActivity.class).putExtra("id", p.id));
            });
            list.addView(r);
            list.addView(Ui.hair(this));
        }
    }
}

package com.sivr.radpa;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Geo;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.core.Peaks;
import com.sivr.radpa.core.Pt;
import com.sivr.radpa.ui.AltLadder;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Readout;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Toggle;
import com.sivr.radpa.ui.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Peak detail: readouts, altitude ladder with shelters, routes, sources with last-checked date + disclaimer, actions. */
public class PeakActivity extends BaseAct {
    private Peaks.Peak p;
    private Toggle doneT;
    private TextView doneSub;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Peaks.Library lib = PeakLib.get(this);
        p = lib.byId(getIntent().getIntExtra("id", 0));
        if (p == null) { finish(); return; }
        LinearLayout body = scaffold(p.fa, p.en + " · " + nz(p.range) + (p.province == null ? "" : " · " + p.province), 7100 + p.id * 7);

        // readouts
        LinearLayout r1 = Ui.row(this);
        r1.setPadding(T.dpi(20), T.dpi(8), T.dpi(20), T.dpi(4));
        Readout ele = new Readout(this, "ارتفاع", "متر", 34).icon(Icons.PEAK, T.SAND);
        ele.set(Fa.grp(Math.round(p.ele)));
        Readout rng = new Readout(this, p.disputed() ? "بازهٔ منابع" : "توافق منابع", p.disputed() ? "متر" : "", 22);
        rng.set(p.disputed() ? Fa.grp(Math.round(p.eleMin)) + "–" + Fa.grp(Math.round(p.eleMax)) : (p.singleSource() ? "تک‌منبع" : Fa.d(p.eleSources.size()) + " منبع"));
        r1.addView(ele, Ui.lpw(1.1f)); r1.addView(rng, Ui.lpw(1));
        body.addView(r1);
        LinearLayout r2 = Ui.row(this);
        r2.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(6));
        Readout co = new Readout(this, "مختصات قله", "", 17);
        co.set(Fa.d(String.format(Locale.US, "%.4f, %.4f", p.lat, p.lon)));
        Readout dist = new Readout(this, "فاصله از شما", "کیلومتر", 22);
        double[] fx = Prefs.lastFix();
        dist.set(fx == null || Double.isNaN(fx[0]) ? "–" : Fa.grp(Math.round(Geo.dist(fx[0], fx[1], p.lat, p.lon) / 1000)));
        r2.addView(co, Ui.lpw(1.3f)); r2.addView(dist, Ui.lpw(0.8f));
        body.addView(r2);
        if (!p.eleSources.isEmpty()) {
            StringBuilder sb = new StringBuilder("ارتفاع در منابع: ");
            boolean f = true;
            for (java.util.Map.Entry<String, Double> e : p.eleSources.entrySet()) {
                if (!f) sb.append(" · "); f = false;
                sb.append(srcName(e.getKey())).append(" ").append(Fa.grp(Math.round(e.getValue())));
            }
            if (!Double.isNaN(p.coordDiffM)) sb.append("\nاختلاف مختصات منابع: ").append(Fa.grp(Math.round(p.coordDiffM))).append(" متر (").append(nz(p.coordSrc)).append(")");
            TextView es = Ui.muted(this, sb.toString());
            es.setPadding(T.dpi(20), 0, T.dpi(20), T.dpi(4));
            body.addView(es);
        }

        // altitude ladder
        body.addView(Ui.section(this, "نردبان ارتفاع"));
        AltLadder lad = new AltLadder(this);
        List<String> sn = new ArrayList<>(); List<Double> se = new ArrayList<>();
        for (Peaks.Shelter s : p.shelters) { sn.add(s.name); se.add(s.ele); }
        lad.set(p.ele, sn, se);
        body.addView(lad, Ui.lpm(-1, -2, 0, 4, 0, 4));

        // actions
        body.addView(Ui.section(this, "کارها"));
        LinearLayout a1 = Ui.pair(this, btn("طلوع و غروب", v -> startActivity(Places.put(new Intent(this, SunActivity.class), p.fa, p.lat, p.lon, p.ele))),
                btn("هوای قله", v -> startActivity(Places.put(new Intent(this, WeatherActivity.class), p.fa, p.lat, p.lon, p.ele))));
        body.addView(a1, Ui.lpm(-1, -2, 16, 6, 16, 4));
        LinearLayout a2 = Ui.pair(this, btn("نمایش روی نقشه", v -> showOnMap(p.lat, p.lon, p.ele, p.fa)),
                btn("برنامهٔ تمرین", v -> startActivity(new Intent(this, TrainingActivity.class).putExtra("peak_id", p.id))));
        body.addView(a2, Ui.lpm(-1, -2, 16, 4, 16, 4));
        doneT = new Toggle(this, PeakLib.conquered(this, p.id));
        LinearLayout dr = Ui.listRow(this, Icons.FLAG, "فتح کرده‌ام", "", doneT);
        doneSub = (TextView) ((LinearLayout) dr.getChildAt(1)).getChildAt(1);
        doneT.setListener(on -> { PeakLib.setConquered(this, p, on); updateDone(); });
        body.addView(dr);
        updateDone();

        // routes
        if (!p.routes.isEmpty()) {
            body.addView(Ui.section(this, "مسیرها (" + Fa.d(p.routes.size()) + ")"));
            for (Peaks.Route r : p.routes) {
                StringBuilder sb = new StringBuilder();
                if (r.start != null) sb.append("شروع: ").append(r.start);
                if (r.up != null) sb.append(sb.length() > 0 ? "\n" : "").append("صعود: ").append(r.up);
                if (r.down != null) sb.append(sb.length() > 0 ? "\n" : "").append("فرود: ").append(r.down);
                if (r.grade != null) sb.append(sb.length() > 0 ? "\n" : "").append(r.grade);
                sb.append(sb.length() > 0 ? "\n" : "").append("منبع: ").append(host(r.src));
                LinearLayout row = Ui.listRow(this, Icons.ROUTE, r.name, Fa.d(sb.toString()), null);
                row.setOnClickListener(v -> open(r.src));
                body.addView(row);
                body.addView(Ui.hair(this));
            }
        }
        // shelters
        if (!p.shelters.isEmpty()) {
            body.addView(Ui.section(this, "پناهگاه‌ها و جان‌پناه‌ها (" + Fa.d(p.shelters.size()) + ")"));
            for (Peaks.Shelter s : p.shelters) {
                String sub = (Double.isNaN(s.ele) ? "ارتفاع نامشخص" : Fa.grp(Math.round(s.ele)) + " متر")
                        + (Double.isNaN(s.lat) ? "" : " · " + Fa.d(String.format(Locale.US, "%.4f, %.4f", s.lat, s.lon)))
                        + (s.note == null ? "" : "\n" + Fa.d(s.note)) + "\nمنبع: " + host(s.src);
                LinearLayout row = Ui.listRow(this, Icons.SHELTER, s.name, sub, null);
                if (!Double.isNaN(s.lat)) row.setOnClickListener(v -> showOnMap(s.lat, s.lon, s.ele, s.name));
                else row.setOnClickListener(v -> open(s.src));
                body.addView(row);
                body.addView(Ui.hair(this));
            }
            TextView sh = Ui.muted(this, "روی پناهگاهِ دارای مختصات بزنید تا روی نقشه نمایش داده شود. وضعیت پناهگاه‌ها تغییر می‌کند؛ پیش از برنامه از باشگاه‌ها و محلی‌ها بپرسید.");
            sh.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(4));
            body.addView(sh);
        }
        // season / hazards / notes
        if (p.season != null || p.hazards != null || p.notes != null) {
            body.addView(Ui.section(this, "فصل، خطرها و نکته‌ها"));
            if (p.season != null) addPara(body, "فصل مناسب: " + p.season);
            if (p.hazards != null) body.addView(Ui.note(this, Icons.DANGER, T.ORANGE, Fa.d(p.hazards)), Ui.lpm(-1, -2, 16, 6, 16, 4));
            if (p.notes != null) addPara(body, p.notes);
        }
        // sources
        body.addView(Ui.section(this, "منابع"));
        for (String s : p.sources) {
            LinearLayout row = Ui.listRow(this, Icons.BOOK, host(s), Uri.decode(s), null);
            ((TextView) ((LinearLayout) row.getChildAt(1)).getChildAt(1)).setTextDirection(android.view.View.TEXT_DIRECTION_LTR);
            ((TextView) ((LinearLayout) row.getChildAt(1)).getChildAt(1)).setMaxLines(2);
            row.setOnClickListener(v -> open(s));
            body.addView(row);
            body.addView(Ui.hair(this));
        }
        String checked = p.checked != null ? p.checked : lib.checked;
        TextView ck = Ui.muted(this, "آخرین بررسی منابع: " + (checked == null ? "نامشخص" : Fa.d(checked) + " (میلادی)") + "\n" + nz(lib.license));
        ck.setPadding(T.dpi(20), T.dpi(8), T.dpi(20), T.dpi(6));
        body.addView(ck);
        body.addView(Ui.note(this, Icons.DANGER, T.SAND, nz(lib.disclaimer)), Ui.lpm(-1, -2, 16, 6, 16, 8));
    }
    private void updateDone() {
        java.util.Map<Integer, long[]> log = PeakLib.log(this);
        long[] l = log.get(p.id);
        if (l == null) { doneSub.setText("علامت بزنید تا در آمار «قله‌های فتح‌شده» بیاید"); return; }
        int off = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
        doneSub.setText("فتح: " + Jalali.format(l[0], off) + (l[1] > 0 ? " · پیوند به دفترچه" : ""));
    }
    private void addPara(LinearLayout body, String s) {
        TextView t = Ui.body(this, Fa.d(s));
        t.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(4));
        body.addView(t);
    }
    private TextView btn(String s, android.view.View.OnClickListener l) {
        TextView b = Ui.button(this, s, Ui.BTN_OUTLINE); b.setOnClickListener(l); return b;
    }
    private void showOnMap(double lat, double lon, double ele, String name) {
        Pt fp = new Pt(lat, lon, ele, 0); fp.name = name; fp.kind = "peak";
        MapScreen.focusPt = fp;
        startActivity(new Intent(this, MainActivity.class).putExtra("tab", MainActivity.TAB_MAP)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }
    private void open(String url) {
        if (url == null || !url.startsWith("http")) return;
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { Ui.toast(this, "مرورگری پیدا نشد"); }
    }
    static String host(String url) {
        if (url == null) return "–";
        try { String h = Uri.parse(url).getHost(); return h == null ? url : h.replaceFirst("^www\\.", ""); } catch (Exception e) { return url; }
    }
    private static String srcName(String k) {
        switch (k) { case "OSM": return "OSM"; case "en.wikipedia": return "ویکی‌پدیای انگلیسی"; case "fa.wikipedia": return "ویکی‌پدیای فارسی"; case "wikidata": return "ویکی‌داده"; default: return k; }
    }
    private static String nz(String s) { return s == null ? "" : s; }
}

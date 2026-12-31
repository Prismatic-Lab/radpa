package com.sivr.radpa;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.ui.BottomNav;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Ui;

/** Hosts the five tabs and the custom bottom navigation. Tab order (RTL, right→left): نقشه، دفترچه، ثبت، ایمنی، بیشتر. */
public class MainActivity extends BaseAct implements RecState.Listener {
    public static final int TAB_MAP = 0, TAB_LOG = 1, TAB_REC = 2, TAB_SAFE = 3, TAB_MORE = 4;
    private final Screen[] screens = new Screen[5];
    private FrameLayout container;
    private BottomNav nav;
    private int current = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        container = new FrameLayout(this);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-1, -1);
        cp.bottomMargin = BottomNav.barHeight();
        root.addView(container, cp);
        nav = new BottomNav(this);
        root.addView(nav, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        nav.setListener(this::show);
        setRoot(root);
        int tab = b != null && b.containsKey("cur_tab") ? b.getInt("cur_tab") // recreated (theme switch): stay on the same tab
                : getIntent().getIntExtra("tab", Db.activeTrip(Db.get(this)) != null ? TAB_REC : TAB_MAP);
        show(tab);
        handleIntent(getIntent());
        if (!Prefs.b(Prefs.ONBOARDED, false)) root.post(this::firstRun);
        new Thread(() -> Reminders.rearm(getApplicationContext())).start();
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        if (i.hasExtra("tab")) {
            int t = i.getIntExtra("tab", current);
            if (t == current && screens[t] != null) screens[t].onShow(); else show(t);
        }
        handleIntent(i);
    }
    private void handleIntent(Intent i) {
        if (i == null) return;
        long fr = i.getLongExtra("follow_route", 0);
        if (fr > 0) { i.removeExtra("follow_route"); followRoute(fr); return; }
        Uri u = null;
        if (Intent.ACTION_VIEW.equals(i.getAction())) u = i.getData();
        else if (Intent.ACTION_SEND.equals(i.getAction())) u = i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u == null) return;
        i.setAction(null);
        importGpx(u);
    }
    public void importGpx(Uri u) {
        final Uri fu = u;
        new Thread(() -> {
            GpxIO.ImportResult r = GpxIO.importUri(this, fu);
            runOnUiThread(() -> {
                if (r.error != null) { Ui.toast(this, r.error); return; }
                Ui.dialog(this, "مسیر وارد شد", Ui.body(this, "«" + r.name + "»\n" + com.sivr.radpa.core.Fa.grp(r.points) + " نقطهٔ مسیر · " +
                                com.sivr.radpa.core.Fa.d(r.waypoints) + " نقطهٔ نشانه"),
                        "دنبال کردن روی نقشه", (Ui.Act) d -> { d.dismiss(); followRoute(r.routeId); },
                        "بعداً", null);
            });
        }).start();
    }
    public void followRoute(long id) {
        Prefs.put(Prefs.ROUTE, id);
        RecordService.routeChanged(this);
        show(TAB_MAP);
        ((MapScreen) screens[TAB_MAP]).routeChanged(true);
    }
    public void show(int tab) {
        if (tab == current) return;
        if (current >= 0 && screens[current] != null) { screens[current].onHide(); screens[current].setVisibility(View.GONE); }
        if (screens[tab] == null) {
            switch (tab) {
                case TAB_MAP: screens[tab] = new MapScreen(this); break;
                case TAB_LOG: screens[tab] = new LogScreen(this); break;
                case TAB_REC: screens[tab] = new RecordScreen(this); break;
                case TAB_SAFE: screens[tab] = new SafetyScreen(this); break;
                default: screens[tab] = new MoreScreen(this); break;
            }
            container.addView(screens[tab], new FrameLayout.LayoutParams(-1, -1));
        }
        screens[tab].setVisibility(View.VISIBLE);
        if (current >= 0) { screens[tab].setAlpha(0f); screens[tab].animate().alpha(1f).setDuration(150).start(); } // soft cross-fade between tabs
        current = tab;
        nav.select(tab);
        screens[tab].onShow();
    }
    public Screen screen(int tab) { return screens[tab]; }
    @Override protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); o.putInt("cur_tab", current); }

    @Override protected void onResume() {
        super.onResume();
        RecState.add(this);
        onRecUpdate();
        // crash recovery: a trip was recording but the process died → resume the service
        if (RecState.status == RecState.IDLE && Db.activeTrip(Db.get(this)) != null && has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            RecordService.send(this, RecordService.A_START);
            Ui.toast(this, "ثبت مسیرِ قبلی ادامه یافت");
        }
        if (current >= 0 && screens[current] != null) screens[current].onActResume();
    }
    @Override protected void onPause() {
        super.onPause();
        RecState.remove(this);
        nav.setRecording(false); // stop the pulse animation while not visible
        if (current >= 0 && screens[current] != null) screens[current].onActPause();
    }
    @Override public void onRecUpdate() { nav.setRecording(RecState.status != RecState.IDLE); }

    private void firstRun() {
        startActivity(new Intent(this, OnboardingActivity.class));
    }
}

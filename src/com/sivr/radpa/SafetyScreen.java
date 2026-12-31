package com.sivr.radpa;

import android.Manifest;
import android.app.NotificationManager;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.sivr.radpa.core.Fa;
import com.sivr.radpa.core.Jalali;
import com.sivr.radpa.ui.Chamfer;
import com.sivr.radpa.ui.ContourDrawable;
import com.sivr.radpa.ui.HoldButton;
import com.sivr.radpa.ui.IconView;
import com.sivr.radpa.ui.Icons;
import com.sivr.radpa.ui.Segmented;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Toggle;
import com.sivr.radpa.ui.Ui;

import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Safety tab: SOS SMS, emergency calls, coordinates, signals, return-time alarm, breadcrumbs, contacts. */
public class SafetyScreen extends Screen implements LocationHub.Listener {
    private final TextView fixLine, coords, retStatus, crumbInfo;
    private final LinearLayout contactsBox;
    private final Toggle crumbToggle;
    private final Segmented crumbSeg;
    private FrameLayout overlay;
    private boolean shown;

    public SafetyScreen(MainActivity a) {
        super(a);
        ScrollView sv = new ScrollView(a);
        LinearLayout col = Ui.col(a);
        sv.addView(col);
        addView(sv, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout head = Ui.col(a);
        head.setBackground(new ContourDrawable(112));
        head.setPadding(T.dpi(T.GUTTER), T.dpi(T.GUTTER), T.dpi(T.GUTTER), T.dpi(T.S1));
        head.addView(Ui.title(a, "ایمنی"));
        head.addView(Ui.muted(a, "همهٔ این ابزارها بدون اینترنت کار می‌کنند؛ پیامک به آنتن تلفن نیاز دارد."));
        HoldButton sos = new HoldButton(a, 3000, T.RED, "SOS", "۳ ثانیه نگه دارید");
        sos.setListener(this::onSosHeld);
        head.addView(sos, Ui.lpm(-1, T.dpi(250), 0, 8, 0, 0));
        fixLine = Ui.text(a, "", T.FS_CAPTION, T.MUTED, T.REG);
        fixLine.setGravity(Gravity.CENTER);
        head.addView(fixLine);
        col.addView(head);

        LinearLayout calls = Ui.row(a);
        calls.setPadding(T.dpi(16), T.dpi(14), T.dpi(16), T.dpi(6));
        calls.addView(callBtn("۱۱۲", "هلال احمر · امداد کوهستان", "112"), Ui.lpw(1));
        View g = new View(a); calls.addView(g, new LinearLayout.LayoutParams(T.dpi(10), 1));
        calls.addView(callBtn("۱۱۵", "اورژانس", "115"), Ui.lpw(1));
        col.addView(calls);

        // coordinates
        col.addView(Ui.section(a, "مختصات من"));
        coords = Ui.text(a, "–", 20, T.TEXT, T.BOLD);
        coords.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(2));
        col.addView(coords);
        LinearLayout cr = Ui.listRow(a, Icons.SCREEN, "نمایش بزرگ مختصات", "اعشاری، درجه‌دقیقه‌ثانیه و UTM — برای خواندن پشت تلفن", null);
        cr.setOnClickListener(v -> a.startActivity(new Intent(a, CoordsActivity.class)));
        col.addView(cr);

        // signals
        col.addView(Ui.section(a, "علامت‌دهی"));
        LinearLayout sg = Ui.row(a);
        sg.setPadding(T.dpi(16), T.dpi(6), T.dpi(16), T.dpi(6));
        sg.addView(tool(Icons.TORCH, "چراغ SOS", 0), Ui.lpw(1));
        sg.addView(tool(Icons.WHISTLE, "سوت", 1), Ui.lpw(1));
        sg.addView(tool(Icons.SCREEN, "صفحهٔ چشمک‌زن", 2), Ui.lpw(1));
        col.addView(sg);

        // return-time alarm
        col.addView(Ui.section(a, "هشدار زمان بازگشت"));
        retStatus = Ui.body(a, "");
        retStatus.setPadding(T.dpi(20), T.dpi(4), T.dpi(20), T.dpi(6));
        col.addView(retStatus);
        LinearLayout rb = Ui.row(a);
        rb.setPadding(T.dpi(16), 0, T.dpi(16), T.dpi(4));
        TextView setR = Ui.button(a, "تنظیم زمان بازگشت", Ui.BTN_FILL);
        setR.setOnClickListener(v -> Pickers.returnTime(a, Prefs.l(Prefs.RETURN_MS, 0), ms -> {
            if (Build.VERSION.SDK_INT >= 31 && !ReturnAlarm.canExact(a)) Ui.toast(a, "برای دقت هشدار، مجوز «هشدارهای دقیق» را در راهنمای باتری بدهید");
            ReturnAlarm.set(a, ms); refresh();
            if (Db.contacts(Db.get(a)).isEmpty()) Ui.toast(a, "مخاطب اضطراری ندارید؛ پیامک تأخیر ارسال نخواهد شد");
        }));
        TextView clr = Ui.button(a, "لغو", Ui.BTN_GHOST);
        clr.setOnClickListener(v -> { ReturnAlarm.cancel(a); refresh(); });
        rb.addView(setR, Ui.lpw(1)); rb.addView(clr);
        col.addView(rb);

        // breadcrumbs
        col.addView(Ui.section(a, "ردپای پیامکی"));
        LinearLayout br = Ui.row(a);
        br.setPadding(T.dpi(20), T.dpi(6), T.dpi(20), T.dpi(6));
        br.addView(Ui.body(a, "ارسال خودکار موقعیت هنگام ثبت مسیر"), Ui.lpw(1));
        crumbToggle = new Toggle(a, Prefs.b(Prefs.CRUMB_ON, false));
        br.addView(crumbToggle);
        col.addView(br);
        crumbSeg = new Segmented(a, new String[]{"هر ۳۰ دقیقه", "هر ۶۰ دقیقه"}, Prefs.i(Prefs.CRUMB_MIN, 30) == 60 ? 1 : 0);
        col.addView(crumbSeg, Ui.lpm(-1, -2, 20, 4, 20, 4));
        crumbInfo = Ui.muted(a, "");
        crumbInfo.setPadding(T.dpi(20), T.dpi(2), T.dpi(20), T.dpi(4));
        col.addView(crumbInfo);
        crumbInfo.setOnClickListener(v -> chooseCrumbContact());
        crumbToggle.setListener(on -> {
            if (on) a.withPerms(new String[]{Manifest.permission.SEND_SMS}, () -> {
                if (Prefs.l(Prefs.CRUMB_CONTACT, 0) == 0) chooseCrumbContact();
                Prefs.put(Prefs.CRUMB_ON, true); RecordService.crumbSettingsChanged(); refresh();
            }, () -> { crumbToggle.set(false, false); Ui.toast(a, "بدون مجوز پیامک ممکن نیست"); });
            else { Prefs.put(Prefs.CRUMB_ON, false); RecordService.crumbSettingsChanged(); refresh(); }
        });
        crumbSeg.setListener(i -> { Prefs.put(Prefs.CRUMB_MIN, i == 1 ? 60 : 30); RecordService.crumbSettingsChanged(); });

        // contacts
        col.addView(Ui.section(a, "مخاطبان اضطراری"));
        contactsBox = Ui.col(a);
        col.addView(contactsBox);
        LinearLayout ab = Ui.row(a);
        ab.setPadding(T.dpi(16), T.dpi(8), T.dpi(16), T.dpi(30));
        TextView pick = Ui.button(a, "از دفترچه تلفن", Ui.BTN_FILL);
        pick.setOnClickListener(v -> pickContact());
        TextView man = Ui.button(a, "ورود دستی", Ui.BTN_OUTLINE);
        man.setOnClickListener(v -> manualContact());
        ab.addView(pick, Ui.lpw(1)); View g2 = new View(a); ab.addView(g2, new LinearLayout.LayoutParams(T.dpi(10), 1)); ab.addView(man, Ui.lpw(1));
        col.addView(ab);
        refresh();
    }
    private View callBtn(String num, String label, String dial) {
        LinearLayout b = Ui.col(a);
        b.setGravity(Gravity.CENTER);
        b.setPadding(T.dpi(8), T.dpi(10), T.dpi(8), T.dpi(10));
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(T.alpha(T.SAND, 0.2f)),
                new Chamfer(T.SURF, T.INK2, 1, T.R_L), new Chamfer(0xFFFFFFFF, 0, 0, T.R_L)));
        LinearLayout r = Ui.row(a); r.setGravity(Gravity.CENTER);
        IconView ic = new IconView(a, Icons.PHONE, T.ORANGE);
        r.addView(ic, new LinearLayout.LayoutParams(T.dpi(22), T.dpi(22)));
        TextView n = Ui.text(a, num, T.FS_DISPLAY, T.TEXT, T.BOLD); n.setPadding(T.dpi(8), 0, 0, 0);
        r.addView(n);
        b.addView(r);
        TextView l = Ui.muted(a, label); l.setGravity(Gravity.CENTER); b.addView(l);
        b.setClickable(true);
        b.setOnClickListener(v -> call(dial));
        return b;
    }
    private void call(String number) {
        boolean direct = Prefs.b(Prefs.DIRECT_CALL, false) && a.has(Manifest.permission.CALL_PHONE);
        Intent i = new Intent(direct ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.parse("tel:" + number));
        try { a.startActivity(i); } catch (Exception e) { Ui.toast(a, "تماس ممکن نشد"); }
    }
    private View tool(int icon, String label, int mode) {
        LinearLayout b = Ui.col(a);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, T.dpi(10), 0, T.dpi(10));
        IconView ic = new IconView(a, icon, T.SAND);
        b.addView(ic, new LinearLayout.LayoutParams(T.dpi(30), T.dpi(30)));
        TextView l = Ui.text(a, label, T.FS_CAPTION, T.TEXT, T.MED); l.setGravity(Gravity.CENTER); b.addView(l);
        Ui.rippleRow(b);
        b.setOnClickListener(v -> a.startActivity(new Intent(a, SignalActivity.class).putExtra("mode", mode)));
        return b;
    }

    @Override public void onShow() {
        shown = true;
        LocationHub hub = LocationHub.get(a);
        hub.addListener(this);
        if (hub.hasPermission()) hub.acquire("safety");
        refresh();
    }
    @Override public void onHide() { shown = false; LocationHub.get(a).removeListener(this); LocationHub.get(a).release("safety"); }
    @Override public void onActResume() { if (shown) onShow(); }
    @Override public void onActPause() { if (shown) LocationHub.get(a).release("safety"); }
    @Override public void onFix(Location l) { refreshFix(); }

    private void refreshFix() {
        LocationHub hub = LocationHub.get(a);
        Location l = hub.last();
        int nc = Db.contacts(Db.get(a)).size();
        String c = nc == 0 ? "هیچ مخاطب اضطراری ثبت نشده" : Fa.d(nc) + " مخاطب اضطراری";
        if (l == null) { fixLine.setText("بدون موقعیت GPS · " + c); coords.setText("در انتظار GPS…"); return; }
        long age = hub.fixAgeMs();
        String ag = age < 60000 ? Fa.d(age / 1000) + " ثانیه پیش" : Fa.durWords(age) + " پیش";
        fixLine.setText("GPS ±" + Fa.grp(Math.round(l.getAccuracy())) + " م · " + ag + " · " + c);
        fixLine.setTextColor(nc == 0 ? T.ORANGE : T.MUTED);
        coords.setText(Fa.d(String.format(Locale.US, "%.5f , %.5f", l.getLatitude(), l.getLongitude())));
    }
    private void refresh() {
        refreshFix();
        long r = Prefs.l(Prefs.RETURN_MS, 0);
        int off = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
        if (r > 0) {
            int[] j = Jalali.fromMillis(r, off);
            retStatus.setText("هشدار برای " + Jalali.WEEKDAYS[j[5]] + " " + Fa.d(j[2]) + " " + Jalali.MONTHS[j[1] - 1] + " ساعت " + Fa.hm(j[3], j[4]) +
                    " تنظیم است. اگر تا " + Fa.d(Prefs.i(Prefs.GRACE_MIN, 30)) + " دقیقه بعد پاسخ ندهید، موقعیت شما برای مخاطبان پیامک می‌شود.");
            retStatus.setTextColor(T.TEXT);
        } else { retStatus.setText("تنظیم نشده. پیش از رفتن، زمان بازگشت را تعیین کنید."); retStatus.setTextColor(T.MUTED); }
        long cid = Prefs.l(Prefs.CRUMB_CONTACT, 0);
        String cn = null;
        List<Db.Contact> cs = Db.contacts(Db.get(a));
        for (Db.Contact k : cs) if (k.id == cid) cn = k.name == null || k.name.isEmpty() ? k.phone : k.name;
        crumbInfo.setText(cn == null ? "گیرنده: انتخاب نشده (بزنید)" : "گیرنده: " + cn + " (برای تغییر بزنید)");
        contactsBox.removeAllViews();
        if (cs.isEmpty()) {
            TextView t = Ui.muted(a, "هنوز مخاطبی اضافه نکرده‌اید. پیامک SOS و هشدار تأخیر به این افراد ارسال می‌شود.");
            t.setPadding(T.dpi(20), T.dpi(8), T.dpi(20), T.dpi(8));
            contactsBox.addView(t);
        }
        for (Db.Contact k : cs) {
            IconView del = new IconView(a, Icons.TRASH, T.MUTED);
            del.setPadding(T.dpi(8), T.dpi(8), T.dpi(8), T.dpi(8));
            LinearLayout row = Ui.listRow(a, Icons.USER, k.name == null || k.name.isEmpty() ? "بی‌نام" : k.name, Fa.d(k.phone), del);
            ((LinearLayout.LayoutParams) del.getLayoutParams()).width = T.dpi(40);
            ((LinearLayout.LayoutParams) del.getLayoutParams()).height = T.dpi(40);
            del.setOnClickListener(v -> Ui.confirm(a, "حذف مخاطب", "«" + (k.name == null ? k.phone : k.name) + "» از فهرست اضطراری حذف شود؟", "!حذف", () -> {
                Db.get(a).delete("contacts", "id=?", new String[]{"" + k.id}); refresh();
            }));
            row.setOnClickListener(v -> testSms(k));
            contactsBox.addView(row);
            contactsBox.addView(Ui.hair(a));
        }
    }
    private void testSms(Db.Contact k) {
        Ui.confirm(a, "پیامک آزمایشی", "یک پیامک آزمایشی با موقعیت فعلی به " + Fa.d(k.phone) + " ارسال شود؟ (هزینهٔ پیامک عادی)", "ارسال", () ->
                a.withPerms(new String[]{Manifest.permission.SEND_SMS}, () -> {
                    Location l = LocationHub.get(a).bestLastKnown();
                    String t = "پیام آزمایشی ردپا — نیازی به اقدام نیست.\n" + Sms.text("crumb", l);
                    Ui.toast(a, Sms.send(a, k.phone, t, "test") ? "ارسال شد" : "ارسال ناموفق");
                }, () -> Ui.toast(a, "مجوز پیامک داده نشد")));
    }
    private void addContact(String name, String phone) {
        phone = Fa.ascii(phone).replaceAll("[^0-9+]", "");
        if (phone.length() < 4) { Ui.toast(a, "شماره معتبر نیست"); return; }
        ContentValues v = new ContentValues(); v.put("name", name); v.put("phone", phone);
        long id = Db.get(a).insert("contacts", null, v);
        if (Prefs.l(Prefs.CRUMB_CONTACT, 0) == 0) Prefs.put(Prefs.CRUMB_CONTACT, id);
        refresh();
        a.withPerms(new String[]{Manifest.permission.SEND_SMS}, () -> {}, () -> Ui.toast(a, "برای ارسال SOS، مجوز پیامک لازم است"));
    }
    private void pickContact() {
        Intent i = new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
        a.startForResult(i, (code, data) -> {
            if (code != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return;
            try (Cursor c = a.getContentResolver().query(data.getData(), new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null)) {
                if (c != null && c.moveToFirst()) addContact(c.getString(0), c.getString(1));
            } catch (Exception e) { Ui.toast(a, "خواندن مخاطب ممکن نشد؛ دستی وارد کنید"); }
        });
    }
    private void manualContact() {
        LinearLayout l = Ui.col(a);
        EditText n = Ui.edit(a, "نام", "", false);
        EditText p = Ui.edit(a, "شماره موبایل", "", false);
        p.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        l.addView(n); l.addView(p, Ui.lpm(-1, -2, 0, 10, 0, 0));
        Ui.dialog(a, "مخاطب اضطراری", l, "افزودن", (Ui.Act) d -> { d.dismiss(); addContact(n.getText().toString().trim(), p.getText().toString()); }, "انصراف", null);
    }
    private void chooseCrumbContact() {
        List<Db.Contact> cs = Db.contacts(Db.get(a));
        if (cs.isEmpty()) { Ui.toast(a, "ابتدا یک مخاطب اضطراری اضافه کنید"); return; }
        LinearLayout l = Ui.col(a);
        final android.app.Dialog[] dd = new android.app.Dialog[1];
        for (Db.Contact k : cs) {
            LinearLayout r = Ui.listRow(a, Icons.USER, k.name == null || k.name.isEmpty() ? k.phone : k.name, Fa.d(k.phone), null);
            r.setOnClickListener(v -> { Prefs.put(Prefs.CRUMB_CONTACT, k.id); refresh(); if (dd[0] != null) dd[0].dismiss(); });
            l.addView(r);
        }
        dd[0] = Ui.dialog(a, "گیرندهٔ ردپای پیامکی", l, "بستن", null);
    }

    // ---- SOS ----
    private void onSosHeld() {
        if (Db.contacts(Db.get(a)).isEmpty()) {
            Ui.dialog(a, "مخاطب اضطراری ندارید", Ui.body(a, "پیامک SOS به مخاطبان اضطراری ارسال می‌شود. اکنون مستقیم با ۱۱۲ تماس بگیرید یا مخاطب اضافه کنید."),
                    "تماس با ۱۱۲", (Ui.Act) d -> { d.dismiss(); call("112"); }, "بستن", null);
            return;
        }
        a.withPerms(new String[]{Manifest.permission.SEND_SMS}, this::countdown, () -> {
            Ui.dialog(a, "مجوز پیامک داده نشد", Ui.body(a, "بدون مجوز پیامک، SOS ارسال نمی‌شود. با ۱۱۲ تماس بگیرید."),
                    "تماس با ۱۱۲", (Ui.Act) d -> { d.dismiss(); call("112"); }, "تنظیمات برنامه", (Ui.Act) d -> {
                        d.dismiss(); a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName())));
                    });
        });
    }
    private int count;
    private void countdown() {
        if (overlay != null) return;
        overlay = new FrameLayout(a);
        overlay.setBackgroundColor(T.alpha(T.ALARM_BG, 0.96f));
        overlay.setClickable(true);
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER);
        TextView t = Ui.text(a, "ارسال پیامک اضطراری در", T.FS_H1, T.TEXT, T.MED); t.setGravity(Gravity.CENTER);
        TextView n = Ui.text(a, "۵", 120, T.RED, T.BOLD); n.setGravity(Gravity.CENTER);
        TextView s = Ui.muted(a, "به همهٔ مخاطبان اضطراری، با مختصات دقیق"); s.setGravity(Gravity.CENTER);
        TextView cancel = Ui.button(a, "لغو", Ui.BTN_FILL);
        cancel.setTextSize(20);
        c.addView(t); c.addView(n); c.addView(s);
        c.addView(cancel, Ui.lpm(T.dpi(220), T.dpi(64), 0, 30, 0, 0));
        overlay.addView(c, new FrameLayout.LayoutParams(-1, -1));
        addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        count = 5;
        Runnable tick = new Runnable() {
            @Override public void run() {
                if (overlay == null) return;
                count--;
                if (count <= 0) { sendSos(); return; }
                n.setText(Fa.d(count));
                n.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                postDelayed(this, 1000);
            }
        };
        cancel.setOnClickListener(v -> { removeCallbacks(tick); removeView(overlay); overlay = null; Ui.toast(a, "لغو شد"); });
        postDelayed(tick, 1000);
        LocationHub.get(a).acquire("sos-warm"); // warm up GPS during countdown
    }
    private void sendSos() {
        if (overlay == null) return;
        overlay.removeAllViews();
        TextView t = Ui.text(a, "در حال دریافت موقعیت…\n(حداکثر ۲۰ ثانیه)", T.FS_H1, T.TEXT, T.MED); t.setGravity(Gravity.CENTER);
        overlay.addView(t, new FrameLayout.LayoutParams(-1, -1));
        LocationHub.get(a).freshFix(20000, l -> {
            LocationHub.get(a).release("sos-warm");
            Location loc = l != null ? l : LocationHub.get(a).bestLastKnown();
            int n = Sms.sendAll(a, "sos", loc);
            if (overlay != null) { removeView(overlay); overlay = null; }
            String msg = n > 0 ? "پیامک SOS برای " + Fa.d(n) + " مخاطب ارسال شد.\n" : "ارسال پیامک ممکن نشد (آنتن یا سیم‌کارت را بررسی کنید).\n";
            if (loc != null) msg += Fa.d(String.format(Locale.US, "%.5f, %.5f", loc.getLatitude(), loc.getLongitude())) + (l == null ? "\n(آخرین موقعیت شناخته‌شده)" : "");
            else msg += "موقعیتی در دسترس نبود.";
            msg += "\n\nدر صورت امکان با ۱۱۲ تماس بگیرید و در محل بمانید.";
            Ui.dialog(a, n > 0 ? "SOS ارسال شد" : "SOS ارسال نشد", Ui.body(a, msg),
                    "تماس با ۱۱۲", (Ui.Act) d -> { d.dismiss(); call("112"); },
                    "ارسال دوباره", (Ui.Act) d -> { d.dismiss(); Sms.sendAll(a, "sos", LocationHub.get(a).bestLastKnown()); Ui.toast(a, "دوباره ارسال شد"); });
        });
    }
}

package com.sivr.radpa;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.sivr.radpa.core.Training;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/** Training plans in SQLite (training_plan / training_session). One active plan at a time; start_ms = local midnight of its first Saturday. */
public final class Train {
    private Train() {}
    public static final long DAY = 86400000L;

    public static final class Plan {
        public long id, targetMs, startMs; public int level, weeks, peakId; public double targetEle; public String name; public final List<String> advice = new ArrayList<>();
    }
    public static final class Sess {
        public long id, doneMs; public int week, day, minutes, ascent; public String kind, title, detail; public double packKg; public boolean done;
    }
    static int off(long ms) { return TimeZone.getDefault().getOffset(ms) / 60000; }
    /** local day number (days since epoch in local time) */
    public static long dayNum(long ms) { return Math.floorDiv(ms + off(ms) * 60000L, DAY); }
    public static long midnightOfDay(long dayNum) { long guess = dayNum * DAY; return guess - off(guess) * 60000L; }
    /** local midnight of the Saturday on/before ms */
    public static long saturdayOnOrBefore(long ms) {
        long d = dayNum(ms);
        int wd = (int) Math.floorMod(d + 2440588L + 2, 7L); // Jalali.weekday on JDN, 0 = Saturday
        return midnightOfDay(d - wd);
    }

    public static Plan active(Context c) {
        try (Cursor k = Db.get(c).rawQuery("SELECT id,name,target_ele,peak_id,target_ms,start_ms,level,weeks,advice FROM training_plan WHERE active=1 ORDER BY id DESC LIMIT 1", null)) {
            if (!k.moveToFirst()) return null;
            Plan p = new Plan();
            p.id = k.getLong(0); p.name = k.getString(1); p.targetEle = k.getDouble(2); p.peakId = k.isNull(3) ? 0 : k.getInt(3);
            p.targetMs = k.getLong(4); p.startMs = k.getLong(5); p.level = k.getInt(6); p.weeks = k.getInt(7);
            String adv = k.getString(8);
            if (adv != null) for (String s : adv.split("\n")) if (!s.trim().isEmpty()) p.advice.add(s);
            return p;
        }
    }
    public static List<Sess> sessions(Context c, long planId) {
        List<Sess> r = new ArrayList<>();
        try (Cursor k = Db.get(c).rawQuery("SELECT id,week,day,kind,title,detail,minutes,ascent,pack_kg,done,done_ms FROM training_session WHERE plan_id=? ORDER BY week,day,id", new String[]{"" + planId})) {
            while (k.moveToNext()) {
                Sess s = new Sess();
                s.id = k.getLong(0); s.week = k.getInt(1); s.day = k.getInt(2); s.kind = k.getString(3); s.title = k.getString(4); s.detail = k.getString(5);
                s.minutes = k.getInt(6); s.ascent = k.getInt(7); s.packKg = k.getDouble(8); s.done = k.getInt(9) != 0; s.doneMs = k.isNull(10) ? 0 : k.getLong(10);
                r.add(s);
            }
        }
        return r;
    }
    /** index of the plan day for ms (0-based from start), may be negative or past the end */
    public static int dayIndex(Plan p, long ms) { return (int) (dayNum(ms) - dayNum(p.startMs)); }
    public static long dateOf(Plan p, int week, int day) { return midnightOfDay(dayNum(p.startMs) + week * 7L + day); }
    public static Sess today(Context c, Plan p, long now) {
        int di = dayIndex(p, now);
        if (di < 0) return null;
        for (Sess s : sessions(c, p.id)) if (s.week * 7 + s.day == di) return s;
        return null;
    }
    public static void setDone(Context c, long sessId, boolean done) {
        ContentValues v = new ContentValues();
        v.put("done", done ? 1 : 0);
        if (done) v.put("done_ms", System.currentTimeMillis()); else v.putNull("done_ms");
        Db.get(c).update("training_session", v, "id=?", new String[]{"" + sessId});
    }
    /** Saves a generated plan as the (only) active plan. */
    public static long save(Context c, Training.Plan g, String name, int peakId, long targetMs, long startMs) {
        SQLiteDatabase db = Db.get(c);
        db.beginTransaction();
        try {
            db.execSQL("UPDATE training_plan SET active=0");
            ContentValues v = new ContentValues();
            v.put("name", name); v.put("target_ele", g.targetEle); if (peakId > 0) v.put("peak_id", peakId);
            v.put("target_ms", targetMs); v.put("start_ms", startMs); v.put("level", g.level); v.put("weeks", g.weeks);
            v.put("advice", android.text.TextUtils.join("\n", g.advice)); v.put("created_ms", System.currentTimeMillis()); v.put("active", 1);
            long id = db.insert("training_plan", null, v);
            for (Training.Week w : g.weekList) for (Training.Session s : w.sessions) {
                ContentValues sv = new ContentValues();
                sv.put("plan_id", id); sv.put("week", s.week); sv.put("day", s.day); sv.put("kind", s.kind); sv.put("title", s.title);
                sv.put("detail", s.detail); sv.put("minutes", s.minutes); sv.put("ascent", s.ascent); sv.put("pack_kg", s.packKg);
                db.insert("training_session", null, sv);
            }
            db.setTransactionSuccessful();
            return id;
        } finally { db.endTransaction(); }
    }
    public static void delete(Context c, long planId) {
        SQLiteDatabase db = Db.get(c);
        db.delete("training_session", "plan_id=?", new String[]{"" + planId});
        db.delete("training_plan", "id=?", new String[]{"" + planId});
    }
}

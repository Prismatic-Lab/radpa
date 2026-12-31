package com.sivr.radpa;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.sivr.radpa.core.Checklists.Template;

import java.util.ArrayList;
import java.util.List;

/** Checklist storage (checklists / checklist_items tables). */
public final class Checklists {
    private Checklists() {}
    public static final class List1 { public long id, tripId; public String name, template; public int total, done; }
    public static final class Item { public long id; public String cat, text; public boolean done; public int sort; }

    public static long create(Context c, String name, Template t) {
        SQLiteDatabase db = Db.get(c);
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            long now = System.currentTimeMillis();
            v.put("name", name); v.put("template", t == null ? null : t.id); v.put("created_ms", now); v.put("updated_ms", now);
            long id = db.insert("checklists", null, v);
            if (t != null) {
                int s = 0;
                for (String[] cat : t.cats) for (int k = 1; k < cat.length; k++) {
                    ContentValues iv = new ContentValues();
                    iv.put("list_id", id); iv.put("cat", cat[0]); iv.put("text", cat[k]); iv.put("sort", s++);
                    db.insert("checklist_items", null, iv);
                }
            }
            db.setTransactionSuccessful();
            return id;
        } finally { db.endTransaction(); }
    }
    public static List<List1> lists(Context c, String where, String[] args) {
        List<List1> r = new ArrayList<>();
        try (Cursor cu = Db.get(c).rawQuery("SELECT l.id,l.name,l.template,l.trip_id,(SELECT COUNT(*) FROM checklist_items i WHERE i.list_id=l.id)," +
                "(SELECT COUNT(*) FROM checklist_items i WHERE i.list_id=l.id AND i.done=1) FROM checklists l" + (where == null ? "" : " WHERE " + where) + " ORDER BY l.updated_ms DESC", args)) {
            while (cu.moveToNext()) {
                List1 l = new List1();
                l.id = cu.getLong(0); l.name = cu.getString(1); l.template = cu.getString(2); l.tripId = cu.isNull(3) ? 0 : cu.getLong(3);
                l.total = cu.getInt(4); l.done = cu.getInt(5); r.add(l);
            }
        }
        return r;
    }
    public static List1 list(Context c, long id) { List<List1> l = lists(c, "l.id=?", new String[]{"" + id}); return l.isEmpty() ? null : l.get(0); }
    public static List<Item> items(Context c, long listId) {
        List<Item> r = new ArrayList<>();
        try (Cursor cu = Db.get(c).rawQuery("SELECT id,cat,text,done,sort FROM checklist_items WHERE list_id=? ORDER BY sort,id", new String[]{"" + listId})) {
            while (cu.moveToNext()) { Item i = new Item(); i.id = cu.getLong(0); i.cat = cu.getString(1); i.text = cu.getString(2); i.done = cu.getInt(3) != 0; i.sort = cu.getInt(4); r.add(i); }
        }
        return r;
    }
    public static void touch(Context c, long listId) { ContentValues v = new ContentValues(); v.put("updated_ms", System.currentTimeMillis()); Db.get(c).update("checklists", v, "id=?", new String[]{"" + listId}); }
    public static void delete(Context c, long listId) {
        Db.get(c).delete("checklist_items", "list_id=?", new String[]{"" + listId});
        Db.get(c).delete("checklists", "id=?", new String[]{"" + listId});
    }
}

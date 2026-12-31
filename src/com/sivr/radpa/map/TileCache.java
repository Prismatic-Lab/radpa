package com.sivr.radpa.map;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * Disk tile cache (MBTiles-like SQLite). Tiles from downloaded regions are pinned (never evicted);
 * browsed tiles are evicted LRU beyond a size budget.
 */
public final class TileCache extends SQLiteOpenHelper {
    private static TileCache inst;
    public static synchronized TileCache get(Context c) { if (inst == null) inst = new TileCache(c.getApplicationContext()); return inst; }
    /** Backup restore swaps tiles.db; the next get() reopens it. */
    public static synchronized void closeAll() { if (inst != null) { try { inst.close(); } catch (Exception ignored) {} inst = null; } }
    private TileCache(Context c) { super(c, "tiles.db", null, 1); setWriteAheadLoggingEnabled(true); }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE tiles(src TEXT NOT NULL, z INTEGER NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, data BLOB, ts INTEGER, pinned INTEGER DEFAULT 0, size INTEGER, PRIMARY KEY(src,z,x,y))");
        db.execSQL("CREATE INDEX tiles_lru ON tiles(pinned, ts)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) {}
    private SQLiteDatabase db() { return getWritableDatabase(); }

    public byte[] read(String src, int z, int x, int y) {
        try (Cursor c = db().rawQuery("SELECT data FROM tiles WHERE src=? AND z=? AND x=? AND y=?", new String[]{src, "" + z, "" + x, "" + y})) {
            return c.moveToFirst() ? c.getBlob(0) : null;
        } catch (Exception e) { return null; }
    }
    public boolean has(String src, int z, int x, int y) {
        return DatabaseUtils.longForQuery(db(), "SELECT COUNT(*) FROM tiles WHERE src=? AND z=? AND x=? AND y=?", new String[]{src, "" + z, "" + x, "" + y}) > 0;
    }
    public void write(String src, int z, int x, int y, byte[] data, boolean pinned) {
        try {
            ContentValues v = new ContentValues();
            v.put("src", src); v.put("z", z); v.put("x", x); v.put("y", y); v.put("data", data);
            v.put("ts", System.currentTimeMillis()); v.put("size", data.length);
            boolean was = false;
            if (!pinned) was = DatabaseUtils.longForQuery(db(), "SELECT COUNT(*) FROM tiles WHERE src=? AND z=? AND x=? AND y=? AND pinned=1", new String[]{src, "" + z, "" + x, "" + y}) > 0;
            v.put("pinned", (pinned || was) ? 1 : 0);
            db().insertWithOnConflict("tiles", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Exception ignored) {}
    }
    public void pin(String src, int z, int x, int y) {
        db().execSQL("UPDATE tiles SET pinned=1 WHERE src=? AND z=? AND x=? AND y=?", new Object[]{src, z, x, y});
    }
    public void unpinRange(String src, int z, int x0, int x1, int y0, int y1) {
        db().execSQL("UPDATE tiles SET pinned=0 WHERE src=? AND z=? AND x BETWEEN ? AND ? AND y BETWEEN ? AND ?", new Object[]{src, z, x0, x1, y0, y1});
    }
    public void pinRange(String src, int z, int x0, int x1, int y0, int y1) {
        db().execSQL("UPDATE tiles SET pinned=1 WHERE src=? AND z=? AND x BETWEEN ? AND ? AND y BETWEEN ? AND ?", new Object[]{src, z, x0, x1, y0, y1});
    }
    public long bytes(boolean pinned) {
        return DatabaseUtils.longForQuery(db(), "SELECT COALESCE(SUM(size),0) FROM tiles WHERE pinned=?", new String[]{pinned ? "1" : "0"});
    }
    /** Evicts least-recently-stored browse tiles above budget. */
    public void trim(long budget) {
        try {
            long cur = bytes(false);
            if (cur <= budget) return;
            long over = cur - budget * 8 / 10, freed = 0;
            try (Cursor c = db().rawQuery("SELECT rowid,size FROM tiles WHERE pinned=0 ORDER BY ts LIMIT 5000", null)) {
                StringBuilder ids = new StringBuilder();
                while (c.moveToNext() && freed < over) { if (ids.length() > 0) ids.append(','); ids.append(c.getLong(0)); freed += c.getLong(1); }
                if (ids.length() > 0) db().execSQL("DELETE FROM tiles WHERE rowid IN (" + ids + ")");
            }
        } catch (Exception ignored) {}
    }
    public void clearBrowse() { db().execSQL("DELETE FROM tiles WHERE pinned=0"); }
}

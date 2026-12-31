package com.sivr.radpa;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Minimal FileProvider replacement (no AndroidX): exposes files under the app's files/share and files/photos dirs.
 * URI: content://com.sivr.radpa.files/<dir>/<name>
 */
public class Provider extends ContentProvider {
    public static final String AUTH = "com.sivr.radpa.files";
    public static Uri uri(File f) { return Uri.parse("content://" + AUTH + "/" + f.getParentFile().getName() + "/" + Uri.encode(f.getName())); }
    private File file(Uri u) throws FileNotFoundException {
        java.util.List<String> s = u.getPathSegments();
        if (s.size() != 2) throw new FileNotFoundException();
        String dir = s.get(0);
        if (!dir.equals("share") && !dir.equals("photos")) throw new FileNotFoundException();
        String name = s.get(1);
        if (name.contains("/") || name.contains("..")) throw new FileNotFoundException();
        return new File(new File(getContext().getFilesDir(), dir), name);
    }
    @Override public boolean onCreate() { return true; }
    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = file(uri);
        int m = mode.contains("w") ? (ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE) : ParcelFileDescriptor.MODE_READ_ONLY;
        if (mode.contains("w")) f.getParentFile().mkdirs();
        return ParcelFileDescriptor.open(f, m);
    }
    @Override public Cursor query(Uri uri, String[] proj, String sel, String[] args, String sort) {
        try {
            File f = file(uri);
            MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
            c.addRow(new Object[]{f.getName(), f.length()});
            return c;
        } catch (Exception e) { return null; }
    }
    @Override public String getType(Uri uri) {
        String p = uri.getPath() == null ? "" : uri.getPath();
        if (p.endsWith(".gpx")) return "application/gpx+xml";
        if (p.endsWith(".jpg")) return "image/jpeg";
        return "application/octet-stream";
    }
    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}

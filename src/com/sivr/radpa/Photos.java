package com.sivr.radpa;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Copies picked/captured photos into app storage (downscaled, EXIF-rotated) with a thumbnail. */
public final class Photos {
    private Photos() {}
    public static File dir(Context c) { File d = new File(c.getFilesDir(), "photos"); d.mkdirs(); return d; }
    public static boolean importUri(Context c, long tripId, Uri u) {
        String[] f = saveImage(c, u, "" + tripId);
        if (f == null) return false;
        ContentValues v = new ContentValues();
        v.put("trip_id", tripId); v.put("path", f[0]); v.put("thumb", f[1]); v.put("t", System.currentTimeMillis());
        Db.get(c).insert("photos", null, v);
        return true;
    }
    /** Downscaled, EXIF-rotated copy in files/photos plus a thumbnail. @return {path, thumbPath} or null */
    public static String[] saveImage(Context c, Uri u, String prefix) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); }
            if (o.outWidth <= 0) return null;
            int sample = 1; while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= 2048) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options(); o2.inSampleSize = sample;
            Bitmap b;
            try (InputStream in = c.getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in, null, o2); }
            if (b == null) return null;
            int rot = 0;
            try (InputStream in = c.getContentResolver().openInputStream(u)) {
                int or = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                rot = or == ExifInterface.ORIENTATION_ROTATE_90 ? 90 : or == ExifInterface.ORIENTATION_ROTATE_180 ? 180 : or == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
            } catch (Exception ignored) {}
            float k = Math.min(1f, 2560f / Math.max(b.getWidth(), b.getHeight()));
            if (rot != 0 || k < 1) {
                Matrix m = new Matrix(); m.postScale(k, k); m.postRotate(rot);
                Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
                if (r != b) b.recycle(); b = r;
            }
            long ts = System.currentTimeMillis();
            File f = new File(dir(c), prefix + "_" + ts + ".jpg"), th = new File(dir(c), prefix + "_" + ts + "_t.jpg");
            try (FileOutputStream os = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.JPEG, 88, os); }
            float tk = 360f / Math.min(b.getWidth(), b.getHeight());
            Bitmap t = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * tk), Math.round(b.getHeight() * tk), true);
            try (FileOutputStream os = new FileOutputStream(th)) { t.compress(Bitmap.CompressFormat.JPEG, 82, os); }
            b.recycle(); t.recycle();
            return new String[]{f.getAbsolutePath(), th.getAbsolutePath()};
        } catch (Exception e) { return null; }
    }
}

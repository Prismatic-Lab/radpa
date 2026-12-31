package com.sivr.radpa.map;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import com.sivr.radpa.Prefs;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Memory LRU → disk (TileCache) → network. Newest requests first (LIFO); stale requests are dropped. */
public final class TileLoader {
    public interface Callback { void onTile(); }
    private static TileLoader inst;
    public static synchronized TileLoader get(Context c) { if (inst == null) inst = new TileLoader(c.getApplicationContext()); return inst; }
    private final Context ctx;
    private final LruCache<String, Bitmap> mem;
    private final ConcurrentHashMap<String, Long> pending = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> failed = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> wanted = new ConcurrentHashMap<>();
    private final ThreadPoolExecutor disk, net;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile long frame;
    public Callback callback;
    private int stored;

    private TileLoader(Context c) {
        ctx = c;
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024 / 6);
        mem = new LruCache<String, Bitmap>(maxKb) { @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024; } };
        disk = new ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS, lifo());
        net = new ThreadPoolExecutor(4, 4, 30, TimeUnit.SECONDS, lifo());
    }
    @SuppressWarnings("unchecked")
    private static java.util.concurrent.BlockingQueue<Runnable> lifo() {
        return (java.util.concurrent.BlockingQueue<Runnable>) (Object) new LinkedBlockingDeque<Runnable>() {
            @Override public boolean offer(Runnable r) { return super.offerFirst(r); }
            @Override public boolean add(Runnable r) { return super.offerFirst(r); }
        };
    }
    public void beginFrame() { frame++; }
    private static String key(String src, int z, int x, int y) { return src + "/" + z + "/" + x + "/" + y; }
    /** Memory-only peek (no load). */
    public Bitmap peek(String src, int z, int x, int y) { return mem.get(key(src, z, x, y)); }
    /** Returns the tile if in memory, else schedules a load and returns null. */
    public Bitmap get(TileSource s, int z, int x, int y) {
        String src = s.cacheId(), k = key(src, z, x, y);
        Bitmap b = mem.get(k);
        if (b != null) return b;
        wanted.put(k, frame);
        if (pending.containsKey(k)) return null;
        Long f = failed.get(k);
        if (f != null && System.currentTimeMillis() - f < 30000) return null;
        pending.put(k, frame);
        disk.execute(() -> loadDisk(s, src, k, z, x, y));
        return null;
    }
    private boolean stale(String k) { Long w = wanted.get(k); return w == null || frame - w > 3; }
    private void loadDisk(TileSource s, String src, String k, int z, int x, int y) {
        if (stale(k)) { pending.remove(k); return; }
        byte[] d = TileCache.get(ctx).read(src, z, x, y);
        if (d != null) {
            Bitmap b = BitmapFactory.decodeByteArray(d, 0, d.length);
            if (b != null) { mem.put(k, b); pending.remove(k); notifyTile(); return; }
        }
        if (Prefs.b(Prefs.OFFLINE_ONLY, false) || !online() || s.url == null || s.url.isEmpty()) { pending.remove(k); failed.put(k, System.currentTimeMillis()); return; }
        net.execute(() -> loadNet(s, src, k, z, x, y));
    }
    private void loadNet(TileSource s, String src, String k, int z, int x, int y) {
        try {
            if (stale(k)) return;
            byte[] d = fetch(s.url(z, x, y));
            if (d == null) { failed.put(k, System.currentTimeMillis()); return; }
            Bitmap b = BitmapFactory.decodeByteArray(d, 0, d.length);
            if (b == null) { failed.put(k, System.currentTimeMillis()); return; }
            TileCache tc = TileCache.get(ctx);
            tc.write(src, z, x, y, d, false);
            if (++stored % 200 == 0) tc.trim(250L * 1024 * 1024);
            mem.put(k, b);
            notifyTile();
        } finally { pending.remove(k); }
    }
    private void notifyTile() {
        main.removeCallbacks(fire);
        main.postDelayed(fire, 16);
    }
    private final Runnable fire = () -> { if (callback != null) callback.onTile(); };
    public boolean online() {
        try {
            ConnectivityManager cm = ctx.getSystemService(ConnectivityManager.class);
            NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) { return true; }
    }
    public static byte[] fetch(String url) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestProperty("User-Agent", TileSource.UA);
            c.setConnectTimeout(10000); c.setReadTimeout(15000);
            if (c.getResponseCode() != 200) return null;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream(32 * 1024);
                byte[] buf = new byte[16384]; int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                return bo.toByteArray();
            }
        } catch (Exception e) { return null; }
        finally { if (c != null) c.disconnect(); }
    }
    public void clearMemory() { mem.evictAll(); failed.clear(); }
}

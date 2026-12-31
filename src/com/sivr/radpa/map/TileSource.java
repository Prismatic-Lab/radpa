package com.sivr.radpa.map;

import com.sivr.radpa.Prefs;

/** Raster tile source definition. */
public final class TileSource {
    public final String id, name, url, attribution; public final int maxZoom; public final boolean allowBulk;
    public TileSource(String id, String name, String url, int maxZoom, String attribution, boolean allowBulk) {
        this.id = id; this.name = name; this.url = url; this.maxZoom = maxZoom; this.attribution = attribution; this.allowBulk = allowBulk;
    }
    public static final String UA = "Radpa/0.1 (Android)";
    public static final TileSource OTM = new TileSource("otm", "اوپن‌توپومپ (خطوط تراز)", "https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png", 17,
            "© OpenStreetMap contributors, SRTM · style © OpenTopoMap (CC-BY-SA)", true);
    /** OSM's tile usage policy forbids bulk downloading from tile.openstreetmap.org — browsing cache only. */
    public static final TileSource OSM = new TileSource("osm", "اوپن‌استریت‌مپ استاندارد", "https://tile.openstreetmap.org/{z}/{x}/{y}.png", 19,
            "© OpenStreetMap contributors", false);
    public static TileSource custom() {
        String u = Prefs.s(Prefs.CUSTOM_URL, "");
        return new TileSource("custom", "منبع سفارشی", u, 18, "منبع سفارشی", true);
    }
    public static TileSource current() {
        String id = Prefs.s(Prefs.MAP_SRC, "otm");
        if ("osm".equals(id)) return OSM;
        if ("custom".equals(id) && Prefs.s(Prefs.CUSTOM_URL, "").contains("{z}")) return custom();
        return OTM;
    }
    public static TileSource byId(String id) {
        if ("osm".equals(id)) return OSM;
        if ("custom".equals(id)) return custom();
        return OTM;
    }
    public String url(int z, int x, int y) {
        String s = "abc".charAt(Math.abs(x + y) % 3) + "";
        return url.replace("{s}", s).replace("{z}", "" + z).replace("{x}", "" + x).replace("{y}", "" + y)
                .replace("{-y}", "" + ((1 << z) - 1 - y));
    }
    /** key used in the cache: custom sources are keyed by URL hash so changing the template doesn't mix tiles */
    public String cacheId() { return "custom".equals(id) ? "c" + Integer.toHexString(url.hashCode()) : id; }
}

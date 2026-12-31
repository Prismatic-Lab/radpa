package com.sivr.radpa.core;

/** Waypoint types, with GPX <type>/<sym> mapping. */
public final class WptKind {
    private WptKind() {}
    public static final String[] IDS = {"spring", "shelter", "camp", "danger", "view", "other"};
    public static final String[] FA = {"چشمه", "پناهگاه", "جای کمپ", "خطر", "دید", "دیگر"};
    public static final String[] SYM = {"Drinking Water", "Lodge", "Campground", "Danger Area", "Scenic Area", "Flag, Blue"};
    public static int index(String id) {
        if (id != null) for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return IDS.length - 1;
    }
    public static String fa(String id) { return FA[index(id)]; }
    public static String sym(String id) { return SYM[index(id)]; }
    /** Maps a GPX <type>/<sym>/name hint from any app to one of our kinds. */
    public static String fromGpx(String type, String sym, String name) {
        for (String s : new String[]{type, sym}) {
            if (s == null) continue;
            String k = s.trim().toLowerCase(java.util.Locale.ROOT);
            for (String id : IDS) if (id.equals(k)) return id;
            for (int i = 0; i < FA.length; i++) if (FA[i].equals(s.trim())) return IDS[i];
            if (k.contains("water") || k.contains("spring") || k.contains("fountain") || k.contains("چشمه")) return "spring";
            if (k.contains("shelter") || k.contains("hut") || k.contains("lodge") || k.contains("refuge") || k.contains("building") || k.contains("پناه")) return "shelter";
            if (k.contains("camp") || k.contains("tent") || k.contains("کمپ")) return "camp";
            if (k.contains("danger") || k.contains("hazard") || k.contains("caution") || k.contains("خطر")) return "danger";
            if (k.contains("scenic") || k.contains("view") || k.contains("panorama") || k.contains("vista")) return "view";
        }
        if (name != null) {
            if (name.contains("چشمه")) return "spring";
            if (name.contains("پناهگاه") || name.contains("جان‌پناه") || name.contains("جانپناه")) return "shelter";
        }
        return "other";
    }
}

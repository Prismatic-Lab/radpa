package com.sivr.radpa.core;

/** A geographic point (track point, route point or waypoint). ele = NaN if unknown, t = 0 if unknown. */
public class Pt {
    public double lat, lon, ele = Double.NaN;
    public long t;
    public String name;
    /** waypoint extras: kind (WptKind id) and description */
    public String kind, desc;
    public Pt() {}
    public Pt(double lat, double lon) { this.lat = lat; this.lon = lon; }
    public Pt(double lat, double lon, double ele, long t) { this.lat = lat; this.lon = lon; this.ele = ele; this.t = t; }
}

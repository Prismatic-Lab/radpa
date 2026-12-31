package com.sivr.radpa.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tiny dependency-free JSON reader (objects → Map, arrays → List, numbers → Double, null → null). Host-testable. */
public final class Json {
    private final String s; private int i;
    private Json(String s) { this.s = s; }
    public static Object parse(String s) {
        Json j = new Json(s);
        j.ws();
        Object v = j.value();
        j.ws();
        if (j.i < s.length()) throw new IllegalArgumentException("trailing data at " + j.i);
        return v;
    }
    private void ws() { while (i < s.length() && s.charAt(i) <= ' ') i++; }
    private Object value() {
        if (i >= s.length()) throw new IllegalArgumentException("eof");
        char c = s.charAt(i);
        switch (c) {
            case '{': return obj();
            case '[': return arr();
            case '"': return str();
            case 't': expect("true"); return Boolean.TRUE;
            case 'f': expect("false"); return Boolean.FALSE;
            case 'n': expect("null"); return null;
            default: return num();
        }
    }
    private void expect(String w) { if (!s.startsWith(w, i)) throw new IllegalArgumentException("bad token at " + i); i += w.length(); }
    private Map<String, Object> obj() {
        Map<String, Object> m = new LinkedHashMap<>();
        i++; ws();
        if (s.charAt(i) == '}') { i++; return m; }
        while (true) {
            ws(); String k = str(); ws();
            if (s.charAt(i) != ':') throw new IllegalArgumentException("':' expected at " + i);
            i++; ws();
            m.put(k, value()); ws();
            char c = s.charAt(i++);
            if (c == '}') return m;
            if (c != ',') throw new IllegalArgumentException("',' expected at " + (i - 1));
        }
    }
    private List<Object> arr() {
        List<Object> l = new ArrayList<>();
        i++; ws();
        if (s.charAt(i) == ']') { i++; return l; }
        while (true) {
            ws(); l.add(value()); ws();
            char c = s.charAt(i++);
            if (c == ']') return l;
            if (c != ',') throw new IllegalArgumentException("',' expected at " + (i - 1));
        }
    }
    private String str() {
        if (s.charAt(i) != '"') throw new IllegalArgumentException("string expected at " + i);
        i++;
        StringBuilder b = new StringBuilder();
        while (true) {
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c == '\\') {
                char e = s.charAt(i++);
                switch (e) {
                    case 'n': b.append('\n'); break; case 't': b.append('\t'); break; case 'r': b.append('\r'); break;
                    case 'b': b.append('\b'); break; case 'f': b.append('\f'); break;
                    case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break;
                    default: b.append(e);
                }
            } else b.append(c);
        }
    }
    private Double num() {
        int st = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        if (st == i) throw new IllegalArgumentException("bad value at " + i);
        return Double.parseDouble(s.substring(st, i));
    }

    // ---- helpers ----
    @SuppressWarnings("unchecked") public static Map<String, Object> obj(Object o, String k) { Object v = o instanceof Map ? ((Map<String, Object>) o).get(k) : null; return v instanceof Map ? (Map<String, Object>) v : null; }
    @SuppressWarnings("unchecked") public static List<Object> arr(Object o, String k) { Object v = o instanceof Map ? ((Map<String, Object>) o).get(k) : null; return v instanceof List ? (List<Object>) v : null; }
    @SuppressWarnings("unchecked") public static double num(Object o, String k, double d) { Object v = o instanceof Map ? ((Map<String, Object>) o).get(k) : null; return v instanceof Double ? (Double) v : d; }
    @SuppressWarnings("unchecked") public static String str(Object o, String k) { Object v = o instanceof Map ? ((Map<String, Object>) o).get(k) : null; return v instanceof String ? (String) v : null; }
    /** list of numbers → double[] with NaN for nulls; null if absent */
    public static double[] nums(List<Object> l) {
        if (l == null) return null;
        double[] r = new double[l.size()];
        for (int k = 0; k < r.length; k++) { Object v = l.get(k); r[k] = v instanceof Double ? (Double) v : Double.NaN; }
        return r;
    }
}

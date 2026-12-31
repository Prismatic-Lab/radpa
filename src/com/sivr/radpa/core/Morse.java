package com.sivr.radpa.core;

/** Morse timing for SOS (··· ––– ···). Returns alternating on/off durations in ms, starting with "on". */
public final class Morse {
    private Morse() {}
    public static long[] sos(long unit) {
        // dot=1 on, dash=3 on, intra=1 off, letter gap=3 off, word gap=7 off
        String code = "... --- ...";
        java.util.ArrayList<Long> seq = new java.util.ArrayList<>();
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == ' ') { seq.set(seq.size() - 1, 3 * unit); continue; }
            seq.add(c == '.' ? unit : 3 * unit);
            seq.add(unit);
        }
        seq.set(seq.size() - 1, 7 * unit);
        long[] r = new long[seq.size()];
        for (int i = 0; i < r.length; i++) r[i] = seq.get(i);
        return r;
    }
}

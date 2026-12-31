package com.sivr.radpa;

import android.content.Context;
import android.location.Location;

/**
 * Phase-2 hook: fall / inactivity detection plugs in here. RecordService calls every registered monitor.
 * Implementations run on the main thread and must be cheap; use Context for sensors (accelerometer, step counter).
 */
public interface SafetyMonitor {
    void onStart(Context c, long tripId);
    void onFix(Location l);
    void onPause();
    void onResume();
    void onStop();

    final class Registry {
        private Registry() {}
        public static final java.util.List<SafetyMonitor> MONITORS = new java.util.concurrent.CopyOnWriteArrayList<>();
        // Phase 2: App.onCreate registers FallMonitor.INSTANCE (fall / inactivity) and StepMonitor.INSTANCE (step-counter fallback).
    }
}

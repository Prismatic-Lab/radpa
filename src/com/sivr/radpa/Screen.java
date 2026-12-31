package com.sivr.radpa;

import android.widget.FrameLayout;

/** A tab screen hosted by MainActivity. */
public abstract class Screen extends FrameLayout {
    protected final MainActivity a;
    public Screen(MainActivity a) { super(a); this.a = a; setLayoutDirection(LAYOUT_DIRECTION_RTL); }
    public void onShow() {}
    public void onHide() {}
    public void onActResume() {}
    public void onActPause() {}
}

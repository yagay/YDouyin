package com.yagay.ydouyin;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.WindowManager;
import java.util.WeakHashMap;

/** Request the fastest mode at the current resolution. Never overrides system thermal/power policy. */
final class RefreshRateHook implements Application.ActivityLifecycleCallbacks {
    private final SharedPreferences prefs;
    private final RuntimeCallbacks callbacks=new RuntimeCallbacks("RefreshRateHook",this::release);
    private final Handler main=callbacks.handler;
    private final WeakHashMap<Activity, State> windows = new WeakHashMap<>();
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p,k) -> {
        if (k == null || k.equals("highRefreshRate")) main.post(this::refresh);
    };
    private static final class State { int old, applied; }
    RefreshRateHook(SharedPreferences prefs) { this.prefs = prefs; }
    void install(Application app) { callbacks.register(app,this); callbacks.register(prefs,listener); }
    private void refresh() { for (Activity a : windows.keySet().toArray(new Activity[0])) apply(a); }
    private void apply(Activity a) {
        State state = windows.get(a); if (state == null) return;
        try {
            WindowManager.LayoutParams attrs = a.getWindow().getAttributes();
            if (!SettingsRegistry.flag(prefs,"highRefreshRate")) { restore(a,state); return; }
            Display display = a.getDisplay(); if (display == null) return;
            Display.Mode current = display.getMode(), best = current;
            for (Display.Mode mode : display.getSupportedModes()) {
                if (mode.getPhysicalWidth() == current.getPhysicalWidth() && mode.getPhysicalHeight() == current.getPhysicalHeight()
                        && mode.getRefreshRate() > best.getRefreshRate()) best = mode;
            }
            int requested = best.getModeId();
            if (state.applied != 0 && attrs.preferredDisplayModeId != state.applied) state.applied = 0;
            if (attrs.preferredDisplayModeId == requested) return;
            if (state.applied == 0) state.old = attrs.preferredDisplayModeId;
            attrs.preferredDisplayModeId = requested; a.getWindow().setAttributes(attrs); state.applied = requested;
        } catch (RuntimeException ignored) { }
    }
    private void restore(Activity a, State s) {
        if (s.applied == 0) return;
        try {
            var attrs = a.getWindow().getAttributes();
            if (attrs.preferredDisplayModeId == s.applied) { attrs.preferredDisplayModeId = s.old; a.getWindow().setAttributes(attrs); }
        } catch (RuntimeException ignored) { }
        s.applied = 0;
    }
    @Override public void onActivityResumed(Activity a) { windows.putIfAbsent(a,new State()); apply(a); }
    @Override public void onActivityPaused(Activity a) { State s = windows.remove(a); if (s != null) restore(a,s); }
    @Override public void onActivityCreated(Activity a, Bundle b) {}
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
    @Override public void onActivityDestroyed(Activity a) { windows.remove(a); }
    private void release(){for(Activity a:windows.keySet().toArray(new Activity[0])){State s=windows.remove(a);if(s!=null)restore(a,s);}}
}

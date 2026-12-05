package com.yagay.ydouyin;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import java.util.*;
import java.util.function.Consumer;

/** One physical listener per Application/preferences identity, independent logical subscriptions. */
final class HostEvents {
    private static final Map<Application,Lifecycle> APPS=new IdentityHashMap<>();
    private static final Map<SharedPreferences,Preferences> PREFS=new IdentityHashMap<>();
    private static final class Lifecycle implements Application.ActivityLifecycleCallbacks {
        final LinkedHashSet<Application.ActivityLifecycleCallbacks> listeners=new LinkedHashSet<>();
        final Set<Activity> started=Collections.newSetFromMap(new WeakHashMap<>());
        final Set<Activity> resumed=Collections.newSetFromMap(new WeakHashMap<>());
        private void send(Consumer<Application.ActivityLifecycleCallbacks> event){List<Application.ActivityLifecycleCallbacks> copy;synchronized(HostEvents.class){copy=List.copyOf(listeners);}for(var l:copy)try{event.accept(l);}catch(RuntimeException|LinkageError e){HookDiagnostics.record(5,"lifecycle subscriber failed: "+e.getClass().getSimpleName());}}
        public void onActivityCreated(Activity a,Bundle b){send(l->l.onActivityCreated(a,b));}
        public void onActivityStarted(Activity a){synchronized(HostEvents.class){started.add(a);}send(l->l.onActivityStarted(a));}
        public void onActivityResumed(Activity a){synchronized(HostEvents.class){started.add(a);resumed.add(a);}send(l->l.onActivityResumed(a));}
        public void onActivityPaused(Activity a){synchronized(HostEvents.class){resumed.remove(a);}send(l->l.onActivityPaused(a));}
        public void onActivityStopped(Activity a){synchronized(HostEvents.class){started.remove(a);resumed.remove(a);}send(l->l.onActivityStopped(a));}
        public void onActivitySaveInstanceState(Activity a,Bundle b){send(l->l.onActivitySaveInstanceState(a,b));}
        public void onActivityDestroyed(Activity a){synchronized(HostEvents.class){started.remove(a);resumed.remove(a);}send(l->l.onActivityDestroyed(a));}
    }
    private static final class Preferences implements SharedPreferences.OnSharedPreferenceChangeListener {
        final LinkedHashSet<SharedPreferences.OnSharedPreferenceChangeListener> listeners=new LinkedHashSet<>();
        public void onSharedPreferenceChanged(SharedPreferences p,String key){List<SharedPreferences.OnSharedPreferenceChangeListener> copy;synchronized(HostEvents.class){copy=List.copyOf(listeners);}for(var l:copy)try{l.onSharedPreferenceChanged(p,key);}catch(RuntimeException|LinkageError e){HookDiagnostics.record(5,"preference subscriber failed: "+e.getClass().getSimpleName());}}
    }
    static synchronized void add(Application app,Application.ActivityLifecycleCallbacks listener){var bus=APPS.get(app);if(bus==null){bus=new Lifecycle();app.registerActivityLifecycleCallbacks(bus);APPS.put(app,bus);}bus.listeners.add(listener);}
    static synchronized void remove(Application app,Application.ActivityLifecycleCallbacks listener){var bus=APPS.get(app);if(bus==null)return;bus.listeners.remove(listener);if(bus.listeners.isEmpty()){app.unregisterActivityLifecycleCallbacks(bus);APPS.remove(app);}}
    static synchronized void add(SharedPreferences p,SharedPreferences.OnSharedPreferenceChangeListener listener){var bus=PREFS.get(p);if(bus==null){bus=new Preferences();p.registerOnSharedPreferenceChangeListener(bus);PREFS.put(p,bus);}bus.listeners.add(listener);}
    static synchronized void remove(SharedPreferences p,SharedPreferences.OnSharedPreferenceChangeListener listener){var bus=PREFS.get(p);if(bus==null)return;bus.listeners.remove(listener);if(bus.listeners.isEmpty()){p.unregisterOnSharedPreferenceChangeListener(bus);PREFS.remove(p);}}
    static synchronized boolean anyStarted(Application app){var bus=APPS.get(app);return bus!=null&&!bus.started.isEmpty();}
    static synchronized boolean started(Activity a){var bus=APPS.get(a.getApplication());return bus!=null&&bus.started.contains(a);}
    static synchronized boolean resumed(Activity a){var bus=APPS.get(a.getApplication());return bus!=null&&bus.resumed.contains(a);}
    static synchronized boolean captureEligible(Activity a){var bus=APPS.get(a.getApplication());return bus!=null&&bus.resumed.contains(a)&&(bus.resumed.size()==1||a.hasWindowFocus());}
    static synchronized String summary(){return "\nHost events: lifecycle buses="+APPS.size()+" subscriptions="+APPS.values().stream().mapToInt(v->v.listeners.size()).sum()+" preference buses="+PREFS.size()+" subscriptions="+PREFS.values().stream().mapToInt(v->v.listeners.size()).sum()+"\n";}
}

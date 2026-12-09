package com.yagay.ydouyin;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import java.util.*;
import java.util.function.Consumer;
import com.yagay.hook.ListenerFanout;

/** One physical listener per Application/preferences identity, independent logical subscriptions. */
final class HostEvents {
    private static final Map<Application,Lifecycle> APPS=new IdentityHashMap<>();
    private static final Map<SharedPreferences,Preferences> PREFS=new IdentityHashMap<>();
    private static final class Lifecycle implements Application.ActivityLifecycleCallbacks {
        final ListenerFanout<Application.ActivityLifecycleCallbacks> listeners=new ListenerFanout<>();
        boolean releaseUncertain;
        final Set<Activity> started=Collections.newSetFromMap(new WeakHashMap<>());
        final Set<Activity> resumed=Collections.newSetFromMap(new WeakHashMap<>());
        private void send(Consumer<Application.ActivityLifecycleCallbacks> event){listeners.dispatch(event,e->HookDiagnostics.record(5,"lifecycle subscriber failed: "+e.getClass().getSimpleName()));}
        public void onActivityCreated(Activity a,Bundle b){send(l->l.onActivityCreated(a,b));}
        public void onActivityStarted(Activity a){synchronized(HostEvents.class){started.add(a);}send(l->l.onActivityStarted(a));}
        public void onActivityResumed(Activity a){synchronized(HostEvents.class){started.add(a);resumed.add(a);}send(l->l.onActivityResumed(a));}
        public void onActivityPaused(Activity a){synchronized(HostEvents.class){resumed.remove(a);}send(l->l.onActivityPaused(a));}
        public void onActivityStopped(Activity a){synchronized(HostEvents.class){started.remove(a);resumed.remove(a);}send(l->l.onActivityStopped(a));}
        public void onActivitySaveInstanceState(Activity a,Bundle b){send(l->l.onActivitySaveInstanceState(a,b));}
        public void onActivityDestroyed(Activity a){synchronized(HostEvents.class){started.remove(a);resumed.remove(a);}send(l->l.onActivityDestroyed(a));}
    }
    private static final class Preferences implements SharedPreferences.OnSharedPreferenceChangeListener {
        final ListenerFanout<SharedPreferences.OnSharedPreferenceChangeListener> listeners=new ListenerFanout<>();
        boolean releaseUncertain;
        public void onSharedPreferenceChanged(SharedPreferences p,String key){listeners.dispatch(l->l.onSharedPreferenceChanged(p,key),e->HookDiagnostics.record(5,"preference subscriber failed: "+e.getClass().getSimpleName()));}
    }
    static synchronized void add(Application app,Application.ActivityLifecycleCallbacks listener){var bus=APPS.get(app);if(bus==null){bus=new Lifecycle();app.registerActivityLifecycleCallbacks(bus);APPS.put(app,bus);}if(bus.releaseUncertain)throw new IllegalStateException("lifecycle release uncertain");bus.listeners.add(listener);}
    static synchronized void remove(Application app,Application.ActivityLifecycleCallbacks listener){var bus=APPS.get(app);if(bus==null)return;bus.listeners.remove(listener);if(bus.listeners.isEmpty()){try{app.unregisterActivityLifecycleCallbacks(bus);APPS.remove(app);}catch(RuntimeException|LinkageError e){bus.releaseUncertain=true;throw e;}}}
    static synchronized void add(SharedPreferences p,SharedPreferences.OnSharedPreferenceChangeListener listener){var bus=PREFS.get(p);if(bus==null){bus=new Preferences();p.registerOnSharedPreferenceChangeListener(bus);PREFS.put(p,bus);}if(bus.releaseUncertain)throw new IllegalStateException("preference release uncertain");bus.listeners.add(listener);}
    static synchronized void remove(SharedPreferences p,SharedPreferences.OnSharedPreferenceChangeListener listener){var bus=PREFS.get(p);if(bus==null)return;bus.listeners.remove(listener);if(bus.listeners.isEmpty()){try{p.unregisterOnSharedPreferenceChangeListener(bus);PREFS.remove(p);}catch(RuntimeException|LinkageError e){bus.releaseUncertain=true;throw e;}}}
    static synchronized Activity[] resumedSnapshot(Application app){var bus=APPS.get(app);return bus==null?new Activity[0]:bus.resumed.toArray(new Activity[0]);}
    static void restoreResumed(Application app,Activity[] activities){Lifecycle bus; synchronized(HostEvents.class){bus=APPS.get(app);}if(bus==null)return;for(Activity a:activities)if(a!=null&&!a.isDestroyed()&&!a.isFinishing()&&a.getApplication()==app&&a.hasWindowFocus())bus.onActivityResumed(a);}
    static synchronized boolean anyStarted(Application app){var bus=APPS.get(app);return bus!=null&&!bus.started.isEmpty();}
    static synchronized boolean started(Activity a){var bus=APPS.get(a.getApplication());return bus!=null&&bus.started.contains(a);}
    static synchronized boolean resumed(Activity a){var bus=APPS.get(a.getApplication());return bus!=null&&bus.resumed.contains(a);}
    static synchronized boolean captureEligible(Activity a){var bus=APPS.get(a.getApplication());return bus!=null&&bus.resumed.contains(a)&&(bus.resumed.size()==1||a.hasWindowFocus());}
    static synchronized String summary(){return "\nHost events: lifecycle buses="+APPS.size()+" subscriptions="+APPS.values().stream().mapToInt(v->v.listeners.size()).sum()+" preference buses="+PREFS.size()+" subscriptions="+PREFS.values().stream().mapToInt(v->v.listeners.size()).sum()+" uncertain releases="+(APPS.values().stream().filter(v->v.releaseUncertain).count()+PREFS.values().stream().filter(v->v.releaseUncertain).count())+"\n";}
}

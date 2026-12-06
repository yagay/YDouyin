package com.yagay.ydouyin;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;

/** One main-thread owner per feature, with independently guarded lifecycle and scheduled callbacks. */
final class RuntimeCallbacks implements AutoCloseable {
    private final String name;
    private final RuntimeGuard lifecycle, scheduled, preference;
    private final Runnable cleanup;
    private final Handler control = new Handler(Looper.getMainLooper());
    private Application app;
    private SharedPreferences prefs;
    private Application.ActivityLifecycleCallbacks registered;
    private SharedPreferences.OnSharedPreferenceChangeListener listener;
    private final com.yagay.hook.CallbackLifetime lifetime=new com.yagay.hook.CallbackLifetime();
    final Handler handler;
    RuntimeCallbacks(String name,Runnable cleanup) {
        this.name=name;this.cleanup=cleanup;
        lifecycle=new RuntimeGuard(name+"/lifecycle",this::close);
        scheduled=new RuntimeGuard(name+"/scheduled",this::close);
        preference=new RuntimeGuard(name+"/preferences",this::close);
        handler=new Handler(Looper.getMainLooper()) {
            @Override public void dispatchMessage(Message message) {
                if(active())scheduled.run(()->super.dispatchMessage(message));
            }
        };
        HostResources.own("callbacks/"+name,this::close);
    }
    boolean active(){return lifetime.active()&&HostResources.active();}
    void run(Runnable action){if(active())scheduled.run(action);}
    synchronized void register(Application a,Application.ActivityLifecycleCallbacks delegate) {
        if(!active()||registered!=null)throw new IllegalStateException("callback owner unavailable");
        app=a;
        registered=new Application.ActivityLifecycleCallbacks(){
            public void onActivityCreated(Activity x,Bundle b){if(active())lifecycle.run(()->delegate.onActivityCreated(x,b));}
            public void onActivityStarted(Activity x){if(active())lifecycle.run(()->delegate.onActivityStarted(x));}
            public void onActivityResumed(Activity x){if(active())lifecycle.run(()->delegate.onActivityResumed(x));}
            public void onActivityPaused(Activity x){if(active())lifecycle.run(()->delegate.onActivityPaused(x));}
            public void onActivityStopped(Activity x){if(active())lifecycle.run(()->delegate.onActivityStopped(x));}
            public void onActivitySaveInstanceState(Activity x,Bundle b){if(active())lifecycle.run(()->delegate.onActivitySaveInstanceState(x,b));}
            public void onActivityDestroyed(Activity x){if(active())lifecycle.run(()->delegate.onActivityDestroyed(x));}
        };
        HostEvents.add(app,registered);
    }
    synchronized void register(SharedPreferences p,SharedPreferences.OnSharedPreferenceChangeListener delegate) {
        if(!active()||listener!=null)throw new IllegalStateException("preference owner unavailable");
        prefs=p;
        listener=(s,k)->{if(active())handler.post(()->{if(active())preference.run(()->delegate.onSharedPreferenceChanged(s,k));});};
        HostEvents.add(p,listener);
    }
    @Override public void close(){
        boolean requested=lifetime.requestClose();
        if(Looper.myLooper()!=Looper.getMainLooper()){
            if(requested&&!control.post(this::finishClose))
                HostResources.releaseFailed(name,new IllegalStateException("callback cleanup dispatch rejected"));
            return;
        }
        finishClose();
    }
    private void finishClose(){
        if(!lifetime.finishClose())return;
        HostResources.forget("callbacks/"+name);
        lifecycle.close();scheduled.close();preference.close();handler.removeCallbacksAndMessages(null);PlaybackPulse.cancelOwner(this);
        Application oldApp;Application.ActivityLifecycleCallbacks oldRegistered;
        SharedPreferences oldPrefs;SharedPreferences.OnSharedPreferenceChangeListener oldListener;
        synchronized(this){oldApp=app;oldRegistered=registered;oldPrefs=prefs;oldListener=listener;
            app=null;registered=null;prefs=null;listener=null;}
        attempt(()->{if(oldApp!=null&&oldRegistered!=null)HostEvents.remove(oldApp,oldRegistered);});
        attempt(()->{if(oldPrefs!=null&&oldListener!=null)HostEvents.remove(oldPrefs,oldListener);});
        attempt(cleanup);
        handler.removeCallbacksAndMessages(null);
    }
    private void attempt(Runnable r){try{r.run();}catch(RuntimeException|LinkageError error){HostResources.releaseFailed(name,error);}}
}

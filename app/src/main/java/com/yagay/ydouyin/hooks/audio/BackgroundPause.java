package com.yagay.ydouyin;
import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/** Pause only the last host activity, optionally resume exactly the module-paused session. */
final class BackgroundPause implements Application.ActivityLifecycleCallbacks {
    private final SharedPreferences prefs;
    private final RuntimeCallbacks callbacks=new RuntimeCallbacks("BackgroundPause",this::release);
    private final Handler main=callbacks.handler;
    private PlaybackSession.ResumeTicket ticket;
    private long generation;
    BackgroundPause(SharedPreferences prefs){this.prefs=prefs;}
    void install(Application app){callbacks.register(app,this);}
    @Override public void onActivityStarted(Activity a){}
    @Override public void onActivityStopped(Activity a){
        if(HostEvents.anyStarted(a.getApplication()))return;
        generation++;ticket=null;
        if(!a.isChangingConfigurations()&&!a.isFinishing()&&SettingsRegistry.flag(prefs,"pauseWhenBackground")){
            var result=PlaybackSession.pauseInBackground(a);
            if(SettingsRegistry.flag(prefs,"resumeWhenForeground"))ticket=result;
        }
    }
    @Override public void onActivityCreated(Activity a,Bundle state){}
    @Override public void onActivityResumed(Activity a){
        var pending=ticket;ticket=null;long seq=++generation;
        if(pending!=null&&pending.owner().get()==a)main.postDelayed(()->{if(seq==generation&&HostEvents.started(a))PlaybackSession.resumeOnForeground(a,pending);},700);
    }
    @Override public void onActivityPaused(Activity a){generation++;}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle state){}
    @Override public void onActivityDestroyed(Activity a){if(ticket!=null&&ticket.owner().get()==a)ticket=null;generation++;}
    private void release(){generation++;ticket=null;}
}

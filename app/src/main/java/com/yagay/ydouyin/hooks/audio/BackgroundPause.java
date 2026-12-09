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
    private final com.yagay.hook.CallbackEpoch generation=new com.yagay.hook.CallbackEpoch();
    BackgroundPause(SharedPreferences prefs){this.prefs=prefs;}
    void install(Application app){callbacks.register(app,this);callbacks.register(prefs,(p,key)->{
        if(key==null||"pauseWhenBackground".equals(key)||"resumeWhenForeground".equals(key)||"nativeKeepBackground".equals(key)){
            if(!SettingsRegistry.flag(prefs,"pauseWhenBackground")||!SettingsRegistry.flag(prefs,"resumeWhenForeground")){generation.advance();ticket=null;}
        }
    });}
    @Override public void onActivityStarted(Activity a){}
    @Override public void onActivityStopped(Activity a){
        if(HostEvents.anyStarted(a.getApplication()))return;
        generation.advance();ticket=null;
        if(!a.isChangingConfigurations()&&!a.isFinishing()&&SettingsRegistry.flag(prefs,"pauseWhenBackground")){
            var result=PlaybackSession.pauseInBackground(a);
            if(SettingsRegistry.flag(prefs,"resumeWhenForeground"))ticket=result;
        }
    }
    @Override public void onActivityCreated(Activity a,Bundle state){}
    @Override public void onActivityResumed(Activity a){
        var pending=ticket;ticket=null;long seq=generation.advance();
        if(pending!=null&&pending.owner().get()==a)main.postDelayed(()->{if(callbacks.active()&&generation.valid(seq)&&HostEvents.started(a))PlaybackSession.resumeOnForeground(a,pending);},700);
    }
    @Override public void onActivityPaused(Activity a){generation.advance();}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle state){}
    @Override public void onActivityDestroyed(Activity a){if(ticket!=null&&ticket.owner().get()==a)ticket=null;generation.advance();}
    private void release(){generation.advance();ticket=null;}
}

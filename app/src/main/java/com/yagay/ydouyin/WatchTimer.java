package com.yagay.ydouyin;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import io.github.libxposed.api.XposedInterface;

/** Foreground home-feed time plus opt-in idle timeout. Idle only if touch hook matched. */
final class WatchTimer implements Application.ActivityLifecycleCallbacks {
    static final int[] MINUTES={0,15,30,45,60,90,120};
    static final String[] LABELS={"关闭","15 分钟","30 分钟","45 分钟","60 分钟","90 分钟","120 分钟"};
    static final int[] IDLE_MINUTES={0,5,10,15,30,60};
    static final String[] IDLE_LABELS={"关闭","5 分钟","10 分钟","15 分钟","30 分钟","60 分钟"};
    private final SharedPreferences prefs;
    private final RuntimeCallbacks callbacks=new RuntimeCallbacks("WatchTimer",this::release);
    private final Handler handler=callbacks.handler;
    private WeakReference<Activity> active=new WeakReference<>(null);
    private long lastTouch;
    private final WatchBudget budget=new WatchBudget();
    private boolean warned;
    private boolean touchReady;
    private final Runnable timer=this::expire;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{
        if(k==null||k.equals("watchTimer")||k.equals("idleTimer")||k.equals("watchCumulative"))handler.post(()->{lastTouch=SystemClock.elapsedRealtime();budget.reset(lastTouch);warned=false;schedule();});else if(k.equals("watchWarn"))handler.post(()->{warned=false;schedule();});
    };
    WatchTimer(SharedPreferences prefs){this.prefs=prefs;}
    void install(Application app,XposedInterface module,ClassLoader loader){
        callbacks.register(app,this);callbacks.register(prefs,listener);
        try{
            var dispatch=HostMethods.touch(loader);
            if(dispatch.getReturnType()!=boolean.class)throw new NoSuchMethodException();
            HookRegistry.contract(module,dispatch,GuardedHook.wrap("WatchTimer-1", chain -> {
                if(callbacks.active()&&active.get()==chain.getThisObject()&&chain.getArg(0) instanceof MotionEvent e&&idleMinutes()>0){
                    int action=e.getActionMasked();
                    if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){lastTouch=SystemClock.elapsedRealtime();schedule();}
                }
                return chain.proceed();
            }), ()->HostMethods.touch(loader));
            touchReady=true;HookDiagnostics.log(module,android.util.Log.INFO,"YDouyin","空闲计时触摸入口已匹配");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,android.util.Log.WARN,"YDouyin","空闲计时未匹配，保持关闭",e);}
    }
    private int value(String key,int[] values){int n=SettingsRegistry.choice(prefs,key);return n>=0&&n<values.length?values[n]:0;}
    private int minutes(){return value("watchTimer",MINUTES);}
    private int idleMinutes(){return touchReady?value("idleTimer",IDLE_MINUTES):0;}
    private long remaining(){long now=SystemClock.elapsedRealtime();long time=budget.remaining(now,minutes());long idle=idleMinutes()>0?idleMinutes()*60000L-(now-lastTouch):Long.MAX_VALUE;return Math.min(time,idle);}
    private void schedule(){handler.removeCallbacks(timer);long next=remaining();if(active.get()!=null&&next!=Long.MAX_VALUE){if(SettingsRegistry.flag(prefs,"watchWarn")&&!warned)next-=60000;handler.postDelayed(timer,Math.max(0,next));}}
    private void expire(){Activity a=active.get();if(a==null||a.isFinishing())return;long next=remaining();if(next>0){if(SettingsRegistry.flag(prefs,"watchWarn")&&!warned&&next<=60000){if(!a.hasWindowFocus()){handler.postDelayed(timer,2000);return;}warned=true;Toast.makeText(a,"YDouyin：即将达到退出时限（不足 1 分钟）",Toast.LENGTH_LONG).show();}schedule();return;}if(!a.hasWindowFocus()){handler.postDelayed(timer,2000);return;}Toast.makeText(a,"YDouyin：达到观看或空闲时限，返回桌面",Toast.LENGTH_SHORT).show();if(a.moveTaskToBack(true)){budget.reset(SystemClock.elapsedRealtime());lastTouch=SystemClock.elapsedRealtime();warned=false;}else handler.postDelayed(timer,5000);}
    @Override public void onActivityResumed(Activity a){if(!a.getClass().getName().equals("com.ss.android.ugc.aweme.main.MainActivity"))return;active=new WeakReference<>(a);lastTouch=SystemClock.elapsedRealtime();budget.resume(lastTouch,SettingsRegistry.flag(prefs,"watchCumulative"));warned=false;schedule();}
    @Override public void onActivityPaused(Activity a){if(active.get()==a){budget.pause(SystemClock.elapsedRealtime());active.clear();handler.removeCallbacks(timer);}}
    @Override public void onActivityCreated(Activity a,Bundle b){}
    @Override public void onActivityStarted(Activity a){}
    @Override public void onActivityStopped(Activity a){}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
    @Override public void onActivityDestroyed(Activity a){if(active.get()==a)onActivityPaused(a);}
    private void release(){active.clear();touchReady=false;}
}

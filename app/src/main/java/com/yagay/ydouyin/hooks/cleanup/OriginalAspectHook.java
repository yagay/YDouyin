package com.yagay.ydouyin;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** Scope fit to the current, ID-verified, non-ad video and a unique attached renderer. */
final class OriginalAspectHook implements Application.ActivityLifecycleCallbacks {
    private final SharedPreferences prefs;
    private final RuntimeCallbacks callbacks=new RuntimeCallbacks("OriginalAspectHook",this::release);
    private final Handler main=callbacks.handler;
    private final HookFuse fuse=new HookFuse(3);
    private WeakReference<Activity> active=new WeakReference<>(null);
    private WeakReference<View> changed=new WeakReference<>(null);
    private FrameLayout.LayoutParams original,applied;
    private String changedId;
    private int appliedWidth,appliedHeight;
    private final Runnable tick=new Runnable(){@Override public void run(){
        Activity a=active.get();if(a==null||!SettingsRegistry.flag(prefs,"originalAspect")||fuse.open()){restore();return;}
        if(a.hasWindowFocus())try{update(a);fuse.success();}catch(ReflectiveOperationException|RuntimeException|LinkageError e){restore();if(fuse.failure())HookDiagnostics.record(android.util.Log.WARN,"原比例 Hook 连续失败，当前进程停用 "+e.getClass().getSimpleName());}
        if(!fuse.open())PlaybackPulse.schedule(callbacks,this,650);
    }};
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{if(k==null||k.equals("originalAspect"))main.post(this::schedule);};
    OriginalAspectHook(SharedPreferences prefs){this.prefs=prefs;}
    void install(Application app){callbacks.register(app,this);callbacks.register(prefs,listener);}
    private void schedule(){PlaybackPulse.cancel(tick);if(active.get()!=null&&SettingsRegistry.flag(prefs,"originalAspect")&&!fuse.open())PlaybackPulse.schedule(callbacks,tick,0);else restore();}
    private void update(Activity a)throws ReflectiveOperationException{
        var target=PlaybackSession.renderTarget(a);if(target==null){restore();return;}
        var renderers=new ArrayList<View>();find(target.container(),renderers,0);
        if(renderers.size()!=1){restore();return;}View v=renderers.get(0);
        if(!(v.getParent() instanceof FrameLayout parent)||!(v.getLayoutParams() instanceof FrameLayout.LayoutParams lp)){restore();return;}
        if(changed.get()!=v||!target.id().equals(changedId)){restore();lp=(FrameLayout.LayoutParams)v.getLayoutParams();}
        if(changed.get()==v&&lp!=applied){clear();} // host took layout ownership
        FrameLayout.LayoutParams base=original!=null?original:lp;
        int gravity=base.gravity; // skip top/bottom anchored or explicitly displaced renderers
        if(gravity!=-1&&gravity!=Gravity.CENTER&&gravity!= (Gravity.CENTER_HORIZONTAL|Gravity.CENTER_VERTICAL)){restore();return;}
        int cw=parent.getWidth()-parent.getPaddingLeft()-parent.getPaddingRight()-base.leftMargin-base.rightMargin;
        int ch=parent.getHeight()-parent.getPaddingTop()-parent.getPaddingBottom()-base.topMargin-base.bottomMargin;
        if(cw<=0||ch<=0){restore();return;}
        var size=AspectFit.fit(cw,ch,target.width(),target.height());
        if(size.width()==cw&&size.height()==ch){restore();return;}
        if(changed.get()==v&&lp==applied&&lp.width==size.width()&&lp.height==size.height())return;
        if(original==null)original=new FrameLayout.LayoutParams(lp);
        var fitted=new FrameLayout.LayoutParams(original);fitted.width=size.width();fitted.height=size.height();fitted.gravity=Gravity.CENTER;
        applied=fitted;changed=new WeakReference<>(v);changedId=target.id();appliedWidth=fitted.width;appliedHeight=fitted.height;v.setLayoutParams(fitted);
    }
    private static void find(View v,ArrayList<View> out,int depth){
        if(depth>7||out.size()>1||!v.isShown())return;
        if(v instanceof android.view.SurfaceView||v.getClass().getName().equals("com.ss.android.ugc.playerkit.videoview.KeepSurfaceTextureView")){if(v.isAttachedToWindow())out.add(v);return;}
        if(v instanceof ViewGroup group)for(int i=0;i<Math.min(64,group.getChildCount());i++)find(group.getChildAt(i),out,depth+1);
    }
    private void restore(){try{View v=changed.get();if(v!=null&&original!=null&&v.getLayoutParams()==applied&&applied.width==appliedWidth&&applied.height==appliedHeight&&applied.gravity==Gravity.CENTER)v.setLayoutParams(original);}catch(RuntimeException e){HookDiagnostics.record(android.util.Log.WARN,"原比例布局恢复失败 "+e.getClass().getSimpleName());}finally{clear();}}
    private void clear(){changed.clear();original=applied=null;changedId=null;}
    @Override public void onActivityResumed(Activity a){active=new WeakReference<>(a);schedule();}
    @Override public void onActivityPaused(Activity a){if(active.get()==a){active.clear();schedule();}}
    @Override public void onActivityCreated(Activity a,Bundle b){}
    @Override public void onActivityStarted(Activity a){}
    @Override public void onActivityStopped(Activity a){}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
    @Override public void onActivityDestroyed(Activity a){if(active.get()==a)onActivityPaused(a);}
    private void release(){active.clear();restore();}
}

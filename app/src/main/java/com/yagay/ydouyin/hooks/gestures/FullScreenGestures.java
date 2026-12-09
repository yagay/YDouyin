package com.yagay.ydouyin;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.media.AudioManager;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.Toast;
import io.github.libxposed.api.XposedInterface;

/** Opt-in two-finger gestures on a verified current native video; one-finger feed navigation untouched. */
final class FullScreenGestures {
    private java.lang.ref.WeakReference<Activity> owner=new java.lang.ref.WeakReference<>(null);
    private String id;
    private PlaybackSession.Position position;
    private GestureControl control;
    private long seek;
    private boolean captured,valid;
    private int firstId,secondId;
    static void install(XposedInterface module,ClassLoader loader,SharedPreferences prefs){
        try{
            var target=HostMethods.touch(loader);
            if(target.getReturnType()!=boolean.class)throw new NoSuchMethodException();
            var gesture=new FullScreenGestures();
            HookRegistry.contract(module,target,GuardedHook.wrap("FullScreenGestures",gesture::reset,chain->{
                if(!(chain.getThisObject() instanceof Activity a)||!(chain.getArg(0) instanceof MotionEvent event))return chain.proceed();
                int action=event.getActionMasked();
                if(action==MotionEvent.ACTION_DOWN)gesture.reset();
                if(gesture.captured){gesture.update(a,event,prefs);return true;}
                if(action==MotionEvent.ACTION_POINTER_DOWN&&event.getPointerCount()==2&&SettingsRegistry.flag(prefs,"fullScreenGestures")&&gesture.begin(a,event)){
                    // Cancel the already-dispatched first finger exactly once, then own the remaining stream.
                    MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);
                    try{chain.proceed(new Object[]{cancel});}finally{cancel.recycle();}
                    return true;
                }
                return chain.proceed();
            }), ()->HostMethods.touch(loader));
            HostResources.own("gestures/fullscreen",gesture::reset);
            HookDiagnostics.record(4,"双指全屏手势入口已匹配");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"双指全屏手势入口不可用");}
    }
    private boolean begin(Activity a,MotionEvent e){
        try{
            if(a.isFinishing()||a.isDestroyed()||!a.hasWindowFocus())return false;
            var target=PlaybackSession.renderTarget(a);if(target==null)return false;
            var frame=target.container();var rect=new Rect();if(!frame.getLocalVisibleRect(rect)||rect.width()<100||rect.height()<100)return false;
            int[] loc=new int[2];frame.getLocationOnScreen(loc);Rect area=new Rect(loc[0]+rect.left,loc[1]+rect.top,loc[0]+rect.right,loc[1]+rect.bottom);
            // Restrict to the central visible video surface; avoid edge/back and right-hand action controls.
            area.inset(Math.max(1,area.width()/10),Math.max(1,area.height()/10));
            if(!area.contains((int)e.getRawX(0),(int)e.getRawY(0))||!area.contains((int)e.getRawX(1),(int)e.getRawY(1)))return false;
            var p=PlaybackSession.position(a,target.id());if(p==null)return false;
            owner=new java.lang.ref.WeakReference<>(a);id=target.id();position=p;firstId=e.getPointerId(0);secondId=e.getPointerId(1);
            float x=(e.getRawX(0)+e.getRawX(1))/2,y=(e.getRawY(0)+e.getRawY(1))/2;
            float b=a.getWindow().getAttributes().screenBrightness;
            var audio=a.getSystemService(AudioManager.class);int volume=audio==null?0:audio.getStreamVolume(AudioManager.STREAM_MUSIC);
            control=new GestureControl(x,y,area.width(),area.height(),area.centerX(),ViewConfiguration.get(a).getScaledTouchSlop()*2,p.currentMs(),p.durationMs(),b,volume);
            seek=p.currentMs();valid=true;captured=true;return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError failure){reset();return false;}
    }
    private void update(Activity a,MotionEvent e,SharedPreferences prefs){
        int action=e.getActionMasked();
        try{
            if(a!=owner.get()||!a.hasWindowFocus()||!SettingsRegistry.flag(prefs,"fullScreenGestures")||PlaybackSession.position(a,id)==null)valid=false;
            if(action==MotionEvent.ACTION_POINTER_DOWN||e.getPointerCount()>2)valid=false;
            if(valid&&action==MotionEvent.ACTION_MOVE){
                int i=e.findPointerIndex(firstId),j=e.findPointerIndex(secondId);if(i<0||j<0){valid=false;return;}
                var audio=a.getSystemService(AudioManager.class);
                int max=audio==null?0:audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                var result=control.move((e.getRawX(i)+e.getRawX(j))/2,(e.getRawY(i)+e.getRawY(j))/2,max);
                if(result.mode()==GestureControl.SEEK)seek=result.seek();
                else if(result.mode()==GestureControl.BRIGHTNESS){var attrs=a.getWindow().getAttributes();attrs.screenBrightness=result.brightness();a.getWindow().setAttributes(attrs);}
                else if(result.mode()==GestureControl.VOLUME&&audio!=null)audio.setStreamVolume(AudioManager.STREAM_MUSIC,result.volume(),0);
            }
            if(action==MotionEvent.ACTION_POINTER_UP){if(valid&&control!=null&&control.mode()==GestureControl.SEEK){if(PlaybackSession.seekReady())PlaybackSession.requestSeek(a,id,seek,position.durationMs());else Toast.makeText(a,"先校准原生进度条",Toast.LENGTH_SHORT).show();}valid=false;}
        }catch(RuntimeException|LinkageError error){valid=false;HookDiagnostics.record(5,"全屏手势已取消");}
        finally{if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)reset();}
    }
    private void reset(){owner.clear();id=null;position=null;if(control!=null)control.cancel();control=null;captured=valid=false;}
}

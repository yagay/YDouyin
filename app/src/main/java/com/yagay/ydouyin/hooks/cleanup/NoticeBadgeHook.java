package com.yagay.ydouyin;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import java.util.WeakHashMap;
import io.github.libxposed.api.XposedInterface;

/** Native badge display only; never changes counts. Two families have separate switches. */
final class NoticeBadgeHook {
    private final SharedPreferences prefs;
    private final RuntimeCallbacks callbacks=new RuntimeCallbacks("NoticeBadgeHook",this::release);
    private final Handler main=callbacks.handler;
    private final WeakHashMap<View,Float> changed=new WeakHashMap<>();
    private final WeakHashMap<View,View.OnAttachStateChangeListener> attachments=new WeakHashMap<>();
    private final WeakHashMap<View,String> tracked=new WeakHashMap<>();
    private final java.util.Set<String> disabled=new java.util.HashSet<>();
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{if(k==null||k.equals("hideNoticeBadges")||k.equals("hideDuxBadges"))main.post(this::refresh);};
    NoticeBadgeHook(SharedPreferences prefs){this.prefs=prefs;}
    void install(XposedInterface module,ClassLoader loader){
        installType(module,loader,"com.ss.android.ugc.aweme.socialnotice.view.diyview.BadgeView","hideNoticeBadges",new String[]{"setBadgeCount"});
        installType(module,loader,"com.bytedance.dux.badge.DuxBadgeView","hideDuxBadges",new String[]{"setCount","setMode"});
        callbacks.register(prefs,listener);
    }
    private void installType(XposedInterface module,ClassLoader loader,String name,String key,String[] setters){
        try{
            var badge=Class.forName(name,false,loader).asSubclass(View.class);
            var methods=new java.util.ArrayList<java.lang.reflect.Method>();
            for(String s:setters){var m=badge.getDeclaredMethod(s,int.class);if(m.getReturnType()!=void.class)throw new NoSuchMethodException();methods.add(m);}
            var fuse=new HookFuse(3);
            java.util.function.Consumer<View> schedule=v->{if(callbacks.active())main.post(()->{if(!callbacks.active()||fuse.open())return;try{track(v,key);fuse.success();}catch(RuntimeException|LinkageError e){if(fuse.failure()){disabled.add(key);for(View old:tracked.keySet().toArray(new View[0]))if(key.equals(tracked.get(old))){try{restore(old);}catch(RuntimeException ignored){}}HookDiagnostics.log(module,Log.WARN,"YDouyin","角标运行异常已停用："+key,e);}}});};
            for(var ctor:badge.getDeclaredConstructors())HookRegistry.install(module,ctor,GuardedHook.wrap("NoticeBadgeHook-1", chain -> {Object r=chain.proceed();if(chain.getThisObject() instanceof View v)schedule.accept(v);return r;}));
            for(var setter:methods)HookRegistry.install(module,setter,GuardedHook.wrap("NoticeBadgeHook-2", chain -> {Object r=chain.proceed();if(chain.getThisObject() instanceof View v)schedule.accept(v);return r;}));
            HookDiagnostics.log(module,Log.INFO,"YDouyin","角标控件已匹配："+key);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,"YDouyin","角标未匹配："+key,e);}
    }
    private void track(View v,String key){
        if(tracked.put(v,key)==null){var l=new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View view){callbacks.run(()->safeApply(view));}public void onViewDetachedFromWindow(View view){callbacks.run(()->restore(view));}};attachments.put(v,l);v.addOnAttachStateChangeListener(l);}
        apply(v);
    }
    private void refresh(){for(View v:tracked.keySet().toArray(new View[0]))safeApply(v);}
    private void safeApply(View v){try{apply(v);}catch(RuntimeException ignored){}}
    private void apply(View v){String key=tracked.get(v);if(key==null||disabled.contains(key)||!SettingsRegistry.flag(prefs,key)||!v.isAttachedToWindow()){restore(v);return;}if(v.getAlpha()!=0f){changed.put(v,v.getAlpha());v.setAlpha(0f);}}
    private void restore(View v){Float before=changed.remove(v);if(before!=null&&v.getAlpha()==0f)v.setAlpha(before);}
    private void release(){for(View v:tracked.keySet().toArray(new View[0])){try{restore(v);}catch(RuntimeException|LinkageError e){HookDiagnostics.record(Log.WARN,"角标恢复失败");}try{var l=attachments.remove(v);if(l!=null)v.removeOnAttachStateChangeListener(l);}catch(RuntimeException|LinkageError e){HookDiagnostics.record(Log.WARN,"角标监听解绑失败");}}tracked.clear();changed.clear();attachments.clear();}
}

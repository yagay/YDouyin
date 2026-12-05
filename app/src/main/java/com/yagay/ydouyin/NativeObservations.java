package com.yagay.ydouyin;

import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.IBinder;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.concurrent.atomic.LongAdder;

/** Observe host-owned operations; never invoke a native service or record personal data. */
final class NativeObservations {
    private static final LongAdder cleanQueries=new LongAdder(),cleanTrue=new LongAdder(),audioCreates=new LongAdder(),audioStarts=new LongAdder(),audioBinds=new LongAdder(),audioDestroys=new LongAdder();
    static void install(XposedInterface module,ClassLoader loader,SharedPreferences prefs){
        try{
            Class<?> api=Class.forName("com.ss.android.ugc.aweme.feed.cleanmode.ICleanModeService",false,loader);
            Class<?> impl=Class.forName("com.ss.android.ugc.aweme.feed.plato.business.contentconsumption.cleanmode.CleanModeServiceImpl",false,loader);
            Class<?> fragment=Class.forName("androidx.fragment.app.Fragment",false,loader);
            if(!api.isAssignableFrom(impl))throw new NoSuchMethodException("clean service contract");
            HookRegistry.Resolver resolver=()->{
                Method contract=HostMethods.unique(api,m->m.getReturnType()==boolean.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{fragment,String.class}));
                return HostMethods.named(impl,contract.getName(),boolean.class,fragment,String.class);
            };
            Method target=(Method)resolver.resolve();
            HookRegistry.contract(module,target,GuardedHook.wrap("NativeCleanQuery",chain->{Object result=chain.proceed();if(SettingsRegistry.flag(prefs,"diagnostics")&&result instanceof Boolean value){cleanQueries.increment();if(value)cleanTrue.increment();}return result;}),resolver);
        }catch(Exception|LinkageError e){HookDiagnostics.record(5,"原生清屏查询观察入口未确认");}
        try{
            Class<?> owner=Class.forName("com.ss.android.ugc.aweme.listen.service.ListenAwemeAudioService",false,loader);
            if(!Service.class.isAssignableFrom(owner))throw new NoSuchMethodException("audio service contract");
            observe(module,owner,prefs,"onCreate",void.class,audioCreates);
            observe(module,owner,prefs,"onStartCommand",int.class,audioStarts,Intent.class,int.class,int.class);
            observe(module,owner,prefs,"onBind",IBinder.class,audioBinds,Intent.class);
            observe(module,owner,prefs,"onDestroy",void.class,audioDestroys);
        }catch(Exception|LinkageError e){HookDiagnostics.record(5,"原生听视频服务观察入口未确认");}
    }
    private static void observe(XposedInterface module,Class<?> owner,SharedPreferences prefs,String name,Class<?> result,LongAdder counter,Class<?>... args){
        try{
            Method target=HostMethods.named(owner,name,result,args);
            HookRegistry.contract(module,target,GuardedHook.wrap("NativeAudio/"+name,chain->{Object value=chain.proceed();if(SettingsRegistry.flag(prefs,"diagnostics"))counter.increment();return value;}),()->HostMethods.named(owner,name,result,args));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"原生听视频观察入口未匹配: "+name);}
    }
    static String summary(){return "\nNative service observations (main process only; no activation):\nclean queries="+cleanQueries.sum()+" true="+cleanTrue.sum()+"\naudio create="+audioCreates.sum()+" bind="+audioBinds.sum()+" start="+audioStarts.sum()+" destroy="+audioDestroys.sum()+"\n";}
}

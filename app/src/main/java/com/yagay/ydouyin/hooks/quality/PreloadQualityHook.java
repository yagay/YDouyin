package com.yagay.ydouyin;

import android.content.Context;
import android.content.SharedPreferences;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;

/** APK 410401 classes53: native preload candidate getter. Only narrow verified bitrate objects. */
final class PreloadQualityHook {
    private static final String OWNER="com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager";
    private static final String MODEL="com.ss.android.ugc.playerkit.simapicommon.model.SimVideoUrlModel";
    static void install(XposedInterface module,Context context,ClassLoader loader,SharedPreferences prefs){
        try{
            Class<?> owner=Class.forName(OWNER,false,loader),model=Class.forName(MODEL,false,loader);
            var candidates=new QualityCandidates(model.getDeclaredField("hitBitrate").getType());
            Method target=resolve(owner,model);
            HookRegistry.contract(module,target,GuardedHook.wrap("PreloadQualityHook",chain->{
                Object original=chain.proceed();
                if(!SettingsRegistry.flag(prefs,"engineQuality")||!model.isInstance(chain.getArg(0)))return original;
                Object chosen=candidates.select(original,SettingsRegistry.choice(prefs,"playbackQuality"),"preload");if(chosen!=original){NativeCleanupDecision.recordAction("engineQuality");FeatureEvidence.applied("engineQuality");}return chosen;
            }),()->resolve(owner,model));
            FeatureEvidence.matched("engineQuality");HookDiagnostics.record(4,"Native preload bitrate candidate contract registered");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            HookDiagnostics.record(5,"Native preload quality unavailable: "+e.getClass().getSimpleName());ProcessDiagnostics.record(5,"Native preload resolution detail",e);
        }
    }
    private static Method resolve(Class<?> owner,Class<?> model)throws NoSuchMethodException{
        Method found=null;
        for(Method m:owner.getDeclaredMethods()){
            if(m.getReturnType()!=List.class||!java.util.Arrays.equals(m.getParameterTypes(),new Class<?>[]{model})||Modifier.isStatic(m.getModifiers())||Modifier.isAbstract(m.getModifiers())||Modifier.isNative(m.getModifiers())||m.isBridge()||m.isSynthetic())continue;
            if(found!=null)throw new NoSuchMethodException("ambiguous preload list contract");found=m;
        }
        if(found==null)throw new NoSuchMethodException("preload list contract");found.setAccessible(true);return found;
    }
}

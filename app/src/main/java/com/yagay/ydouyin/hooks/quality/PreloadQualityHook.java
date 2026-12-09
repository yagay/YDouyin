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
            long build=context.getPackageManager().getPackageInfo(Options.TARGET,0).getLongVersionCode();
            if(build!=Options.BUILD)return;
            Class<?> owner=Class.forName(OWNER,false,loader),model=Class.forName(MODEL,false,loader);
            var candidates=new QualityCandidates(model.getDeclaredField("hitBitrate").getType());
            Method target=resolve(owner,model);
            HookRegistry.contract(module,target,GuardedHook.wrap("PreloadQualityHook",chain->{
                Object original=chain.proceed();
                if(!SettingsRegistry.flag(prefs,"engineQuality")||!model.isInstance(chain.getArg(0)))return original;
                return candidates.select(original,SettingsRegistry.choice(prefs,"playbackQuality"),"preload");
            }),()->resolve(owner,model));
            HookDiagnostics.record(4,"Native preload bitrate candidate contract registered");
        }catch(android.content.pm.PackageManager.NameNotFoundException|ReflectiveOperationException|RuntimeException|LinkageError e){
            HookDiagnostics.record(5,"Native preload quality unavailable: "+e.getClass().getSimpleName());
        }
    }
    private static Method resolve(Class<?> owner,Class<?> model)throws NoSuchMethodException{
        Method m=owner.getDeclaredMethod("LIZJ",model);
        if(m.getReturnType()!=List.class||Modifier.isAbstract(m.getModifiers())||Modifier.isNative(m.getModifiers()))throw new NoSuchMethodException("preload list contract");
        return m;
    }
}

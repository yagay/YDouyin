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
    static void install(XposedInterface module,Context context,ClassLoader loader,SharedPreferences prefs,HostDexSearch dex){
        try{
            Class<?> owner=Class.forName(OWNER,false,loader),model=Class.forName(MODEL,false,loader);
            var candidates=new QualityCandidates(model.getDeclaredField("hitBitrate").getType());
            Method target=resolve(owner,model,dex,loader);
            HookRegistry.contract(module,target,GuardedHook.wrap("PreloadQualityHook",chain->{
                Object original=chain.proceed();
                if(!SettingsRegistry.flag(prefs,"engineQuality")||!model.isInstance(chain.getArg(0)))return original;
                Object chosen=candidates.select(original,SettingsRegistry.choice(prefs,"playbackQuality"),"preload");if(chosen!=original){NativeCleanupDecision.recordAction("engineQuality");FeatureEvidence.applied("engineQuality");}return chosen;
            }),()->{try(var fresh=HostDexSearch.open(context)){return resolve(owner,model,fresh,loader);}});
            FeatureEvidence.matched("engineQuality");HookDiagnostics.record(4,"Native preload bitrate candidate contract registered");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            HookDiagnostics.record(5,"Native preload quality unavailable: "+e.getClass().getSimpleName());ProcessDiagnostics.record(5,"Native preload resolution detail",e);
        }
    }
    private static Method resolve(Class<?> owner,Class<?> model,HostDexSearch dex,ClassLoader loader)throws ReflectiveOperationException{
        // Prefer direct reads or calls to a verified model bitrate reader; reject an arbitrary List getter.
        var field=model.getDeclaredField("bitRate");if(field.getType()!=List.class)throw new NoSuchFieldException("bitRate model");
        String descriptor="L"+model.getName().replace('.','/')+";->bitRate:Ljava/util/List;";
        var query=org.luckypray.dexkit.query.FindMethod.create().matcher(org.luckypray.dexkit.query.matchers.MethodMatcher.create().declaredClass(owner.getName()).returnType("java.util.List"));
        var candidates=new java.util.LinkedHashSet<Method>();
        for(var data:dex.findMethod(query))try{
            Method m=data.getMethodInstance(loader);if(!valid(m,model))continue;
            var direct=dex.findMethod(org.luckypray.dexkit.query.FindMethod.create().matcher(org.luckypray.dexkit.query.matchers.MethodMatcher.create().declaredClass(owner.getName()).name(m.getName()).returnType("java.util.List").addUsingField(descriptor)));
            if(direct.size()==1){candidates.add(m);continue;}
            for(var call:data.getInvokes())if(call.getClassInstance(loader)==model){
                var readers=dex.findMethod(org.luckypray.dexkit.query.FindMethod.create().matcher(org.luckypray.dexkit.query.matchers.MethodMatcher.create().declaredClass(model.getName()).name(call.getMethodName()).paramCount(0).returnType("java.util.List").addUsingField(descriptor)));
                if(readers.size()==1)candidates.add(m);
            }
        }catch(ReflectiveOperationException|LinkageError ignored){}
        if(candidates.size()==1){Method m=candidates.iterator().next();m.setAccessible(true);return m;}
        if(candidates.size()>1)throw new NoSuchMethodException("ambiguous preload bitrate readers");
        Method found=null;
        for(Method m:owner.getDeclaredMethods()){
            if(m.getReturnType()!=List.class||!java.util.Arrays.equals(m.getParameterTypes(),new Class<?>[]{model})||Modifier.isStatic(m.getModifiers())||Modifier.isAbstract(m.getModifiers())||Modifier.isNative(m.getModifiers())||m.isBridge()||m.isSynthetic())continue;
            if(found!=null)throw new NoSuchMethodException("ambiguous preload list contract");found=m;
        }
        if(found==null)throw new NoSuchMethodException("preload list contract");found.setAccessible(true);return found;
    }
    private static boolean valid(Method m,Class<?> model){return m.getReturnType()==List.class&&m.getParameterCount()>=1&&m.getParameterTypes()[0]==model&&!Modifier.isAbstract(m.getModifiers())&&!Modifier.isNative(m.getModifiers())&&!m.isBridge()&&!m.isSynthetic();}
}

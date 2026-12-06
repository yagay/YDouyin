package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import java.lang.reflect.Modifier;
import java.util.List;

/** Engine-side candidate narrowing, independently opt-in. Does not rewrite URLs or ABR state. */
final class EngineQualityHook {
    static void install(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs,MappingCache cache){
        try{
            Class<?> model=Class.forName("com.ss.android.ugc.playerkit.simapicommon.model.SimVideoUrlModel",false,loader);
            var field=model.getDeclaredField("bitRate");if(field.getType()!=List.class)throw new NoSuchFieldException();
            Class<?> rate=model.getDeclaredField("hitBitrate").getType();
            var candidates=new QualityCandidates(rate);
            String descriptor="L"+model.getName().replace('.','/')+";->bitRate:Ljava/util/List;";
            final String key="engine-quality-readers-v1";
            var matcher=MethodMatcher.create().declaredClass(model.getName()).paramCount(0).returnType("java.util.List").addUsingField(descriptor);
            java.util.function.Predicate<java.lang.reflect.Method> memberValid=t->valid(t,model);
            java.util.function.Predicate<List<java.lang.reflect.Method>> groupValid=g->true;
            MappingCache.GroupResolver resolver=search->com.yagay.hook.VerifiedGroup.materialize(
                search.findMethod(FindMethod.create().matcher(matcher)),3,
                candidate->candidate.getMethodInstance(loader),memberValid,groupValid);
            final List<java.lang.reflect.Method> targets=cache==null?resolver.resolve(bridge):
                cache.resolveGroup(bridge,key,3,resolver,memberValid,groupValid);
            int installed=0;
            for(var target:targets){
                try{
                    var spec=GuardedHook.wrap("EngineQualityHook-1",()->{if(cache!=null)cache.removeSet(key,3);},chain->{
                        Object original=chain.proceed();
                        if(!SettingsRegistry.flag(prefs,"engineQuality"))return original;
                        return candidates.select(original,SettingsRegistry.choice(prefs,"playbackQuality"),"engine");
                    });
                    // A group member may be re-discovered, never mapped to a different reader.
                    if(cache!=null)HookRegistry.resolved(module,target,spec,()->cache.rescanGroupMember(
                        key,3,targets,target,resolver,memberValid,groupValid));
                    else HookRegistry.install(module,target,spec);
                    installed++;
                }catch(RuntimeException|LinkageError e){if(cache!=null)cache.removeSet(key,3);HookDiagnostics.log(module,Log.WARN,"YDouyin","单个引擎画质入口失败",e);}
            }
            HookDiagnostics.log(module,installed==targets.size()?Log.INFO:Log.WARN,"YDouyin",
                "引擎码率入口已注册="+installed+"/"+targets.size()+"；"+(installed==targets.size()?"完整注册":"部分注册，组合未完全安装")+"；实际播放画质待验证");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,"YDouyin","引擎画质入口未匹配",e);}
    }
    private static boolean valid(java.lang.reflect.Method t,Class<?> owner){return t.getDeclaringClass()==owner&&!Modifier.isStatic(t.getModifiers())&&t.getParameterCount()==0&&t.getReturnType()==List.class;}
}

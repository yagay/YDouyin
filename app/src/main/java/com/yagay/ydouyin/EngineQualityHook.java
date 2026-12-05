package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.ArrayList;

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
            List<java.lang.reflect.Method> targets=cache==null?List.of():cache.getSet(key,3);
            if(targets.isEmpty()||targets.stream().anyMatch(t->!valid(t,model))){
                if(cache!=null)cache.removeSet(key,3);
                var matches=bridge.findMethod(FindMethod.create().matcher(matcher));
                if(matches.size()==0||matches.size()>3)throw new NoSuchMethodException("引擎码率候选数="+matches.size());
                var resolved=new ArrayList<java.lang.reflect.Method>();for(int i=0;i<matches.size();i++){var t=matches.get(i).getMethodInstance(loader);if(valid(t,model)&&!resolved.contains(t))resolved.add(t);}
                if(resolved.isEmpty())throw new NoSuchMethodException();targets=List.copyOf(resolved);if(cache!=null)cache.putSet(key,targets,3);
            }
            int installed=0;
            for(var target:targets){
                try{
                    var spec=GuardedHook.wrap("EngineQualityHook-1",()->{if(cache!=null)cache.removeSet(key,3);},chain->{
                        Object original=chain.proceed();
                        if(!SettingsRegistry.flag(prefs,"engineQuality"))return original;
                        return candidates.select(original,SettingsRegistry.choice(prefs,"playbackQuality"),"engine");
                    });
                    // A group member may be re-discovered, never mapped to a different reader.
                    if(cache!=null)HookRegistry.resolved(module,target,spec,()->cache.rescan(key+"-member-"+MappingCache.signature(target),fresh->{
                        var matches=fresh.findMethod(FindMethod.create().matcher(matcher));
                        if(matches.isEmpty()||matches.size()>3)throw new NoSuchMethodException("ambiguous engine readers");
                        java.lang.reflect.Method replacement=null;
                        for(var item:matches){var m=item.getMethodInstance(loader);if(target.equals(m)&&valid(m,model)){if(replacement!=null)throw new NoSuchMethodException("duplicate engine reader");replacement=m;}}
                        if(replacement==null)throw new NoSuchMethodException("engine reader changed");return replacement;
                    }));else HookRegistry.install(module,target,spec);
                    installed++;
                }catch(RuntimeException|LinkageError e){if(cache!=null)cache.removeSet(key,3);HookDiagnostics.log(module,Log.WARN,"YDouyin","单个引擎画质入口失败",e);}
            }
            HookDiagnostics.log(module,Log.INFO,"YDouyin","引擎码率读取入口匹配数="+installed+"；实际播放画质待验证");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,"YDouyin","引擎画质入口未匹配",e);}
    }
    private static boolean valid(java.lang.reflect.Method t,Class<?> owner){return t.getDeclaringClass()==owner&&!Modifier.isStatic(t.getModifiers())&&t.getParameterCount()==0&&t.getReturnType()==List.class;}
}

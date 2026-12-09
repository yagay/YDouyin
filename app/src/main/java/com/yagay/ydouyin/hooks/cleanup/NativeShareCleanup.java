package com.yagay.ydouyin;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.query.FindMethod;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Resolve builder from CommonShareDialog's typed constructor wrapper, then validate
 * List.add bytecode and unique action/channel parameter contracts in current DEX.
 * The builder is shared by host share panels: rules are intentionally per key, not per recipient.
 */
final class NativeShareCleanup {
    private static final String P="com.ss.android.ugc.aweme.";
    private static final String DIALOG=P+"refactor.douyin.share.improve.CommonShareDialog";
    private static final String ACTION=P+"sharer.ui.SheetAction",CHANNEL=P+"sharer.Channel";
    static void install(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs,MappingCache cache,Context context){
        try{
            Class<?> dialog=Class.forName(DIALOG,false,loader),action=Class.forName(ACTION,false,loader),channel=Class.forName(CHANNEL,false,loader);
            Class<?> owner=builder(dialog,action,channel);
            installOne(module,bridge,loader,prefs,cache,context,owner,action,Scene.SHARE_ACTION);
            installOne(module,bridge,loader,prefs,cache,context,owner,channel,Scene.SHARE_CHANNEL);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeShareCleanup contract unavailable "+e.getClass().getSimpleName());}
    }
    private static Class<?> builder(Class<?> dialog,Class<?> action,Class<?> channel)throws NoSuchMethodException{
        var wrappers=new LinkedHashSet<Class<?>>();
        for(var ctor:dialog.getDeclaredConstructors()){
            var p=ctor.getParameterTypes();if(p.length==2&&p[0]==Activity.class)wrappers.add(p[1]);
        }
        if(wrappers.size()!=1)throw new NoSuchMethodException("share wrapper");
        var candidates=new LinkedHashSet<Class<?>>();
        for(Method getter:wrappers.iterator().next().getDeclaredMethods()){
            if(Modifier.isStatic(getter.getModifiers())||getter.getParameterCount()!=0)continue;
            Class<?> owner=getter.getReturnType();
            if(owner.isPrimitive()||owner==Object.class)continue;
            if(Arrays.stream(owner.getDeclaredMethods()).filter(m->valid(m,owner,action)).count()==1&&
                Arrays.stream(owner.getDeclaredMethods()).filter(m->valid(m,owner,channel)).count()==1)candidates.add(owner);
        }
        if(candidates.size()!=1)throw new NoSuchMethodException("share builder");
        return candidates.iterator().next();
    }
    private static boolean valid(Method m,Class<?> owner,Class<?> type){
        return m!=null&&m.getDeclaringClass()==owner&&m.getReturnType()==void.class&&!Modifier.isStatic(m.getModifiers())
            &&!Modifier.isAbstract(m.getModifiers())&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{type});
    }
    private static void installOne(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs,MappingCache cache,Context context,Class<?> owner,Class<?> type,Scene scene)throws ReflectiveOperationException{
        Method keyMethod=type.getMethod("key");if(keyMethod.getReturnType()!=String.class)throw new NoSuchMethodException("share key");
        var matcher=MethodMatcher.create().declaredClass(owner.getName()).returnType("void").paramTypes(type.getName())
            .addInvoke("Ljava/util/List;->add(Ljava/lang/Object;)Z");
        String mapKey="native-share-add-v1-"+scene.name();
        java.util.function.Predicate<Method> check=m->valid(m,owner,type);
        Method target=cache==null?bridge.unique(FindMethod.create().matcher(matcher),loader,check):cache.resolveUnique(bridge,mapKey,matcher,check);
        HookRegistry.resolved(module,target,GuardedHook.wrap("NativeShareCleanup-"+scene.name(),chain->{
            Object item=chain.getArg(0);
            if(type.isInstance(item)&&keyMethod.invoke(item) instanceof String raw){
                String id=DynamicCleanupRules.key(scene,raw);
                if(id!=null){
                    if(SettingsRegistry.flag(prefs,"nativePanelCleanup"))DynamicCleanup.observe(scene,List.of(id));
                    if(DynamicCleanupRules.selected(scene).contains(id)){DynamicCleanupRules.hit(scene,1);return null;}
                }
            }
            return chain.proceed();
        }),()->{
            if(cache!=null)return cache.rescanUnique(mapKey,matcher,check);
            try(var fresh=HostDexSearch.open(context)){return fresh.unique(FindMethod.create().matcher(matcher),loader,check);}
        });
        HookDiagnostics.record(4,"NativeShareCleanup contract matched "+scene.name());
    }
}

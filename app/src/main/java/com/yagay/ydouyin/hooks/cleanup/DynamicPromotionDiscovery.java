package com.yagay.ydouyin;

import android.content.Context;
import android.content.SharedPreferences;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Runtime APK discovery for new, named promotional registry contracts only.
 * No general interception of BaseStateTask or arbitrary popup windows.
 * Candidate classes must be semantically named and constructor-linked, unique across scanned registries.
 */
final class DynamicPromotionDiscovery {
    private static final String BASE="com.bytedance.ies.popviewmanager.";
    private static final Set<String> FIXED=Set.of(PromotionHooks.REGISTRIES);
    static void install(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs,Context host){
        // Register validated optional tasks once at startup, so fixed switches can be changed without a new DEX scan.
        try{
            var candidates=discover(bridge,loader);
            int installed=0;
            for(var entry:candidates.entrySet()){
                if(installed>=48||!HostResources.active())break;
                String registry=entry.getKey();Method method=entry.getValue();
                var spec=GuardedHook.wrap("DynamicPromotion-"+registry,chain->{
                    Object original=chain.proceed();
                    if(Boolean.TRUE.equals(original)&&NativeCleanupDecision.hide(prefs,Scene.POPUP,registry))return false;
                    return original;
                });
                HookRegistry.resolved(module,method,spec,()->{
                    try(var fresh=HostDexSearch.open(host)){
                        Method match=discover(fresh,loader).get(registry);
                        if(match==null)throw new NoSuchMethodException("promotion contract unavailable");
                        return match;
                    }
                });
                installed++;
            }
            HookDiagnostics.record(4,"Dynamic promotion candidate hooks="+installed+" (observation required)");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"Dynamic promotion scan skipped: "+e.getClass().getSimpleName());}
    }
    private static Map<String,Method> discover(HostDexSearch bridge,ClassLoader loader)throws ReflectiveOperationException{
        Class<?> base=Class.forName(BASE+"BaseStateTask",false,loader);
        Class<?> context=Class.forName(BASE+"PopViewContext",false,loader);
        var methods=bridge.findMethod(FindMethod.create().matcher(MethodMatcher.create().name("getTask").paramCount(0)));
        if(methods.size()>2048){HookDiagnostics.record(5,"Dynamic promotion registry query exceeded budget");return Map.of();}
        var links=new LinkedHashMap<String,Set<Method>>();
        var reverse=new HashMap<Method,Set<String>>();
        for(var data:methods){
            Method factory;
            try{factory=data.getMethodInstance(loader);}catch(ReflectiveOperationException|LinkageError e){continue;}
            if(!base.isAssignableFrom(factory.getReturnType())||Modifier.isAbstract(factory.getModifiers())||Modifier.isStatic(factory.getModifiers())||factory.isBridge()||factory.isSynthetic())continue;
            String registry=factory.getDeclaringClass().getName();
            var targets=links.computeIfAbsent(registry,k->new LinkedHashSet<>());
            Class<?> declared=factory.getReturnType();if(declared!=base)try{Method gate=declared.getDeclaredMethod("canShowBySync",context);if(gate.getReturnType()==boolean.class&&!Modifier.isStatic(gate.getModifiers())&&!Modifier.isAbstract(gate.getModifiers())){targets.add(gate);reverse.computeIfAbsent(gate,k->new LinkedHashSet<>()).add(registry);}}catch(NoSuchMethodException|LinkageError ignored){}
            for(var invoke:data.getInvokes()){
                if(!"<init>".equals(invoke.getMethodName()))continue;
                try{
                    Class<?> type=invoke.getClassInstance(loader);
                    if(type==base||!base.isAssignableFrom(type))continue;
                    Method gate=type.getDeclaredMethod("canShowBySync",context);
                    if(gate.getReturnType()!=boolean.class||Modifier.isStatic(gate.getModifiers())||Modifier.isAbstract(gate.getModifiers()))continue;
                    targets.add(gate);reverse.computeIfAbsent(gate,k->new LinkedHashSet<>()).add(registry);
                }catch(ReflectiveOperationException|LinkageError ignored){}
            }
            // Count typed task fields as ownership evidence even for registries that cache a task.
            for(var field:factory.getDeclaringClass().getDeclaredFields())try{
                Class<?> type=field.getType();if(type==base||!base.isAssignableFrom(type))continue;
                Method gate=type.getDeclaredMethod("canShowBySync",context);
                reverse.computeIfAbsent(gate,k->new LinkedHashSet<>()).add(registry);
            }catch(NoSuchMethodException|LinkageError ignored){}
        }
        var result=new TreeMap<String,Method>();
        links.forEach((registry,targets)->{
            if(FIXED.contains(registry)||!DynamicCleanupRules.popupRegistry(registry)||targets.size()!=1)return;
            Method gate=targets.iterator().next();
            if(reverse.getOrDefault(gate,Set.of()).size()!=1)return;
            String type=gate.getDeclaringClass().getName(),lower=type.toLowerCase(Locale.ROOT);
            if(!type.startsWith("com.ss.android.ugc.aweme.")||!lower.matches(".*(?:redpacket|coupon|promotion|goldbooster).*")||lower.matches(".*(?:login|security|verify|captcha|payment|checkout|privacy|permission|password|account|report).*"))return;
            // Named task must live in the same business package family, not a generic shared task.
            String prefix=registry.substring(0,registry.lastIndexOf('.')+1);
            if(!type.startsWith(prefix))return;
            result.put(registry,gate);
        });
        return result;
    }
}

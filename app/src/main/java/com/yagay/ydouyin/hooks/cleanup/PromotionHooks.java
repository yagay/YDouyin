package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashSet;

/** Only explicitly identified promotion tasks, never generic dialog or security interception. */
final class PromotionHooks {
    private static final String BASE = "com.bytedance.ies.popviewmanager.";
    static final String[] REGISTRIES = {
            "com.ss.android.ugc.aweme.goldbooster.popup.BigRedPacketRegistry",
            "com.ss.android.ugc.aweme.goldbooster.popup.LostUserBigRedPacketRegistry",
            "com.ss.android.ugc.aweme.share.popview.CouponGotDialogRegistry",
            "com.ss.android.ugc.aweme.framework.pop.mix.poi.MixPoiCouponPopupRegistry",
            "com.ss.android.ugc.aweme.goldbooster.popup.BigRedPacketCompensateRegistry",
            "com.ss.android.ugc.aweme.goldbooster.popup.LostUserBigRedPacketCompensateRegistry"
    };
    static final String[] KEYS = SettingsMetadata.PROMOTION_KEYS;
    static final String[] LABELS = SettingsMetadata.PROMOTION_LABELS;
    static void install(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs,MappingCache cache,android.content.Context host){
        for(int i=0;i<REGISTRIES.length;i++){
            final int index=i;String pref=KEYS[i],key="promotion-"+pref;
            try{
                Method target=resolve(bridge,loader,cache,index);
                var spec=GuardedHook.wrap("Promotion-"+pref,()->{if(cache!=null)cache.remove(key);},chain->{
                    var scene=DynamicCleanupRules.Scene.POPUP;String id=REGISTRIES[index];
                    if(SettingsRegistry.flag(prefs,"nativePanelCleanup"))DynamicCleanup.observe(scene,java.util.List.of(id));
                    Object original=chain.proceed();FeatureEvidence.seen(pref);
                    if(Boolean.TRUE.equals(original)&&(SettingsRegistry.flag(prefs,pref)||DynamicCleanupRules.selected(scene).contains(id))){DynamicCleanupRules.hit(scene,1);if(SettingsRegistry.flag(prefs,pref))NativeCleanupDecision.recordAction(pref);return false;}return original;
                });
                HookRegistry.resolved(module,target,spec,()->{
                    if(cache!=null)cache.remove(key);
                    try(var fresh=HostDexSearch.open(host)){return resolve(fresh,loader,cache,index);}
                });
                FeatureEvidence.matched(pref);HookDiagnostics.log(module,Log.INFO,"YDouyin","推广任务入口已匹配："+LABELS[index]);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){if(cache!=null)cache.remove(key);FeatureEvidence.unresolved(pref);HookDiagnostics.log(module,Log.WARN,"YDouyin","推广任务入口未匹配："+LABELS[index],e);}
        }
        DynamicPromotionDiscovery.install(module,bridge,loader,prefs,host);
    }
    private static Method resolve(HostDexSearch bridge,ClassLoader loader,MappingCache cache,int index)throws ReflectiveOperationException{
        String registry=REGISTRIES[index],pref=KEYS[index],label=LABELS[index],key="promotion-"+pref;
        try {
            Class<?> base = Class.forName(BASE + "BaseStateTask", false, loader);
            Class<?> context = Class.forName(BASE + "PopViewContext", false, loader);
            Method target = cache == null ? null : cache.get(key);
            if (!valid(target, base, context)) {
                java.util.List<org.luckypray.dexkit.result.MethodData> matches = bridge.findMethod(FindMethod.create().matcher(MethodMatcher.create()
                        .declaredClass(registry).name("getTask").paramCount(0)));
                matches=matches.stream().filter(data->{try{Method factory=data.getMethodInstance(loader);return base.isAssignableFrom(factory.getReturnType())&&!Modifier.isStatic(factory.getModifiers())&&!factory.isBridge()&&!factory.isSynthetic();}catch(ReflectiveOperationException|LinkageError e){return false;}}).toList();
                if (matches.size() != 1) throw new NoSuchMethodException();
                var candidates = new LinkedHashSet<Method>();
                Class<?> declared=matches.get(0).getMethodInstance(loader).getReturnType();
                if(declared!=base)try{Method gate=declared.getDeclaredMethod("canShowBySync",context);if(valid(gate,base,context))candidates.add(gate);}catch(NoSuchMethodException ignored){}
                for (var invoke : matches.get(0).getInvokes()) {
                    if (!"<init>".equals(invoke.getMethodName())) continue;
                    try {
                        Class<?> owner = invoke.getClassInstance(loader);
                        if (!base.isAssignableFrom(owner) || owner == base) continue;
                        Method method = owner.getDeclaredMethod("canShowBySync", context);
                        if (valid(method, base, context)) candidates.add(method);
                    } catch (ReflectiveOperationException | LinkageError ignored) { }
                }
                // Some registries return an existing typed task rather than construct one.
                if(candidates.isEmpty()) {
                    Class<?> registryType=Class.forName(registry,false,loader);
                    for(var field:registryType.getDeclaredFields()) {
                        Class<?> owner=field.getType();
                        if(!base.isAssignableFrom(owner)||owner==base)continue;
                        try{Method method=owner.getDeclaredMethod("canShowBySync",context);if(valid(method,base,context))candidates.add(method);}
                        catch(NoSuchMethodException ignored){}
                    }
                }
                if (candidates.size() != 1) throw new NoSuchMethodException("nonunique task");
                target = candidates.iterator().next();
                if (cache != null) cache.put(key, target);
            }
            return target;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            if(cache!=null)cache.remove(key);throw e;
        }
    }
    private static boolean valid(Method m, Class<?> base, Class<?> context) {
        return m != null && m.getName().equals("canShowBySync") && m.getReturnType() == boolean.class
                && !Modifier.isStatic(m.getModifiers()) && base.isAssignableFrom(m.getDeclaringClass())
                && java.util.Arrays.equals(m.getParameterTypes(), new Class<?>[]{context});
    }
}

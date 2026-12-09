package com.yagay.ydouyin;

import android.content.SharedPreferences;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.*;
import java.util.*;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** 410401 common-anchor framework calls a typed provider eligibility gate:
 * boolean(VideoItemParams, CommonAnchorBasicInfoStruct, enum). Derive the obfuscated
 * signature from the named service, then discover concrete implementations in current DEX.
 * Never mutate Aweme or capture anchor IDs, titles, URLs, or payment providers.
 */
final class NativeAnchorCleanup {
    private static final String SERVICE="com.ss.android.ugc.aweme.feed.anchor.framework.service.IFeedAnchorFrameworkService";
    private static final String VIDEO="com.ss.android.ugc.aweme.feed.model.VideoItemParams";
    private static final String BASIC="com.ss.ugc.aweme.CommonAnchorBasicInfoStruct";
    static void install(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs){
        try{
            Class<?> service=Class.forName(SERVICE,false,loader),video=Class.forName(VIDEO,false,loader),basic=Class.forName(BASIC,false,loader);
            Method gate=HostMethods.unique(service,m->{
                Class<?>[] p=m.getParameterTypes();
                return m.getReturnType()==boolean.class&&p.length==3&&p[0]==video&&p[1]==basic&&p[2].isEnum();
            });
            Class<?> route=gate.getParameterTypes()[2];
            Method event=video.getMethod("getEventType"),providerType=service.getMethod("anchorType");
            Field type=basic.getField("type"),sub=basic.getField("subType");
            if(event.getReturnType()!=String.class||providerType.getReturnType()!=int.class||type.getType()!=int.class||sub.getType()!=int.class)throw new NoSuchMethodException("anchor model");
            var matcher=MethodMatcher.create().name(gate.getName()).returnType("boolean").paramTypes(video.getName(),basic.getName(),route.getName());
            var found=bridge.findMethod(FindMethod.create().matcher(matcher));
            if(found.size()>128){HookDiagnostics.record(5,"NativeAnchorCleanup discovery exceeded budget");return;}
            var targets=new LinkedHashSet<Method>();
            for(var data:found){
                try{
                    Method m=data.getMethodInstance(loader);
                    if(service.isAssignableFrom(m.getDeclaringClass())&&!Modifier.isAbstract(m.getModifiers())&&!Modifier.isStatic(m.getModifiers())&&
                        m.getReturnType()==boolean.class&&Arrays.equals(m.getParameterTypes(),gate.getParameterTypes()))targets.add(m);
                }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            }
            for(Method target:targets){
                target.setAccessible(true);
                HookRegistry.contract(module,target,GuardedHook.wrap("NativeAnchorCleanup-provider",chain->{
                    Object original=chain.proceed(),provider=chain.getThisObject(),item=chain.getArg(0),info=chain.getArg(1);
                    if(!Boolean.TRUE.equals(original)||!service.isInstance(provider)||!video.isInstance(item)||!basic.isInstance(info)||!NativeCleanupDecision.enabled(prefs,Scene.ANCHOR))return original;
                    // A named optional provider can inherit an obfuscated implementation; validate the actual receiver, not the declaration owner.
                    if(!DynamicCleanupRules.anchorProvider(provider.getClass().getName()))return original;
                    int t=type.getInt(info),s=sub.getInt(info);
                    if(t<0||s<0||!Integer.valueOf(t).equals(providerType.invoke(provider)))return original;
                    Object raw=event.invoke(item);if(!(raw instanceof String page))return original;
                    String key=DynamicCleanupRules.key(Scene.ANCHOR,page+"|"+t+"|"+s+"|"+provider.getClass().getName());
                    if(key==null)return original;
                    if(NativeCleanupDecision.hide(prefs,Scene.ANCHOR,key))return false;
                    return original;
                }),()->HostMethods.named(target.getDeclaringClass(),gate.getName(),boolean.class,gate.getParameterTypes()));
            }
            HookDiagnostics.record(4,"NativeAnchorCleanup verified candidate contracts="+targets.size());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeAnchorCleanup unavailable "+e.getClass().getSimpleName());}
    }
}

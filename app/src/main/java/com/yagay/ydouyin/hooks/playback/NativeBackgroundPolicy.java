package com.yagay.ydouyin;

import android.content.Context;
import android.content.SharedPreferences;
import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.enums.StringMatchType;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** Reference APK 410401: use the official keep-background preference getters, not
 * player-wide pause interception. Never replace capability/scene checks or audio focus. */
final class NativeBackgroundPolicy {
    private static final String OWNER="com.ss.android.ugc.aweme.back_ground_play.impl.KeepBgPlayServiceImpl";
    private static final String API="com.ss.android.ugc.aweme.back_ground_play.api.IKeepBgPlayService";
    static void install(XposedInterface module,HostDexSearch dex,Context context,ClassLoader loader,SharedPreferences prefs){
        try {
            Class<?> owner=Class.forName(OWNER,false,loader),api=Class.forName(API,false,loader);
            if(!api.isAssignableFrom(owner))throw new NoSuchMethodException("background service identity");
            var oldMatcher=MethodMatcher.create().declaredClass(OWNER).paramCount(0).returnType("boolean")
                .addUsingString("enable_keep_bg_play",StringMatchType.Equals)
                .addInvoke("Lcom/bytedance/keva/Keva;->getBoolean(Ljava/lang/String;Z)Z");
            var newMatcher=MethodMatcher.create().declaredClass(OWNER).paramCount(0).returnType("boolean")
                .addUsingString("新的后台音频开关，结果: shouldKeepBgPlayNew: localSwitch = ",StringMatchType.Equals)
                .addInvoke("Lcom/bytedance/keva/Keva;->getBoolean(Ljava/lang/String;Z)Z");
            Method old=dex.unique(FindMethod.create().matcher(oldMatcher),loader,m->valid(m,owner));
            Method modern=dex.unique(FindMethod.create().matcher(newMatcher),loader,m->valid(m,owner));
            if(old.equals(modern))throw new NoSuchMethodException("distinct native getters");
            // Require a common, uniquely identified typed service guard actually called by both getters.
            // Its native result must remain true; never assume an obfuscated method name.
            var a=guardCalls(dex,loader,old,owner,api);var b=guardCalls(dex,loader,modern,owner,api);a.retainAll(b);a.remove(old);a.remove(modern);
            if(a.size()!=1)throw new NoSuchMethodException("ambiguous native availability guard");
            Method available=a.iterator().next();available.setAccessible(true);
            for(Method target:new Method[]{old,modern}){
                HookRegistry.contract(module,target,GuardedHook.wrap("NativeBackgroundPolicy-switch",chain->{
                    Object original=chain.proceed();FeatureEvidence.seen("nativeKeepBackground");
                    if(!(original instanceof Boolean enabled)||enabled||!SettingsRegistry.flag(prefs,"nativeKeepBackground"))return original;
                    Object service=chain.getThisObject();
                    if(service==null||service.getClass()!=owner||!Boolean.TRUE.equals(available.invoke(service)))return original;
                    // Scope to this preference result only. Native scene rules, service lifecycle,
                    // media session, audio focus, permissions and user actions are not replaced.
                    NativeCleanupDecision.recordAction("nativeKeepBackground");FeatureEvidence.applied("nativeKeepBackground");return true;
                }),()->owner.getDeclaredMethod(target.getName()));
            }
            FeatureEvidence.matched("nativeKeepBackground");HookDiagnostics.record(4,"Native background policy: two dynamically resolved preference getters registered");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            FeatureEvidence.unresolved("nativeKeepBackground");HookDiagnostics.record(5,"Native background policy unavailable "+e.getClass().getSimpleName());ProcessDiagnostics.record(5,"Native background resolution detail",e);
        }
    }
    private static java.util.Set<Method> guardCalls(HostDexSearch dex,ClassLoader loader,Method getter,Class<?> owner,Class<?> api)throws ReflectiveOperationException{
        var query=FindMethod.create().matcher(MethodMatcher.create().declaredClass(owner.getName()).name(getter.getName()).paramCount(0).returnType("boolean"));
        var matches=dex.findMethod(query);if(matches.size()!=1)throw new NoSuchMethodException("getter DEX identity");
        var out=new java.util.LinkedHashSet<Method>();
        for(var call:matches.get(0).getInvokes())try{
            String name=call.getMethodName();Method method=owner.getDeclaredMethod(name);
            if((call.getClassInstance(loader)==owner||call.getClassInstance(loader)==api)&&valid(method,owner)&&api.getMethod(name).getReturnType()==boolean.class)out.add(method);
        }catch(ReflectiveOperationException|LinkageError ignored){}
        return out;
    }
    private static boolean valid(Method m,Class<?> owner){
        return m.getDeclaringClass()==owner&&m.getParameterCount()==0&&m.getReturnType()==boolean.class&&!Modifier.isStatic(m.getModifiers())&&!Modifier.isAbstract(m.getModifiers());
    }
}

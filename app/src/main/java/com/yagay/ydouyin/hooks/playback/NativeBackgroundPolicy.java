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
            if(context.getPackageManager().getPackageInfo(Options.TARGET,0).getLongVersionCode()!=Options.BUILD){
                HookDiagnostics.record(4,"Native background policy: reference build mismatch; no override");return;
            }
            Class<?> owner=Class.forName(OWNER,false,loader),api=Class.forName(API,false,loader);
            if(!api.isAssignableFrom(owner))throw new NoSuchMethodException("background service identity");
            // LIZLLL is the reference-build availability gate. It is never hooked.
            Method available=owner.getDeclaredMethod("LIZLLL");
            if(!valid(available,owner))throw new NoSuchMethodException("availability gate");
            available.setAccessible(true);
            var oldMatcher=MethodMatcher.create().declaredClass(OWNER).paramCount(0).returnType("boolean")
                .addUsingString("enable_keep_bg_play",StringMatchType.Equals)
                .addInvoke("Lcom/bytedance/keva/Keva;->getBoolean(Ljava/lang/String;Z)Z");
            var newMatcher=MethodMatcher.create().declaredClass(OWNER).paramCount(0).returnType("boolean")
                .addUsingString("新的后台音频开关，结果: shouldKeepBgPlayNew: localSwitch = ",StringMatchType.Equals)
                .addInvoke("Lcom/bytedance/keva/Keva;->getBoolean(Ljava/lang/String;Z)Z");
            Method old=dex.unique(FindMethod.create().matcher(oldMatcher),loader,m->valid(m,owner)&&m.getName().equals("LIZJ"));
            Method modern=dex.unique(FindMethod.create().matcher(newMatcher),loader,m->valid(m,owner)&&m.getName().equals("LJ"));
            if(old.equals(modern)||available.equals(old)||available.equals(modern))throw new NoSuchMethodException("distinct native getters");
            for(Method target:new Method[]{old,modern}){
                HookRegistry.contract(module,target,GuardedHook.wrap("NativeBackgroundPolicy-switch",chain->{
                    Object original=chain.proceed();
                    if(!(original instanceof Boolean enabled)||enabled||!SettingsRegistry.flag(prefs,"nativeKeepBackground"))return original;
                    Object service=chain.getThisObject();
                    if(service==null||service.getClass()!=owner||!Boolean.TRUE.equals(available.invoke(service)))return original;
                    // Scope to this preference result only. Native scene rules, service lifecycle,
                    // media session, audio focus, permissions and user actions are not replaced.
                    return true;
                }),()->owner.getDeclaredMethod(target.getName()));
            }
            HookDiagnostics.record(4,"Native background policy: two reference preference getters registered");
        }catch(android.content.pm.PackageManager.NameNotFoundException|ReflectiveOperationException|RuntimeException|LinkageError e){
            HookDiagnostics.record(5,"Native background policy unavailable "+e.getClass().getSimpleName());
        }
    }
    private static boolean valid(Method m,Class<?> owner){
        return m.getDeclaringClass()==owner&&m.getParameterCount()==0&&m.getReturnType()==boolean.class&&!Modifier.isStatic(m.getModifiers())&&!Modifier.isAbstract(m.getModifiers());
    }
}

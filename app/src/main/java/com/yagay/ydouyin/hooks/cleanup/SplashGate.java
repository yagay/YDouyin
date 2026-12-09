package com.yagay.ydouyin;
import android.content.SharedPreferences;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;

/** Skip only two named ad tasks; never suppress global dialog or security prompts. */
final class SplashGate {
    static void install(XposedInterface module,ClassLoader loader,SharedPreferences prefs) {
        for(String suffix:new String[]{"EnterHomeSplashAdTask","AppForegroundSplashAdTask"}) {
            try {
                Class<?> task=Class.forName("com.ss.android.ugc.aweme.main.guidemanager."+suffix,false,loader);
                Class<?> context=Class.forName("com.bytedance.ies.popviewmanager.PopViewContext",false,loader);
                var target=HostMethods.named(task,"canShowBySync",boolean.class,context);
                if(target.getReturnType()!=boolean.class)throw new NoSuchMethodException();
                HookRegistry.contract(module,target,GuardedHook.wrap("SplashGate-1", chain -> {
                    var scene=DynamicCleanupRules.Scene.POPUP;String id=suffix.startsWith("Enter")?"splash_ad_enter":"splash_ad_foreground";
                    if(SettingsRegistry.flag(prefs,"nativePanelCleanup"))DynamicCleanupRules.observe(scene,java.util.List.of(id));
                    if(SettingsRegistry.flag(prefs,"hideSplashAds")||DynamicCleanupRules.selected(scene).contains(id)){DynamicCleanupRules.hit(scene,1);return false;}
                    return chain.proceed();
                }),()->HostMethods.named(task,"canShowBySync",boolean.class,context));
                HookDiagnostics.log(module,Log.INFO,"YDouyin","开屏广告条件入口已匹配："+suffix);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,"YDouyin","开屏广告条件未匹配："+suffix,e);}
        }
    }
}

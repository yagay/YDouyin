package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Field;

import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.query.enums.StringMatchType;

final class CleanModeHooks {
    private static final String PRESENTER =
            "com.ss.android.ugc.aweme.feed.plato.business.contentconsumption.cleanmode.CleanModePresenter";
    private static final String BARRAGE = "com.bytedance.common.ultra.danmaku.view.DanmakuView";

    static void install(XposedInterface module, HostDexSearch bridge, ClassLoader loader, SharedPreferences prefs, MappingCache cache) {
        try {
            var matcher = MethodMatcher.create().declaredClass(PRESENTER).returnType("void")
                    .paramTypes("android.view.View", "int", "int", "boolean")
                    .addUsingString("curMarPriority", StringMatchType.Contains);
            final String key="clean-danmaku-v1";
            var method=cache==null?null:cache.get(key);
            if(method==null||!method.getDeclaringClass().getName().equals(PRESENTER)||method.getReturnType()!=void.class||!java.util.Arrays.equals(method.getParameterTypes(),new Class<?>[]{View.class,int.class,int.class,boolean.class})){
                var matches=bridge.findMethod(FindMethod.create().matcher(matcher));
                if(matches.size()!=1){HookDiagnostics.log(module,Log.WARN,"YDouyin","清屏弹幕入口候选数="+matches.size());return;}
                method=matches.get(0).getMethodInstance(loader);if(cache!=null)cache.put(key,method);
            }
            Class<?> presenter = method.getDeclaringClass();
            Class<?> barrage = Class.forName(BARRAGE, false, loader);
            Field container = presenter.getField("mDanmakuContainer");
            Field inner = presenter.getField("mDanmakuInnerView");
            var spec=GuardedHook.wrap("CleanModeHooks-1",()->{if(cache!=null)cache.remove(key);},chain -> {
                    if (SettingsRegistry.flag(prefs,"cleanModeDanmaku") && chain.getArg(0) instanceof View view) {
                        Object owner = chain.getThisObject();
                        boolean keep=view.getVisibility() == View.VISIBLE && Boolean.TRUE.equals(chain.getArg(3)) && (chain.getArg(2).equals(View.INVISIBLE)
                                || chain.getArg(2).equals(View.GONE)) && (view == container.get(owner) || view == inner.get(owner)) && contains(view, barrage, 0);
                        if(keep)return null;
                    }
                return chain.proceed();
            });
            if(cache!=null)HookRegistry.resolved(module,method,spec,()->cache.rescanUnique(key,matcher,m->m.getDeclaringClass()==presenter&&m.getReturnType()==void.class&&java.util.Arrays.equals(m.getParameterTypes(),new Class<?>[]{View.class,int.class,int.class,boolean.class})));
            else HookRegistry.install(module,method,spec);
            HookDiagnostics.log(module, Log.INFO, "YDouyin", "已定位清屏弹幕");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            HookDiagnostics.log(module, Log.WARN, "YDouyin", "清屏弹幕入口未匹配", error);
        }
    }

    private static boolean contains(View view, Class<?> type, int depth) {
        if (type.isInstance(view)) return true;
        if (depth >= 4 || !(view instanceof ViewGroup group)) return false;
        for (int index = 0; index < Math.min(group.getChildCount(), 16); index++) {
            if (contains(group.getChildAt(index), type, depth + 1)) return true;
        }
        return false;
    }
}

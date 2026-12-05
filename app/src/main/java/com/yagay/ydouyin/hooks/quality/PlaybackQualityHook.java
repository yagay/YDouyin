package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** Only narrows the playback URL model's bitrate candidates; no model mutation. */
final class PlaybackQualityHook {
    private static final String PREFIX = "com.ss.android.ugc.aweme.feed.model.";
    static void install(XposedInterface module, HostDexSearch bridge, ClassLoader loader, SharedPreferences prefs, MappingCache cache) {
        try {
            Class<?> model = Class.forName(PREFIX + "VideoUrlModel", false, loader);
            Class<?> rate = Class.forName(PREFIX + "BitRate", false, loader);
            var candidates=new QualityCandidates(rate);
            var field = model.getDeclaredField("bitRate");
            if (field.getType() != List.class) throw new NoSuchFieldException("码率列表类型变化");
            String descriptor = "L" + model.getName().replace('.', '/') + ";->" + field.getName() + ":Ljava/util/List;";
            final String key="playback-quality-v1";
            var matcher=MethodMatcher.create().declaredClass(model.getName()).paramCount(0).returnType("java.util.List").addUsingField(descriptor);
            java.util.function.Predicate<Method> valid=m->m!=null&&m.getDeclaringClass()==model&&!java.lang.reflect.Modifier.isStatic(m.getModifiers())&&m.getParameterCount()==0&&m.getReturnType()==List.class;
            Method getter=cache==null?bridge.unique(FindMethod.create().matcher(matcher),loader,valid):cache.resolveUnique(bridge,key,matcher,valid);
            getter.setAccessible(true);
            var spec=GuardedHook.wrap("PlaybackQualityHook-1",()->{if(cache!=null)cache.remove(key);},chain->{
                Object original=chain.proceed();
                return candidates.select(original,SettingsRegistry.choice(prefs,"playbackQuality"),"model");
            });
            if(cache!=null)HookRegistry.resolved(module,getter,spec,()->cache.rescanUnique(key,matcher,valid));
            else HookRegistry.install(module,getter,spec);
            HookDiagnostics.log(module, Log.INFO, "YDouyin", "播放码率候选已定位: " + getter.getName());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            HookDiagnostics.log(module, Log.WARN, "YDouyin", "播放码率入口未匹配: " + failure.getClass().getSimpleName());
        }
    }
}

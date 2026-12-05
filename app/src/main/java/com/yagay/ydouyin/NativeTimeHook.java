package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;

final class NativeTimeHook {
    private static final String PRESENTER = "com.ss.android.ugc.aweme.o.oseekbar.presenter.TimeDescPresenter";

    static void install(XposedInterface module, HostDexSearch bridge, ClassLoader loader, SharedPreferences prefs, MappingCache cache) {
        try {
            var match = MethodMatcher.create().declaredClass(PRESENTER + "$progressObserver$1")
                    .paramTypes("java.lang.Object").returnType("void")
                    .addInvoke("Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V");
            final String key="native-time-v1";
            var callback=cache==null?null:cache.get(key);
            if(callback==null||!callback.getDeclaringClass().getName().equals(PRESENTER+"$progressObserver$1")||callback.getReturnType()!=void.class||!Arrays.equals(callback.getParameterTypes(),new Class<?>[]{Object.class})){
                var methods=bridge.findMethod(FindMethod.create().matcher(match));
                if(methods.size()!=1){HookDiagnostics.log(module,Log.WARN,"YDouyin","进度时间回调候选数="+methods.size());return;}
                callback=methods.get(0).getMethodInstance(loader);if(cache!=null)cache.put(key,callback);
            }
            Class<?> presenter = Class.forName(PRESENTER, false, loader);
            Field owner = uniqueField(callback.getDeclaringClass(), presenter);
            Field played = presenter.getField("tvCurTime");
            Field totalLabel = presenter.getField("tvTotalTime");
            Field total = presenter.getField("mTotalTime");
            var getView = presenter.getMethod("getView");
            var formatter = Arrays.stream(presenter.getDeclaredMethods())
                    .filter(method -> method.getReturnType() == String.class && !Modifier.isStatic(method.getModifiers()))
                    .filter(method -> Arrays.equals(method.getParameterTypes(), new Class<?>[]{int.class}))
                    .reduce((first, second) -> { throw new IllegalStateException("时间格式化方法不唯一"); })
                    .orElseThrow(NoSuchMethodException::new);
            var changed = new WeakHashMap<View, Integer>();
            HostResources.own("native-time/views",()->{for(View v:changed.keySet().toArray(new View[0]))restore(v,changed);});
            var positionFields = new java.util.HashMap<Class<?>, Field>();
            var spec=GuardedHook.wrap("NativeTimeHook-1",()->{if(cache!=null)cache.remove(key);for(View v:changed.keySet().toArray(new View[0]))restore(v,changed);positionFields.clear();},chain -> {
                Object result = chain.proceed();
                if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) return result;
                boolean enabled = SettingsRegistry.flag(prefs,"nativeSeekTimes");
                if (!enabled && changed.isEmpty()) return result;
                Object instance = owner.get(chain.getThisObject());
                Object target = getView.invoke(instance);
                if (!(target instanceof View row)) return result;
                Object data = chain.getArg(0);
                long totalMs = total.getLong(instance);
                if (!enabled || totalMs < 1 || data == null || !(row.getParent() instanceof View parent)
                        || !parent.isShown()) {
                    restore(row, changed);
                    return result;
                }
                if (!(played.get(instance) instanceof TextView currentLabel)
                        || !(totalLabel.get(instance) instanceof TextView fullLabel)) return result;
                Class<?> payload = data.getClass();
                Field position = positionFields.get(payload);
                if (position == null) {
                    position = uniqueField(payload, int.class);
                    positionFields.put(payload, position);
                }
                int currentMs = position.getInt(data);
                if (currentMs < 0 || totalMs > Integer.MAX_VALUE) return result;
                if (row.getVisibility() != View.VISIBLE) {
                    changed.putIfAbsent(row, row.getVisibility());
                    row.setVisibility(View.VISIBLE);
                }
                setIfChanged(currentLabel, (String) formatter.invoke(instance, currentMs));
                setIfChanged(fullLabel, (String) formatter.invoke(instance, (int) totalMs));
                return result;
            });
            if(cache!=null)HookRegistry.resolved(module,callback,spec,()->cache.rescanUnique(key,match,m->m.getDeclaringClass()==owner.getDeclaringClass()&&m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{Object.class})));
            else HookRegistry.install(module,callback,spec);
            HookDiagnostics.log(module, Log.INFO, "YDouyin", "已定位原生进度时间回调");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            HookDiagnostics.log(module, Log.WARN, "YDouyin", "进度时间入口未匹配", failure);
        }
    }

    private static Field uniqueField(Class<?> owner, Class<?> type) throws NoSuchFieldException {
        Field match = null;
        for (Field field : owner.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.getType() != type) continue;
            if (match != null) throw new NoSuchFieldException("时间字段不唯一");
            match = field;
        }
        if (match == null) throw new NoSuchFieldException("时间字段未发现");
        match.setAccessible(true);
        return match;
    }

    private static void setIfChanged(TextView view, String text) {
        if (text != null && !android.text.TextUtils.equals(view.getText(), text)) view.setText(text);
    }

    private static void restore(View view, WeakHashMap<View, Integer> changed) {
        Integer previous = changed.remove(view);
        if (previous != null && view.getVisibility() == View.VISIBLE) view.setVisibility(previous);
    }
}

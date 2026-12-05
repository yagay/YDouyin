package com.yagay.ydouyin;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Map;

final class ShareMediaHook {
    private static final String PREFIX = "com.ss.android.ugc.aweme.";
    private final Map<String, WeakReference<Object>> recent = new LinkedHashMap<>(20, 0.75f, true);

    void install(YDouyinHook module, Context context, ClassLoader loader, SharedPreferences prefs) {
        try {
            Class<?> panel = Class.forName(PREFIX + "feed.panel.BaseListFragmentPanel", false, loader);
            var current = panel.getMethod("getCurrentAweme");
            var aid = AwemeAdapter.idMethod(current.getReturnType());

            Class<?> dialog = Class.forName(PREFIX + "refactor.douyin.share.improve.CommonShareDialog", false, loader);
            Class<?> payload = Class.forName(PREFIX + "sharer.ui.SharePackage", false, loader);
            Field[] path = findPayloadPath(dialog, payload);
            Field identifier = payload.getField("identifier");
            var extras = payload.getMethod("getExtras");
            MediaSaver saver = HostAdapters.media(context, prefs, loader);

            HookRegistry.install(module,current,GuardedHook.wrap("ShareMediaHook-1", chain -> {
                Object item = chain.proceed();
                if (item != null && SettingsRegistry.flag(prefs,"sharePanelSave")
                        && aid.invoke(item) instanceof String id && isId(id)) remember(id, item);
                return item;
            }));
            HookRegistry.install(module,dialog.getDeclaredMethod("show"),GuardedHook.wrap("ShareMediaHook-2", chain -> {
                Object result = chain.proceed();
                if (!SettingsRegistry.flag(prefs,"sharePanelSave")) return result;
                try {
                    Object owner = chain.getThisObject();
                    Object carrier = path[0].get(owner);
                    Object share = carrier == null ? null : path[1].get(carrier);
                    if (share == null || !(owner instanceof Dialog sheet) || sheet.getWindow() == null) return result;
                    Object identifierValue = identifier.get(share);
                    Object item = lookup(identifierValue);
                    if (item == null && extras.invoke(share) instanceof Bundle bundle) {
                        item = lookup(bundle.getString("aweme_id"));
                        if (item == null) item = lookup(bundle.getString("group_id"));
                    }
                    if (item != null && sheet.getWindow().findViewById(android.R.id.content) instanceof FrameLayout root) {
                        addAction(root, item, saver);
                    }
                } catch (ReflectiveOperationException | RuntimeException failure) {
                    HookDiagnostics.log(module, Log.WARN, "YDouyin", "分享保存入口已跳过：" + failure.getClass().getSimpleName());
                }
                return result;
            }));
            HookDiagnostics.log(module, Log.INFO, "YDouyin", "已定位原生分享保存入口");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            HookDiagnostics.log(module, Log.WARN, "YDouyin", "原生分享保存入口未匹配", error);
        }
    }

    private static void addAction(FrameLayout root, Object item, MediaSaver saver) {
        Button button = root.findViewWithTag("ydouyin.share.save");
        if (button == null) {
            button = new Button(root.getContext());
            button.setText("保存媒体");
            button.setTag("ydouyin.share.save");
            root.addView(button, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END));
            HostResources.view(button);
        }
        button.setOnClickListener(view -> {if(HostResources.active())saver.save(item);});
    }

    private synchronized void remember(String id, Object item) {
        recent.put(id, new WeakReference<>(item));
        if (recent.size() > 16) recent.remove(recent.keySet().iterator().next());
    }

    private synchronized Object lookup(Object value) {
        if (!(value instanceof String id) || !isId(id)) return null;
        var item = recent.get(id);
        return item == null ? null : item.get();
    }

    private static boolean isId(String id) {
        return id.matches("[0-9]{1,30}");
    }

    private static Field[] findPayloadPath(Class<?> owner, Class<?> payload) throws NoSuchFieldException {
        Field[] match = null;
        for (Field outer : owner.getDeclaredFields()) {
            if (Modifier.isStatic(outer.getModifiers())) continue;
            for (Field inner : outer.getType().getDeclaredFields()) {
                if (inner.getType() != payload || Modifier.isStatic(inner.getModifiers())) continue;
                if (match != null) throw new NoSuchFieldException("分享载体不唯一");
                outer.setAccessible(true);
                inner.setAccessible(true);
                match = new Field[]{outer, inner};
            }
        }
        if (match == null) throw new NoSuchFieldException("分享载体不可用");
        return match;
    }
}

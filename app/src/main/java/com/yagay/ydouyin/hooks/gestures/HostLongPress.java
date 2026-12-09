package com.yagay.ydouyin;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

final class HostLongPress {
    static final String[] ZONES = SettingsMetadata.ZONES;
    private static final String PREFIX = "com.ss.android.ugc.aweme.feed.";
    private static final String PANEL = PREFIX + "long_press_panel.impl.LongPressPanelFragmentImpl";
    private long pressedAt;
    private float x;
    private float y;

    void install(YDouyinHook module, Context context, ClassLoader loader, SharedPreferences prefs) {
        try {
            Class<?> panel = Class.forName(PANEL, false, loader);
            Class<?> params = Class.forName(PREFIX + "long_press_panel.model.LongPressPanelParams", false, loader);
            Class<?> awemeType = Class.forName(PREFIX + "model.Aweme", false, loader);
            Field panelParams = uniqueField(panel, params);
            Field current = uniqueField(params, awemeType);
            var getDialog = panel.getMethod("getDialog");
            var getActivity = panel.getMethod("getActivity");
            var dismiss = panel.getMethod("dismiss");
            var saver = HostAdapters.media(context, prefs, loader);
            var tools = HostAdapters.tools(awemeType);
            HookRegistry.install(module,panel.getDeclaredMethod("onStart"),GuardedHook.wrap("HostLongPress-1", chain -> {
                Object result = chain.proceed();
                try {
                    Object fragment = chain.getThisObject();
                    Object data = panelParams.get(fragment);
                    Object item = data == null ? null : current.get(data);
                    if (!(getActivity.invoke(fragment) instanceof Activity activity)) return result;
                    int action = consume(activity, prefs);
                    if (action != 0 && (action == 1 || item != null)) {
                        dismiss.invoke(fragment);
                        HostResources.post(() -> {
                            switch (action) {
                                case 1 -> openSettings(activity);
                                case 2 -> saver.save(item);
                                case 3 -> tools.show(activity, item);
                                default -> { }
                            }
                        });
                        return result;
                    }
                    if (getDialog.invoke(fragment) instanceof Dialog dialog && dialog.getWindow() != null
                            && dialog.getWindow().findViewById(android.R.id.content) instanceof FrameLayout root) {
                        attach(root, activity, item, dialog, prefs, saver, tools);
                    }
                } catch (ReflectiveOperationException | RuntimeException failure) {
                    HookDiagnostics.log(module, Log.WARN, "YDouyin", "视频长按菜单增强失败", failure);
                }
                return result;
            }));
            installTouch(module, context, loader, prefs);
            installHeight(module, context, loader, prefs);
            HookDiagnostics.log(module, Log.INFO, "YDouyin", "已定位视频长按菜单");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            HookDiagnostics.log(module, Log.WARN, "YDouyin", "视频长按菜单入口未匹配", failure);
        }
    }

    private void attach(FrameLayout root, Activity activity, Object item, Dialog dialog,
                        SharedPreferences prefs, MediaSaver saver, PlaybackTools tools) {
        View existing = root.findViewWithTag("ydouyin.longpress.actions");
        if (existing != null && existing.getParent() == root) root.removeView(existing);
        var row = new LinearLayout(dialog.getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (SettingsRegistry.flag(prefs,"nativePanelSettings")) add(row, "YDouyin 设置", () -> {
            dialog.dismiss();
            openSettings(activity);
        });
        if (SettingsRegistry.flag(prefs,"nativePanelSettings")||SettingsRegistry.flag(prefs,"nativePanelDiagnostics")) add(row,"导出日志 ZIP",()->{dialog.dismiss();HookDiagnostics.export(activity,prefs);});
        if (SettingsRegistry.flag(prefs,"nativePanelDiagnostics")) {add(row,"原生功能分析",()->{dialog.dismiss();RuntimeAnalyzer.show(activity);});add(row,"功能运行状态",()->{dialog.dismiss();HookFeatureStatus.show(activity,prefs);});add(row,"本进程停用",()->{dialog.dismiss();HostResources.confirmStop(activity);});}
        if (SettingsRegistry.flag(prefs,"nativePanelCleanup")) {add(row,"动态清理管理",()->{dialog.dismiss();DynamicCleanup.show(activity);});add(row,"识别当前页面",()->{dialog.dismiss();ScopedViewCleanup.inspect(activity);});}
        if (SettingsRegistry.flag(prefs,"nativePanelPrivacy")) add(row,"消息与隐私",()->{dialog.dismiss();NativeSettings.show(activity);});
        if (SettingsRegistry.flag(prefs,"nativePanelOfflineStatus")) add(row,"离线缓存",()->{dialog.dismiss();OfflineStatus.show(activity,prefs);});
        if(SettingsRegistry.flag(prefs,"nativePanelHistory"))add(row,"观看历史",()->{dialog.dismiss();WatchHistory.show(activity);});
        if (SettingsRegistry.flag(prefs,"nativePanelDownloads")) {add(row,"下载管理",()->{dialog.dismiss();DownloadHistory.show(activity);});add(row,"媒体任务",()->{dialog.dismiss();MediaTasks.show(activity);});}
        if (item != null && SettingsRegistry.flag(prefs,"nativePanelMusic")) add(row,"保存音乐",()->saver.saveMusic(item));
        if (item != null && SettingsRegistry.flag(prefs,"nativePanelSave")) add(row, "保存媒体", () -> saver.save(item));
        if (item != null && SettingsRegistry.flag(prefs,"nativePanelTools")) add(row, "播放工具", () -> {
            dialog.dismiss();
            tools.show(activity, item);
        });
        if (row.getChildCount() != 0) {
            var scroll=new android.widget.HorizontalScrollView(dialog.getContext());
            scroll.setTag("ydouyin.longpress.actions");scroll.setHorizontalScrollBarEnabled(true);scroll.addView(row,new FrameLayout.LayoutParams(-2,-2));
            root.addView(scroll,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));HostResources.view(scroll);
        }
    }

    private static void add(LinearLayout row, String title, Runnable action) {
        var button = new Button(row.getContext());
        button.setText(title);
        button.setAllCaps(false);
        button.setOnClickListener(view -> {if(HostResources.active())action.run();});
        row.addView(button, -2, -2);
    }

    private static void openSettings(Activity activity) {
        HostRuntimeSnapshot.flush(activity);
        try {
            activity.startActivity(new Intent().setClassName("com.yagay.ydouyin","com.yagay.ydouyin.PanelSettingsActivity"));
        } catch (android.content.ActivityNotFoundException unavailable) {
            try { activity.startActivity(new Intent().setClassName("com.yagay.ydouyin","com.yagay.ydouyin.SettingsActivity")); }
            catch (RuntimeException fallback) { android.widget.Toast.makeText(activity,"找不到 YDouyin 设置",android.widget.Toast.LENGTH_SHORT).show(); }
        }
    }

    private void installTouch(YDouyinHook module, Context context, ClassLoader loader, SharedPreferences prefs) {
        try {
            var target=HostMethods.touch(loader);
            int slop = ViewConfiguration.get(context).getScaledTouchSlop();
            if (target.getReturnType() != boolean.class) return;
            HookRegistry.contract(module,target,GuardedHook.wrap("HostLongPress-2", chain -> {
                if (SettingsRegistry.flag(prefs,"zonedLongPress") && chain.getArg(0) instanceof MotionEvent motion) {
                    switch (motion.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN -> {
                            pressedAt = motion.getEventTime();
                            x = motion.getRawX();
                            y = motion.getRawY();
                        }
                        case MotionEvent.ACTION_MOVE -> {
                            if (Math.abs(motion.getRawX() - x) > slop || Math.abs(motion.getRawY() - y) > slop) pressedAt = 0;
                        }
                        case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> pressedAt = 0;
                        default -> { }
                    }
                }
                return chain.proceed();
            }), ()->HostMethods.touch(loader));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            HookDiagnostics.log(module, Log.WARN, "YDouyin", "分区长按入口未匹配");
        }
    }

    private int consume(Activity activity, SharedPreferences prefs) {
        if (pressedAt == 0 || !SettingsRegistry.flag(prefs,"zonedLongPress")) return 0;
        long elapsed = SystemClock.uptimeMillis() - pressedAt;
        pressedAt = 0;
        if (elapsed < ViewConfiguration.getLongPressTimeout() - 100 || elapsed > 1500) return 0;
        var bounds = activity.getWindowManager().getCurrentWindowMetrics().getBounds();
        int index = (y >= bounds.exactCenterY() ? 2 : 0) + (x >= bounds.exactCenterX() ? 1 : 0);
        return SettingsRegistry.choice(prefs,"long"+ZONES[index]);
    }

    private void installHeight(YDouyinHook module, Context context, ClassLoader loader, SharedPreferences prefs) {
        try {
            Class<?> cap = Class.forName(PREFIX + "long_press_panel.ui.MaxHeightFrameLayout", false, loader);
            var target = cap.getMethod("setMaxHeight", int.class);
            if (target.getReturnType() != void.class) return;
            HookRegistry.install(module,target,GuardedHook.wrap("HostLongPress-3", chain -> {
                int percent = SettingsFields.number(prefs,"nativePanelHeight");
                if (percent < 30 || percent > 95) return chain.proceed();
                int height = context.getResources().getDisplayMetrics().heightPixels;
                return chain.proceed(new Object[]{Math.round(height * percent / 100f)});
            }));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            HookDiagnostics.log(module, Log.WARN, "YDouyin", "长按菜单限高入口未匹配");
        }
    }

    private static Field uniqueField(Class<?> owner, Class<?> type) throws NoSuchFieldException {
        Field match = null;
        for (Field candidate : owner.getDeclaredFields()) {
            if (candidate.getType() != type || Modifier.isStatic(candidate.getModifiers())) continue;
            if (match != null) throw new NoSuchFieldException("面板字段不唯一");
            match = candidate;
        }
        if (match == null) throw new NoSuchFieldException("面板字段缺失");
        match.setAccessible(true);
        return match;
    }
}

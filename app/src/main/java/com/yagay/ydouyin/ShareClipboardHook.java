package com.yagay.ydouyin;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;

final class ShareClipboardHook {
    static void install(XposedInterface module, SharedPreferences prefs) {
        try {
            var method = ClipboardManager.class.getMethod("setPrimaryClip", ClipData.class);
            HookRegistry.install(module,method,GuardedHook.wrap("ShareClipboardHook-1", chain -> {
                if (!SettingsRegistry.flag(prefs,"cleanShareLink") || !(chain.getArg(0) instanceof ClipData clip)
                        || clip.getItemCount() != 1 || !clip.getDescription().hasMimeType("text/plain")) return chain.proceed();
                boolean shareOrigin = false;
                for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
                    String name = frame.getClassName();
                    if (name.startsWith("com.ss.android.ugc.aweme.sharer.")
                            || name.startsWith("com.ss.android.ugc.aweme.share.")
                            || name.startsWith("com.ss.android.ugc.aweme.refactor.douyin.share.")) {
                        shareOrigin = true; break;
                    }
                }
                if (!shareOrigin || clip.getItemAt(0).getText() == null || clip.getItemAt(0).getIntent() != null
                        || clip.getItemAt(0).getUri() != null) return chain.proceed();
                String original = clip.getItemAt(0).getText().toString();
                String cleaned = ShareLinkCleaner.clean(original);
                if (original.equals(cleaned)) return chain.proceed();
                ClipData replacement = ClipData.newPlainText(clip.getDescription().getLabel(), cleaned);
                if (clip.getDescription().getExtras() != null) replacement.getDescription().setExtras(clip.getDescription().getExtras());
                return chain.proceed(new Object[]{replacement});
            }));
            HookDiagnostics.log(module, Log.INFO, "YDouyin", "已安装分享剪贴板净化入口");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            HookDiagnostics.log(module, Log.WARN, "YDouyin", "分享剪贴板入口未匹配");
        }
    }
}

package com.yagay.ydouyin;

import android.app.Activity;
import android.content.SharedPreferences;
import java.util.List;

/** In-host observations only. A called interceptor is not proof of a visible feature effect. */
final class HookFeatureStatus {
    private record Binding(String title,String[] flags,String choice,String[] guards) {}
    private static Binding flag(String title,String key,String... guards){return new Binding(title,new String[]{key},null,guards);}
    private static final List<Binding> BINDINGS=List.of(
        flag("推荐流过滤","enabled","YDouyinHook-3"),
        new Binding("播放画质候选",new String[0],"playbackQuality",new String[]{"PlaybackQualityHook-1"}),
        flag("引擎画质候选","engineQuality","EngineQualityHook-1"),
        flag("原生清屏保留弹幕","cleanModeDanmaku","CleanModeHooks-1"),
        flag("彩虹弹幕","rainbowDanmaku","RainbowDanmakuHook-1"),
        flag("全屏双指手势","fullScreenGestures","FullScreenGestures"),
        flag("评论媒体保存","saveCommentMedia","CommentMediaHook-1"),
        flag("语音已加载模型保存","saveLoadedVoice","VoiceMediaResolver","CommentMediaHook-1"),
        flag("开屏广告过滤","hideSplashAds","SplashGate-1"),
        flag("通知角标隐藏","hideNoticeBadges","NoticeBadgeHook-1","NoticeBadgeHook-2"),
        flag("Dux 角标隐藏","hideDuxBadges","NoticeBadgeHook-1","NoticeBadgeHook-2"),
        flag("分享链接净化","cleanShareLink","ShareClipboardHook-1"),
        flag("分享面板保存","sharePanelSave","ShareMediaHook-2"),
        flag("长按工具入口","nativePanelTools","HostLongPress-1"),
        flag("长按设置入口","nativePanelSettings","HostLongPress-1"),
        flag("长按保存入口","nativePanelSave","HostLongPress-1"),
        flag("原生倍速继承","inheritSpeed","ExtendedHooks-1"),
        flag("播放结束暂停","pauseOnComplete","ExtendedHooks-4"),
        flag("自动下一条","autoNext","ExtendedHooks-4"),
        flag("原生播放时间","nativeSeekTimes","NativeTimeHook-1"),
        flag("原生语音 ID 复制","copyVoiceId","CommentMediaHook-1")
    );
    static String summary(SharedPreferences prefs){
        var b=new StringBuilder("\nFeature observations (calls do not prove effect):\n");
        var observation=HookRegistry.observations();
        for(var binding:BINDINGS){boolean enabled=binding.choice()!=null?SettingsRegistry.choice(prefs,binding.choice())!=0:java.util.Arrays.stream(binding.flags()).anyMatch(k->SettingsRegistry.flag(prefs,k));
            b.append(binding.title()).append(": ").append(enabled?"已开启":"已关闭");
            for(String name:binding.guards())b.append(" | ").append(name).append(": ").append(observation.apply(name));b.append('\n');
        }return b.append(NativeObservations.summary()).append("\n").append(DiagnosticFeatures.report(prefs,observation)).toString();
    }
    static void show(Activity activity,SharedPreferences prefs){
        var view=new android.widget.ScrollView(activity);var text=new android.widget.TextView(activity);int pad=(int)(16*activity.getResources().getDisplayMetrics().density);text.setPadding(pad,pad,pad,pad);text.setText("以下为当前进程 Hook 调用证据，不代表功能已实际生效。\n"+summary(prefs));view.addView(text);
        new ManagedDialog(activity).setTitle("功能运行状态").setView(view).setNegativeButton("关闭",null).setNeutralButton("刷新",(d,w)->show(activity,prefs)).show();
    }
}

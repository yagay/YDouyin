package com.yagay.ydouyin;

import android.content.SharedPreferences;
import java.util.*;
import java.util.function.Function;
import org.json.*;

/** Full catalog coverage. Never exports free-form user strings or claims that a callback proves an effect. */
final class DiagnosticFeatures {
    private static String evidenceRoute(SettingsCatalog.Item i){
        String key=i.key(),group=i.group();
        if(Arrays.asList(SettingsMetadata.PROMOTION_KEYS).contains(key))return "Promotion-"+key;
        if(key.equals("offlineCount"))return "OfflineCache/cache_count";
        if(key.equals("forceOfflineEnabled"))return "OfflineCache/user_enable";
        var option=SettingsMetadata.cleanupOption(key);
        if(option!=null)return switch(option.scene()){
            case "NATIVE_MENU","FEED_MODULE","KIWI_COMPONENT"->"NativeModuleCleanup-visibility";
            case "SEARCH_ENTRANCE"->"NativePageContracts-search";
            case "PROFILE_CARD"->"NativePageContracts-profile";
            case "COMMENT_MODULE"->key.equals("hideCommentGif")?"NativePageContracts-commentGif":"NativePageContracts-comment";
            case "IM_COMPONENT"->"NativePageContracts-im";
            case "LIVE_WIDGET"->key.equals("hideLiveShareGuide")?"NativePageContracts-liveShareGuide":"NativePageContracts-live";
            case "SEARCH_CARD"->"NativeSearchCardCleanup-setData";
            case "SIDEBAR","SIDEBAR_COMPONENT"->"NativeSidebarCleanup-visible";
            case "ANCHOR"->"NativeAnchorCleanup-provider";
            case "SHARE_ACTION"->"NativeShareCleanup-SHARE_ACTION";
            case "SHARE_CHANNEL"->"NativeShareCleanup-SHARE_CHANNEL";
            case "POPUP"->"DynamicPromotionDiscovery";
            default->"";
        };
        if(key.equals("moduleEnabled"))return "YDouyinHook-1";
        if(key.equals("diagnostics"))return "YDouyinHook-3";
        if(key.equals("playbackQuality"))return "PlaybackQualityHook-1";
        if(key.equals("engineQuality"))return "EngineQualityHook-1";
        if(key.equals("defaultSpeed"))return "ExtendedHooks-1";
        if(key.equals("completionMode"))return "ExtendedHooks-4";
        if(key.equals("nativeKeepBackground"))return "NativeBackgroundPolicy-switch";
        if(key.equals("fullScreenGestures"))return "FullScreenGestures";
        if(key.startsWith("double")||key.equals("zonedGestures"))return "ExtendedHooks-3";
        if(key.startsWith("long")&&i.page()==SettingsCatalog.Page.PLAYER||key.equals("zonedLongPress"))return "HostLongPress-2";
        if(Set.of("watchTimer","watchCumulative","watchWarn","idleTimer").contains(key))return "WatchTimer-1";
        if(key.equals("nativeSeekTimes"))return "NativeTimeHook-1";
        if(key.equals("cleanModeDanmaku"))return "CleanModeHooks-1";
        if(key.equals("rainbowDanmaku"))return "RainbowDanmakuHook-1";
        if(key.equals("hideSplashAds"))return "SplashGate-1";
        if(key.equals("hideNoticeBadges")||key.equals("hideDuxBadges"))return "NoticeBadgeHook-1";
        if(key.equals("cleanShareLink"))return "ShareClipboardHook-1";
        if(key.equals("sharePanelSave"))return "ShareMediaHook-2";
        if(key.equals("saveCommentMedia")||key.equals("copyVoiceId")||key.equals("saveLoadedVoice"))return "CommentMediaHook-1";
        if(key.startsWith("nativePanel"))return "HostLongPress-1";
        if(Set.of("ads","enabled","live","shopping","images","noCaption","filterDuplicates","filterAcrossPages","filterWatched","allowEmpty","minLikes","keywords","captionRegex","authorRules","topicRules","durationMin","durationMax","metadataAll").contains(key)||FeedRules.EXTRA_KEYS.contains(key))return "YDouyinHook-3";
        if(group.equals("首页导航")&&!key.startsWith("alpha"))return "YDouyinHook-2";
        if(SettingsRegistry.controlChoice(key))return "NativeModuleCleanup-visibility / FeedAppearance / scoped native rows";
        if(group.equals("视频右侧控件")||key.equals("controlAlpha")||key.equals("restoreControlsWhenPaused")||key.startsWith("alpha"))return "FeedAppearance-1";
        if(Arrays.asList(SettingsMetadata.MENU_KEYS).contains(key))return "MenuCleanup-1";
        // Not every option has its own interceptor. Do not guess a guard identity.
        return "";
    }
    static List<com.yagay.hook.CommonFeatureReport.Row> runtimeRows(SharedPreferences prefs){
        var rows=new ArrayList<com.yagay.hook.CommonFeatureReport.Row>();
        boolean master=SettingsRegistry.flag(prefs,"moduleEnabled");
        for(var item:SettingsCatalog.all()){
            String key=item.key(),route=evidenceRoute(item);
            boolean enabled=switch(item.kind()){
                case FLAG->SettingsRegistry.flag(prefs,key);
                case CHOICE->SettingsRegistry.choice(prefs,key)!=0;
                case FIELD->!Objects.equals(SettingsStore.read(prefs,item),SettingsStore.defaultValue(item));
            };
            if(SettingsRegistry.legacyCountKey(key)!=null||key.equals("alphaMusic"))enabled=SettingsRegistry.controlOpacity(prefs,key)<100;
            if(item.parent()!=null&&!SettingsRegistry.flag(prefs,item.parent()))enabled=false;
            if(key.equals("filterWatched")&&!SettingsRegistry.flag(prefs,"enabled"))enabled=false;
            var counts=route.isEmpty()?new GuardedHook.Counts(0,0,0,0):GuardedHook.counts(route);
            // Shared route registration/callback evidence, never infer per-feature visible effect.
            long actions=NativeCleanupDecision.hits(SettingsMetadata.canonicalFlag(key));
            var specific=FeatureEvidence.snapshot(key);
            boolean scoped=SettingsRegistry.controlChoice(key)||SettingsMetadata.cleanupOption(key)!=null||Arrays.asList(SettingsMetadata.PROMOTION_KEYS).contains(key)||key.equals("nativeKeepBackground");
            long registered=scoped?specific.matched():counts.registered(),calls=scoped?specific.seen():counts.callbacks();
            long missing=scoped&&registered==0&&calls==0?specific.missing():0;
            if(scoped&&calls>0&&registered==0)registered=1; // verified business callback, not a shared route count
            String state=com.yagay.hook.CommonFeatureDiagnostics.state(enabled,master,key.equals("moduleEnabled"),registered,missing,calls,actions,scoped?0:counts.errors(),scoped?0:counts.isolated());
            rows.add(new com.yagay.hook.CommonFeatureReport.Row(key,state,Map.of("registered",registered,"missing",missing,"callbacks",calls,"change_evidence",actions,"errors",scoped?0:counts.errors(),"isolated",scoped?0:counts.isolated())));
        }
        return List.copyOf(rows);
    }
    static String manifest(){var entries=new JSONArray();for(var item:SettingsCatalog.all())try{entries.put(new JSONObject().put("id",item.key()).put("title",item.title()).put("category",item.page().name()).put("route",evidenceRoute(item)).put("kind",item.kind().name()));}catch(JSONException ignored){}return entries.toString();}
    static String report(SharedPreferences prefs,Function<String,String> evidence){
        var out=new StringBuilder("YDouyin complete settings catalog\n");
        out.append("Configuration source: ").append(prefs==null?"unavailable (defaults only)":"remote preferences").append('\n');
        out.append("Hook observations and repair phases are current-process entry evidence, not proof of individual feature effect. A repaired registration is not a verified effect. Text settings are redacted.\n");
        int count=0;
        for(var item:SettingsCatalog.all()){
            count++;
            out.append(item.page().name()).append(" | ").append(item.group()).append(" | ").append(item.key()).append(" | ").append(item.title()).append(" | ");
            try{
                Object value=SettingsStore.read(prefs,item);
                if(item.kind()==SettingsCatalog.Kind.FIELD&&value instanceof String text)out.append("text configured=").append(!text.isEmpty()).append(" [redacted]");
                else if(item.kind()==SettingsCatalog.Kind.CHOICE)out.append(value).append(" (").append(SettingsRegistry.labels(item.key())[(Integer)value]).append(')');
                else out.append(value);
                if(item.parent()!=null)out.append(" | parent=").append(item.parent()).append(':').append(SettingsStore.read(prefs,SettingsCatalog.item(item.parent())));
            }catch(RuntimeException|LinkageError ex){out.append("read error=").append(ex.getClass().getSimpleName());}
            String route=evidenceRoute(item);
            out.append(" | ");
            if(evidence==null)out.append("host not observed in this process");
            else if(route.isEmpty())out.append("no dedicated guard mapping; see runtime sections");
            else{out.append("shared guard ").append(route).append(": ");try{out.append(evidence.apply(route));}catch(RuntimeException|LinkageError e){out.append("unavailable");}}
            if(SettingsMetadata.cleanupOption(item.key())!=null)out.append(" | native cleanup actions=").append(NativeCleanupDecision.hits(item.key()));
            out.append('\n');
        }
        return out.append("TOTAL=").append(count).append('\n').toString();
    }
}

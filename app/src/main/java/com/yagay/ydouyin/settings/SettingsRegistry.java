package com.yagay.ydouyin;

import android.content.SharedPreferences;
import java.util.*;

/** Authoritative remote-setting keys, types and ranges, independent of instantiated widgets. */
final class SettingsRegistry {
    static final String[] GESTURES={"抖音默认", "停用双击点赞", "打开评论", "保存当前媒体", "播放工具"};
    static final String[] ZONE_GESTURES={"跟随上面的双击设置", GESTURES[0], GESTURES[1], GESTURES[2], GESTURES[3], GESTURES[4]};
    static final String[] LONG_ACTIONS={"抖音长按菜单", "YDouyin 设置", "保存媒体", "播放工具"};
    static final String[] NAMING={"默认 YDouyin + 时间","仅时间 + 随机编号","自定义前缀 + 时间"};
    static final String[] DOWNLOAD_QUALITY={"最高码率", "中间码率", "最低码率"};
    private static final Map<String,Boolean> FLAGS=flags();
    private static final Map<String,String[]> CHOICES=choices();
    private static Map<String,Boolean> flags(){var m=new LinkedHashMap<String,Boolean>();
        m.put("moduleEnabled",true);
        for(String key:List.of(
        "enabled", "live", "ads", "shopping", "images", "noCaption",
        "filterDuplicates", "filterAcrossPages", "filterWatched", "allowEmpty", "metadataAll", "fullScreenGestures", "watchHistory",
        "inheritSpeed", "engineQuality", "watchCumulative", "watchWarn", "pauseOnComplete", "autoNext",
        "zonedGestures", "nativePanelSettings", "nativePanelSave", "nativePanelTools", "zonedLongPress", "cleanModeDanmaku",
        "rainbowDanmaku", "pauseWhenBackground", "resumeWhenForeground", "originalAspect", "restoreControlsWhenPaused", "highRefreshRate",
        "calibrateSeek", "nativeSeekTimes", "hideStatusBar", "hideNavigationBar", "saveCommentMedia", "copyVoiceId",
        "saveLoadedVoice", "hideNoticeBadges", "downloadWifiOnly", "downloadDeduplicate", "nativePanelHistory", "nativePanelDownloads",
        "nativePanelMusic", "sharePanelSave", "cleanShareLink", "forceOfflineEnabled", "hideSplashAds", "hideDuxBadges",
        "nativePanelCleanup", "nativePanelPrivacy", "nativePanelOfflineStatus", "nativePanelDiagnostics", "diagnostics"))m.put(key,"nativePanelSettings".equals(key));
        for(String key:FeedRules.EXTRA_KEYS)m.put(key,false);
        for(String key:SettingsMetadata.MENU_KEYS)m.put(key,false);
        for(var option:SettingsMetadata.CLEANUP_OPTIONS)m.put(option.key(),false);
        for(String key:SettingsMetadata.PROMOTION_KEYS)m.put(key,false);
        for(var option:HomeTabRules.TOP)m.put(option.key(),false);
        for(var option:HomeTabRules.BOTTOM)m.put(option.key(),false);
        return Collections.unmodifiableMap(m);
    }
    private static Map<String,String[]> choices(){var m=new LinkedHashMap<String,String[]>();
        m.put("defaultSpeed",PlaybackPolicy.SPEED_LABELS);m.put("skipIntro",PlaybackPolicy.INTRO_LABELS);
        m.put("playbackQuality",QualitySelection.LABELS);m.put("watchTimer",SettingsMetadata.WATCH_LABELS);m.put("idleTimer",SettingsMetadata.IDLE_LABELS);
        m.put("doubleTap",GESTURES);for(String zone:SettingsMetadata.ZONES){m.put("double"+zone,ZONE_GESTURES);m.put("long"+zone,LONG_ACTIONS);}
        for(String key:SettingsMetadata.CONTROL_KEYS)m.put(key,SettingsMetadata.CONTROL_ALPHA_LABELS);
        for(String key:SettingsMetadata.BAR_KEYS)m.put(key,SettingsMetadata.BAR_ALPHA_LABELS);
        m.put("downloadNaming",NAMING);m.put("downloadQuality",DOWNLOAD_QUALITY);
        return Collections.unmodifiableMap(m);
    }
    static Set<String> flagKeys(){return FLAGS.keySet();}
    static Set<String> choiceKeys(){return CHOICES.keySet();}
    static boolean flagDefault(String key){Boolean value=FLAGS.get(key);if(value==null)throw new IllegalArgumentException("Unknown flag: "+key);return value;}
    static boolean flag(SharedPreferences p,String key){boolean fallback=flagDefault(key);try{return p.getBoolean(key,fallback);}catch(ClassCastException e){return fallback;}}
    static String[] labels(String key){String[] value=CHOICES.get(key);if(value==null)throw new IllegalArgumentException("Unknown choice: "+key);return value.clone();}
    static boolean validChoice(String key,int value){String[] options=CHOICES.get(key);if(options==null)throw new IllegalArgumentException("Unknown choice: "+key);return value>=0&&value<options.length;}
    static String legacyCountKey(String key){
        return switch(key){case "alphaLike"->"hideLikeControlCount";case "alphaComment"->"hideCommentControlCount";case "alphaShare"->"hideShareControlCount";case "alphaCollect"->"hideCollectControlCount";default->null;};
    }
    static int normalizeChoice(String key,int raw,boolean oldCountHidden){
        if(Arrays.asList(SettingsMetadata.CONTROL_KEYS).contains(key)&&(oldCountHidden||raw==6))return 5;
        return validChoice(key,raw)?raw:0;
    }
    static int choice(SharedPreferences p,String key){
        int raw=0;boolean oldCount=false;
        try{raw=p.getInt(key,0);}catch(ClassCastException ignored){}
        String legacy=legacyCountKey(key);
        if(legacy!=null)try{oldCount=p.getBoolean(legacy,false);}catch(ClassCastException ignored){}
        return normalizeChoice(key,raw,oldCount);
    }
    static String controlKeyForModule(String identity){
        if(identity==null)return null;
        return switch(identity.substring(identity.lastIndexOf('.')+1)){
            case "FeedDiggModule"->"alphaLike";case "FeedCommentModule"->"alphaComment";
            case "FeedShareModule"->"alphaShare";case "FeedCollectModule"->"alphaCollect";default->null;
        };
    }
    static int controlOpacity(SharedPreferences p,String key){
        int selected=choice(p,key);
        return switch(selected){case 1->100;case 2->75;case 3->50;case 4->25;case 5->0;default->SettingsFields.number(p,"controlAlpha");};
    }
    static boolean nativeControlHidden(SharedPreferences p,String key){
        return key!=null&&!flag(p,"restoreControlsWhenPaused")&&controlOpacity(p,key)==0;
    }
    static void assertBindings(Set<String> flags,Set<String> choices){if(!flagKeys().equals(flags)||!choiceKeys().equals(choices))throw new IllegalStateException("Settings UI/schema mismatch");}
}

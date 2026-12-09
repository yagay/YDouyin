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
        "filterWatched", "allowEmpty", "metadataAll", "fullScreenGestures", "watchHistory",
        "engineQuality", "watchCumulative", "watchWarn", 
        "zonedGestures", "nativePanelSettings", "nativePanelSave", "nativePanelTools", "zonedLongPress", "cleanModeDanmaku",
        "rainbowDanmaku", "pauseWhenBackground", "resumeWhenForeground", "nativeKeepBackground", "originalAspect", "restoreControlsWhenPaused", "highRefreshRate",
        "calibrateSeek", "nativeSeekTimes", "hideStatusBar", "hideNavigationBar", "saveCommentMedia", "copyVoiceId",
        "saveLoadedVoice", "hideNoticeBadges", "downloadWifiOnly", "downloadDeduplicate", "nativePanelHistory", "nativePanelDownloads",
        "nativePanelMusic", "sharePanelSave", "cleanShareLink", "forceOfflineEnabled", "hideSplashAds", "hideDuxBadges",
        "nativePanelCleanup", "nativePanelPrivacy", "nativePanelOfflineStatus", "nativePanelDiagnostics", "diagnostics"))m.put(key,"nativePanelSettings".equals(key));
        for(String key:FeedRules.EXTRA_KEYS)m.put(key,false);
        for(String key:SettingsMetadata.MENU_KEYS)m.put(SettingsMetadata.canonicalFlag(key),false);
        for(var option:SettingsMetadata.CLEANUP_OPTIONS)m.put(SettingsMetadata.canonicalFlag(option.key()),false);
        for(String key:SettingsMetadata.PROMOTION_KEYS)m.put(key,false);
        for(var option:HomeTabRules.TOP)m.put(option.key(),false);
        for(var option:HomeTabRules.BOTTOM)m.put(option.key(),false);
        return Collections.unmodifiableMap(m);
    }
    private static Map<String,String[]> choices(){var m=new LinkedHashMap<String,String[]>();
        m.put("defaultSpeed",java.util.stream.Stream.concat(Arrays.stream(PlaybackPolicy.SPEED_LABELS),java.util.stream.Stream.of("继承上一次倍速")).toArray(String[]::new));m.put("completionMode",new String[]{"跟随抖音","播完暂停","自动下一条"});m.put("skipIntro",java.util.stream.Stream.concat(Arrays.stream(PlaybackPolicy.INTRO_LABELS),java.util.stream.Stream.of("自定义时长")).toArray(String[]::new));m.put("duplicateScope",new String[]{"关闭","仅同页","仅连续跨页","同页与连续跨页"});
        m.put("playbackQuality",QualitySelection.LABELS);m.put("watchTimer",SettingsMetadata.WATCH_LABELS);m.put("idleTimer",SettingsMetadata.IDLE_LABELS);
        m.put("doubleTap",GESTURES);for(String zone:SettingsMetadata.ZONES){m.put("double"+zone,ZONE_GESTURES);m.put("long"+zone,LONG_ACTIONS);}
        for(String key:SettingsMetadata.CONTROL_KEYS)m.put(key,SettingsMetadata.CONTROL_ALPHA_LABELS);
        for(String key:SettingsMetadata.BAR_KEYS)m.put(key,SettingsMetadata.BAR_ALPHA_LABELS);
        m.put("downloadNaming",NAMING);m.put("downloadQuality",DOWNLOAD_QUALITY);
        return Collections.unmodifiableMap(m);
    }
    static Set<String> flagKeys(){return FLAGS.keySet();}
    static Set<String> choiceKeys(){return CHOICES.keySet();}
    static boolean flagDefault(String key){Boolean value=FLAGS.get(SettingsMetadata.canonicalFlag(key));if(value==null)throw new IllegalArgumentException("Unknown flag: "+key);return value;}
    static boolean rawFlag(SharedPreferences p,String key,boolean fallback){try{return p.getBoolean(key,fallback);}catch(ClassCastException e){return fallback;}}
    static boolean flag(SharedPreferences p,String key){
        key=SettingsMetadata.canonicalFlag(key);
        if(key.equals("filterDuplicates"))return (choice(p,"duplicateScope")&1)!=0;
        if(key.equals("filterAcrossPages"))return (choice(p,"duplicateScope")&2)!=0;
        if(key.equals("inheritSpeed"))return choice(p,"defaultSpeed")==7;
        if(key.equals("pauseOnComplete"))return choice(p,"completionMode")==1;
        if(key.equals("autoNext"))return choice(p,"completionMode")==2;
        if(key.equals("nativeKeepBackground"))return rawFlag(p,key,false)&&!rawFlag(p,"pauseWhenBackground",false);
        boolean value=rawFlag(p,key,flagDefault(key));
        String legacy=SettingsMetadata.legacyFlag(key);
        if(legacy!=null)value|=rawFlag(p,legacy,false);
        if(key.equals("hideLiveTaskBanner")&&!rawFlag(p,"cleanupPolicyV2",false))value|=rawFlag(p,"hideLiveBanners",false);
        return value;
    }
    static int legacyDuplicates(boolean same,boolean across){return (same?1:0)|(across?2:0);}
    static int legacyCompletion(boolean pause,boolean next){return pause?1:next?2:0;}
    static int legacySpeed(int raw,boolean inherit){return raw==0&&inherit?7:raw;}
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
        int fallback=key.equals("completionMode")?legacyCompletion(rawFlag(p,"pauseOnComplete",false),rawFlag(p,"autoNext",false)):0;
        if(key.equals("duplicateScope"))fallback=legacyDuplicates(rawFlag(p,"filterDuplicates",false),rawFlag(p,"filterAcrossPages",false));
        try{raw=p.getInt(key,fallback);}catch(ClassCastException ignored){}
        if(key.equals("defaultSpeed"))raw=legacySpeed(raw,rawFlag(p,"inheritSpeed",false));
        String legacy=legacyCountKey(key);
        if(legacy!=null)try{oldCount=p.getBoolean(legacy,false);}catch(ClassCastException ignored){}
        return normalizeChoice(key,raw,oldCount);
    }
    static String controlKeyForModule(String identity){
        if(identity==null)return null;
        return switch(identity.substring(identity.lastIndexOf('.')+1)){
            case "FeedDiggModule"->"alphaLike";case "FeedCommentModule"->"alphaComment";
            case "FeedShareModule"->"alphaShare";case "FeedCollectModule"->"alphaCollect";case "FeedVideoMusicBlockModule"->"alphaMusic";default->null;
        };
    }
    static boolean controlChoice(String key){return Arrays.asList(SettingsMetadata.CONTROL_KEYS).contains(key);}
    static int controlOpacity(SharedPreferences p,String key){
        int selected=choice(p,key);
        return switch(selected){case 1->100;case 2->75;case 3->50;case 4->25;case 5->0;default->SettingsFields.number(p,"controlAlpha");};
    }
    static boolean controlRequestedHidden(SharedPreferences p,String key){return key!=null&&controlOpacity(p,key)==0;}
    static boolean nativeControlHidden(SharedPreferences p,String key){
        return !flag(p,"restoreControlsWhenPaused")&&controlRequestedHidden(p,key);
    }
    static void assertBindings(Set<String> flags,Set<String> choices){if(!flagKeys().equals(flags)||!choiceKeys().equals(choices))throw new IllegalStateException("Settings UI/schema mismatch");}
}

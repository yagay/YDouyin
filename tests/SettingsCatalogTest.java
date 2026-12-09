package com.yagay.ydouyin;
import java.util.*;

/** Executes the production catalog and registry in a desktop JVM with minimal API test doubles. */
public final class SettingsCatalogTest {
    private static int checks;
    private static void check(boolean value,String label){if(!value)throw new AssertionError(label);checks++;}
    private static final class Prefs implements android.content.SharedPreferences{
        final Map<String,Object> values=new HashMap<>();
        Prefs(Object... pairs){for(int i=0;i<pairs.length;i+=2)values.put((String)pairs[i],pairs[i+1]);}
        public boolean getBoolean(String key,boolean fallback){return (Boolean)values.getOrDefault(key,fallback);}
        public int getInt(String key,int fallback){return (Integer)values.getOrDefault(key,fallback);}
        public String getString(String key,String fallback){return (String)values.getOrDefault(key,fallback);}
    }
    public static void main(String[] args){
        var old=new Prefs("pauseOnComplete",true,"autoNext",true,"inheritSpeed",true,"hideCommentSearchModule",true,"hideMenuShareTargets",true,"hideLiveBanners",true);
        check(SettingsRegistry.choice(old,"completionMode")==1&&SettingsRegistry.choice(old,"defaultSpeed")==7,"legacy modes read");
        check(SettingsRegistry.flag(old,"hideCommentSearch")&&SettingsRegistry.flag(old,"hideShareExternal")&&SettingsRegistry.flag(old,"hideLiveTaskBanner"),"legacy merged flags");
        old.values.put("cleanupPolicyV2",true);check(!SettingsRegistry.flag(old,"hideLiveTaskBanner"),"explicit task separation");
        var ads=FeedRules.read(new Prefs("ads",true,"live",true,"images",true,"filterDuplicates",true,"allowEmpty",true,"keywords","foo","durationMin",10));
        check(ads.enabled()&&ads.ads()&&!ads.live()&&!ads.images()&&!ads.duplicates()&&!ads.allowEmpty()&&ads.keywords().isEmpty()&&!ads.metadata().active(),"ads-only isolation");
        var content=FeedRules.read(new Prefs("enabled",true,"live",true,"allowEmpty",true));
        check(content.enabled()&&!content.ads()&&content.live()&&content.allowEmpty(),"content master still controls content");
        Set<String> flags=new HashSet<>(),choices=new HashSet<>(),fields=new HashSet<>(),all=new HashSet<>();
        for(var item:SettingsCatalog.all()){
            check(all.add(item.key()),"unique "+item.key());
            check(!item.title().isBlank()&&!item.group().isBlank(),"label/group "+item.key());
            var group=SettingsCatalog.groupInfo(item.group());check(!group.summary().isBlank()&&!group.icon().isBlank(),"group metadata "+item.key());
            if(SettingsCatalog.bulk(item))check(item.kind()==SettingsCatalog.Kind.FLAG&&!SettingsCatalog.master(item),"safe bulk "+item.key());
            check(SettingsCatalog.page(item.page()).contains(item),"page membership "+item.key());
            if(item.parent()!=null){var parent=SettingsCatalog.item(item.parent());check(parent!=null&&parent.kind()==SettingsCatalog.Kind.FLAG&&!parent.key().equals(item.key()),"parent "+item.key());}
            switch(item.kind()){
                case FLAG->{flags.add(item.key());SettingsRegistry.flagDefault(item.key());}
                case CHOICE->{choices.add(item.key());check(SettingsRegistry.validChoice(item.key(),0)&&!SettingsRegistry.validChoice(item.key(),-1),"choice default "+item.key());}
                case FIELD->{fields.add(item.key());var spec=SettingsCatalog.field(item.key());check(spec.parse(spec.fallback().toString()).equals(spec.fallback()),"field default "+item.key());}
            }
        }
        check(flags.equals(SettingsRegistry.flagKeys()),"flag coverage");
        check(choices.equals(SettingsRegistry.choiceKeys()),"choice coverage");
        check(fields.equals(new HashSet<>(SettingsFields.ALL.stream().map(SettingsFields.Spec::key).toList())),"field coverage");
        check(flags.size()==81+SettingsMetadata.CLEANUP_OPTIONS.size()&&choices.size()==25&&fields.size()==13,"preserve original settings plus fixed cleanup catalog");
        for(var option:SettingsMetadata.CLEANUP_OPTIONS){
            var item=SettingsCatalog.item(SettingsMetadata.canonicalFlag(option.key()));
            check(item!=null&&(item.page()==SettingsCatalog.Page.CLEANUP||item.page()==SettingsCatalog.Page.ADS)&&item.kind()==SettingsCatalog.Kind.FLAG,"fixed option catalog "+option.key());
            check(!SettingsRegistry.flagDefault(option.key()),"fixed option opt-in "+option.key());
            check(SettingsCatalog.bulk(item),"fixed option batch "+option.key());
        }
        check(SettingsCatalog.item("hideCommentSearchModule")==null&&SettingsCatalog.item("hideMenuShareTargets")==null,"duplicate controls collapsed");
        check(SettingsCatalog.item("pauseOnComplete")==null&&SettingsCatalog.item("autoNext")==null&&SettingsCatalog.item("inheritSpeed")==null,"mutually exclusive modes");
        check(SettingsRegistry.legacyCompletion(true,true)==1&&SettingsRegistry.legacyCompletion(false,true)==2,"completion migration priority");
        check(SettingsRegistry.legacySpeed(0,true)==7&&SettingsRegistry.legacySpeed(3,true)==3,"speed migration priority");
        check(SettingsCatalog.item("ads").parent()==null,"independent ad filter");
        check(SettingsCatalog.item("filterDuplicates")==null&&SettingsCatalog.item("filterAcrossPages")==null,"one duplicate range");
        check(SettingsRegistry.legacyDuplicates(true,false)==1&&SettingsRegistry.legacyDuplicates(false,true)==2&&SettingsRegistry.legacyDuplicates(true,true)==3,"duplicate migration preserves all old combinations");
        check(!SettingsMetadata.cleanupOption("hideLiveBanners").matches("com.bytedance.android.live.TaskBannerKmpWidget"),"task banner is separate");
        check(SettingsCatalog.item("cleanShareLink").page()==SettingsCatalog.Page.MEDIA,"share enhancement");
        check(SettingsCatalog.item("nativePanelCleanup").page()==SettingsCatalog.Page.MODULE,"dynamic entry");
        check(!SettingsCatalog.bulk(SettingsCatalog.item("hideMenuReport"))&&!SettingsCatalog.bulk(SettingsCatalog.item("hideMenuDislike")),"feedback excluded from bulk");
        for(var item:SettingsCatalog.page(SettingsCatalog.Page.CLEANUP))check(SettingsCatalog.cleanupRoute(item.group())!=null,"cleanup route "+item.key());
        check(SettingsRegistry.flagDefault("moduleEnabled"),"master preserves previous behavior");
        check(SettingsRegistry.flagDefault("nativePanelSettings"),"native panel default preserved");
        check(!SettingsRegistry.flagDefault("enabled"),"filter default preserved");
        for(var page:SettingsCatalog.Page.values())check(!SettingsCatalog.page(page).isEmpty(),"nonempty "+page);
        check(SettingsCatalog.search("画质").stream().anyMatch(i->i.key().equals("playbackQuality")),"search localized");
        check(SettingsCatalog.search("playbackquality").stream().anyMatch(i->i.key().equals("playbackQuality")),"search case insensitive");
        check(SettingsCatalog.search("不存在的项目zzzz").isEmpty(),"empty result");
        check(SettingsCatalog.item("unknown")==null,"unknown key");
        for(String key:List.of("alphaLike","alphaComment","alphaShare","alphaCollect")){
            check(SettingsCatalog.item(SettingsRegistry.legacyCountKey(key))==null,"no count-only setting "+key);
            check(SettingsRegistry.labels(key).length==6&&!SettingsRegistry.validChoice(key,6),"no icon-only choice "+key);
            check(SettingsRegistry.normalizeChoice(key,6,false)==5&&SettingsRegistry.normalizeChoice(key,1,true)==5,"legacy cleanup becomes whole control "+key);
            check(SettingsRegistry.normalizeChoice(key,1,false)==1,"preserve original opacity "+key);
        }
        check(SettingsRegistry.controlKeyForModule("homepage_hot|com.ss.android.ugc.aweme.feed.quick.uimodule.FeedDiggModule").equals("alphaLike"),"native group identity");
        check(SettingsRegistry.controlKeyForModule("com.ss.android.ugc.aweme.feed.FeedDiggModuleFake")==null,"reject unrelated module");
        System.out.println(checks+" production catalog / schema checks passed");
    }
}

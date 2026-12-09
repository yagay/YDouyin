package com.yagay.ydouyin;

import android.content.SharedPreferences;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Native adapters prove identity and return/view ownership. Counts are module actions, not screenshots. */
final class NativeCleanupDecision {
    private static final Map<String,LongAdder> APPLIED=new ConcurrentHashMap<>();
    static boolean enabled(SharedPreferences prefs,Scene... scenes){
        if(!HostResources.active())return false;
        if(SettingsRegistry.flag(prefs,"nativePanelCleanup"))return true;
        for(Scene s:scenes){
            if(!DynamicCleanupRules.selected(s).isEmpty())return true;
            if(s==Scene.FEED_MODULE)for(String key:SettingsMetadata.CONTROL_KEYS)if(SettingsRegistry.controlRequestedHidden(prefs,key))return true;
            for(var option:SettingsMetadata.cleanupOptions(s.name()))if(SettingsRegistry.flag(prefs,option.key()))return true;
            if(s==Scene.NATIVE_MENU&&(SettingsRegistry.flag(prefs,"hideMenuPromote")||SettingsRegistry.flag(prefs,"hideMenuDuet")||SettingsRegistry.flag(prefs,"hideMenuQRCode")))return true;
        }
        return false;
    }
    static boolean hide(SharedPreferences prefs,Scene scene,String identity){
        if(!selected(prefs,scene,identity))return false;
        applied(prefs,scene,identity);return true;
    }
    static boolean selected(SharedPreferences prefs,Scene scene,String identity){
        if(!HostResources.active())return false;
        String key=DynamicCleanupRules.key(scene,identity);if(key==null)return false;
        FeatureEvidence.observe(scene,key);
        if(SettingsRegistry.flag(prefs,"nativePanelCleanup"))DynamicCleanup.observe(scene,List.of(key));
        return selectedKnown(prefs,scene,key);
    }
    /** Call only with canonical identity already validated by the adapter; no persistence on draw. */
    static boolean selectedKnown(SharedPreferences prefs,Scene scene,String key){
        if(!HostResources.active()||key==null)return false;
        if(DynamicCleanupRules.selected(scene).contains(key))return true;
        if(scene==Scene.FEED_MODULE&&SettingsRegistry.nativeControlHidden(prefs,SettingsRegistry.controlKeyForModule(key)))return true;
        for(var option:SettingsMetadata.cleanupOptions(scene.name()))
            if(SettingsRegistry.flag(prefs,option.key())&&option.matches(key))return true;
        String legacy=legacyKey(scene,key);
        return legacy!=null&&SettingsRegistry.flag(prefs,legacy);
    }
    static boolean selectedOwned(SharedPreferences prefs,Scene scene,String key){
        if(scene!=Scene.FEED_MODULE)return selectedKnown(prefs,scene,key);
        return HostResources.active()&&(selectedKnown(prefs,scene,key)||SettingsRegistry.controlRequestedHidden(prefs,SettingsRegistry.controlKeyForModule(key)));
    }
    private static String legacyKey(Scene scene,String key){
        if(scene!=Scene.NATIVE_MENU)return null;
        String name=key.substring(key.lastIndexOf('.')+1);
        return switch(name){
            case "LPPDouPlusModule"->"hideMenuPromote";
            case "LPPShootDuetModule"->"hideMenuDuet";
            case "LPPScanQrCodeModule"->"hideMenuQRCode";
            default->null;
        };
    }
    /** Count only after the adapter commits its list edit, changes visibility, or blocks a native gate. */
    static void applied(SharedPreferences prefs,Scene scene,String identity){
        String key=DynamicCleanupRules.key(scene,identity);if(key==null)return;
        DynamicCleanupRules.hit(scene,1);
        if(scene==Scene.FEED_MODULE){String control=SettingsRegistry.controlKeyForModule(key);if(SettingsRegistry.controlRequestedHidden(prefs,control))APPLIED.computeIfAbsent(control,k->new LongAdder()).increment();}
        for(var option:SettingsMetadata.cleanupOptions(scene.name()))
            if(SettingsRegistry.flag(prefs,option.key())&&option.matches(key))APPLIED.computeIfAbsent(SettingsMetadata.canonicalFlag(option.key()),k->new LongAdder()).increment();
        String legacy=legacyKey(scene,key);
        if(legacy!=null&&SettingsRegistry.flag(prefs,legacy))APPLIED.computeIfAbsent(legacy,k->new LongAdder()).increment();
    }
    static void recordAction(String key){if(key!=null&&SettingsCatalog.item(key)!=null)APPLIED.computeIfAbsent(key,k->new LongAdder()).increment();}
    static long hits(String key){var count=APPLIED.get(key);return count==null?0:count.sum();}
}

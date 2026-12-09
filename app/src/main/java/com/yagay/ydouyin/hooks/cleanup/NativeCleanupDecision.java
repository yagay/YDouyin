package com.yagay.ydouyin;

import android.content.SharedPreferences;
import java.util.List;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Unified opt-in decision for native gates and data builders. Hook adapters own
 * the structural proof and original return contract; this owns selection and counters.
 */
final class NativeCleanupDecision {
    static boolean enabled(SharedPreferences prefs,Scene... scenes){
        if(!HostResources.active())return false;
        if(SettingsRegistry.flag(prefs,"nativePanelCleanup"))return true;
        for(Scene s:scenes){
            if(!DynamicCleanupRules.selected(s).isEmpty())return true;
            for(var option:SettingsMetadata.CLEANUP_OPTIONS)if(option.scene().equals(s.name())&&SettingsRegistry.flag(prefs,option.key()))return true;
            if(s==Scene.NATIVE_MENU&&(SettingsRegistry.flag(prefs,"hideMenuPromote")||SettingsRegistry.flag(prefs,"hideMenuDuet")||SettingsRegistry.flag(prefs,"hideMenuQRCode")))return true;
        }
        return false;
    }
    static boolean hide(SharedPreferences prefs,Scene scene,String identity){
        if(!selected(prefs,scene,identity))return false;
        DynamicCleanupRules.hit(scene,1);return true;
    }
    static boolean selected(SharedPreferences prefs,Scene scene,String identity){
        if(!HostResources.active())return false;
        boolean discover=SettingsRegistry.flag(prefs,"nativePanelCleanup");
        var selected=DynamicCleanupRules.selected(scene);
        String key=DynamicCleanupRules.key(scene,identity);
        if(key==null)return false;
        if(discover)DynamicCleanup.observe(scene,List.of(key));
        if(selected.contains(key))return true;
        for(var option:SettingsMetadata.CLEANUP_OPTIONS)
            if(option.scene().equals(scene.name())&&option.matches(key)&&SettingsRegistry.flag(prefs,option.key()))return true;
        if(scene==Scene.NATIVE_MENU){
            String name=key.substring(key.lastIndexOf('.')+1);
            if(name.equals("LPPDouPlusModule")&&SettingsRegistry.flag(prefs,"hideMenuPromote"))return true;
            if(name.equals("LPPShootDuetModule")&&SettingsRegistry.flag(prefs,"hideMenuDuet"))return true;
            if(name.equals("LPPScanQrCodeModule")&&SettingsRegistry.flag(prefs,"hideMenuQRCode"))return true;
        }
        return false;
    }
}

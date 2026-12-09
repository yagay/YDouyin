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
        for(Scene s:scenes)if(!DynamicCleanupRules.selected(s).isEmpty())return true;
        return false;
    }
    static boolean hide(SharedPreferences prefs,Scene scene,String identity){
        if(!enabled(prefs,scene))return false;
        String key=DynamicCleanupRules.key(scene,identity);
        if(key==null)return false;
        if(SettingsRegistry.flag(prefs,"nativePanelCleanup"))DynamicCleanup.observe(scene,List.of(key));
        if(!DynamicCleanupRules.selected(scene).contains(key))return false;
        DynamicCleanupRules.hit(scene,1);return true;
    }
}

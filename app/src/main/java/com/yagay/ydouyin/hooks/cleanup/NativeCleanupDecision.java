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
        if(!selected(prefs,scene,identity))return false;
        DynamicCleanupRules.hit(scene,1);return true;
    }
    static boolean selected(SharedPreferences prefs,Scene scene,String identity){
        if(!HostResources.active())return false;
        boolean discover=SettingsRegistry.flag(prefs,"nativePanelCleanup");
        var selected=DynamicCleanupRules.selected(scene);
        if(!discover&&selected.isEmpty())return false;
        String key=DynamicCleanupRules.key(scene,identity);
        if(key==null)return false;
        if(discover)DynamicCleanup.observe(scene,List.of(key));
        return selected.contains(key);
    }
}

package com.yagay.ydouyin;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

final class HomeTabRules {
    record Switch(String key, String label, List<String> ids) {}

    static final List<Switch> TOP = List.of(
            new Switch("hideLiveTab", "隐藏顶部直播", List.of("homepage_tablive", "homepage_xlive", "homepage_live")),
            new Switch("hideFollowTab", "隐藏顶部关注", List.of("homepage_follow", "homepage_followtab")),
            new Switch("hideNearbyTab", "隐藏顶部同城", List.of("homepage_nearby")),
            new Switch("hideTrendsTab", "隐藏顶部热点", List.of("homepage_trending", "homepage_trends")),
            new Switch("hideTopMall", "隐藏顶部商城", List.of("homepage_mall", "homepage_shopping")));
    static final List<Switch> BOTTOM = List.of(
            new Switch("hideBottomMall", "隐藏底部商城", List.of("homepage_mall", "homepage_shopping")),
            new Switch("hideBottomFriends", "隐藏底部朋友", List.of("homepage_friends", "homepage_familiar")),
            new Switch("hideBottomPublish", "隐藏底部拍摄", List.of("homepage_publish")));

    private final List<String> top;
    private final List<String> bottom;

    HomeTabRules(SharedPreferences prefs) {
        top = selected(prefs, TOP);
        bottom = selected(prefs, BOTTOM);
    }

    Object filter(List<?> tabs) {
        boolean isTop = tabs.contains("homepage_hot");
        boolean isBottom = tabs.contains("homepage_home") || tabs.contains("homepage_home_tab");
        if (isTop == isBottom) return tabs;
        List<String> hidden = isTop ? top : bottom;
        if (hidden.isEmpty()) return tabs;
        var result = new ArrayList<>(tabs);
        result.removeIf(hidden::contains);
        return result.isEmpty() || result.size() == tabs.size() ? tabs : result;
    }

    private static List<String> selected(SharedPreferences prefs, List<Switch> options) {
        var result = new ArrayList<String>();
        for (Switch option : options) {
            if (SettingsRegistry.flag(prefs,option.key())) result.addAll(option.ids());
        }
        return List.copyOf(result);
    }
}

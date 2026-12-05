package com.yagay.ydouyin;

import android.content.SharedPreferences;
import java.util.List;
import java.util.Locale;

record FeedRules(boolean enabled, boolean live, boolean ads, boolean shopping, boolean images,
                 boolean noCaption, boolean allowEmpty, int minLikes, List<String> keywords,
                 boolean diagnostics, boolean hideLiveTab, int extra, List<com.google.re2j.Pattern> regex, MetadataFilter.Rules metadata, boolean duplicates, boolean watched, boolean acrossPages) {
    static FeedRules read(SharedPreferences prefs) {
        return new FeedRules(Options.flag(prefs, "enabled"), Options.flag(prefs, "live"),
                Options.flag(prefs, "ads"), Options.flag(prefs, "shopping"),
                Options.flag(prefs, "images"), Options.flag(prefs, "noCaption"),
                Options.flag(prefs, "allowEmpty"), SettingsFields.number(prefs,"minLikes"),
                Options.keywords(prefs.getString("keywords", "")), Options.flag(prefs, "diagnostics"),
                Options.flag(prefs, "hideLiveTab"), extraMask(prefs),
                Options.regex(prefs.getString("captionRegex", "")), MetadataFilter.Rules.read(prefs), Options.flag(prefs,"filterDuplicates"),Options.flag(prefs,"filterWatched")&&Options.flag(prefs,"watchHistory"),Options.flag(prefs,"filterAcrossPages"));
    }

    static final List<String> EXTRA_KEYS = List.of(
            "longVideo", "recommendCard", "merchantCard", "aiInteractive", "musicVideo", "panoramic", "pureText", "article", "story", "promotionalMusic");
    static final List<String> EXTRA_NAMES = List.of(
            "长视频", "推荐卡片", "商家卡片", "过滤 AI 互动内容（不使用 AI）", "音乐视频", "全景视频", "纯文字作品", "文章", "日常／故事", "带推广音乐的作品");

    private static int extraMask(SharedPreferences prefs) {
        int mask = 0;
        for (int i = 0; i < EXTRA_KEYS.size(); i++) {
            if (Options.flag(prefs, EXTRA_KEYS.get(i))) mask |= 1 << i;
        }
        return mask;
    }

    boolean matchesCaption(String caption) {
        if (noCaption && (caption == null || caption.trim().isEmpty())) return true;
        if (caption == null) return false;
        for (var pattern : regex) {
            if (pattern.matcher(caption).find()) return true;
        }
        if (keywords.isEmpty()) return false;
        String normalized = caption.toLowerCase(Locale.ROOT);
        for (String keyword : keywords) {
            if (normalized.contains(keyword)) return true;
        }
        return false;
    }
}

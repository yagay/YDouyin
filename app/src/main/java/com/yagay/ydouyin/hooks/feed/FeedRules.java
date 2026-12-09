package com.yagay.ydouyin;

import android.content.SharedPreferences;
import java.util.List;
import java.util.Locale;

record FeedRules(boolean enabled, boolean live, boolean ads, boolean shopping, boolean images,
                 boolean noCaption, boolean allowEmpty, int minLikes, List<String> keywords,
                 boolean diagnostics, boolean hideLiveTab, int extra, List<com.google.re2j.Pattern> regex, MetadataFilter.Rules metadata, boolean duplicates, boolean watched, boolean acrossPages) {
    static FeedRules read(SharedPreferences prefs) {
        boolean content=Options.flag(prefs,"enabled"),ads=Options.flag(prefs,"ads");
        return new FeedRules(content||ads,content&&Options.flag(prefs,"live"),ads,content&&Options.flag(prefs,"shopping"),
                content&&Options.flag(prefs,"images"),content&&Options.flag(prefs,"noCaption"),
                content&&Options.flag(prefs,"allowEmpty"),content?SettingsFields.number(prefs,"minLikes"):0,
                content?Options.keywords(prefs.getString("keywords","")):List.of(),Options.flag(prefs,"diagnostics"),
                Options.flag(prefs,"hideLiveTab"),content?extraMask(prefs):0,
                content?Options.regex(prefs.getString("captionRegex","")):List.of(),
                content?MetadataFilter.Rules.read(prefs):new MetadataFilter.Rules(List.of(),List.of(),0,0,false),
                content&&Options.flag(prefs,"filterDuplicates"),content&&Options.flag(prefs,"filterWatched")&&Options.flag(prefs,"watchHistory"),content&&Options.flag(prefs,"filterAcrossPages"));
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

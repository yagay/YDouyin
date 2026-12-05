package com.yagay.ydouyin;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class Options {
    static final String TARGET = "com.ss.android.ugc.aweme";
    static final int BUILD = 410401;
    static final String GROUP = "feed";
    static final int MAX_KEYWORDS = 100;
    static final int MAX_KEYWORD_LENGTH = 80;

    static boolean flag(SharedPreferences prefs, String key) {
        return SettingsRegistry.flag(prefs,key);
    }

    static List<com.google.re2j.Pattern> regex(String text) {
        List<com.google.re2j.Pattern> result = new ArrayList<>();
        for (String line : text.split("\\R")) {
            String pattern = line.trim();
            if (pattern.isEmpty()) continue;
            if (pattern.length() > 160 || result.size() == 30) {
                throw new IllegalArgumentException("最多 30 条正则，每条最多 160 个字符");
            }
            try {
                result.add(com.google.re2j.Pattern.compile(pattern));
            } catch (com.google.re2j.PatternSyntaxException invalid) {
                throw new IllegalArgumentException("第 " + (result.size() + 1) + " 条正则格式无效");
            }
        }
        return List.copyOf(result);
    }

    static List<String> keywords(String text) {
        List<String> result = new ArrayList<>();
        for (String line : text.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.length() > MAX_KEYWORD_LENGTH || result.size() == MAX_KEYWORDS) {
                throw new IllegalArgumentException("最多 100 条关键词，每条最多 80 个字符");
            }
            result.add(trimmed.toLowerCase(Locale.ROOT));
        }
        return List.copyOf(result);
    }
}

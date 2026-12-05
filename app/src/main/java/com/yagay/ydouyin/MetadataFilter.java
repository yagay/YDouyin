package com.yagay.ydouyin;

import android.content.SharedPreferences;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;

final class MetadataFilter {
    static final int MAX_SECONDS = 7 * 24 * 60 * 60;

    record Rules(List<String> authors, List<String> topics, int minSeconds, int maxSeconds, boolean all) {
        static Rules read(SharedPreferences prefs) {
            int min = SettingsFields.number(prefs,"durationMin");
            int max = SettingsFields.number(prefs,"durationMax");
            validateDuration(min, max);
            return new Rules(Options.keywords(prefs.getString("authorRules", "")),
                    Options.keywords(prefs.getString("topicRules", "")).stream()
                            .map(MetadataFilter::normalizeTopic).filter(value -> !value.isEmpty())
                            .collect(java.util.stream.Collectors.toList()),
                    min, max, SettingsRegistry.flag(prefs,"metadataAll"));
        }

        boolean active() {
            return !authors.isEmpty() || !topics.isEmpty() || minSeconds > 0 || maxSeconds > 0;
        }

        boolean outsideDuration(long millis) {
            return millis > 0 && ((minSeconds > 0 && millis < minSeconds * 1000L)
                    || (maxSeconds > 0 && millis > maxSeconds * 1000L));
        }
    }

    private final Field author, nickname, duration, topics, topicName, alternateTopic;
    private final Method uid;

    MetadataFilter(Class<?> aweme) {
        author = field(aweme, "author");
        nickname = author == null ? null : field(author.getType(), "nickname");
        duration = field(aweme, "duration");
        topics = field(aweme, "textExtra");
        Class<?> tag = null;
        try {
            tag = Class.forName("com.ss.android.ugc.aweme.model.TextExtraStruct", false, aweme.getClassLoader());
        } catch (ClassNotFoundException ignored) { }
        topicName = tag == null ? null : field(tag, "hashTagName");
        alternateTopic = tag == null ? null : field(tag, "hashtagname");
        uid = method(aweme, "getAuthorUid");
    }

    boolean matches(Object item, Rules rules) throws ReflectiveOperationException {
        if (!rules.active()) return false;
        int enabled = 0;
        int matched = 0;
        if (!rules.authors().isEmpty()) {
            enabled++;
            String name = text(value(nickname, value(author, item)));
            String id = uid == null ? "" : text(uid.invoke(item));
            if (rules.authors().stream().anyMatch(candidate -> candidate.equals(id) || name.contains(candidate))) matched++;
        }
        if (!rules.topics().isEmpty()) {
            enabled++;
            if (matchesTopic(value(topics, item), rules.topics())) matched++;
        }
        if (rules.minSeconds() > 0 || rules.maxSeconds() > 0) {
            enabled++;
            Object length = value(duration, item);
            if (length instanceof Number number && rules.outsideDuration(number.longValue())) matched++;
        }
        return rules.all() ? matched == enabled : matched > 0;
    }

    private boolean matchesTopic(Object tags, List<String> rules) throws IllegalAccessException {
        if (!(tags instanceof List<?> list)) return false;
        for (Object tag : list) {
            String first = normalizeTopic(text(value(topicName, tag)));
            String second = normalizeTopic(text(value(alternateTopic, tag)));
            if (rules.contains(first) || rules.contains(second)) return true;
        }
        return false;
    }

    static void validateDuration(int min, int max) {
        if (min < 0 || max < 0 || min > MAX_SECONDS || max > MAX_SECONDS || (max != 0 && min > max)) {
            throw new IllegalArgumentException("时长须为 0 到 604800 秒，最短时长不能高于已设的最长时长");
        }
    }

    private static String normalizeTopic(String name) {
        return name.startsWith("#") ? name.substring(1).trim() : name;
    }

    private static String text(Object value) {
        return value instanceof String text ? text.trim().toLowerCase(Locale.ROOT) : "";
    }

    private static Object value(Field field, Object owner) throws IllegalAccessException {
        return field != null && field.getDeclaringClass().isInstance(owner) ? field.get(owner) : null;
    }

    private static Field field(Class<?> owner, String name) {
        try {
            return owner.getField(name);
        } catch (NoSuchFieldException ignored) {
            return null;
        }
    }

    private static Method method(Class<?> owner, String name) {
        try {
            Method method = owner.getMethod(name);
            return method.getReturnType() == String.class ? method : null;
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }
}

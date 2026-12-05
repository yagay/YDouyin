package com.yagay.ydouyin;

import java.net.URI;
import java.util.regex.Pattern;

final class ShareLinkCleaner {
    private static final Pattern LINKS = Pattern.compile("https://[^\\s<>\\\"，。；！？、]+", Pattern.CASE_INSENSITIVE);
    /** Preserve short-link paths and signed query strings. Never modify ambiguous/multiple links. */
    static String clean(String original) {
        if (original == null || original.length() > 4096) return original;
        var matcher = LINKS.matcher(original);
        if (!matcher.find()) return original;
        String link = matcher.group();
        if (matcher.find()) return original;
        try {
            URI uri = URI.create(link);
            String host = uri.getHost();
            if (host == null || uri.getUserInfo() != null || uri.getPort() != -1) return original;
            String path = uri.getPath();
            if (path == null || !(host.equalsIgnoreCase("v.douyin.com") && path.matches("/[A-Za-z0-9_-]+/?")
                    || host.equalsIgnoreCase("www.douyin.com") && path.matches("/(video|note)/[0-9]+/?"))) return original;
            return link;
        } catch (IllegalArgumentException invalid) { return original; }
    }
}

package com.yagay.ydouyin;

import android.app.DownloadManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import android.widget.Toast;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;

final class MediaSaver {
    private static final String MODEL = "com.ss.android.ugc.aweme.feed.model.";
    static final String DEFAULT_FOLDER = "YDouyin";
    private final Context context;
    private final SharedPreferences prefs;
    private final Method firstPlay, getVideo, urlList;
    private final Field originals, images, photoOriginals, photoDownload, photoUrls, photoMotion;
    private final Field bitrates, bitrate, avcAddress, hevcAddress, byteAddress, videoPlay;

    MediaSaver(Context context, SharedPreferences prefs, ClassLoader loader) throws ReflectiveOperationException {
        this.context = context;
        this.prefs = prefs;
        Class<?> aweme = Class.forName(MODEL + "Aweme", false, loader);
        Class<?> photo = Class.forName("com.ss.ugc.aweme.ImageUrlStruct", false, loader);
        Class<?> rate = Class.forName(MODEL + "BitRate", false, loader);
        Class<?> url = Class.forName("com.ss.android.ugc.aweme.base.model.UrlModel", false, loader);
        firstPlay = aweme.getMethod("getFirstPlayAddr");
        getVideo = aweme.getMethod("getVideo");
        urlList = url.getMethod("getUrlList");
        originals = field(aweme, "original_images", "originalImages", List.class);
        images = field(aweme, "images", "images", List.class);
        photoOriginals = field(photo, "watermark_free_download_url_list", "watermarkFreeDownloadUrlList", List.class);
        photoDownload = field(photo, "download_url_list", "downloadUrlList", List.class);
        photoUrls = field(photo, "url_list", "urlList", List.class);
        photoMotion = field(photo, "video", "video", getVideo.getReturnType());
        bitrates = field(getVideo.getReturnType(), "bit_rate", "", List.class);
        videoPlay = field(getVideo.getReturnType(), "play_addr", "", url);
        bitrate = field(rate, "bit_rate", "bitRate", int.class);
        avcAddress = field(rate, "play_addr", "playAddr", url);
        hevcAddress = field(rate, "play_addr_265", "playAddr265", url);
        byteAddress = field(rate, "play_addr_bytevc1", "playAddrBytevc1", url);
    }

    void save(Object item) {
        try {
            enqueue(assets(item));
        } catch (ReflectiveOperationException | RuntimeException error) {
            message("素材读取或提交下载失败，可在系统下载器查看已提交任务");
        }
    }

    void saveMusic(Object item) {
        try {
            Object music=read(field(item.getClass(),"music","music",Object.class),item);
            if(music==null){message("当前作品没有可读的背景音乐");return;}
            Uri audio=modelAddress(read(field(music.getClass(),"play_url","playUrl",urlList.getDeclaringClass()),music));
            if(audio==null){message("当前音乐未提供可下载的地址");return;}
            String path=audio.getPath().toLowerCase(java.util.Locale.ROOT);
            String ext=path.endsWith(".mp3")?".mp3":path.endsWith(".m4a")?".m4a":path.endsWith(".aac")?".aac":".audio";
            String mime=ext.equals(".mp3")?"audio/mpeg":ext.equals(".m4a")?"audio/mp4":ext.equals(".aac")?"audio/aac":"audio/*";
            enqueue(List.of(new Asset(audio,ext,mime)));
        }catch(ReflectiveOperationException|RuntimeException e){message("音乐地址读取失败");}
    }

    private void enqueue(List<Asset> assets) {
            if (assets.isEmpty()) {
                message("当前内容没有可保存的媒体地址");
                return;
            }
            int queued = 0, skipped=0, sequence=0;
            String folder = folder(prefs.getString("downloadFolder", DEFAULT_FOLDER));
            if (folder == null) folder = DEFAULT_FOLDER;
            String time = Long.toString(System.currentTimeMillis()) + "_" + java.util.UUID.randomUUID().toString().substring(0,8);
            var manager = context.getSystemService(DownloadManager.class);
            var existing=SettingsRegistry.flag(prefs,"downloadDeduplicate")?DownloadHistory.existingAddresses(context,manager):new java.util.HashSet<String>();
            boolean dedup=SettingsRegistry.flag(prefs,"downloadDeduplicate");
            String prefix=DownloadNames.prefix(SettingsRegistry.choice(prefs,"downloadNaming"),prefs.getString("downloadPrefix",DownloadNames.DEFAULT));
            for (Asset asset : assets) {
                sequence++;
                if(dedup&&asset.pair<=0&&existing.contains(asset.uri.toString())){skipped++;continue;}
                String filename = prefix + time + "_" + (asset.pair > 0 ? "live" + asset.pair : "item" + sequence) + asset.extension;
                var request = new DownloadManager.Request(asset.uri)
                        .setTitle(filename)
                        .setMimeType(asset.mime)
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, folder + "/" + filename);
                DownloadHistory.record(context,manager.enqueue(DownloadHistory.networkPolicy(request,prefs)));
                existing.add(asset.uri.toString());
                queued++;
            }
            message("已加入 " + queued + " 项下载"+(skipped>0?"，跳过重复 "+skipped+" 项":""));
    }

    List<Asset> commentAssets(Object comment) throws ReflectiveOperationException {
        Class<?> type = comment.getClass();
        var assets = new ArrayList<Asset>();
        var seen = new LinkedHashSet<Uri>();
        int pair=0;
        for (Object value : values(field(type, "image_list", "imageList", List.class), comment)) {
            if (value == null || assets.size() >= 50) break;
            pair++;
            Class<?> photo = value.getClass();
            Uri cover = modelAddress(read(field(photo, "origin_url", "", urlList.getDeclaringClass()), value));
            if (cover == null) cover = modelAddress(read(field(photo, "download_url", "", urlList.getDeclaringClass()), value));
            Object live = read(field(photo, "live_video", "", Object.class), value);
            Uri motion=live==null?null:firstUri(values(field(live.getClass(), "url_list", "", List.class), live));
            if(cover!=null&&seen.add(cover)){Asset still=image(cover);assets.add(motion==null?still:still.paired(pair));}
            if(motion!=null&&seen.add(motion))assets.add(new Asset(motion,".mp4","video/mp4",pair));
        }
        Object sticker = read(field(type, "sticker", "emoji", Object.class), comment);
        if (sticker != null) {
            Class<?> emoji = sticker.getClass();
            Class<?> model = urlList.getDeclaringClass();
            Uri asset = modelAddress(read(field(emoji, "animate_url", "animateUrl", model), sticker));
            if (asset == null) asset = modelAddress(read(field(emoji, "static_url", "staticUrl", model), sticker));
            if (asset != null && seen.add(asset)) assets.add(image(asset));
        }
        Object audio = read(field(type, "comment_audio", "commentAudio", Object.class), comment);
        if (audio != null) {
            Uri asset = uri(read(field(audio.getClass(), "content", "", String.class), audio));
            if (asset != null && seen.add(asset)) {
                assets.add(new Asset(asset, ".audio", "audio/*"));
            }
        }
        return List.copyOf(assets);
    }

    void saveComment(List<Asset> assets) {
        try {
            enqueue(assets);
        } catch (RuntimeException failure) {
            message("提交下载失败，可在系统下载器查看已提交任务");
        }
    }

    private Uri modelAddress(Object model) throws ReflectiveOperationException {
        if (model == null) return null;
        Object urls = urlList.invoke(model);
        return urls instanceof List<?> list ? firstUri(list) : null;
    }

    private List<Asset> assets(Object item) throws ReflectiveOperationException {
        var media = new ArrayList<Asset>();
        List<?> gallery = values(originals, item);
        if (gallery.isEmpty()) gallery = values(images, item);
        var unique = new LinkedHashSet<Uri>();
        int pair = 0;
        for (Object photo : gallery) {
            if (media.size() >= 200) break;
            if (photo == null) continue;
            pair++;
            Uri cover = firstUri(values(photoOriginals, photo));
            if (cover == null) cover = firstUri(values(photoDownload, photo));
            if (cover == null) cover = firstUri(values(photoUrls, photo));
            Uri motion = videoAddress(read(photoMotion, photo));
            if (cover != null && unique.add(cover)) { Asset still=image(cover); media.add(motion==null?still:still.paired(pair)); }
            if (motion != null && unique.add(motion)) media.add(new Asset(motion, ".mp4", "video/mp4",pair));
        }
        if (!media.isEmpty()) return media;
        Uri video = videoAddress(getVideo.invoke(item));
        if (video == null) video = uri(firstPlay.invoke(item));
        if (video != null) media.add(new Asset(removeWatermarkPath(video), ".mp4", "video/mp4"));
        return media;
    }

    private Uri videoAddress(Object video) throws ReflectiveOperationException {
        if (video == null) return null;
        var choices = new ArrayList<Quality>();
        for (Object rate : values(bitrates, video)) {
            if (rate == null) continue;
            Object address = read(avcAddress, rate);
            if (address == null) address = read(hevcAddress, rate);
            if (address == null) address = read(byteAddress, rate);
            if (address == null) continue;
            Object urls = urlList.invoke(address);
            Uri uri = urls instanceof List<?> list ? firstUri(list) : null;
            if (uri == null) continue;
            Object value = read(bitrate, rate);
            int score = value instanceof Integer number ? number : 0;
            choices.add(new Quality(score, removeWatermarkPath(uri)));
        }
        if (choices.isEmpty()) {
            Object direct = read(videoPlay, video);
            Object urls = direct == null ? null : urlList.invoke(direct);
            Uri uri = urls instanceof List<?> list ? firstUri(list) : null;
            return uri == null ? null : removeWatermarkPath(uri);
        }
        choices.sort(Comparator.comparingInt(Quality::bitrate));
        int quality = SettingsRegistry.choice(prefs,"downloadQuality");
        int index = quality == 2 ? 0 : quality == 1 ? (choices.size() - 1) / 2 : choices.size() - 1;
        return choices.get(index).uri;
    }

    static String folder(String value) {
        String trimmed = value.trim();
        if (trimmed.isEmpty()) return DEFAULT_FOLDER;
        if (trimmed.length() > 40 || trimmed.equals(".") || trimmed.equals("..")
                || trimmed.indexOf('/') >= 0 || trimmed.indexOf('\\') >= 0
                || trimmed.chars().anyMatch(Character::isISOControl)) return null;
        return trimmed;
    }

    private static Asset image(Uri cover) {
        String path = cover.getPath().toLowerCase(java.util.Locale.ROOT);
        if (path.contains(".heic") || path.contains(".heif")) return new Asset(cover, ".heic", "image/heic");
        if (path.contains(".webp")) return new Asset(cover, ".webp", "image/webp");
        if (path.contains(".gif")) return new Asset(cover, ".gif", "image/gif");
        if (path.contains(".png")) return new Asset(cover, ".png", "image/png");
        return new Asset(cover, ".jpg", "image/jpeg");
    }

    private static Uri removeWatermarkPath(Uri uri) {
        String path = uri.getEncodedPath();
        return path.contains("/playwm/")
                ? uri.buildUpon().encodedPath(path.replace("/playwm/", "/play/")).build()
                : uri;
    }

    private static Uri firstUri(List<?> values) {
        for (Object value : values) {
            Uri uri = uri(value);
            if (uri != null) return uri;
        }
        return null;
    }

    private static Uri uri(Object value) {
        if (!(value instanceof String text)) return null;
        Uri uri = Uri.parse(text);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getEncodedPath() == null) return null;
        return uri;
    }

    private static List<?> values(Field field, Object owner) throws IllegalAccessException {
        Object value = read(field, owner);
        return value instanceof List<?> list ? list : List.of();
    }

    private static Object read(Field field, Object owner) throws IllegalAccessException {
        return field == null || owner == null || !field.getDeclaringClass().isInstance(owner)
                ? null : field.get(owner);
    }

    private static Field field(Class<?> owner, String json, String stable, Class<?> expected) {
        Field match = null;
        for (Field field : owner.getFields()) {
            if (Modifier.isStatic(field.getModifiers()) || !expected.isAssignableFrom(field.getType())) continue;
            if (!json.equals(serializedName(field))) continue;
            if (match != null) return null;
            match = field;
        }
        if (match != null || stable.isEmpty()) return match;
        try {
            Field field = owner.getField(stable);
            return !Modifier.isStatic(field.getModifiers()) && expected.isAssignableFrom(field.getType())
                    ? field : null;
        } catch (NoSuchFieldException absent) {
            return null;
        }
    }

    private static String serializedName(Field field) {
        for (Annotation annotation : field.getDeclaredAnnotations()) {
            if (!annotation.annotationType().getName().equals("com.google.gson.annotations.SerializedName")) continue;
            try {
                Object value = annotation.annotationType().getMethod("value").invoke(annotation);
                return value instanceof String name ? name : null;
            } catch (ReflectiveOperationException failure) {
                return null;
            }
        }
        return null;
    }

    private void message(String text) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show();
    }

    private record Quality(int bitrate, Uri uri) {}
    record Asset(Uri uri, String extension, String mime,int pair) {
        Asset(Uri uri,String extension,String mime){this(uri,extension,mime,0);}
        Asset paired(int id){return new Asset(uri,extension,mime,id);}
    }
}

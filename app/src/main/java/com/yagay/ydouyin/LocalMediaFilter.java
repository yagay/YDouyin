package com.yagay.ydouyin;
import java.util.Locale;
/** Pure, local task filtering; no remote lookups. */
final class LocalMediaFilter {
    static final String[] TYPES={"全部类型","视频","图片","音频","其他"};
    static final String[] SORTS={"最近添加","最早添加","文件名","已下载大小"};
    static boolean matches(String title,String query,int type){
        String name=title==null?"":title.toLowerCase(Locale.ROOT);
        String key=query==null?"":query.trim().toLowerCase(Locale.ROOT);
        return name.contains(key)&&(type==0||type==typeOf(name));
    }
    static int typeOf(String title){
        String n=title==null?"":title.toLowerCase(Locale.ROOT);
        int dot=n.lastIndexOf('.');String ext=dot<0?"":n.substring(dot+1);
        return switch(ext){case "mp4","webm","mkv","mov","m4v","avi"->1;case "jpg","jpeg","png","webp","gif","heic","avif"->2;case "mp3","m4a","aac","wav","flac","ogg","opus"->3;default->4;};
    }
    static long addBytes(long total,long bytes){long a=Math.max(0,total),b=Math.max(0,bytes);return Long.MAX_VALUE-a<b?Long.MAX_VALUE:a+b;}
    static String size(long bytes){if(bytes<0)return "未知";if(bytes<1024)return bytes+" B";if(bytes<1048576)return String.format(Locale.ROOT,"%.1f KiB",bytes/1024.0);if(bytes<1073741824)return String.format(Locale.ROOT,"%.1f MiB",bytes/1048576.0);return String.format(Locale.ROOT,"%.2f GiB",bytes/1073741824.0);}
}

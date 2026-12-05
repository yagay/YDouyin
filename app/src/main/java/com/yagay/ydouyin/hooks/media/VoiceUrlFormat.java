package com.yagay.ydouyin;

/** Reject unknown media formats, insecure URLs and credentials; never rewrite a native URL. */
final class VoiceUrlFormat {
    record Format(String extension,String mime){}
    static Format parse(String text){
        if(text==null||text.length()>16384||text.chars().anyMatch(Character::isISOControl))return null;
        try{
            var uri=new java.net.URI(text);
            if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getRawUserInfo()!=null||uri.getRawFragment()!=null)return null;
            String path=uri.getPath();if(path==null)return null;path=path.toLowerCase(java.util.Locale.ROOT);
            if(path.endsWith(".mp3"))return new Format(".mp3","audio/mpeg");
            if(path.endsWith(".m4a"))return new Format(".m4a","audio/mp4");
            if(path.endsWith(".aac"))return new Format(".aac","audio/aac");
            if(path.endsWith(".ogg"))return new Format(".ogg","audio/ogg");
            if(path.endsWith(".opus"))return new Format(".opus","audio/ogg");
            if(path.endsWith(".wav"))return new Format(".wav","audio/wav");
        }catch(java.net.URISyntaxException ignored){}
        return null;
    }
}

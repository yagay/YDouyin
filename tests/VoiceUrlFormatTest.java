package com.yagay.ydouyin;
public final class VoiceUrlFormatTest {
    static int n;
    static void check(boolean v){if(!v)throw new AssertionError("check "+n);n++;}
    public static void main(String[] args){
        check(".mp3".equals(VoiceUrlFormat.parse("https://example.com/v.MP3?token=x").extension()));
        check("audio/mp4".equals(VoiceUrlFormat.parse("https://example.com/a.m4a").mime()));
        check("audio/aac".equals(VoiceUrlFormat.parse("https://example.com/a.aac").mime()));
        check("audio/ogg".equals(VoiceUrlFormat.parse("https://example.com/a.opus").mime()));
        check("audio/wav".equals(VoiceUrlFormat.parse("https://example.com/a.wav").mime()));
        for(String url:new String[]{null,"http://example.com/a.mp3","https://u:p@example.com/a.mp3","https://example.com/a.mp3#x","https://example.com/a.mp4","https://example.com/noext?file=a.mp3","file:///a.mp3","https:///a.mp3","https://example.com/a.mp3\n","https://example.com/a.mp3.exe"})check(VoiceUrlFormat.parse(url)==null);
        System.out.println(n+" voice media URL checks passed");
    }
}

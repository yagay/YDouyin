package com.yagay.ydouyin;
public final class WebDavTargetTest {
    private static void eq(String a,String b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
    private static void reject(String url,String file){try{WebDavTarget.destination(url,file);}catch(IllegalArgumentException good){return;}throw new AssertionError("Accepted invalid target");}
    public static void main(String[] args){
        eq(WebDavTarget.destination("https://nas.example:443/dav","a b.mp4").toASCIIString(),"https://nas.example:443/dav/a%20b.mp4");
        eq(WebDavTarget.destination("https://nas.example/dav%20folder/","video.mp4").toASCIIString(),"https://nas.example/dav%20folder/video.mp4");
        eq(WebDavTarget.destination("https://nas.example","音频.m4a").toASCIIString(),"https://nas.example/%E9%9F%B3%E9%A2%91.m4a");
        reject("http://nas.example/","a.mp4");reject("https://user:pass@nas.example/","a.mp4");reject("https://nas.example/?secret=x","a.mp4");reject("https://nas.example/#x","a.mp4");reject("https://nas.example/","../file");reject("https://nas.example/","..");reject("https://nas.example/","a\\b");
        System.out.println("10 WebDAV target checks passed");
    }
}

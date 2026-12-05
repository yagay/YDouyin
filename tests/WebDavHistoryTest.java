package com.yagay.ydouyin;
import java.util.ArrayList;
import java.util.List;
public final class WebDavHistoryTest {
    private static int assertions;
    private static void check(boolean b){assertions++;if(!b)throw new AssertionError("assertion "+assertions);}
    public static void main(String[] args){
        var normalized=WebDavHistory.normalize(List.of("https://example.org/dav","https://example.org/dav/","http://example.org/","https://a:b@example.org/","https://example.org/?token=abc","https://other.example/dav"));
        check(normalized.equals(List.of("https://example.org/dav/","https://other.example/dav/")));
        check(WebDavHistory.remember(normalized,"https://other.example/dav").equals(List.of("https://other.example/dav/","https://example.org/dav/")));
        var list=new ArrayList<String>();for(int i=0;i<20;i++)list.add("https://example.org/"+i);
        check(WebDavHistory.normalize(list).size()==10);
        check(WebDavHistory.remember(list,"https://example.org/new").size()==10);
        check(WebDavHistory.remember(list,"https://example.org/new").get(0).endsWith("/new/"));
        check(WebDavHistory.normalize(List.of("https://example.org/"+"x".repeat(2049))).isEmpty());
        check(WebDavHistory.normalize(List.of("https://example.org/#fragment")).isEmpty());
        check(WebDavHistory.normalize(new ArrayList<>()).isEmpty());
        System.out.println(assertions+" WebDAV history checks passed");
    }
}

package com.yagay.ydouyin;
import java.util.List;
public class FeatureSmokeTest {
    private static void eq(Object actual,Object expected) { if(!java.util.Objects.equals(actual,expected)) throw new AssertionError(actual+" != "+expected); }
    public static void main(String[] args) {
        var rates = List.of(new QualitySelection.Rate(720,1280,800), new QualitySelection.Rate(1920,1080,1500), new QualitySelection.Rate(1080,1920,2000), new QualitySelection.Rate(0,0,9999));
        eq(QualitySelection.select(rates,0),-1);
        eq(QualitySelection.select(rates,4),0);
        eq(QualitySelection.select(rates,5),2);
        eq(QualitySelection.select(rates,8),2);
        eq(QualitySelection.select(List.of(new QualitySelection.Rate(0,0,5)),8),-1);
        eq(ShareLinkCleaner.clean("复制打开抖音 https://v.douyin.com/Abc_123/ 观看"),"https://v.douyin.com/Abc_123/");
        eq(ShareLinkCleaner.clean("分享 https://www.douyin.com/video/123?x=1"),"https://www.douyin.com/video/123?x=1");
        String foreign="分享 https://v.douyin.com.evil.example/xyz";
        eq(ShareLinkCleaner.clean(foreign),foreign);
        String two="https://v.douyin.com/abc/ https://v.douyin.com/def/";
        eq(ShareLinkCleaner.clean(two),two);
        eq(ShareLinkCleaner.clean("无链接"),"无链接");
        System.out.println("10 checks passed");
    }
}

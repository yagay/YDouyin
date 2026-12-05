package com.yagay.ydouyin;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
final class ResumeMotionTest {
    static int checks;
    static void ok(boolean value){checks++;if(!value)throw new AssertionError("check "+checks);}
    static byte[] bytes(int... input){byte[] a=new byte[input.length];for(int i=0;i<input.length;i++)a[i]=(byte)input[i];return a;}
    static void reject(byte[] data){try{MotionPhotoFormat.insertionPoint(data);throw new AssertionError("bad input accepted");}catch(IOException expected){checks++;}}
    public static void main(String[] args)throws Exception{
        ok(ResumeGuard.matches("1","1",10000,10000,30000,30000,500));
        ok(!ResumeGuard.matches("1","2",10000,10000,30000,30000,500));
        ok(!ResumeGuard.matches("1","1",10000,10000,30000,31000,500));
        ok(!ResumeGuard.matches("1","1",10000,12000,30000,30000,500));
        ok(!ResumeGuard.matches("1","1",29500,29500,30000,30000,500));
        ok(!ResumeGuard.matches("1","1",10000,10000,30000,30000,120001));
        ok(!ResumeGuard.matches("1","1",-1,1000,30000,30000,500));
        ok(!ResumeGuard.matches(null,"1",1000,1000,30000,30000,500));
        ok(ResumeGuard.matches("1","1",0,0,30000,30000,0));
        ok(RainbowRanges.colorIndex(Integer.MAX_VALUE,20,7)>=0);
        ok(RainbowRanges.colorIndex(-100,0,7)!=RainbowRanges.colorIndex(-100,1,7));
        ok(RainbowRanges.colorIndex(-100,0,7)==RainbowRanges.colorIndex(-100,7,7));
        ok("YDouyin_123_123456ab_live2".equals(MotionPhotoFormat.pairStem("YDouyin_123_123456ab_live2.jpg")));
        ok("YDouyin_123_123456ab_live2".equals(MotionPhotoFormat.pairStem("YDouyin_123_123456ab_live2.mp4")));
        ok(MotionPhotoFormat.pairStem("YDouyin_retry_123.mp4")==null);
        ok(MotionPhotoFormat.pairStem("YDouyin_123_123456ab_item2.jpg")==null);
        byte[] jpg=bytes(255,216,255,224,0,4,1,2,255,218,0,2,1,255,217);
        ok(MotionPhotoFormat.insertionPoint(jpg)==8);
        reject(bytes(0,0));reject(bytes(255,216,255,224,0,200,1,2,255,218,0,2,1,255,217));
        reject(bytes(255,216,255,226,0,6,77,80,70,0,255,218,0,2,1,255,217));
        var xmp=MotionPhotoFormat.xmp(12345);String xml=new String(xmp,StandardCharsets.UTF_8);
        ok(xml.contains("Item:Length=\"12345\""));ok(xml.contains("Camera:MotionPhoto=\"1\""));
        var output=new ByteArrayOutputStream();MotionPhotoFormat.writeImage(output,jpg,12345);byte[] merged=output.toByteArray();
        ok(merged[8]==(byte)255&&merged[9]==(byte)225);ok(Arrays.equals(Arrays.copyOfRange(merged,merged.length-(jpg.length-8),merged.length),Arrays.copyOfRange(jpg,8,jpg.length)));reject(merged);
        ok(MotionPhotoFormat.mp4Header(bytes(0,0,0,24,102,116,121,112,105,115,111,109)));
        ok(!MotionPhotoFormat.mp4Header(bytes(0,0,0,24,109,111,111,118,105,115,111,109)));
        System.out.println(checks+" resume / rainbow / motion photo assertions passed");
    }
}

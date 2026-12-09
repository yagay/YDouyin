package com.yagay.ydouyin;
public final class PlaybackPolicyTest {
    private static int checks;
    private static void ok(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
    public static void main(String[] a){
        ok(PlaybackPolicy.speed(-1)==0);ok(PlaybackPolicy.speed(99)==0);ok(PlaybackPolicy.speed(0)==0);ok(PlaybackPolicy.speed(1)==.75f);ok(PlaybackPolicy.speed(2)==1f);ok(PlaybackPolicy.speed(6)==2f);
        ok(PlaybackPolicy.intro(0,20000,0)==-1);ok(PlaybackPolicy.intro(1,7999,0)==-1);ok(PlaybackPolicy.intro(1,8000,0)==3000);ok(PlaybackPolicy.intro(1,10000,1999)==3000);ok(PlaybackPolicy.intro(1,10000,2000)==-1);ok(PlaybackPolicy.intro(2,10000,-1)==-1);ok(PlaybackPolicy.intro(5,35000,0)==30000);ok(PlaybackPolicy.intro(7,35000,0)==-1);
        ok(!PlaybackPolicy.validLoop(-1,4000,5000));ok(!PlaybackPolicy.validLoop(1000,2999,5000));ok(!PlaybackPolicy.validLoop(1000,5000,5000));ok(PlaybackPolicy.validLoop(1000,3000,5000));ok(PlaybackPolicy.loopTarget(1000,3000,5000,2999)==-1);ok(PlaybackPolicy.loopTarget(1000,3000,5000,3000)==1000);ok(PlaybackPolicy.loopTarget(1000,3000,5000,5000)==-1);
        ok(PlaybackPolicy.clampSeek(1000,.5f,10000)==6000);ok(PlaybackPolicy.clampSeek(1000,-1f,10000)==0);ok(PlaybackPolicy.clampSeek(9000,1f,10000)==9999);ok(PlaybackPolicy.clampSeek(1000,Float.NaN,10000)==0);ok(PlaybackPolicy.clampSeek(1000,.5f,0)==0);
        ok(!PlaybackPolicy.validId(null));ok(!PlaybackPolicy.validId(""));ok(!PlaybackPolicy.validId("1a"));ok(PlaybackPolicy.validId("123456789"));ok(!PlaybackPolicy.validId("1".repeat(31)));
        ok("123_123456ab_live2".equals(MotionPhotoFormat.pairStem("123_123456ab_live2.jpg")));ok("123_123456ab_live2".equals(MotionPhotoFormat.pairStem("123_123456ab_live2.mp4")));ok(MotionPhotoFormat.pairStem("123_123456ab_item2.jpg")==null);
        if(PlaybackPolicy.intro(6,12,20000,0)!=12000||PlaybackPolicy.intro(6,12,16000,0)!=-1||PlaybackPolicy.intro(6,301,400000,0)!=-1)throw new AssertionError("custom intro safety");
        System.out.println(checks+" playback policy / naming checks passed");
    }
}

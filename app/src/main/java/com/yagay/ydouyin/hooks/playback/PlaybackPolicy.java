package com.yagay.ydouyin;

/** Pure bounds and timing policy shared by the session controller and UI. */
final class PlaybackPolicy {
    static final String[] SPEED_LABELS={"跟随原生","0.75×","1×","1.25×","1.5×","1.75×","2×"};
    static final float[] SPEEDS={0,.75f,1f,1.25f,1.5f,1.75f,2f};
    static final String[] INTRO_LABELS={"关闭","3 秒","5 秒","10 秒","15 秒","30 秒"};
    static final int[] INTRO_SECONDS={0,3,5,10,15,30};
    static float speed(int i){return i>=0&&i<SPEEDS.length?SPEEDS[i]:0;}
    static long intro(int i,long duration,long position){return intro(i,0,duration,position);}
    static long intro(int i,int customSeconds,long duration,long position){long target=i==INTRO_SECONDS.length&&customSeconds>=0&&customSeconds<=300?1000L*customSeconds:i>=0&&i<INTRO_SECONDS.length?1000L*INTRO_SECONDS[i]:0;return target>0&&duration>=target+5000&&position>=0&&position<Math.min(target,2000)?target:-1;}
    static boolean validLoop(long a,long b,long duration){return a>=0&&b>a&&b-a>=2000&&b<duration;}
    static long loopTarget(long a,long b,long duration,long position){return validLoop(a,b,duration)&&position>=b&&position<duration?a:-1;}
    static long clampSeek(long start,float fraction,long duration){if(duration<=0||!Float.isFinite(fraction))return 0;return Math.max(0,Math.min(duration-1,start+Math.round((double)fraction*duration)));}
    static boolean inheritSpeed(boolean nativeResult,boolean enabled,int explicitSpeed){return nativeResult||(speed(explicitSpeed)==0&&enabled);}
    static boolean suppressCompletion(boolean sameWork,boolean calibrated,long a,long b,long duration){return sameWork&&calibrated&&validLoop(a,b,duration);}
    static boolean validId(String id){return id!=null&&id.matches("[0-9]{1,30}");}
}

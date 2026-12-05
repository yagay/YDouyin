package com.yagay.ydouyin;
/** Pure session validation. Refuse changed/expired video and near-end playback. */
final class ResumeGuard {
    static boolean matches(String previous,String current,long saved,long now,long oldDuration,long duration,long age){
        return previous!=null&&!previous.isBlank()&&previous.equals(current)&&age>=0&&age<=120_000&&saved>=0&&now>=0&&duration>0&&duration==oldDuration&&saved<duration&&now<duration&&duration-now>1500&&Math.abs(saved-now)<=1500;
    }
}

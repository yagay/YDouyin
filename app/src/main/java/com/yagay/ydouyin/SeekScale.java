package com.yagay.ydouyin;

/** Derive a seek convention from two distinct, unambiguous observed host seeks. */
final class SeekScale {
    enum Unit { MILLISECONDS, SECONDS, FRACTION, PERCENT }
    private Unit candidate, verified;
    private double lastFraction;
    private int samples;
    static double toMs(Unit u,double raw,long duration) {
        return switch(u){case MILLISECONDS->raw;case SECONDS->raw*1000d;case FRACTION->raw*duration;case PERCENT->raw*duration/100d;};
    }
    static float encode(Unit u,long ms,long duration){
        if(u==null||duration<=0||ms<0||ms>=duration)throw new IllegalArgumentException();
        return (float)switch(u){case MILLISECONDS->ms;case SECONDS->ms/1000d;case FRACTION->(double)ms/duration;case PERCENT->100d*ms/duration;};
    }
    synchronized Unit observe(float raw,long before,long after,long duration,long elapsed){
        if(!Float.isFinite(raw)||raw<0||duration<10000||before<0||after<0||before>=duration||after>=duration||elapsed<0||elapsed>2000||Math.abs(after-before)<3000)return verified;
        Unit match=null;
        for(Unit unit:Unit.values()){
            double target=toMs(unit,raw,duration);
            if(target<1000||target>duration-2000)continue;
            // Playback can progress after a seek, but not backwards by more than 500 ms.
            if(after<target-500||after>target+elapsed+500)continue;
            if(match!=null)return verified;
            match=unit;
        }
        if(match==null)return verified;
        double fraction=toMs(match,raw,duration)/duration;
        if(match!=candidate){candidate=match;verified=null;samples=1;lastFraction=fraction;}
        else if(Math.abs(lastFraction-fraction)>=0.12){samples++;lastFraction=fraction;if(samples>=2)verified=match;}
        return verified;
    }
    synchronized Unit verified(){return verified;}
    synchronized void reset(){candidate=null;verified=null;samples=0;}
}

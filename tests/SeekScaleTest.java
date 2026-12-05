package com.yagay.ydouyin;
public final class SeekScaleTest {
    static int n;
    static void eq(Object a,Object b){if(!java.util.Objects.equals(a,b))throw new AssertionError(a+" != "+b);n++;}
    public static void main(String[] args){
        for(var unit:SeekScale.Unit.values()){
            var s=new SeekScale();long d=90_000;
            float a=SeekScale.encode(unit,20_000,d),b=SeekScale.encode(unit,60_000,d);
            eq(s.observe(a,2_000,20_250,d,1000),null);
            eq(s.observe(a,3_000,20_300,d,1000),null);
            eq(s.observe(b,20_300,60_400,d,1000),unit);
            eq(s.verified(),unit);
            eq(Math.round(SeekScale.toMs(unit,b,d)),60_000L);
            s.reset();eq(s.verified(),null);
        }
        var s=new SeekScale();
        eq(s.observe(Float.NaN,0,6000,90000,1000),null);
        eq(s.observe(0.5f,0,45000,90000,3000),null);
        eq(s.observe(0.5f,44000,45000,90000,1000),null);
        eq(s.observe(0.5f,0,500,1000,1000),null);
        eq(s.observe(0.5f,1000,50000,100000,1000),null);
        // At 100 seconds, seconds and percent are ambiguous; neither may verify.
        eq(s.observe(70f,1000,70000,100000,1000),null);
        eq(s.verified(),null);
        s.reset();
        eq(s.observe(.25f,1000,22500,90000,1000),null);
        eq(s.observe(.30f,1000,27000,90000,1000),null);
        eq(s.observe(.70f,1000,63000,90000,1000),SeekScale.Unit.FRACTION);
        eq(s.observe(25_000f,1000,25000,90000,1000),null);
        eq(s.verified(),null);
        System.out.println(n+" seek scale checks passed");
    }
}

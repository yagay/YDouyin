package com.yagay.ydouyin;
public final class ConsolidationTest {
    private static int checks;
    private static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    public static class Work { public String getAid(){return "123";} }
    public static class Unknown { public int getAid(){return 123;} }
    public static class StaticWork { public static String getAid(){return "123";} }
    public static class InvalidWork { public String getAid(){return "bad";} }
    public static void main(String[] args)throws Exception {
        for(int i=0;i<PlaybackPolicy.SPEEDS.length;i++)for(boolean nativeValue:new boolean[]{false,true})for(boolean enable:new boolean[]{false,true})check(PlaybackPolicy.inheritSpeed(nativeValue,enable,i)==(nativeValue||(enable&&i==0)));
        check(PlaybackPolicy.suppressCompletion(true,true,0,3000,10000));
        check(!PlaybackPolicy.suppressCompletion(false,true,0,3000,10000));
        check(!PlaybackPolicy.suppressCompletion(true,false,0,3000,10000));
        check(!PlaybackPolicy.suppressCompletion(true,true,0,1000,10000));
        check(!PlaybackPolicy.suppressCompletion(true,true,0,10000,10000));
        check("123".equals(AwemeAdapter.id(new Work())));
        check(AwemeAdapter.id(new InvalidWork())==null);check(AwemeAdapter.id(null)==null);
        check(AwemeAdapter.idMethod(Work.class)==AwemeAdapter.idMethod(Work.class));
        for(Class<?> invalid:new Class<?>[]{Unknown.class,StaticWork.class,Object.class}){try{AwemeAdapter.idMethod(invalid);check(false);}catch(NoSuchMethodException e){check(true);}}
        AwemeAdapter.clear();check("123".equals(AwemeAdapter.id(new Work())));
        System.out.println(checks+" shared policy and model adapter checks passed");
    }
}

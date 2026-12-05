package com.yagay.ydouyin;

public final class RuntimeGuardTest {
    private static int checks;
    private static void check(boolean value){checks++;if(!value)throw new AssertionError("check "+checks);}
    private static void fail(){throw new IllegalStateException();}
    public static void main(String[] args){
        int[] cleaned={0},calls={0};
        var g=new RuntimeGuard("test",()->cleaned[0]++);
        check(g.active());g.run(RuntimeGuardTest::fail);check(g.failures()==1);check(g.active());
        g.run(()->calls[0]++);check(calls[0]==1);g.run(RuntimeGuardTest::fail);g.run(RuntimeGuardTest::fail);check(g.active());check(cleaned[0]==0);
        g.run(()->{throw new NoClassDefFoundError();});check(!g.active());check(cleaned[0]==1);check(g.failures()==4);g.run(()->calls[0]++);check(calls[0]==1);check(cleaned[0]==1);
        var second=new RuntimeGuard("other",()->{});check(second.active());second.run(()->calls[0]++);check(calls[0]==2);second.close();check(!second.active());second.run(()->calls[0]++);check(calls[0]==2);
        var third=new RuntimeGuard("fatal",()->{});boolean propagated=false;try{third.run(()->{throw new OutOfMemoryError();});}catch(OutOfMemoryError e){propagated=true;}check(propagated);check(third.failures()==0);check(third.active());
        var fourth=new RuntimeGuard("cleanup",RuntimeGuardTest::fail);fourth.run(RuntimeGuardTest::fail);fourth.run(RuntimeGuardTest::fail);fourth.run(RuntimeGuardTest::fail);check(!fourth.active());check(RuntimeGuard.summary().contains("cleanup: failures=3 active=false"));
        System.out.println(checks+" runtime guard checks passed");
    }
}

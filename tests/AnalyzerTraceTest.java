package com.yagay.ydouyin;

import java.util.*;
import java.lang.reflect.Method;

public final class AnalyzerTraceTest {
    static int checks;
    static void check(boolean value,String name){if(!value)throw new AssertionError(name);checks++;}
    static class Fake {
        int LJ(){return 1;} int LJII(){return 2;}
        long LJIII(){return 3;} boolean getReady(){return true;}
        void test(int a,String[] b){}
    }
    enum Choice {A,B}
    static class Secret {public String toString(){throw new AssertionError("must not stringify host object");}}
    public static void main(String[] args)throws Exception{
        var trace=new AnalyzerTrace(1000);
        trace.add(new AnalyzerTrace.Probe(1,0,"Player#one",false,true,0));
        trace.add(new AnalyzerTrace.Probe(2,1,"Voice#two",false,false,-1));
        trace.status(1,"registered");trace.status(2,"registered");
        var outer=trace.begin(1,new Secret(),List.of(17,"SECRET_TOKEN"),2000);
        var inner=trace.begin(2,new Secret(),List.of("PRIVATE_MESSAGE",new Secret()),3000);
        trace.end(2,inner,"SECRET_URL",false,4000);trace.end(1,outer,1080,false,5000);
        String report=trace.report();check(report.contains("calls=1 completed=1"),"counts");check(report.contains("scalar=17"),"allowed scalar");check(report.contains("=> 1080"),"allowed result");check(report.contains("2 1 1 2"),"nested parent");
        for(String forbidden:List.of("SECRET_TOKEN","PRIVATE_MESSAGE","SECRET_URL"))check(!report.contains(forbidden),"redaction "+forbidden);
        check(AnalyzerTrace.scalar(new Secret()).equals("redacted"),"no toString");check(AnalyzerTrace.scalar(Double.NaN).equals("redacted"),"finite only");check(AnalyzerTrace.scalar(Choice.B).equals("enumOrdinal:1"),"ordinal only");
        for(int i=0;i<1000;i++){var t=trace.begin(1,null,List.of(i),6000+i*3L);trace.end(1,t,i,false,6001+i*3L);}
        check(trace.hits()==1002,"count unsampled calls");report=trace.report();check(report.contains("calls=1001 completed=1001"),"completion count");check(report.contains("scalar=17"),"preserve earliest sample");check(report.lines().filter(l->l.matches("\\d+ \\d+ 0 1 .*=>.*")).count()<=8,"per probe bound");
        trace.stop();check(trace.begin(1,null,List.of(),10000)==null,"stop");check(!trace.running(10000),"not running");check(!new AnalyzerTrace(0).running(AnalyzerTrace.WINDOW_NS),"timeout");
        var failure=new AnalyzerTrace(0);failure.add(new AnalyzerTrace.Probe(1,0,"failure",false,true,-1));var token=failure.begin(1,null,List.of(),1);failure.end(1,token,new Secret(),true,2);check(failure.report().contains("errors=1"),"failure count");check(failure.report().contains("=> exception"),"no exception message");
        String owner=Fake.class.getName();ClassLoader loader=Fake.class.getClassLoader();
        check(AnalyzerProbes.descriptor(Fake.class.getDeclaredMethod("test",int.class,String[].class)).equals("(I,[Ljava/lang/String;)V"),"DEX descriptor");
        var exact=new AnalyzerProbes.Spec(0,owner,"LJ()I",false,false,-1);check(exact.resolve(loader,410401,410401).getName().equals("LJ"),"versioned exact");
        try{exact.resolve(loader,410402,410401);throw new AssertionError("ambiguous accepted");}catch(NoSuchMethodException expected){checks++;}
        var unique=new AnalyzerProbes.Spec(0,owner,"LJJ()J",false,false,-1);check(unique.resolve(loader,410402,410401).getName().equals("LJIII"),"unique structural fallback");
        var stable=new AnalyzerProbes.Spec(0,owner,"getReady()Z",false,true,-1);check(stable.resolve(loader,410402,410401).getName().equals("getReady"),"stable signature");
        check(AnalyzerProbes.ALL.size()==110,"verified probe count");
        var bounded=new AnalyzerTrace(0);for(int i=0;i<AnalyzerTrace.MAX_PROBES;i++)bounded.add(new AnalyzerTrace.Probe(i,i%10,"p"+i,false,false,-1));try{bounded.add(new AnalyzerTrace.Probe(AnalyzerTrace.MAX_PROBES,0,"overflow",false,false,-1));throw new AssertionError("bound");}catch(IllegalArgumentException expected){checks++;}
        bounded.status(0,"registered:test");bounded.release(0,true);check(bounded.report().contains("registered:test release=released"),"lease released state");bounded.release(0,false);check(bounded.report().contains("release=uncertain"),"lease failure state");
        check(bounded.report().length()<=AnalyzerTrace.MAX_REPORT,"report bound");
        System.out.println(checks+" analyzer JVM checks passed");
    }
}

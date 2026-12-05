package com.yagay.ydouyin;
import java.util.List;
public final class QualityCandidatesTest {
    public record Rate(int w,int h,int b){public int getVideoWidth(){return w;}public int getVideoHeight(){return h;}public int getBitRate(){return b;}}
    static int checks;static void check(boolean ok){if(!ok)throw new AssertionError("candidate "+checks);checks++;}
    public static void main(String[] args)throws Exception{
        var selection=new QualityCandidates(Rate.class);
        var low=new Rate(720,1280,2000000);var high=new Rate(1080,1920,4000000);var source=List.of(low,high);
        check(selection.select(source,0,"model")==source);
        for(int i=1;i<=7;i++)check(selection.select(source,i,"model").equals(selection.select(source,i,"engine")));
        var invalid=List.of(low,"unexpected");check(selection.select(invalid,1,"engine")==invalid);
        var unknown=List.of(low,new Rate(0,0,0));check(selection.select(unknown,1,"model")==unknown);
        check(source.size()==2);check(QualityAudit.summary().contains("candidate observations"));
        System.out.println(checks+" shared quality candidate checks passed");
    }
}

package com.yagay.ydouyin;
import java.util.List;
public class QualityAuditTest {
    static int checks;
    static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        var a=new QualitySelection.Rate(720,1280,800);var b=new QualitySelection.Rate(1920,1080,1500);var c=new QualitySelection.Rate(1080,1920,2000);
        var list=List.of(a,b,c);check(QualitySelection.selectComplete(list,5)==2);check(QualitySelection.selectComplete(list,8)==2);check(QualitySelection.selectComplete(list,4)==0);
        check(QualitySelection.selectComplete(List.of(a,new QualitySelection.Rate(0,0,1)),5)==-1);
        check(QualitySelection.selectComplete(List.of(a,new QualitySelection.Rate(1080,1920,0)),8)==-1);
        check(QualitySelection.selectComplete(java.util.Arrays.asList(a,null),8)==-1);
        check(QualitySelection.selectComplete(List.of(a),8)==-1);check(QualitySelection.selectComplete(null,8)==-1);
        check(QualitySelection.selectComplete(java.util.Collections.nCopies(129,a),8)==-1);check(QualitySelection.selectComplete(list,0)==-1);
        QualityAudit.record("model",list,2,5);QualityAudit.record("engine",list,0,4);QualityAudit.record("model",list,-1,5);QualityAudit.kept("engine");
        String report=QualityAudit.summary();check(report.contains("model: selected=1 kept=1"));check(report.contains("engine: selected=1 kept=1"));check(report.contains("candidate=1080x1920"));check(report.contains("candidate=720x1280"));check(report.contains("not actual playback"));
        System.out.println(checks+" quality consistency / audit checks passed");
    }
}

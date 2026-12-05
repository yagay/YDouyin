package com.yagay.ydouyin;

import android.app.Activity;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import io.github.libxposed.api.XposedInterface;
import java.util.*;

/** Explicit opt-in, read-only, main-process session. Probe leases are removed at stop. */
final class RuntimeAnalyzer {
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static RuntimeAnalyzer instance;
    private final XposedInterface module;private final ClassLoader loader;private final long build;
    private final Object lock=new Object();
    private record Lease(int probe,HookRegistryCore.Handle handle){}
    private final ArrayList<Lease> leases=new ArrayList<>();
    private volatile AnalyzerTrace trace;
    private volatile boolean installing,stopping,releaseUncertain;
    private volatile String completed="",before="";
    private volatile String[] selectedTopics=new String[0];
    private volatile boolean[] selectedFlags=new boolean[AnalyzerProbes.TOPICS.length];
    private final Runnable timeout=this::stop;
    private RuntimeAnalyzer(XposedInterface module,ClassLoader loader,long build){this.module=module;this.loader=loader;this.build=build;}
    static void initialize(XposedInterface module,ClassLoader loader,long build){
        instance=new RuntimeAnalyzer(module,loader,build);
        HostResources.own("runtime-analyzer",()->{RuntimeAnalyzer a=instance;if(a!=null)a.dispose();instance=null;});
    }
    static void show(Activity a){RuntimeAnalyzer analyzer=instance;if(analyzer==null||!HostResources.active()){Toast.makeText(a,"原生分析未初始化",Toast.LENGTH_SHORT).show();return;}analyzer.panel(a);}
    private void panel(Activity a){
        AnalyzerTrace current=trace;boolean busy=installing||stopping;boolean active=current!=null&&current.running(System.nanoTime());
        String status=releaseUncertain?"探针释放状态不确定；请重启抖音后再开启。":installing?"正在安装探针，完成后再执行测试操作。":stopping?"正在卸载探针。":active?"正在分析，已记录调用 "+current.hits()+" 次。最长 5 分钟。":"未在采集。";
        new ManagedDialog(a).setTitle("YDouyin 原生功能分析").setMessage(status+"\n仅记录必要方法签名、调用统计和白名单数值，不保存消息、文本、链接、VID、账号或凭据。分析可能增加开销。建议先关闭相关增强功能，获得原生基线。")
            .setPositiveButton(active||installing?"停止分析":busy?"刷新":"开始分析",(d,w)->{if(active||installing){stop();Toast.makeText(a,"已停止采集，正在释放探针",Toast.LENGTH_SHORT).show();}else if(busy)panel(a);else choose(a);})
            .setNeutralButton("导出 ZIP",(d,w)->export(a)).setNegativeButton("关闭",null).show();
    }
    private void choose(Activity a){
        if(releaseUncertain){Toast.makeText(a,"请重启抖音后再开始",Toast.LENGTH_LONG).show();return;}
        boolean[] selected=new boolean[AnalyzerProbes.TOPICS.length];Arrays.fill(selected,true);
        new ManagedDialog(a).setTitle("选择需要分析的功能（最多 5 分钟）")
            .setMultiChoiceItems(AnalyzerProbes.TOPICS,selected,(d,i,value)->selected[i]=value)
            .setNegativeButton("取消",null).setPositiveButton("开始",(d,w)->{boolean any=false;for(boolean s:selected)any|=s;if(!any){Toast.makeText(a,"请至少选择一项",Toast.LENGTH_SHORT).show();return;}start(selected);Toast.makeText(a,"开始安装分析探针；通过长按菜单查看状态",Toast.LENGTH_LONG).show();}).show();
    }
    private void start(boolean[] selected){
        if(!HostResources.active()||releaseUncertain||installing||stopping||trace!=null)return;
        AnalyzerTrace session=new AnalyzerTrace(System.nanoTime(),build==Options.BUILD);trace=session;installing=true;completed="";before="";
        ArrayList<String> topics=new ArrayList<>();for(int i=0;i<selected.length;i++)if(selected[i])topics.add(AnalyzerProbes.TOPICS[i]);selectedTopics=topics.toArray(new String[0]);selectedFlags=selected.clone();
        MAIN.removeCallbacks(timeout);MAIN.postDelayed(timeout,300_000);
        HookRegistry.scan(()->install(session,selected.clone()));
    }
    private void install(AnalyzerTrace session,boolean[] selected){
        try{
            if(selected[9]||selected[10]||selected[11])before=runtimeSnapshot();
            int id=0;for(AnalyzerProbes.Spec spec:AnalyzerProbes.ALL){int probe=++id;if(!selected[spec.group()])continue;
                // On an unknown build, an obfuscated structural match is metadata only, never scalar capture.
                boolean allowScalar=build==Options.BUILD||!spec.obfuscated();
                session.add(new AnalyzerTrace.Probe(probe,spec.group(),spec.label(),spec.correlate(),allowScalar&&spec.scalarResult(),allowScalar?spec.scalarArg():-1));
            }
            id=0;for(AnalyzerProbes.Spec spec:AnalyzerProbes.ALL){int probe=++id;if(!selected[spec.group()])continue;if(!session.running(System.nanoTime())||!HostResources.active()){session.status(probe,"not-attempted:session-ended");continue;}
                try{
                    var method=spec.resolve(loader,build,Options.BUILD);
                    synchronized(lock){
                        if(!session.running(System.nanoTime())||!HostResources.active()){session.status(probe,"cancelled");continue;}
                        var handle=HookRegistry.external(module,method,GuardedHook.wrap("Analyzer/"+probe,chain->{
                            AnalyzerTrace.Token token=null;Object receiver=null;
                            try{receiver=chain.getThisObject();token=session.begin(probe,receiver,chain.getArgs(),System.nanoTime());}catch(RuntimeException|LinkageError ignored){}
                            Object result=null;boolean failed=true;
                            try{result=chain.proceed();failed=false;return result;}
                            finally{try{session.end(probe,token,result,failed,System.nanoTime(),receiver);}catch(RuntimeException|LinkageError ignored){}}
                        }));leases.add(new Lease(probe,handle));
                        session.status(probe,"registered:"+method.getName()+(spec.obfuscated()&&build!=Options.BUILD?":structural-candidate":""));
                    }
                }catch(ReflectiveOperationException|RuntimeException|LinkageError e){session.status(probe,"unavailable:"+e.getClass().getSimpleName());}
            }
        }finally{installing=false;}
    }
    private void stop(){
        AnalyzerTrace session=trace;if(session==null||stopping)return;session.stop();stopping=true;MAIN.removeCallbacks(timeout);
        HookRegistry.scan(()->{
            try{releaseLeases(session);completed=makeReport(session);}
            finally{trace=null;stopping=false;installing=false;}
        });
    }
    private void releaseLeases(AnalyzerTrace session){synchronized(lock){
        for(var it=leases.iterator();it.hasNext();){var h=it.next();try{h.handle().unhook();if(session!=null)session.release(h.probe(),true);it.remove();}catch(RuntimeException|LinkageError e){releaseUncertain=true;if(session!=null)session.release(h.probe(),false);HostResources.releaseFailed("analyzer-probe",e);}}
    }}
    private void dispose(){MAIN.removeCallbacks(timeout);AnalyzerTrace t=trace;if(t!=null)t.stop();releaseLeases(t);trace=null;completed="";}
    private static String runtimeSnapshot(){return HostResources.summary()+HookRegistry.summary()+HostDexSearch.summary()+HostEvents.summary()+GuardedHook.summary();}
    private String makeReport(AnalyzerTrace session){
        String metadata="Host build="+build+" Android API="+android.os.Build.VERSION.SDK_INT+" Process=main only (ListenMainProcessService runs in :push on 410401, not observed there)\nSelected="+String.join(" | ",selectedTopics)+"\nProbe release uncertain="+releaseUncertain+"\n";
        String evidence=selectedFlags[0]||selectedFlags[1]?QualityAudit.summary():"";
        if(selectedFlags[2]||selectedFlags[3])evidence+=NativeObservations.summary();
        if(selectedFlags[9]||selectedFlags[10]||selectedFlags[11])evidence+="\nBefore probe installation:\n"+before+"\nAfter probe release:\n"+runtimeSnapshot()+"\nCode reload not enabled; resource summaries are snapshots, not proof of full release.\n";
        String body=metadata+session.report()+"\n"+evidence;
        return body.length()>AnalyzerTrace.MAX_REPORT?body.substring(0,AnalyzerTrace.MAX_REPORT):body;
    }
    static String diagnosticSnapshot(){
        RuntimeAnalyzer a=instance;if(a==null)return "Analyzer not initialized";
        if(a.trace!=null||a.installing||a.stopping)return "Analyzer running or releasing; stop before exporting full probe trace.";
        return a.completed.isEmpty()?"No completed optional analyzer session.":a.completed;
    }
    private void export(Activity a){
        if(trace!=null||installing||stopping){Toast.makeText(a,"请先停止分析，等待探针卸载后再导出",Toast.LENGTH_LONG).show();return;}
        if(completed.isEmpty()){Toast.makeText(a,"尚无分析结果，请先采集",Toast.LENGTH_SHORT).show();return;}
        try{a.startActivity(new Intent().setClassName("com.yagay.ydouyin",AnalyzerExportActivity.class.getName()).putExtra(AnalyzerExportActivity.EXTRA,completed));}
        catch(RuntimeException e){Toast.makeText(a,"无法打开 YDouyin 导出页面",Toast.LENGTH_LONG).show();}
    }
}

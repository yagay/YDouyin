package com.yagay.ydouyin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Build;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.zip.*;

/** Explicit user-reviewed export. No network upload, no exported writer or arbitrary file paths. */
public final class DiagnosticExportActivity extends Activity {
    private static final String FEATURES="com.yagay.ydouyin.DIAG_FEATURES";
    private static final String HOST="com.yagay.ydouyin.DIAG_HOST";
    private static final String ANALYZER="com.yagay.ydouyin.DIAG_ANALYZER";
    private static final int MAX_FEATURES=32_000,MAX_HOST=100_000,MAX_ANALYZER=100_000,MAX_ROOT=100_000,MAX_CATALOG=256_000;
    private static final int SAVE=120;
    private final Map<String,String> sections=new LinkedHashMap<>();
    private TextView preview,notice;
    private Button save,root;
    private boolean collecting;
    static void open(Activity activity){
        activity.startActivity(new Intent().setClassName("com.yagay.ydouyin","com.yagay.ydouyin.DiagnosticExportActivity"));
    }
    static void openHost(Activity activity,String features,String host,String analyzer){
        Intent intent=new Intent().setClassName("com.yagay.ydouyin","com.yagay.ydouyin.DiagnosticExportActivity");
        intent.putExtra(FEATURES,bounded(features,MAX_FEATURES));intent.putExtra(HOST,bounded(host,MAX_HOST));intent.putExtra(ANALYZER,bounded(analyzer,MAX_ANALYZER));
        activity.startActivity(intent);
    }
    private static String bounded(String value,int cap){
        if(value==null)return "";
        return value.length()<=cap?value:value.substring(0,cap-30)+"\n[truncated at export limit]\n";
    }
    private String external(String key,int cap){
        try{String s=getIntent().getStringExtra(key);return s!=null&&s.length()<=cap?s:"";}
        catch(RuntimeException invalid){return "";}
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        var local=getSharedPreferences("ydouyin_ui",MODE_PRIVATE);var t=new UiTheme(this,local);
        var shell=t.column();shell.setBackgroundColor(t.page);int pad=t.dp(16);
        shell.setOnApplyWindowInsetsListener((v,insets)->{var safe=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());v.setPadding(pad+safe.left,pad+safe.top,pad+safe.right,pad+safe.bottom);return insets;});
        shell.addView(t.label("导出完整诊断日志",24,t.text,true));
        notice=t.label("报告仅在设备上生成，保存前请检查内容。独立 App 与宿主运行证据分开记录。",13,t.secondary,false);shell.addView(notice);
        save=new Button(this);save.setText("保存诊断 ZIP");save.setOnClickListener(v->pick());shell.addView(save);
        root=new Button(this);root.setText("完整采集 / Root 日志");root.setOnClickListener(v->confirmRoot());shell.addView(root);
        var scroll=new ScrollView(this);preview=t.label("",12,t.text,false);preview.setTextIsSelectable(true);scroll.addView(preview);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(shell);
        try{getWindow().setDecorFitsSystemWindows(false);}catch(RuntimeException|LinkageError ignored){}
        collect();render();
        collectLocal();
    }
    private void collect(){
        String version="unknown",hostVersion="not installed";
        try{var p=getPackageManager().getPackageInfo(getPackageName(),0);version=p.versionName+" ("+p.getLongVersionCode()+")";}catch(Exception ignored){}
        try{var p=getPackageManager().getPackageInfo(Options.TARGET,0);hostVersion=p.versionName+" ("+p.getLongVersionCode()+")";}catch(Exception ignored){}
        var app=(YDouyinApp)getApplication();
        SharedPreferences preferences=null;String bridge="disconnected";
        try{
            var service=app.service();
            if(service!=null){bridge="API "+service.apiVersion()+" scope="+service.hasScope(Options.TARGET);if(service.apiVersion()>=102)preferences=service.preferences(Options.GROUP);}
        }catch(RuntimeException|LinkageError error){bridge="service error "+error.getClass().getSimpleName();}
        String host=external(HOST,MAX_HOST),features=external(FEATURES,MAX_FEATURES),analysis=external(ANALYZER,MAX_ANALYZER);
        boolean supplied=!host.isEmpty();
        sections.put("REPORT.txt","YDouyin diagnostics v2\nCaptured="+java.time.Instant.now()+"\nModule="+version+"\nHost="+hostVersion+"\nAndroid API="+Build.VERSION.SDK_INT+"\nFramework="+bridge+"\nHost snapshot="+(supplied?"supplied by another activity; not authenticated, check content":"not available; export from host menu or supplement Root log")+
            "\nConfiguration and registered/called hooks are not proof of effect. Main-process host coverage only. Recent events are bounded; old events may have expired. No raw user text settings.\n");
        try{sections.put("FEATURES.txt",bounded(DiagnosticFeatures.report(preferences,null),MAX_CATALOG));}
        catch(RuntimeException|LinkageError error){sections.put("FEATURES.txt","Catalog unavailable: "+error.getClass().getSimpleName());}
        sections.put("FEATURE_MANIFEST.json",DiagnosticFeatures.manifest());
        sections.put("device.txt","Module="+version+"\nHost="+hostVersion+"\nAndroid="+Build.VERSION.RELEASE+" API="+Build.VERSION.SDK_INT+"\nDevice="+Build.MANUFACTURER+" "+Build.MODEL+"\nFramework="+bridge);
        var origins=new StringBuilder();for(var item:SettingsCatalog.all()){origins.append(item.key()).append('=').append(preferences==null?"unavailable":preferences.contains(item.key())?"saved":"default").append('\n');}sections.put("settings-origin.txt",origins.toString());
        sections.put("root/status.txt","Root collection not requested yet");
        sections.put("APP_EVENTS.txt",bounded(DiagnosticEvents.snapshot(),MAX_ROOT));
        String startup=StartupDiagnostics.lastReport();if(!startup.isEmpty())sections.put("STARTUP.txt",bounded(startup,MAX_FEATURES));else if(app.bridgeFailure()!=null)sections.put("STARTUP.txt",bounded(app.bridgeFailure(),MAX_FEATURES));
        if(supplied){sections.put("HOST_FEATURES.txt",features);sections.put("HOST_RUNTIME.txt",host);sections.put("NATIVE_ANALYZER.txt",analysis);}
        else {String saved=RuntimeEvidenceProvider.raw(this);sections.put("HOST_RUNTIME.txt",saved==null?"No authenticated host evidence yet. Open YDouyin settings from Douyin long-press menu to transfer the snapshot.":"Last transferred host evidence (not live):\n"+saved);}
    }
    private void collectLocal(){
        collecting=true;render();new Thread(()->{var logs=ProcessDiagnostics.collect(this);runOnUiThread(()->{if(isFinishing()||isDestroyed())return;sections.putAll(logs);collecting=false;render();var p=getSharedPreferences("diagnostic_export",MODE_PRIVATE);if(p.getBoolean("auto_root",false))collectRoot();else if(!p.contains("auto_root"))confirmRoot();});},"YDouyin-log-collect").start();
    }
    private void render(){
        StringBuilder text=new StringBuilder();
        sections.forEach((name,body)->text.append("\n--- ").append(name).append(" ---\n").append(bounded(body,16000)).append('\n'));
        preview.setText(text.toString());save.setEnabled(!collecting);root.setEnabled(!collecting);
    }
    private void confirmRoot(){
        new AlertDialog.Builder(this).setTitle("补充模块专用日志")
            .setMessage("完整导出读取模块专用日志、抖音主进程状态、匹配模块的框架记录及限定的异常堆栈。不会读取账号或整机日志。以后打开导出页自动采集；可以改回基础导出。")
            .setNegativeButton("仅基础导出",(d,w)->{getSharedPreferences("diagnostic_export",MODE_PRIVATE).edit().putBoolean("auto_root",false).apply();}).setPositiveButton("完整采集",(d,w)->{getSharedPreferences("diagnostic_export",MODE_PRIVATE).edit().putBoolean("auto_root",true).apply();collectRoot();}).show();
    }
    private void collectRoot(){
        if(collecting)return;collecting=true;render();notice.setText("正在读取模块专用日志…");
        new Thread(()->{
            var disk=ProcessDiagnostics.collectHostRoot(this);
            if("ROOT GRANTED".equals(disk.get("root/status.txt"))){disk.put("logcat/module.txt",readRoot());disk.putAll(HostDiagnosticCollector.collect(this));}
            runOnUiThread(()->{if(isFinishing()||isDestroyed())return;sections.putAll(disk);if(disk.containsKey("features/host-root.txt"))sections.put("HOST_RUNTIME.txt","Historical root snapshot (not live):\n"+disk.get("features/host-root.txt"));collecting=false;notice.setText("完整采集结束，请检查报告后保存。缺失来源会在 status/ 中说明。");render();});
        },"YDouyin-DiagnosticRoot").start();
    }
    private static String readRoot(){
        java.lang.Process process=null;Thread reader=null;
        final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try{
            // Constant command and constant tag; no caller-supplied shell text.
            process=new ProcessBuilder("su","-c","logcat -d -t 1500 -v threadtime -s YDouyinEvidence:I '*:S'").redirectErrorStream(true).start();
            final java.lang.Process p=process;
            reader=new Thread(()->{try(InputStream in=p.getInputStream()){
                byte[] buf=new byte[4096];for(int n;(n=in.read(buf))!=-1;){synchronized(bytes){int remaining=MAX_ROOT-bytes.size();if(remaining<=0)break;bytes.write(buf,0,Math.min(n,remaining));}}
            }catch(IOException ignored){}},"YDouyin-DiagnosticReader");reader.setDaemon(true);reader.start();
            boolean done=process.waitFor(12,TimeUnit.SECONDS);
            if(!done)process.destroyForcibly();
            reader.join(1200);
            String raw;synchronized(bytes){raw=bytes.toString(StandardCharsets.UTF_8.name());}
            StringBuilder safe=new StringBuilder("Root logcat, YDouyinEvidence tag only; recent buffered records, not authenticated.\n");
            if(!done)safe.append("Root request or logcat timed out.\n");else if(process.exitValue()!=0)safe.append("Root command failed, exit=").append(process.exitValue()).append('\n');
            for(String line:raw.split("\\R"))if(line.contains("YDouyinEvidence:"))safe.append(line).append('\n');
            if(bytes.size()>=MAX_ROOT)safe.append("[truncated]\n");
            return bounded(safe.toString(),MAX_ROOT);
        }catch(Exception|LinkageError failure){return "Root collection unavailable: "+failure.getClass().getSimpleName();}
        finally{if(process!=null&&process.isAlive())process.destroyForcibly();if(reader!=null&&reader.isAlive())reader.interrupt();}
    }
    private void pick(){
        if(collecting)return;
        String date=new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date());
        try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE,"YDouyin-diagnostic-"+date+".zip"),SAVE);}
        catch(RuntimeException error){Toast.makeText(this,"无法打开文件选择器",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=SAVE||result!=RESULT_OK||data==null||data.getData()==null)return;
        var copy=new LinkedHashMap<>(sections);var uri=data.getData();save.setEnabled(false);
        new Thread(()->{
            boolean ok=false;
            try(OutputStream stream=getContentResolver().openOutputStream(uri,"wt")){
                if(stream==null)throw new IOException();
                com.yagay.common.ReportZip.writeTree(stream,copy);ok=true;
            }catch(IOException|RuntimeException ignored){}
            final boolean success=ok;
            runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){save.setEnabled(true);Toast.makeText(this,success?"诊断 ZIP 已保存":"保存失败，请重新选择文件",Toast.LENGTH_LONG).show();}});
        },"YDouyin-DiagnosticZip").start();
    }
}

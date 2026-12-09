package com.yagay.ydouyin;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.util.ArrayDeque;

/** Bounded process-local diagnostics: never includes content, tokens, URLs or exception messages. */
final class HookDiagnostics {
    private static final int MAX=1000;
    private static final ArrayDeque<String> EVENTS=new ArrayDeque<>();
    static synchronized void record(int priority,String text) {
        ProcessDiagnostics.record(priority,text,null);
        if(EVENTS.size()>=MAX)EVENTS.removeFirst();
        EVENTS.addLast(java.time.Instant.now()+" ["+priority+"] "+(text.length()>1000?text.substring(0,1000):text));
        // Root fallback accepts only explicitly structured, fixed-format evidence.
        if(text.matches("(?:HOOK (?:registered|first-call|error|fuse|released) [A-Za-z0-9_./#-]+(?: [A-Za-z0-9_.$-]+)?|HOST (?:init|ready|disabled|preferences-unavailable))"))DiagnosticEvents.record(text);
    }
    static void log(XposedInterface module,int priority,String tag,String text){record(priority,text);module.log(priority,tag,text);}
    static void log(XposedInterface module,int priority,String tag,String text,Throwable error){record(priority,text+" ["+error.getClass().getSimpleName()+"]");ProcessDiagnostics.record(priority,text,error);module.log(priority,tag,text,error);}
    static String report(Activity a){
        String build="unknown";try{build=Long.toString(a.getPackageManager().getPackageInfo(Options.TARGET,0).getLongVersionCode());}catch(Exception ignored){}
        String events; synchronized(HookDiagnostics.class){events=String.join("\n",EVENTS);}
        return "YDouyin host runtime diagnostics\nHost build="+build+"\nAndroid API="+Build.VERSION.SDK_INT+"\nProcess-local recent events (max "+MAX+")\n"+HookRegistry.summary()+GuardedHook.summary()+RuntimeGuard.summary()+QualityAudit.summary()+PlaybackSession.mediaSummary(a)+events+HostResources.summary()+HostDexSearch.summary()+HostEvents.summary()+MediaTasks.summary()+NativeObservations.summary()+DiagnosticFeedCounts.summary()+DynamicCleanupRules.summary()+CleanupStructureEvidence.summary()+nativeCleanupRoutes()+"\n"+DiagnosticEvents.snapshot();
    }
    static void export(Activity a,android.content.SharedPreferences prefs){
        try{
            HostRuntimeSnapshot.flush(a);
            String runtime=report(a);
            String features=DiagnosticFeatures.report(prefs,HookRegistry.observations());
            String analysis=RuntimeAnalyzer.diagnosticSnapshot();
            DiagnosticExportActivity.openHost(a,features,runtime,analysis);
        }catch(RuntimeException|LinkageError failure){
            android.widget.Toast.makeText(a,"无法打开完整诊断导出："+failure.getClass().getSimpleName(),android.widget.Toast.LENGTH_LONG).show();
        }
    }
    static void share(Activity a){export(a,null);}
    private static String nativeCleanupRoutes(){
        var routes=HookRegistry.observations();
        var out=new StringBuilder("\nNative cleanup route registration/entry evidence (not verified UI effect)\n");
        for(String name:java.util.List.of("NativeModuleCleanup-discover","NativeModuleCleanup-visibility",
            "NativeShareCleanup-SHARE_ACTION","NativeShareCleanup-SHARE_CHANNEL",
            "NativeSidebarCleanup-discover","NativeSidebarCleanup-visible","NativeAnchorCleanup-provider",
            "NativePageContracts-search","NativePageContracts-profile","NativePageContracts-comment",
            "NativePageContracts-im","NativePageContracts-live","NativeSearchCardCleanup-setData",
            "NativeSearchCardCleanup-setDataAfterLoadMore","NativeSearchCardCleanup-setDataAfterLoadLatest")){
            out.append(name).append(": ").append(routes.apply(name)).append('\n');
        }
        return out.toString();
    }
}

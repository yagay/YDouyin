package com.yagay.ydouyin;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.util.ArrayDeque;

/** Bounded process-local diagnostics: never includes content, tokens, URLs or exception messages. */
final class HookDiagnostics {
    private static final int MAX=400;
    private static final ArrayDeque<String> EVENTS=new ArrayDeque<>();
    static synchronized void record(int priority,String text) {
        if(EVENTS.size()>=MAX)EVENTS.removeFirst();
        EVENTS.addLast(java.time.Instant.now()+" ["+priority+"] "+text);
    }
    static void log(XposedInterface module,int priority,String tag,String text){record(priority,text);module.log(priority,tag,text);}
    static void log(XposedInterface module,int priority,String tag,String text,Throwable error){record(priority,text+" ["+error.getClass().getSimpleName()+"]");module.log(priority,tag,text,error);}
    static String report(Activity a){
        String build="unknown";try{build=Long.toString(a.getPackageManager().getPackageInfo(Options.TARGET,0).getLongVersionCode());}catch(Exception ignored){}
        String events; synchronized(HookDiagnostics.class){events=String.join("\n",EVENTS);}
        return "YDouyin 1.0.0-analyzer\nHost build="+build+"\nAndroid API="+Build.VERSION.SDK_INT+"\nProcess-local recent events (max "+MAX+")\n"+events+GuardedHook.summary()+RuntimeGuard.summary()+QualityAudit.summary()+HookRegistry.summary()+HostResources.summary()+HostDexSearch.summary()+HostEvents.summary()+MediaTasks.summary()+NativeObservations.summary();
    }
    static void share(Activity a){a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,report(a)),"导出 YDouyin Hook 诊断"));}
}

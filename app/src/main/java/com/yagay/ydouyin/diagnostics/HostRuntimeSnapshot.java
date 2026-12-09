package com.yagay.ydouyin;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;

/** Event-driven private host snapshot, no periodic task, network transfer or exported writer. */
final class HostRuntimeSnapshot implements Application.ActivityLifecycleCallbacks{
    private static volatile HostRuntimeSnapshot installed;
    private final Application application;
    private final SharedPreferences preferences;
    private final long build;
    private final AtomicLong last=new AtomicLong(-10_000);
    private final java.util.concurrent.ExecutorService writer=java.util.concurrent.Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"YDouyin-runtime-evidence");t.setDaemon(true);return t;});
    private HostRuntimeSnapshot(Application a,SharedPreferences p,long build){application=a;preferences=p;this.build=build;}
    static void install(Application a,SharedPreferences p,long build){
        if(p==null)return;
        var snapshot=new HostRuntimeSnapshot(a,p,build);
        installed=snapshot;
        a.registerActivityLifecycleCallbacks(snapshot);
        HostResources.own("runtime-evidence-snapshot",()->{installed=null;a.unregisterActivityLifecycleCallbacks(snapshot);snapshot.writer.shutdownNow();});
    }
    static void flush(Activity a){var snapshot=installed;if(snapshot!=null&&HostResources.active()&&a.getApplication()==snapshot.application){snapshot.write(true);}}
    static void checkpoint(){var s=installed;if(s!=null)s.enqueue(false);}
    private void enqueue(boolean transfer){if(!HostResources.active())return;try{writer.execute(()->write(transfer));}catch(java.util.concurrent.RejectedExecutionException ignored){}}
    private void capture(){
        long now=SystemClock.elapsedRealtime(),previous=last.get();
        if(now-previous<1000||!last.compareAndSet(previous,now))return;
        enqueue(false);
    }
    private synchronized void write(boolean transfer){
            if(!HostResources.active())return;
            FileOutputStream out=null;AtomicFile file=null;
            try{
                String data=com.yagay.hook.CommonRuntimeSnapshot.encode(Options.TARGET,build,System.currentTimeMillis(),DiagnosticFeatures.runtimeRows(preferences));
                file=new AtomicFile(new File(application.getFilesDir(),"ycommon-runtime-v1.txt"));
                out=file.startWrite();out.write(data.getBytes(StandardCharsets.UTF_8));file.finishWrite(out);out=null;
                try{File[] dirs=application.getExternalMediaDirs();if(dirs.length>0&&dirs[0]!=null){File dir=new File(dirs[0],"YDouyin");if(dir.isDirectory()||dir.mkdirs()){AtomicFile mirror=new AtomicFile(new File(dir,"ycommon-runtime-v1.txt"));FileOutputStream stream=null;try{stream=mirror.startWrite();stream.write(data.getBytes(StandardCharsets.UTF_8));mirror.finishWrite(stream);stream=null;HookDiagnostics.record(4,"HOST runtime snapshot media mirror written");}finally{if(stream!=null)mirror.failWrite(stream);}}}}catch(Exception|LinkageError e){ProcessDiagnostics.record(5,"Runtime evidence media mirror unavailable",e);}
                HookDiagnostics.record(4,"HOST runtime snapshot written bytes="+data.getBytes(StandardCharsets.UTF_8).length);
                if(transfer){boolean ok=RuntimeEvidenceProvider.publish(application,data);DiagnosticEvents.record("HOST runtime evidence transfer accepted="+ok);}
            }catch(Exception|LinkageError e){if(file!=null&&out!=null)file.failWrite(out);HookDiagnostics.record(5,"Runtime snapshot unavailable "+e.getClass().getSimpleName());ProcessDiagnostics.record(5,"Runtime snapshot write failed",e);}
    }
    public void onActivityResumed(Activity a){capture();}
    public void onActivityPaused(Activity a){capture();}
    public void onActivityCreated(Activity a,Bundle b){}
    public void onActivityStarted(Activity a){}
    public void onActivityStopped(Activity a){}
    public void onActivitySaveInstanceState(Activity a,Bundle b){}
    public void onActivityDestroyed(Activity a){}
}

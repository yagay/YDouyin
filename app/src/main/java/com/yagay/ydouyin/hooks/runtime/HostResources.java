package com.yagay.ydouyin;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import java.util.ArrayList;
import com.yagay.hook.OwnedResources;
import java.util.WeakHashMap;

/** Host-process ownership; terminal stop is deliberately NOT code reload. */
final class HostResources {
    private static final OwnedResources OWNED=new OwnedResources();
    private static final WeakHashMap<View,Boolean> VIEWS=new WeakHashMap<>();
    private static final WeakHashMap<AlertDialog,Boolean> DIALOGS=new WeakHashMap<>();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final java.util.concurrent.atomic.AtomicInteger RELEASE_FAILURES=new java.util.concurrent.atomic.AtomicInteger();
    static void releaseFailed(String owner,Throwable error){RELEASE_FAILURES.incrementAndGet();HookDiagnostics.record(5,"资源释放失败: "+owner+" ["+error.getClass().getSimpleName()+"]");}
    static boolean active(){return OWNED.active();}
    static void own(String name,Runnable release){OWNED.own(name,release);}
    static void forget(String name){OWNED.forget(name);}
    static void view(View view){
        if(Looper.myLooper()!=Looper.getMainLooper())return;
        if(!active()){remove(view);return;}VIEWS.put(view,Boolean.TRUE);
    }
    static void dialog(AlertDialog dialog){
        if(Looper.myLooper()!=Looper.getMainLooper()||!active())throw new IllegalStateException("dialog owner inactive");
        DIALOGS.put(dialog,Boolean.TRUE);
        dialog.setOnDismissListener(d->DIALOGS.remove(dialog));
    }
    private static void remove(View v){
        if(v.getParent() instanceof ViewGroup group)group.removeView(v);
    }
    static void post(Runnable task){if(active())MAIN.post(()->{if(active())try{task.run();}catch(RuntimeException|LinkageError e){HookDiagnostics.record(5,"owned UI callback failed: "+e.getClass().getSimpleName());}});}
    static void confirmStop(Activity a){new ManagedDialog(a).setTitle("本次进程停用 YDouyin")
            .setMessage("卸载本模块已注册的 Hook、监听和定时任务，并尝试恢复界面。已开始的媒体任务允许结束；抖音原有下载不取消。不是热更新，重新打开抖音进程才能重新启用。")
            .setNegativeButton("取消",null).setPositiveButton("停用",(d,w)->{boolean ok=stop();Toast.makeText(a,ok?"已请求释放运行资源，请重启抖音后重新启用":"部分资源释放失败，请重启抖音",Toast.LENGTH_LONG).show();}).show();}
    static boolean stop(){
        if(Looper.myLooper()!=Looper.getMainLooper())throw new IllegalStateException("main thread required");
        var releases=OWNED.beginStop();
        if(releases==null)return false;
        MAIN.removeCallbacksAndMessages(null);PlaybackPulse.clear();
        boolean ok=HookRegistry.close();
        if(!OwnedResources.release(releases,HostResources::releaseFailed))ok=false;
        for(AlertDialog dialog:new ArrayList<>(DIALOGS.keySet()))try{if(dialog!=null)dialog.dismiss();}catch(RuntimeException|LinkageError e){ok=false;releaseFailed("dialog",e);}
        DIALOGS.clear();
        try{MenuCleanup.closeAll();}catch(RuntimeException|LinkageError e){ok=false;}
        for(View v:new ArrayList<>(VIEWS.keySet()))try{if(v!=null)remove(v);}catch(RuntimeException|LinkageError e){ok=false;}
        VIEWS.clear();HostAdapters.clear();AwemeAdapter.clear();ok=ok&&RELEASE_FAILURES.get()==0;HookDiagnostics.record(4,"terminal host stop: release requested, ok="+ok+"; generation resources released");ProcessDiagnostics.close();return ok;
    }
    static String summary(){return "\nHost resources: active="+active()+" owners="+OWNED.names()+" releaseFailures="+RELEASE_FAILURES.get()+"\n";}
}

package com.yagay.ydouyin;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.Toast;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;
import java.util.LinkedHashMap;

/** Bounded work lanes plus per-task lifecycle, pending cancellation and diagnostics. */
final class MediaTasks {
    private static final LinkedHashMap<String,ThreadPoolExecutor> POOLS=new LinkedHashMap<>();
    private static final LinkedHashMap<Long,Ticket> JOBS=new LinkedHashMap<>();
    private static long sequence;
    private static final ThreadLocal<Ticket> CURRENT=new ThreadLocal<>();
    static void checkpoint(){Ticket t=CURRENT.get();if(t!=null)t.job.checkpoint();}
    static void beginCommit(){Ticket t=CURRENT.get();if(t!=null)t.job.beginCommit();}
    static void progress(long done,long total,String unit){Ticket t=CURRENT.get();if(t!=null)t.job.progress(done,total,unit);}
    static void success(){Ticket t=CURRENT.get();if(t!=null)t.success=true;}
    static void error(){Ticket t=CURRENT.get();if(t!=null)t.reportedError=true;}
    static boolean cancelled(){Ticket t=CURRENT.get();return t!=null&&t.job.snapshot().cancelRequested();}
    private static final LongAdder accepted=new LongAdder(),rejected=new LongAdder(),failed=new LongAdder(),finished=new LongAdder(),discarded=new LongAdder();
    private static final class Ticket implements Runnable {
        final long id;final String lane;final ThreadPoolExecutor pool;final MediaJob job;final android.content.Context journalContext;final String journalId;boolean success,reportedError;
        private Runnable action,onCancelled;
        Ticket(long id,String lane,ThreadPoolExecutor pool,Runnable action,Runnable onCancelled,boolean cooperative,android.content.Context journalContext,String journalId){this.journalContext=journalContext;this.journalId=journalId;this.job=new MediaJob(cooperative);this.id=id;this.lane=lane;this.pool=pool;this.action=action;this.onCancelled=onCancelled;}
        public void run(){
            if(!HostResources.active()){cancel(false);return;}
            if(!job.start())return;
            journal("RUNNING");
            boolean error=false;CURRENT.set(this);
            try{action.run();}catch(CancellationException e){if(!job.snapshot().cancelRequested()){error=true;failed.increment();}}catch(RuntimeException|LinkageError e){error=true;failed.increment();HookDiagnostics.record(5,"媒体任务异常: "+e.getClass().getSimpleName());}
            finally{CURRENT.remove();job.finish(error||reportedError,success);journal(job.state().name());action=null;onCancelled=null;finished.increment();trim();}
        }
        boolean cancel(boolean notify){
            if(!job.cancel())return false;
            pool.remove(this);discarded.increment();Runnable callback=onCancelled;action=null;onCancelled=null;
            if(notify){journal("CANCELLED");if(callback!=null)HostResources.post(callback);}trim();return true;
        }
        void reject(){job.reject();journal("REJECTED");action=null;onCancelled=null;trim();}
        void journal(String state){if(journalId==null||!HostResources.active())return;try{LocalDataStore.updateMediaRecord(journalContext,journalId,state);}catch(RuntimeException e){HookDiagnostics.record(5,"媒体记录状态写入失败");}}
        boolean cancelOrRequest(){if(cancel(true))return true;return job.requestCancel();}
        String title(){var snapshot=job.snapshot();String progress=snapshot.done()>0||snapshot.total()>0?" · "+snapshot.done()+(snapshot.total()>0?"/"+snapshot.total():"")+" "+snapshot.unit()+(snapshot.total()>0?" ("+Math.min(100,Math.round(100.0*snapshot.done()/snapshot.total()))+"%)":""):"";return "#"+id+" · "+lane+" · "+(snapshot.cancelRequested()&&snapshot.state()==MediaJob.State.RUNNING?"取消请求中":switch(snapshot.state()){
            case QUEUED->"排队中";case RUNNING->"运行中";case RETURNED->"已返回（不代表媒体成功）";case SUCCESS->"成功";case ERROR->"异常";case CANCELLED->"已取消";case REJECTED->"已拒绝";})+progress;}
    }
    private static synchronized void trim(){if(JOBS.size()>100){var it=JOBS.values().iterator();while(JOBS.size()>100&&it.hasNext())if(it.next().job.terminal())it.remove();}}
    private static synchronized ExecutorService create(String name,int count){
        var pool=new ThreadPoolExecutor(count,count,30,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(16),r->{Thread t=new Thread(r,"YDouyin-"+name);t.setDaemon(true);return t;},new ThreadPoolExecutor.AbortPolicy());
        pool.allowCoreThreadTimeOut(true);POOLS.put(name,pool);
        HostResources.own("media/"+name,()->{var pending=new java.util.ArrayList<Runnable>();pool.getQueue().drainTo(pending);for(Runnable r:pending)if(r instanceof Ticket t)t.cancel(false);pool.shutdown();});return pool;
    }
    private static final class Codec {static final ExecutorService POOL=create("codec",2);}
    private static final class Transfer {static final ExecutorService POOL=create("transfer",1);}
    private static final class Retry {static final ExecutorService POOL=create("retry",1);}
    private static final class Hash {static final ExecutorService POOL=create("hash",1);}
    static ExecutorService codec(){return Codec.POOL;}
    static ExecutorService transfer(){return Transfer.POOL;}
    static ExecutorService retry(){return Retry.POOL;}
    static ExecutorService hash(){return Hash.POOL;}
    static boolean submit(Activity owner,ExecutorService pool,Runnable task){return submit(owner,pool,task,()->{});}
    static boolean submit(Activity owner,ExecutorService pool,Runnable task,Runnable onRejected){return submit(owner,pool,task,onRejected,false,null);}
    static boolean submitCancellable(Activity owner,ExecutorService pool,Runnable task){return submit(owner,pool,task,()->{},true,null);}
    static boolean submitCancellable(Activity owner,ExecutorService pool,Runnable task,Runnable onRejected){return submit(owner,pool,task,onRejected,true,null);}
    static boolean submitLocal(Activity owner,ExecutorService pool,LocalMediaRequest request,Runnable task){return submit(owner,pool,task,()->{},true,request);}
    private static boolean submit(Activity owner,ExecutorService pool,Runnable task,Runnable onRejected,boolean cooperative,LocalMediaRequest request){
        Ticket ticket=null;
        try{
            if(!HostResources.active()||!(pool instanceof ThreadPoolExecutor executor))throw new RejectedExecutionException("module stopped or unknown lane");
            String journalId=null;android.content.Context journalContext=null;
            if(request!=null){journalId=java.util.UUID.randomUUID().toString();journalContext=owner.getApplicationContext();try{LocalDataStore.addMediaRecord(journalContext,journalId,request);}catch(RuntimeException e){HookDiagnostics.record(5,"媒体持久记录建立失败");Toast.makeText(owner,"无法建立持久任务记录，未开始转换",Toast.LENGTH_SHORT).show();return false;}}
            synchronized(MediaTasks.class){String lane=POOLS.entrySet().stream().filter(e->e.getValue()==executor).map(java.util.Map.Entry::getKey).findFirst().orElseThrow(()->new RejectedExecutionException("unknown lane"));ticket=new Ticket(++sequence,lane,executor,task,onRejected,cooperative,journalContext,journalId);JOBS.put(ticket.id,ticket);}
            executor.execute(ticket);accepted.increment();return true;
        }catch(RejectedExecutionException e){if(ticket!=null)ticket.reject();rejected.increment();onRejected.run();if(HostResources.active())Toast.makeText(owner,"媒体任务队列已满，请稍后再试",Toast.LENGTH_SHORT).show();return false;}
    }
    static void show(Activity a){
        java.util.ArrayList<Ticket> snapshot;synchronized(MediaTasks.class){snapshot=new java.util.ArrayList<>(JOBS.values());}java.util.Collections.reverse(snapshot);
        var b=new ManagedDialog(a).setTitle("媒体任务 · 当前进程").setNegativeButton("关闭",null).setNeutralButton("刷新",(d,w)->show(a)).setPositiveButton("历史 / 恢复",(d,w)->showJournal(a));
        if(snapshot.isEmpty())b.setMessage("暂无模块任务。系统下载请在下载管理查看。");
        else b.setItems(snapshot.stream().map(Ticket::title).toArray(String[]::new),(d,i)->{Ticket t=snapshot.get(i);if(t.job.snapshot().cancellable())new ManagedDialog(a).setTitle(t.title()).setMessage("取消任务？支持协作取消的本地任务会在下一个安全检查点停止，并清理未提交的输出。网络上传和批量下载提交开始后不可取消。").setNegativeButton("返回",(x,y)->show(a)).setPositiveButton("取消任务",(x,y)->{Toast.makeText(a,t.cancelOrRequest()?"已提交取消请求":"任务已进入提交阶段或已结束",Toast.LENGTH_SHORT).show();show(a);}).show();else show(a);});b.show();
    }
    private static void showJournal(Activity a){
        java.util.ArrayList<LocalDataStore.MediaRecord> rows;
        try{rows=LocalDataStore.mediaRecords(a);}catch(RuntimeException e){Toast.makeText(a,"媒体历史不可读取",Toast.LENGTH_SHORT).show();return;}
        java.util.HashSet<String> live=new java.util.HashSet<>();synchronized(MediaTasks.class){for(Ticket t:JOBS.values())if(t.journalId!=null&&!t.job.terminal())live.add(t.journalId);}
        var b=new ManagedDialog(a).setTitle("本地转换历史 / 恢复").setNegativeButton("返回",(d,w)->show(a));
        if(rows.isEmpty())b.setMessage("暂无持久转换任务。WebDAV 凭据及网络任务不保存、不自动重放。");
        else b.setItems(rows.stream().map(r->r.request().label()+" · "+(live.contains(r.id())?"当前进程任务":switch(r.state()){case "QUEUED","RUNNING"->"上次未确认，可重新提交";case "SUCCESS"->"成功";case "RESUBMITTED"->"已重新提交";case "ERROR","REJECTED"->"失败";case "CANCELLED"->"取消";default->r.state();})).toArray(String[]::new),(d,i)->{
            var row=rows.get(i);if(live.contains(row.id())){Toast.makeText(a,"请在当前任务列表操作",Toast.LENGTH_SHORT).show();return;}
            var actions=new ManagedDialog(a).setTitle(row.request().label()).setMessage("恢复会从原下载文件重新开始。若上次已生成文件但未记账，可能生成第二份文件；不会覆盖原文件。")
                .setNegativeButton("返回",(x,w)->showJournal(a)).setNeutralButton("删除记录",(x,w)->{try{LocalDataStore.deleteMediaRecord(a,row.id());}catch(RuntimeException e){Toast.makeText(a,"删除失败",Toast.LENGTH_SHORT).show();}showJournal(a);});
            if(!row.state().equals("SUCCESS")&&!row.state().equals("RESUBMITTED"))actions.setPositiveButton("重新提交",(x,w)->{if(replay(a,row.request())){try{LocalDataStore.updateMediaRecord(a,row.id(),"RESUBMITTED");}catch(RuntimeException e){HookDiagnostics.record(5,"原恢复记录状态更新失败");}show(a);}else showJournal(a);});actions.show();
        });b.show();
    }
    private static boolean replay(Activity a,LocalMediaRequest request){
        var dm=a.getSystemService(android.app.DownloadManager.class);if(dm==null)return false;
        try{var known=LocalDataStore.downloadIds(a);for(long id:new long[]{request.first(),request.second()}){if(id==0)continue;if(!known.contains(id))throw new java.io.IOException();try(var fd=dm.openDownloadedFile(id)){if(fd==null||fd.getStatSize()<=0)throw new java.io.IOException();}}}
        catch(java.io.IOException|RuntimeException e){Toast.makeText(a,"原下载文件不可用，请重新下载",Toast.LENGTH_LONG).show();return false;}
        return switch(request.kind()){case "aac"->AudioExport.start(a,dm,request.first());case "mp3"->Mp3Export.start(a,dm,request.first());case "motion","samsung"->MotionPhotoExport.start(a,dm,request.first(),request.second(),request.kind().equals("samsung"));default->false;};
    }
    static synchronized boolean idleForReload(){return JOBS.values().stream().allMatch(t->t.job.terminal());}
    static synchronized String summary(){var b=new StringBuilder("\nMedia tasks: submitted="+accepted.sum()+" finished="+finished.sum()+" rejected="+rejected.sum()+" unexpectedErrors="+failed.sum()+" discarded="+discarded.sum()+"\n");POOLS.forEach((key,p)->b.append(key).append(": running=").append(p.getActiveCount()).append(" queued=").append(p.getQueue().size()).append("\n"));JOBS.values().stream().skip(Math.max(0,JOBS.size()-20)).forEach(t->b.append(t.title()).append('\n'));return b.toString();}
}

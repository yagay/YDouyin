package com.yagay.ydouyin;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.ByteArrayInputStream;
public final class CompletionMigrationTest {
    static int checks;
    static void check(boolean condition){checks++;if(!condition)throw new AssertionError("completion check "+checks);}
    public static void main(String[] args)throws Exception {
        var job=new MediaJob(true);check(job.start());job.progress(25,100,"B");check(job.snapshot().done()==25&&job.snapshot().total()==100);check(job.requestCancel());check(!job.snapshot().cancellable());
        try{job.beginCommit();throw new AssertionError("cancelled task committed");}catch(CancellationException expected){checks++;}job.finish(false,true);check(job.state()==MediaJob.State.CANCELLED);
        var commit=new MediaJob(true);check(commit.start());commit.beginCommit();check(!commit.requestCancel());commit.finish(false,true);check(commit.state()==MediaJob.State.SUCCESS);
        var failure=new MediaJob(true);check(failure.start());failure.finish(true,true);check(failure.state()==MediaJob.State.ERROR);
        var remote=new MediaJob();check(remote.start());check(!remote.requestCancel());remote.progress(5,-1,"B");check(remote.snapshot().total()==-1);remote.finish(false,true);check(remote.state()==MediaJob.State.SUCCESS);
        for(int i=0;i<100;i++){
            var contested=new MediaJob(true);check(contested.start());var accepted=new AtomicBoolean();Thread t=new Thread(()->accepted.set(contested.requestCancel()));t.start();boolean committed;
            try{contested.beginCommit();committed=true;}catch(CancellationException expected){committed=false;}
            t.join();check(committed!=accepted.get());contested.finish(false,committed);check(contested.state()==(committed?MediaJob.State.SUCCESS:MediaJob.State.CANCELLED));
        }
        byte[] data=new byte[131073];var last=new java.util.concurrent.atomic.AtomicLong();var in=new ByteArrayInputStream(data);
        String hash=MediaFingerprint.sha256(in,data.length,data.length,n->{if(n<=last.getAndSet(n))throw new AssertionError();});
        check(last.get()==data.length);check(hash.equals(MediaFingerprint.sha256(new ByteArrayInputStream(data),data.length,data.length)));
        try{MediaFingerprint.sha256(new ByteArrayInputStream(data),data.length,data.length,n->{throw new CancellationException();});throw new AssertionError();}catch(CancellationException expected){checks++;}
        var guard=GuardedHook.wrap("observation-test",c->c.proceed());check(GuardedHook.observation("observation-test").contains("未观察到"));guard.installed();check(GuardedHook.observation("observation-test").contains("注册=1"));guard.disable();check(GuardedHook.observation("observation-test").contains("未观察到"));
        check(new LocalMediaRequest("aac",1,0).label().equals("AAC 音轨"));check(new LocalMediaRequest("samsung",1,2).second()==2);
        for(var invalid:new Object[][]{{"mp3",0L,0L},{"mp3",1L,2L},{"motion",1L,1L},{"motion",1L,0L},{"remote",1L,0L}}){try{new LocalMediaRequest((String)invalid[0],(Long)invalid[1],(Long)invalid[2]);throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}}
        System.out.println(checks+" media cancellation, commit, progress and hook observation checks passed");
    }
}

package com.yagay.ydouyin;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import com.yagay.hook.DeadlineQueue;

/** Shared main-thread fallback scheduler; each feature keeps its own guard and cadence. */
final class PlaybackPulse {
    private record Entry(RuntimeCallbacks owner,Runnable task){}
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final DeadlineQueue<Runnable,Entry> PENDING=new DeadlineQueue<>();
    private static final Runnable TICK=PlaybackPulse::dispatch;
    static void schedule(RuntimeCallbacks owner,Runnable task,long delay){
        if(Looper.myLooper()!=Looper.getMainLooper())throw new IllegalStateException("main thread required");
        if(!owner.active())return;
        PENDING.put(task,SystemClock.uptimeMillis()+Math.max(0,delay),new Entry(owner,task),DeadlineQueue.Policy.LATEST);arm();
    }
    static void cancel(Runnable task){PENDING.cancel(task);arm();}
    static void cancelOwner(RuntimeCallbacks owner){PENDING.cancelIf(e->e.owner()==owner);arm();}
    private static void arm(){MAIN.removeCallbacks(TICK);Long due=PENDING.nextAt();if(due!=null)MAIN.postAtTime(TICK,due);}
    private static void dispatch(){
        for(var ticket:PENDING.ready(SystemClock.uptimeMillis())){
            if(!PENDING.claim(ticket))continue;
            var e=ticket.value();if(e.owner().active())e.owner().run(e.task());
        }
        arm();
    }
    static void clear(){PENDING.clear();MAIN.removeCallbacks(TICK);}
}

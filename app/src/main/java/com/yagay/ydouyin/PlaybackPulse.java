package com.yagay.ydouyin;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.*;

/** Shared main-thread fallback scheduler; each feature keeps its own guard and cadence. */
final class PlaybackPulse {
    private record Entry(RuntimeCallbacks owner,Runnable task,long due){}
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final LinkedHashMap<Runnable,Entry> PENDING=new LinkedHashMap<>();
    private static final Runnable TICK=PlaybackPulse::dispatch;
    static void schedule(RuntimeCallbacks owner,Runnable task,long delay){
        if(Looper.myLooper()!=Looper.getMainLooper())throw new IllegalStateException("main thread required");
        if(!owner.active())return;PENDING.put(task,new Entry(owner,task,SystemClock.uptimeMillis()+Math.max(0,delay)));arm();
    }
    static void cancel(Runnable task){PENDING.remove(task);arm();}
    static void cancelOwner(RuntimeCallbacks owner){PENDING.values().removeIf(e->e.owner()==owner);arm();}
    private static void arm(){MAIN.removeCallbacks(TICK);long due=Long.MAX_VALUE;for(var e:PENDING.values())due=Math.min(due,e.due());if(due!=Long.MAX_VALUE)MAIN.postAtTime(TICK,due);}
    private static void dispatch(){long now=SystemClock.uptimeMillis();var ready=new ArrayList<Entry>();for(var e:PENDING.values())if(e.due()<=now)ready.add(e);
        for(var e:ready){if(PENDING.get(e.task())!=e)continue;PENDING.remove(e.task());if(e.owner().active())e.owner().run(e.task());}arm();}
    static void clear(){PENDING.clear();MAIN.removeCallbacks(TICK);}
}

package com.yagay.ydouyin;
/** Elapsed-realtime foreground budget. Never counts time spent paused. */
final class WatchBudget {
    private long accumulated,started=-1;
    void resume(long now,boolean cumulative){if(started>=0)return;if(!cumulative)accumulated=0;started=now;}
    void pause(long now){if(started>=0){accumulated=LocalMediaFilter.addBytes(accumulated,Math.max(0,now-started));started=-1;}}
    void reset(long now){accumulated=0;if(started>=0)started=now;}
    long elapsed(long now){return LocalMediaFilter.addBytes(accumulated,started<0?0:Math.max(0,now-started));}
    long remaining(long now,int minutes){return minutes<=0?Long.MAX_VALUE:minutes*60000L-elapsed(now);}
}

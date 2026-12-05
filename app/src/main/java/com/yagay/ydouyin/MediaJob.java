package com.yagay.ydouyin;

/** Cooperative cancellation: a commit barrier prevents cancelling a published result. */
final class MediaJob {
    enum State { QUEUED,RUNNING,RETURNED,SUCCESS,ERROR,CANCELLED,REJECTED }
    record Snapshot(State state,boolean cancelRequested,boolean cancellable,long done,long total,String unit) {}
    private State state=State.QUEUED;
    private final boolean cooperative;
    private boolean cancelRequested,committing;
    private long done,total=-1;
    private String unit="";
    MediaJob(){this(false);}
    MediaJob(boolean cooperative){this.cooperative=cooperative;}
    synchronized boolean start(){if(state!=State.QUEUED)return false;state=State.RUNNING;return true;}
    synchronized boolean cancel(){if(state==State.QUEUED){state=State.CANCELLED;return true;}return false;}
    synchronized boolean requestCancel(){if(state!=State.RUNNING||!cooperative||committing||cancelRequested)return false;cancelRequested=true;return true;}
    synchronized void checkpoint(){if(cancelRequested)throw new java.util.concurrent.CancellationException();}
    synchronized void beginCommit(){if(state!=State.RUNNING)throw new IllegalStateException("not running");checkpoint();committing=true;}
    synchronized boolean reject(){if(state!=State.QUEUED)return false;state=State.REJECTED;return true;}
    synchronized void finish(boolean error){finish(error,false);}
    synchronized void finish(boolean error,boolean success){if(state==State.RUNNING)state=cancelRequested?State.CANCELLED:error?State.ERROR:success?State.SUCCESS:State.RETURNED;}
    synchronized void progress(long value,long maximum,String kind){if(state!=State.RUNNING)return;done=Math.max(0,value);total=maximum>0?Math.max(done,maximum):-1;unit=kind;}
    synchronized State state(){return state;}
    synchronized Snapshot snapshot(){return new Snapshot(state,cancelRequested,state==State.QUEUED||(state==State.RUNNING&&cooperative&&!committing&&!cancelRequested),done,total,unit);}
    synchronized boolean terminal(){return state!=State.QUEUED&&state!=State.RUNNING;}
}

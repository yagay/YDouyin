package com.yagay.ydouyin;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** A single owned registration. At most one repair per process; never install over an unconfirmed unhook. */
final class RepairSlot {
    interface Registration { void unhook() throws Exception; }
    interface Installer { Registration install(Runnable onFuse) throws Exception; }
    private enum State { NEW, INSTALLING, ACTIVE, QUEUED, REMOVING, DISABLED }
    private static final ConcurrentHashMap<String,RepairSlot> SLOTS = new ConcurrentHashMap<>();
    private final String name;
    private final Consumer<Runnable> scheduler;
    private final Consumer<String> reporter;
    private final Installer repair;
    private State state=State.NEW;
    private Registration registration;
    private long generation;
    private boolean attempted, earlyFuse;

    RepairSlot(String name, Consumer<Runnable> scheduler, Consumer<String> reporter, Installer repair) {
        this.name=name;this.scheduler=scheduler;this.reporter=reporter;this.repair=repair;SLOTS.put(name,this);
    }
    void start(Installer initial) {
        long token;
        synchronized(this){if(state!=State.NEW)return;state=State.INSTALLING;token=++generation;}
        install(initial,token);
    }
    private void install(Installer installer,long token){
        try{
            Registration result=installer.install(()->onFuse(token));
            if(result==null)throw new IllegalStateException("missing registration");
            boolean fused;
            synchronized(this){registration=result;state=State.ACTIVE;fused=earlyFuse;earlyFuse=false;}
            report("installed generation="+token);
            if(fused)onFuse(token);
        }catch(Exception|LinkageError e){
            synchronized(this){state=State.DISABLED;registration=null;}
            report("installation stopped: "+e.getClass().getSimpleName());
        }
    }
    private void onFuse(long token){
        synchronized(this){
            if(token!=generation)return;
            if(state==State.INSTALLING){earlyFuse=true;return;}
            if(state!=State.ACTIVE)return;
            if(attempted){state=State.DISABLED;report("repair budget exhausted; original chain only");return;}
            attempted=true;state=State.QUEUED;
        }
        try{scheduler.accept(()->recover(token));}
        catch(RuntimeException|LinkageError e){synchronized(this){if(generation==token&&state==State.QUEUED)state=State.DISABLED;}report("repair scheduling failed: "+e.getClass().getSimpleName());}
    }
    private void recover(long token){
        Registration old;
        synchronized(this){if(token!=generation||state!=State.QUEUED)return;state=State.REMOVING;old=registration;}
        try{if(old==null)throw new IllegalStateException("missing registration");old.unhook();}
        catch(Exception|LinkageError e){synchronized(this){state=State.DISABLED;}report("unhook failed; no replacement: "+e.getClass().getSimpleName());return;}
        long next;
        synchronized(this){registration=null;state=State.INSTALLING;next=++generation;}
        install(repair,next);
    }
    private void report(String message){try{reporter.accept(name+": "+message);}catch(RuntimeException|LinkageError ignored){}}
    synchronized String status(){return state+" generation="+generation+" repairAttempted="+attempted;}
    static String summary(){var out=new StringBuilder("\nManaged hook repair:\n");SLOTS.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(e->out.append(e.getKey()).append(": ").append(e.getValue().status()).append('\n'));return out.toString();}
}

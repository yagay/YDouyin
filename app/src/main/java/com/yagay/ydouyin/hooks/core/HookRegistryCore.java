package com.yagay.ydouyin;

import java.util.function.Consumer;
import com.yagay.hook.HookRepairEngine;

/** Host API adapter. Common owns registration, generation and repair lifecycle. */
final class HookRegistryCore {
    interface Handle { void unhook(); }
    interface Factory { Handle install(Runnable failed, boolean repairing) throws Exception; }
    private final HookRepairEngine engine;
    HookRegistryCore(Consumer<Runnable> scheduler,Consumer<String> reporter){
        engine=new HookRepairEngine(scheduler,reporter);
    }
    Ticket install(String key,Factory factory,boolean repair){
        return new Ticket(engine.install(key,(failed,retrying)->{
            Handle handle=java.util.Objects.requireNonNull(factory.install(failed,retrying));
            return handle::unhook;
        },repair));
    }
    static final class Ticket implements Handle {
        private final HookRepairEngine.Ticket delegate;
        Ticket(HookRepairEngine.Ticket delegate){this.delegate=delegate;}
        @Override public void unhook(){delegate.unhook();}
        String status(){return delegate.status();}
    }
    java.util.List<HookRepairEngine.Snapshot> snapshots(){return engine.snapshots();}
    boolean close(){return engine.close();}
    String summary(){return engine.summary();}
}

package com.yagay.ydouyin;

import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Executable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** All framework registrations pass through this process-local owner. */
final class HookRegistry {
    private static final java.util.concurrent.ScheduledExecutorService WORKER=Executors.newSingleThreadScheduledExecutor(r->{
        Thread t=new Thread(r,"YDouyin-RegistryRepair");t.setDaemon(true);t.setPriority(Thread.MIN_PRIORITY);return t;
    });
    private static final HookRegistryCore CORE=new HookRegistryCore(task->WORKER.schedule(task,1,TimeUnit.SECONDS),m->HookDiagnostics.record(4,m));
    private static volatile PhysicalHooks physical;
    private static XposedInterface owner;
    private static synchronized PhysicalHooks dispatcher(XposedInterface module){
        if(physical==null){owner=module;physical=new PhysicalHooks((target,hook)->{
            var handle=module.hook(target).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept(hook);
            return handle::unhook;
        });}
        if(owner!=module)throw new IllegalStateException("different module owner");
        return physical;
    }
    // Before-observers must see the real touch before a gesture consumes it. After-observers
    // execute on unwind: session capture before completion actions, cleanup after tool insertion.
    private static int priority(String name){if(name.startsWith("Analyzer/"))return -10000;return switch(name){
        case "WatchTimer-1", "HostLongPress-2", "ExtendedHooks-4", "MenuCleanup-1" -> -100;
        case "FullScreenGestures", "PlaybackSession-1", "HostLongPress-1", "ShareMediaHook-2" -> 100;
        default -> 0;
    };}
    interface Resolver { Executable resolve() throws Exception; }
    static HookRegistryCore.Handle install(XposedInterface module,Executable target,GuardedHook.Spec spec){
        return install(module,target,spec,()->verify(target),true,"signature");
    }
    // One-shot Application.attach registration has no repair; it must never run initialization twice.
    static HookRegistryCore.Handle external(XposedInterface module,Executable target,GuardedHook.Spec spec){
        return install(module,target,spec,()->target,false,"one-shot");
    }
    static HookRegistryCore.Handle resolved(XposedInterface module,Executable target,GuardedHook.Spec spec,Resolver resolver){
        return install(module,target,spec,resolver,true,"resolver");
    }
    static HookRegistryCore.Handle contract(XposedInterface module,Executable target,GuardedHook.Spec spec,Resolver resolver){
        return install(module,target,spec,resolver,true,"structural-contract");
    }
    private static HookRegistryCore.Handle install(XposedInterface module,Executable target,GuardedHook.Spec spec,Resolver resolver,boolean repair,String mode){
        String key=spec.name+" / "+target.toGenericString();
        // The template is never used as an installed guard; each generation owns a fresh fuse.
        spec.disable();
        return CORE.install(key,(failed,retrying)->{
            Executable selected=retrying?resolver.resolve():target;
            if(selected==null){HookDiagnostics.record(5,"HOOK error "+spec.name+" NoSuchMethodException");throw new NoSuchMethodException("no verified replacement");}
            if(retrying)HookDiagnostics.record(4,"repair strategy="+mode+" feature="+spec.name);
            var guard=spec.fresh(failed);
            try{
                var handle=dispatcher(module).subscribe(selected,priority(spec.name),guard);guard.installed();
                return ()->{guard.disable();handle.unhook();};
            }catch(RuntimeException|LinkageError e){HookDiagnostics.record(5,"HOOK error "+spec.name+" "+e.getClass().getSimpleName());guard.disable();throw e;}
        },repair);
    }
    private static Executable verify(Executable target)throws ReflectiveOperationException{
        Executable found=target instanceof java.lang.reflect.Method m?m.getDeclaringClass().getDeclaredMethod(m.getName(),m.getParameterTypes()):target.getDeclaringClass().getDeclaredConstructor(target.getParameterTypes());
        if(!found.equals(target))throw new NoSuchMethodException("signature changed");
        return found;
    }
    static void scan(Runnable task){if(HostResources.active())try{WORKER.execute(()->{if(HostResources.active())task.run();});}catch(java.util.concurrent.RejectedExecutionException e){if(HostResources.active())HookDiagnostics.record(5,"扫描任务拒绝");}}
    static boolean close(){boolean result=CORE.close();WORKER.shutdownNow();return result;}
    /** Capture registration state once per report; exact route matches only. */
    static java.util.function.Function<String,String> observations(){
        var routes=new java.util.HashMap<String,java.util.List<com.yagay.hook.HookRepairEngine.Snapshot>>();
        for(var snapshot:CORE.snapshots()){
            int separator=snapshot.key().indexOf(" / ");
            if(separator>0)routes.computeIfAbsent(snapshot.key().substring(0,separator),k->new java.util.ArrayList<>()).add(snapshot);
        }
        return name->{
            var result=new StringBuilder(GuardedHook.observation(name));
            var matches=routes.get(name);
            if(matches!=null&&!matches.isEmpty()){
                var counts=new java.util.EnumMap<com.yagay.hook.HookRepairEngine.Phase,Integer>(com.yagay.hook.HookRepairEngine.Phase.class);
                for(var snapshot:matches)counts.merge(snapshot.phase(),1,Integer::sum);
                result.append(" | registry=").append(counts);
            }
            return result.toString();
        };
    }
    static String summary(){return CORE.summary()+(physical==null?"":physical.summary());}
}

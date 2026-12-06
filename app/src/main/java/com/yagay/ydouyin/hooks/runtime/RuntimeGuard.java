package com.yagay.ydouyin;

/** Failure isolation for module-owned callbacks only. Do not use around host callbacks. */
final class RuntimeGuard {
    private static final java.util.concurrent.ConcurrentHashMap<String,RuntimeGuard> STATES=new java.util.concurrent.ConcurrentHashMap<>();
    private final String name;
    private final HookFuse fuse = new HookFuse(3);
    private final Runnable onOpen;
    private boolean closed;
    private long failures,calls;
    RuntimeGuard(String name, Runnable onOpen) { this.name=name; this.onOpen=onOpen; STATES.put(name,this); }
    synchronized boolean active() { return !closed && !fuse.open(); }
    synchronized long failures() { return failures; }
    synchronized long calls() { return calls; }
    synchronized void close() { closed=true; }
    static String summary(){var out=new StringBuilder("\nRuntime callback guards:\n");STATES.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(e->out.append(e.getKey()).append(": failures=").append(e.getValue().failures()).append(" active=").append(e.getValue().active()).append(" calls=").append(e.getValue().calls()).append('\n'));return out.toString();}
    synchronized void run(Runnable action) {
        if(!active()) return;
        calls++;
        if(calls==1)HookDiagnostics.record(4,"HOOK first-call "+name);
        if(com.yagay.hook.CallbackBoundary.run(action,error->{
            failures++;
            if(failures==1)HookDiagnostics.record(5,"HOOK error "+name+" "+error.getClass().getSimpleName());
            if(fuse.failure()) {
                HookDiagnostics.record(5,"HOOK fuse "+name);
                HookDiagnostics.record(5,"回调熔断: "+name+" ["+error.getClass().getSimpleName()+"]");
                try { onOpen.run(); } catch(RuntimeException | LinkageError cleanup) {
                    HookDiagnostics.record(5,"回调恢复失败: "+name+" ["+cleanup.getClass().getSimpleName()+"]");
                }
            }
        }))fuse.success();
    }
}

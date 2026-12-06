package com.yagay.ydouyin;

import com.yagay.hook.ModuleCallbackGuard;

/** Host diagnostic adapter. The shared guard owns module-only callback isolation. */
final class RuntimeGuard {
    private static final java.util.concurrent.ConcurrentHashMap<String,RuntimeGuard> STATES=new java.util.concurrent.ConcurrentHashMap<>();
    private final ModuleCallbackGuard delegate;
    RuntimeGuard(String name,Runnable onOpen){
        delegate=new ModuleCallbackGuard(3,onOpen,(event,error)->{
            switch(event){
                case FIRST_CALL -> HookDiagnostics.record(4,"HOOK first-call "+name);
                case FIRST_ERROR -> HookDiagnostics.record(5,"HOOK error "+name+" "+error.getClass().getSimpleName());
                case ISOLATED -> {
                    HookDiagnostics.record(5,"HOOK fuse "+name);
                    HookDiagnostics.record(5,"回调熔断: "+name+" ["+error.getClass().getSimpleName()+"]");
                }
                case CLEANUP_FAILED -> HookDiagnostics.record(5,"回调恢复失败: "+name+" ["+error.getClass().getSimpleName()+"]");
            }
        });
        STATES.put(name,this);
    }
    boolean active(){return delegate.active();}
    long failures(){return delegate.snapshot().failures();}
    long calls(){return delegate.snapshot().calls();}
    void close(){delegate.close();}
    void run(Runnable action){delegate.run(action);}
    static String summary(){
        var out=new StringBuilder("\nRuntime callback guards:\n");
        STATES.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(e->{
            var state=e.getValue().delegate.snapshot();
            out.append(e.getKey()).append(": failures=").append(state.failures()).append(" active=").append(state.active())
                .append(" calls=").append(state.calls()).append(" isolated=").append(state.isolated()).append(" closed=").append(state.closed()).append('\n');
        });
        return out.toString();
    }
}

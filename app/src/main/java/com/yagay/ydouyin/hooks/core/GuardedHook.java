package com.yagay.ydouyin;

import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Executable;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** An independent fuse for every installed interceptor. Never retry an already invoked host method. */
final class GuardedHook {
    private static final java.util.concurrent.atomic.AtomicInteger IDS = new java.util.concurrent.atomic.AtomicInteger();
    private static final ConcurrentHashMap<String, State> STATES = new ConcurrentHashMap<>();
    private static final class State {
        final HookFuse fuse = new HookFuse(3);
        volatile boolean installed;
        final LongAdder errors = new LongAdder(), calls = new LongAdder(), bypassed = new LongAdder();
        final java.util.concurrent.atomic.AtomicBoolean firstCall=new java.util.concurrent.atomic.AtomicBoolean(),firstError=new java.util.concurrent.atomic.AtomicBoolean();
    }
    static Spec wrap(String name, XposedInterface.Hooker delegate) {
        return wrap(name, () -> {}, delegate);
    }
    static Spec wrap(String name, Runnable onOpen, XposedInterface.Hooker delegate) {
        return new Spec(name,onOpen,delegate);
    }
    static final class Spec implements XposedInterface.Hooker {
        final String name;
        private final Runnable onOpen;
        private final XposedInterface.Hooker delegate;
        private final State state = new State();
        private final String stateKey;
        private volatile boolean disabled;
        Spec(String name,Runnable onOpen,XposedInterface.Hooker delegate){
            this.name=name;this.onOpen=onOpen;this.delegate=delegate;
            stateKey=name+"#"+IDS.incrementAndGet();STATES.put(stateKey,state);
        }
        Spec fresh(Runnable repair){return new Spec(name,()->{try{onOpen.run();}finally{repair.run();}},delegate);}
        void installed(){state.installed=true;HookDiagnostics.record(4,"HOOK registered "+name);}
        void disable(){disabled=true;STATES.remove(stateKey,state);if(state.installed)HookDiagnostics.record(4,"HOOK released "+name);}
        @Override public Object intercept(XposedInterface.Chain chain) throws Throwable {
            if (disabled || state.fuse.open()) {state.bypassed.increment();return chain.proceed();}
            state.calls.increment();
            if(state.firstCall.compareAndSet(false,true))HookDiagnostics.record(4,"HOOK first-call "+name);
            TrackingChain tracked = new TrackingChain(chain);
            try {
                Object result = delegate.intercept(tracked);
                if (tracked.tracker.failure() != null) throw tracked.tracker.failure();
                state.fuse.success();
                return result;
            } catch (Throwable error) {
                if (tracked.tracker.failure() != null) throw tracked.tracker.failure();
                if (!com.yagay.hook.CallbackBoundary.recoverable(error)) throw error;
                state.errors.increment();
                if(state.firstError.compareAndSet(false,true))HookDiagnostics.record(5,"HOOK error "+name+" "+error.getClass().getSimpleName());
                if (state.fuse.failure()) {
                    HookDiagnostics.record(5,"HOOK fuse "+name);
                    HookDiagnostics.record(5, "拦截器熔断: " + name + " [" + error.getClass().getSimpleName() + "]");
                    try { onOpen.run(); } catch (RuntimeException | LinkageError ignored) { }
                }
                return tracked.tracker.called() ? tracked.tracker.result() : chain.proceed();
            }
        }
    }
    record Counts(long registered,long callbacks,long errors,long isolated){}
    static Counts counts(String name){
        long registered=0,calls=0,errors=0,isolated=0;
        for(var e:STATES.entrySet())if(e.getKey().startsWith(name+"#")){
            var state=e.getValue();if(!state.installed)continue;
            registered++;calls+=state.calls.sum();errors+=state.errors.sum();if(state.fuse.open())isolated++;
        }
        return new Counts(registered,calls,errors,isolated);
    }
    static String observation(String name) {
        int installed=0,opened=0;long calls=0,failures=0;
        for(var e:STATES.entrySet())if(e.getKey().startsWith(name+"#")){
            var state=e.getValue();if(!state.installed)continue;installed++;if(state.fuse.open())opened++;calls+=state.calls.sum();failures+=state.errors.sum();
        }
        var assessment=com.yagay.hook.EvidenceAssessment.assess(0,0,installed,calls,0,0,failures,opened,0,0);
        String evidence=com.yagay.hook.EvidenceAssessment.describe(assessment);
        // Guard observations are shared-route entry evidence only; no dedicated effect is inferred.
        String commonState=com.yagay.hook.CommonFeatureDiagnostics.state(true,true,false,installed,0,calls,0,failures,opened);
        evidence+=" | commonRouteState="+commonState;
        if(installed==0)return "未观察到已注册入口（可能未安装或已停用） | "+evidence;
        String live=opened==installed?"全部熔断，已隔离":opened>0?"部分熔断，效果待验证":calls==0?"已注册，尚未触发":"已触发，效果待验证";
        return "注册="+installed+" 未熔断="+(installed-opened)+" 调用="+calls+" 异常="+failures+" 熔断="+opened+"（"+live+"） | "+evidence;
    }
    static String summary() {
        var out = new StringBuilder("\nInterceptor guards:\n");
        STATES.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(e ->
                out.append(e.getKey()).append(": calls=").append(e.getValue().calls.sum()).append(" bypassed=").append(e.getValue().bypassed.sum()).append(" failures=").append(e.getValue().errors.sum())
                        .append(" open=").append(e.getValue().fuse.open()).append('\n'));
        return out.toString();
    }
    private static final class TrackingChain implements XposedInterface.Chain {
        final XposedInterface.Chain original;
        final com.yagay.hook.NativeInvocationBoundary.Tracker tracker=new com.yagay.hook.NativeInvocationBoundary.Tracker();
        TrackingChain(XposedInterface.Chain original) { this.original = original; }
        @Override public Executable getExecutable() { return original.getExecutable(); }
        @Override public Object getThisObject() { return original.getThisObject(); }
        @Override public List<Object> getArgs() { return original.getArgs(); }
        @Override public Object getArg(int index) { return original.getArg(index); }
        private interface Call { Object run() throws Throwable; }
        private Object once(Call call) throws Throwable {
            return tracker.proceed(call::run);
        }
        @Override public Object proceed() throws Throwable { return once(original::proceed); }
        @Override public Object proceed(Object[] args) throws Throwable { return once(() -> original.proceed(args)); }
        @Override public Object proceedWith(Object receiver) throws Throwable { return once(() -> original.proceedWith(receiver)); }
        @Override public Object proceedWith(Object receiver, Object[] args) throws Throwable { return once(() -> original.proceedWith(receiver, args)); }
    }
}

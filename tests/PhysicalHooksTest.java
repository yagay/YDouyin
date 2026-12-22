package com.yagay.ydouyin;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Executable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class PhysicalHooksTest {
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("physical dispatch check "+checks);checks++;}
    public static void target(){}
    public static void other(){}
    static class Chain implements XposedInterface.Chain {
        Object receiver="original receiver";Object[] args={"original"};int calls;Throwable error;
        public Executable getExecutable(){return null;}
        public Object getThisObject(){return receiver;}
        public List<Object> getArgs(){return java.util.Arrays.asList(args);}
        public Object getArg(int i){return args[i];}
        public Object proceed()throws Throwable{calls++;if(error!=null)throw error;return args[0];}
        public Object proceed(Object[] replacement)throws Throwable{args=replacement;return proceed();}
        public Object proceedWith(Object r)throws Throwable{receiver=r;return proceed();}
        public Object proceedWith(Object r,Object[] replacement)throws Throwable{receiver=r;return proceed(replacement);}
    }
    public static void main(String[] unused)throws Throwable{
        var target=PhysicalHooksTest.class.getMethod("target");
        var installs=new AtomicInteger();var removes=new AtomicInteger();var slots=new java.util.HashMap<Executable,XposedInterface.Hooker>();
        var engine=new PhysicalHooks((m,h)->{check(!slots.containsKey(m));installs.incrementAndGet();slots.put(m,h);return ()->{check(slots.remove(m,h));removes.incrementAndGet();};});
        var events=new ArrayList<String>();
        var inner=engine.subscribe(target,100,GuardedHook.wrap("gesture",c->{events.add("inner");return c.proceed(new Object[]{"changed"});}));
        var outer=engine.subscribe(target,-100,GuardedHook.wrap("timer",c->{events.add("before");Object result=c.proceed();events.add("after");return result;}));
        check(installs.get()==1);check(engine.summary().contains("methods=1 subscribers=2 shared=1"));
        Chain chain=new Chain();check("changed".equals(slots.get(target).intercept(chain)));check(chain.calls==1);check(events.equals(List.of("before","inner","after")));
        var blocking=engine.subscribe(target,0,GuardedHook.wrap("consume",c->false));events.clear();chain=new Chain();check(Boolean.FALSE.equals(slots.get(target).intercept(chain)));check(chain.calls==0);check(events.equals(List.of("before","after")));
        blocking.unhook();check(removes.get()==0);check(installs.get()==1);
        var bad=engine.subscribe(target,0,GuardedHook.wrap("bad",c->{c.proceed();throw new IllegalStateException();}));chain=new Chain();check("changed".equals(slots.get(target).intercept(chain)));check(chain.calls==1);bad.unhook();
        chain=new Chain();chain.error=new IllegalArgumentException("host");try{slots.get(target).intercept(chain);throw new AssertionError();}catch(IllegalArgumentException e){check(e==chain.error);}check(chain.calls==1);
        inner.unhook();chain=new Chain();check("original".equals(slots.get(target).intercept(chain)));check(chain.calls==1);check(removes.get()==0);
        outer.unhook();outer.unhook();check(removes.get()==1);check(engine.summary().contains("methods=0"));
        var a=engine.subscribe(target,0,GuardedHook.wrap("receiver",c->c.proceedWith("new receiver")));
        var b=engine.subscribe(target,1,GuardedHook.wrap("args",c->{check("new receiver".equals(c.getThisObject()));return c.proceed(new Object[]{null});}));
        chain=new Chain();check(slots.get(target).intercept(chain)==null);check(chain.calls==1);check("new receiver".equals(chain.receiver));b.unhook();a.unhook();
        var attempts=new AtomicInteger();var failedEngine=new PhysicalHooks((m,h)->{attempts.incrementAndGet();return ()->{throw new IllegalStateException("release failed");};});
        var fail=failedEngine.subscribe(target,0,GuardedHook.wrap("fail",c->c.proceed()));try{fail.unhook();throw new AssertionError();}catch(IllegalStateException expected){checks++;}
        check(failedEngine.summary().contains("methods=1 subscribers=1"));try{failedEngine.subscribe(target,0,GuardedHook.wrap("another",c->c.proceed()));throw new AssertionError();}catch(IllegalStateException expected){checks++;}check(attempts.get()==1);
        // An uncertain unhook must block a second physical engine in the same process.
        try{engine.subscribe(target,0,GuardedHook.wrap("conflict",c->c.proceed()));throw new AssertionError();}catch(IllegalStateException expected){checks++;}
        // Registry repair uses a distinct method; releasing the uncertain Hook is not assumed.
        var repairTarget=PhysicalHooksTest.class.getMethod("other");
        // Registry repair must preserve other subscribers and replace only its own logical lease.
        var scheduled=new java.util.ArrayDeque<Runnable>();var registry=new HookRegistryCore(scheduled::add,s->{});var faults=new ArrayList<Runnable>();
        var stable=engine.subscribe(repairTarget,-1,GuardedHook.wrap("stable",c->c.proceed()));int before=installs.get();
        registry.install("logical",(fault,retry)->{faults.add(fault);var guard=GuardedHook.wrap("repairable",c->c.proceed()).fresh(fault);var lease=engine.subscribe(repairTarget,1,guard);return ()->{guard.disable();lease.unhook();};},true);
        faults.get(0).run();scheduled.remove().run();check(faults.size()==2);check(installs.get()==before);check(engine.summary().contains("subscribers=2"));check(registry.close());check(engine.summary().contains("subscribers=1"));stable.unhook();
        System.out.println(checks+" physical hook dispatch checks passed");
    }
}

package com.yagay.ydouyin;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Executable;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
public final class GuardedHookTest {
    private static int checks;
    private static void check(boolean value){if(!value)throw new AssertionError("check "+checks);checks++;}
    static final class Chain implements XposedInterface.Chain {
        int calls; Throwable error; Object output="host"; Object[] args;
        public Executable getExecutable(){return null;} public Object getThisObject(){return this;}
        public List<Object> getArgs(){return List.of("original");} public Object getArg(int index){return getArgs().get(index);}
        public Object proceed() throws Throwable {calls++;if(error!=null)throw error;return output;}
        public Object proceed(Object[] args)throws Throwable{this.args=args;return proceed();}
        public Object proceedWith(Object receiver)throws Throwable{return proceed();}
        public Object proceedWith(Object receiver,Object[] args)throws Throwable{return proceed(args);}
    }
    public static void main(String[] args)throws Throwable{
        var invoked=new AtomicInteger();var opens=new AtomicInteger();
        var failBefore=GuardedHook.wrap("before",opens::incrementAndGet,c->{invoked.incrementAndGet();throw new IllegalStateException();});
        for(int i=0;i<5;i++){var c=new Chain();check("host".equals(failBefore.intercept(c)));check(c.calls==1);}
        check(invoked.get()==3);check(opens.get()==1);
        var failAfter=GuardedHook.wrap("after",c->{c.proceed();throw new IllegalArgumentException();});
        var c=new Chain();check("host".equals(failAfter.intercept(c)));check(c.calls==1);
        var duplicate=GuardedHook.wrap("duplicate",x->{x.proceed();return x.proceed();});c=new Chain();check("host".equals(duplicate.intercept(c)));check(c.calls==1);
        var downstream=GuardedHook.wrap("downstream",x->{try{x.proceed();}catch(Throwable e){return "wrong";}return "wrong";});
        c=new Chain();c.error=new IllegalStateException("host failure");try{downstream.intercept(c);throw new AssertionError();}catch(IllegalStateException e){check(e==c.error);}check(c.calls==1);
        var changed=GuardedHook.wrap("changed",x->x.proceed(new Object[]{"modified"}));c=new Chain();check("host".equals(changed.intercept(c)));check(c.calls==1);check("modified".equals(c.args[0]));
        var skipped=GuardedHook.wrap("skip",x->false);c=new Chain();check(Boolean.FALSE.equals(skipped.intercept(c)));check(c.calls==0);
        var alternating=new AtomicInteger();var recovered=GuardedHook.wrap("recover",x->{if(alternating.incrementAndGet()%2==1)throw new IllegalStateException();return x.proceed();});for(int i=0;i<8;i++){c=new Chain();check("host".equals(recovered.intercept(c)));check(c.calls==1);}check(alternating.get()==8);
        check(GuardedHook.summary().contains("open=true"));check(GuardedHook.summary().contains("open=false"));
        var fresh=failBefore.fresh(()->{});c=new Chain();check("host".equals(fresh.intercept(c)));check(invoked.get()==4);fresh.disable();c=new Chain();check("host".equals(fresh.intercept(c)));check(invoked.get()==4);check(c.calls==1);
        var isolated=GuardedHook.wrap("isolated-status",x->{throw new IllegalStateException();});
        isolated.installed();
        check(GuardedHook.observation("isolated-status").contains("尚未触发"));
        for(int i=0;i<3;i++)isolated.intercept(new Chain());
        check(GuardedHook.observation("isolated-status").contains("全部熔断"));
        isolated.disable();
        check(GuardedHook.observation("isolated-status").contains("未观察到已注册入口"));
        System.out.println(checks+" guarded hook checks passed (test API surface)");
    }
}

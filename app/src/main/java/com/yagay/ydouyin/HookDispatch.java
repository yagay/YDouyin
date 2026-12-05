package com.yagay.ydouyin;

import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Executable;
import java.util.Arrays;
import java.util.List;

/** In-process chain for logical subscribers. A physical hook invokes the host at most once. */
final class HookDispatch {
    private HookDispatch() {}
    static Object run(List<? extends XposedInterface.Hooker> hooks,XposedInterface.Chain terminal) throws Throwable {
        return new Cursor(hooks,0,terminal,terminal.getThisObject(),terminal.getArgs().toArray(),false,false).next();
    }
    private static final class Cursor implements XposedInterface.Chain {
        final List<? extends XposedInterface.Hooker> hooks; final int index;
        final XposedInterface.Chain terminal; final Object receiver; final Object[] args;
        final boolean receiverChanged,argsChanged;
        boolean proceeded;
        Cursor(List<? extends XposedInterface.Hooker> hooks,int index,XposedInterface.Chain terminal,Object receiver,Object[] args,boolean receiverChanged,boolean argsChanged){
            this.hooks=hooks;this.index=index;this.terminal=terminal;this.receiver=receiver;this.args=args;this.receiverChanged=receiverChanged;this.argsChanged=argsChanged;
        }
        Object next() throws Throwable {
            if(index<hooks.size())return hooks.get(index).intercept(new Cursor(hooks,index+1,terminal,receiver,args,receiverChanged,argsChanged));
            if(receiverChanged)return argsChanged?terminal.proceedWith(receiver,args):terminal.proceedWith(receiver);
            return argsChanged?terminal.proceed(args):terminal.proceed();
        }
        @Override public Executable getExecutable(){return terminal.getExecutable();}
        @Override public Object getThisObject(){return receiver;}
        @Override public List<Object> getArgs(){return java.util.Collections.unmodifiableList(Arrays.asList(args.clone()));}
        @Override public Object getArg(int index){return args[index];}
        private Object advance(Object r,Object[] a,boolean rc,boolean ac)throws Throwable{
            if(proceeded)throw new IllegalStateException("logical hook called proceed twice");proceeded=true;
            return new Cursor(hooks,index,terminal,r,a,rc,ac).next();
        }
        @Override public Object proceed()throws Throwable{return advance(receiver,args,receiverChanged,argsChanged);}
        @Override public Object proceed(Object[] replacement)throws Throwable{return advance(receiver,replacement.clone(),receiverChanged,true);}
        @Override public Object proceedWith(Object r)throws Throwable{return advance(r,args,true,argsChanged);}
        @Override public Object proceedWith(Object r,Object[] replacement)throws Throwable{return advance(r,replacement.clone(),true,true);}
    }
}

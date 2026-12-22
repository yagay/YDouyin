package com.yagay.ydouyin;

import com.yagay.hook.SharedHookDispatch;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Executable;

/** Thin libxposed adapter; common library owns physical registration and ordered leases. */
final class PhysicalHooks {
    interface Installer { HookRegistryCore.Handle install(Executable target,XposedInterface.Hooker dispatcher); }
    private final SharedHookDispatch<Executable,XposedInterface.Hooker,XposedInterface.Chain> engine;
    PhysicalHooks(Installer installer){
        engine=new SharedHookDispatch<>((target,invocation)->{
            var lease=com.yagay.common.sdk.plugin.YProcessHookLease.acquire(target,"ydouyin");
            try {
                var handle=java.util.Objects.requireNonNull(installer.install(target,invocation::invoke));
                return ()->{handle.unhook();lease.close();};
            } catch(RuntimeException | LinkageError failure){lease.close();throw failure;}
        },(hooks,chain)->{
            if(hooks.isEmpty())return chain.proceed();
            if(hooks.size()==1)return hooks.get(0).intercept(chain);
            return HookDispatch.run(hooks,chain);
        });
    }
    HookRegistryCore.Handle subscribe(Executable target,int priority,XposedInterface.Hooker hook){
        var lease=engine.subscribe(target,priority,hook);
        return lease::unhook;
    }
    String summary(){return engine.summary();}
}

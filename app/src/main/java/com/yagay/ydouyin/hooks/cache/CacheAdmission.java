package com.yagay.ydouyin;

import android.content.Context;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;

/** Admission only; never deletes data, changes counters or cancels existing host tasks. */
final class CacheAdmission {
    static void install(XposedInterface module, Context context, ClassLoader loader) {
        try {
            var type=Class.forName("com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineKevaUtils",false,loader);
            var target=type.getMethod("isOfflineAutoDownloadEnabled");
            if(target.getReturnType()!=boolean.class||target.getParameterCount()!=0)throw new NoSuchMethodException();
            var prefs=OfflineStatus.budgetStore(context);
            // Guard against recursive native statistics reads.
            ThreadLocal<Boolean> checking=new ThreadLocal<>();
            HookRegistry.install(module,target,GuardedHook.wrap("CacheAdmission",chain->{
                Object original=chain.proceed();
                if(!Boolean.TRUE.equals(original)||Boolean.TRUE.equals(checking.get()))return original;
                int cap=OfflineStatus.readBudget(prefs,"admissionMiB");if(cap==0||!CacheBudget.valid(cap))return original;
                checking.set(true);
                try {return CacheBudget.exceeded(OfflineCapacity.bytes(),cap)?false:original;}
                finally {checking.remove();}
            }));
            HookDiagnostics.record(Log.INFO,"原生缓存准入入口已匹配（非磁盘硬上限）");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(Log.WARN,"缓存准入入口不可用");}
    }
}

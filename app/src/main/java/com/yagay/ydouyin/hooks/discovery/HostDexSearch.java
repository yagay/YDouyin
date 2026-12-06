package com.yagay.ydouyin;

import android.content.Context;
import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.result.MethodData;
import java.util.*;
import java.util.zip.ZipFile;

/** Lazy scan leases. No native bridge is opened for a cache-only resolution. */
final class HostDexSearch implements AutoCloseable {
    private static final com.yagay.hook.KeyedLeasePool<List<String>,List<DexKitBridge>> POOLS=
            new com.yagay.hook.KeyedLeasePool<>(HostDexSearch::create,HostDexSearch::release);
    private final com.yagay.hook.KeyedLeasePool<List<String>,List<DexKitBridge>>.Lease lease;
    private HostDexSearch(List<String> paths){lease=POOLS.open(List.copyOf(paths));}
    static HostDexSearch open(Context host){
        var info=host.getApplicationInfo();
        return new HostDexSearch(com.yagay.hook.ApkInventory.paths(info.sourceDir,info.splitSourceDirs));
    }
    private static List<DexKitBridge> create(List<String> paths){
        var bridges=new ArrayList<DexKitBridge>();
        try{
            for(String path:paths){
                boolean hasCode;
                try(var zip=new ZipFile(path)){hasCode=zip.stream().anyMatch(e->!e.isDirectory()&&com.yagay.hook.ApkInventory.dexName(e.getName()));}
                catch(java.io.IOException e){throw new IllegalStateException("Cannot inspect installed APK",e);}
                if(hasCode)bridges.add(DexKitBridge.create(path));
            }
            if(bridges.isEmpty())throw new IllegalStateException("No host DEX");
            HookDiagnostics.record(4,"DEX opened: code APKs="+bridges.size());
            return List.copyOf(bridges);
        }catch(RuntimeException|LinkageError e){try{release(bridges);}catch(RuntimeException|LinkageError cleanup){e.addSuppressed(cleanup);}throw e;}
    }
    List<MethodData> findMethod(FindMethod query){
        return lease.use(bridges->{
            var result=new ArrayList<MethodData>();
            for(var bridge:bridges)for(var method:bridge.findMethod(query))result.add(method);
            return List.copyOf(result);
        });
    }
    java.lang.reflect.Method unique(FindMethod query,ClassLoader loader,java.util.function.Predicate<java.lang.reflect.Method> valid)throws ReflectiveOperationException{
        var matches=findMethod(query);
        try {
            var target=com.yagay.hook.VerifiedResolution.uniqueRaw(matches,candidate->candidate.getMethodInstance(loader),valid);
            target.setAccessible(true);return target;
        }catch(com.yagay.hook.VerifiedResolution.Rejected rejected){
            HookDiagnostics.record(5,"DEX unique failed: "+rejected.outcome()+" candidate count="+rejected.candidateCount());
            throw rejected;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError error){
            HookDiagnostics.record(5,"DEX validation failed: "+error.getClass().getSimpleName());throw error;
        }
    }
    private static void release(List<DexKitBridge> bridges){
        Throwable failure=null;
        for(var bridge:bridges)try{bridge.close();}catch(RuntimeException|LinkageError e){if(failure==null)failure=e;else failure.addSuppressed(e);}
        if(failure!=null)throw new IllegalStateException("DEX bridge release failed",failure);
    }
    @Override public void close(){lease.close();}
    static String summary(){
        var s=POOLS.snapshot();
        return "\nDEX pools: opens="+s.opens()+" queries="+s.uses()+" reused="+s.reused()+" active="+s.active()+" releaseFailures="+s.releaseFailures()+"\n";
    }
}

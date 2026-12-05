package com.yagay.ydouyin;

import android.content.Context;
import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.result.MethodData;
import java.util.*;
import java.util.zip.ZipFile;

/** Lazy scan leases. No native bridge is opened for a cache-only resolution. */
final class HostDexSearch implements AutoCloseable {
    private static final Object LOCK=new Object();
    private static final Map<List<String>,Pool> POOLS=new HashMap<>();
    private static long opens, queries, reused;
    private static final class Pool { final List<DexKitBridge> bridges=new ArrayList<>(); int leases; }
    private final List<String> paths;
    private Pool pool;
    private boolean closed;
    private HostDexSearch(List<String> paths){this.paths=paths;}
    static HostDexSearch open(Context host){
        var info=host.getApplicationInfo();var paths=new LinkedHashSet<String>();paths.add(info.sourceDir);
        if(info.splitSourceDirs!=null)Collections.addAll(paths,info.splitSourceDirs);
        return new HostDexSearch(List.copyOf(paths));
    }
    private Pool acquire(){
        if(closed)throw new IllegalStateException("DEX search closed");
        if(pool!=null)return pool;
        Pool existing=POOLS.get(paths);
        if(existing!=null){existing.leases++;reused++;return pool=existing;}
        Pool fresh=new Pool();
        try{
            for(String path:paths){
                boolean hasCode;
                try(var zip=new ZipFile(path)){hasCode=zip.stream().anyMatch(e->e.getName().matches("classes(?:[0-9]+)?\\.dex"));}
                catch(java.io.IOException e){throw new IllegalStateException("Cannot inspect installed APK",e);}
                if(hasCode)fresh.bridges.add(DexKitBridge.create(path));
            }
            if(fresh.bridges.isEmpty())throw new IllegalStateException("No host DEX");
            fresh.leases=1;POOLS.put(paths,fresh);opens++;pool=fresh;
            HookDiagnostics.record(4,"DEX opened: code APKs="+fresh.bridges.size());return fresh;
        }catch(RuntimeException|LinkageError e){try{release(fresh);}catch(RuntimeException|LinkageError cleanup){e.addSuppressed(cleanup);}throw e;}
    }
    List<MethodData> findMethod(FindMethod query){synchronized(LOCK){
        var result=new ArrayList<MethodData>();for(var bridge:acquire().bridges)for(var method:bridge.findMethod(query))result.add(method);
        queries++;return List.copyOf(result);
    }}
    java.lang.reflect.Method unique(FindMethod query,ClassLoader loader,java.util.function.Predicate<java.lang.reflect.Method> valid)throws ReflectiveOperationException{
        var matches=findMethod(query);if(matches.size()!=1){HookDiagnostics.record(5,"DEX unique failed: candidate count="+matches.size());throw new NoSuchMethodException("candidate count="+matches.size());}
        var target=matches.get(0).getMethodInstance(loader);if(!valid.test(target)){HookDiagnostics.record(5,"DEX unique failed: signature mismatch");throw new NoSuchMethodException("target signature mismatch");}target.setAccessible(true);return target;
    }
    private static void release(Pool p){Throwable failure=null;for(var bridge:p.bridges)try{bridge.close();}catch(RuntimeException|LinkageError e){if(failure==null)failure=e;else failure.addSuppressed(e);}p.bridges.clear();if(failure!=null)throw new IllegalStateException("DEX bridge release failed",failure);}
    @Override public void close(){synchronized(LOCK){if(closed)return;closed=true;if(pool!=null){Pool old=pool;pool=null;if(--old.leases==0){POOLS.remove(paths);release(old);}}}}
    static String summary(){synchronized(LOCK){return "\nDEX pools: opens="+opens+" queries="+queries+" reused="+reused+" active="+POOLS.size()+"\n";}}
}

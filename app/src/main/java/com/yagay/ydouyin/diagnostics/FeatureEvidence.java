package com.yagay.ydouyin;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Per-setting observed identity counters; never attribute shared callbacks to all options. */
final class FeatureEvidence {
    private static final ConcurrentHashMap<String,Entry> ALL=new ConcurrentHashMap<>();
    private static final class Entry {final LongAdder matched=new LongAdder(),seen=new LongAdder(),missing=new LongAdder(),applied=new LongAdder(),restored=new LongAdder();}
    record Counts(long matched,long seen,long missing,long applied,long restored){}
    private static Entry entry(String key){return key==null||SettingsCatalog.item(key)==null?null:ALL.computeIfAbsent(key,k->new Entry());}
    static void matched(String key){var e=entry(key);if(e!=null)e.matched.increment();}
    static void seen(String key){var e=entry(key);if(e!=null)e.seen.increment();}
    static void unresolved(String key){var e=entry(key);if(e!=null)e.missing.increment();}
    static void applied(String key){var e=entry(key);if(e!=null)e.applied.increment();}
    private static void visit(Scene scene,String identity,java.util.function.Consumer<String> action){
        if(scene==Scene.FEED_MODULE){String key=SettingsRegistry.controlKeyForModule(identity);if(key!=null)action.accept(key);}
        for(var option:SettingsMetadata.cleanupOptions(scene.name()))if(option.matches(identity))action.accept(SettingsMetadata.canonicalFlag(option.key()));
    }
    static void observe(Scene scene,String identity){visit(scene,identity,FeatureEvidence::seen);}
    static void restore(Scene scene,String identity){visit(scene,identity,key->{var e=entry(key);if(e!=null)e.restored.increment();});}
    static Counts snapshot(String key){var e=ALL.get(SettingsMetadata.canonicalFlag(key));return e==null?new Counts(0,0,0,0,0):new Counts(e.matched.sum(),e.seen.sum(),e.missing.sum(),e.applied.sum(),e.restored.sum());}
}

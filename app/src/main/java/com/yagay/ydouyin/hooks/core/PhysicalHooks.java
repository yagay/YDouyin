package com.yagay.ydouyin;

import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Executable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Exactly one framework hook per executable, with independent logical leases. */
final class PhysicalHooks {
    interface Installer { HookRegistryCore.Handle install(Executable target,XposedInterface.Hooker dispatcher); }
    private final Installer installer;
    private final LinkedHashMap<Executable,Slot> slots=new LinkedHashMap<>();
    private long sequence;
    private final com.yagay.hook.RegistrationGate<Executable> registrations=new com.yagay.hook.RegistrationGate<>();
    private record Entry(int priority,long order,XposedInterface.Hooker hook) {}
    private static final class Slot {
        volatile List<Entry> entries=List.of();
        HookRegistryCore.Handle physical;
        boolean releaseUncertain;
        Object dispatch(XposedInterface.Chain chain)throws Throwable{
            var snapshot=entries;
            if(snapshot.isEmpty())return chain.proceed();
            if(snapshot.size()==1)return snapshot.get(0).hook().intercept(chain);
            var hooks=new ArrayList<XposedInterface.Hooker>(snapshot.size());for(var entry:snapshot)hooks.add(entry.hook());
            return HookDispatch.run(hooks,chain);
        }
    }
    PhysicalHooks(Installer installer){this.installer=installer;}
    synchronized HookRegistryCore.Handle subscribe(Executable target,int priority,XposedInterface.Hooker hook){
        Slot slot=slots.get(target);
        Entry entry=new Entry(priority,++sequence,hook);
        if(slot==null){
            if(registrations.begin(target)!=com.yagay.hook.RegistrationGate.Result.RESERVED)
                throw new IllegalStateException("physical registration pending or already installed");
            slot=new Slot();slot.entries=List.of(entry);
            try {
                // Publish only after framework installation succeeds.
                slot.physical=java.util.Objects.requireNonNull(installer.install(target,slot::dispatch));
                registrations.commit(target);slots.put(target,slot);
            } finally { registrations.abort(target); }
        }else{
            if(slot.releaseUncertain)throw new IllegalStateException("physical release status unknown");
            var copy=new ArrayList<>(slot.entries);copy.add(entry);copy.sort(java.util.Comparator.comparingInt(Entry::priority).thenComparingLong(Entry::order));slot.entries=List.copyOf(copy);
        }
        final Slot owned=slot;
        return ()->remove(target,owned,entry);
    }
    private synchronized void remove(Executable target,Slot slot,Entry entry){
        if(slots.get(target)!=slot||!slot.entries.contains(entry))return;
        if(slot.entries.size()==1){
            // A failed unhook must retain the lease and block a duplicate physical install.
            try{slot.physical.unhook();}catch(RuntimeException|LinkageError failure){slot.releaseUncertain=true;throw failure;}
            slot.entries=List.of();slots.remove(target,slot);registrations.released(target);
        }else{var copy=new ArrayList<>(slot.entries);copy.remove(entry);slot.entries=List.copyOf(copy);}
    }
    synchronized String summary(){
        int logical=0;for(var slot:slots.values())logical+=slot.entries.size();
        return "\nPhysical dispatch: methods="+slots.size()+" subscribers="+logical+" shared="+slots.values().stream().filter(s->s.entries.size()>1).count()+" releaseUncertain="+slots.values().stream().filter(s->s.releaseUncertain).count()+"\n";
    }
}

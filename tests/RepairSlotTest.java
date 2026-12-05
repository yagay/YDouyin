package com.yagay.ydouyin;
import java.util.ArrayDeque;
import java.util.ArrayList;
public final class RepairSlotTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        var queue=new ArrayDeque<Runnable>();var callbacks=new ArrayList<Runnable>();var log=new ArrayList<String>();int[] installed={0},removed={0};
        RepairSlot.Installer installer=signal->{installed[0]++;callbacks.add(signal);return ()->removed[0]++;};
        var slot=new RepairSlot("test",queue::add,log::add,installer);
        check(slot.status().startsWith("NEW"));slot.start(installer);check(installed[0]==1);check(slot.status().startsWith("ACTIVE"));slot.start(installer);check(installed[0]==1);
        callbacks.get(0).run();callbacks.get(0).run();check(queue.size()==1);check(slot.status().startsWith("QUEUED"));check(removed[0]==0);
        var task=queue.remove();task.run();check(removed[0]==1);check(installed[0]==2);check(slot.status().contains("generation=2"));task.run();check(installed[0]==2);callbacks.get(0).run();check(queue.isEmpty());check(slot.status().startsWith("ACTIVE"));
        callbacks.get(1).run();check(queue.isEmpty());check(slot.status().startsWith("DISABLED"));check(removed[0]==1);
        var broken=new RepairSlot("unhook",queue::add,log::add,installer);broken.start(signal->{callbacks.add(signal);return ()->{throw new IllegalStateException();};});callbacks.get(2).run();queue.remove().run();check(installed[0]==2);check(broken.status().startsWith("DISABLED"));
        var bad=new RepairSlot("install",queue::add,log::add,installer);bad.start(signal->{throw new IllegalArgumentException();});check(bad.status().startsWith("DISABLED"));check(queue.isEmpty());
        var rejected=new RepairSlot("rejected",r->{throw new java.util.concurrent.RejectedExecutionException();},log::add,installer);rejected.start(installer);callbacks.get(3).run();check(rejected.status().startsWith("DISABLED"));check(installed[0]==3);
        var noReplacement=new RepairSlot("replacement",queue::add,log::add,signal->{throw new IllegalStateException();});noReplacement.start(installer);callbacks.get(4).run();queue.remove().run();check(removed[0]==2);check(noReplacement.status().startsWith("DISABLED"));check(installed[0]==4);
        var early=new RepairSlot("early",queue::add,log::add,installer);early.start(signal->{signal.run();return ()->removed[0]++;});check(early.status().startsWith("QUEUED"));check(queue.size()==1);queue.remove().run();check(early.status().startsWith("ACTIVE"));check(installed[0]==5);check(removed[0]==3);
        check(RepairSlot.summary().contains("test: DISABLED generation=2"));check(log.stream().anyMatch(x->x.contains("unhook failed")));System.out.println(checks+" repair slot checks passed");
    }
}

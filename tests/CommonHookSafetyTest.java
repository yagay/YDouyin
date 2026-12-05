package com.yagay.ydouyin;
import com.yagay.hook.RegistrationGate;
import com.yagay.hook.FailureFuse;
public final class CommonHookSafetyTest {
    private static void check(boolean value) { if(!value)throw new AssertionError(); }
    public static void main(String[] args) {
        var gate=new RegistrationGate<String>();
        check(gate.begin("a")==RegistrationGate.Result.RESERVED);
        check(gate.begin("a")==RegistrationGate.Result.IN_FLIGHT);
        gate.abort("a");
        check(gate.begin("a")==RegistrationGate.Result.RESERVED);
        gate.commit("a");
        check(gate.begin("a")==RegistrationGate.Result.ALREADY_INSTALLED);
        gate.abort("a");check(gate.installed("a"));
        gate.released("a");check(gate.begin("a")==RegistrationGate.Result.RESERVED);
        var fuse=new FailureFuse(3);
        check(!fuse.failure());fuse.success();check(!fuse.failure());check(!fuse.failure());
        check(fuse.failure());check(fuse.open());fuse.success();check(fuse.open());check(!fuse.failure());
        var epoch=new com.yagay.hook.CallbackEpoch();
        long first=epoch.current();check(epoch.valid(first));
        long second=epoch.advance();check(!epoch.valid(first));check(epoch.valid(second));
        var permit=new com.yagay.hook.RepairPermit();
        check(!permit.claim());check(permit.reserve());check(!permit.reserve());
        check(permit.claim());check(!permit.claim());check(permit.attempted());check(!permit.reserve());
        var cancelled=new com.yagay.hook.RepairPermit();
        check(cancelled.reserve());cancelled.cancel();check(!cancelled.claim());check(!cancelled.reserve());
        check(com.yagay.hook.ReversibleValue.baseline(0,100,0)==100);
        check(com.yagay.hook.ReversibleValue.baseline(50,100,0)==50);
        check(com.yagay.hook.ReversibleValue.owns(0f,0f));
        check(!com.yagay.hook.ReversibleValue.owns(0.5f,0f));
        var graph=java.util.Map.of("r",java.util.List.of("a","b"),"a",java.util.List.of("c"),"b",java.util.List.of("d"),"c",java.util.List.of("r"));
        java.util.function.Function<String,java.util.List<String>> children=n->graph.getOrDefault(n,java.util.List.of());
        check(com.yagay.hook.BoundedTree.breadthFirst("r",4,children,n->true).equals(java.util.List.of("r","a","b","c")));
        check(com.yagay.hook.BoundedTree.depthFirst("r",10,1,children,n->true).equals(java.util.List.of("r","a","b")));
        check(com.yagay.hook.BoundedTree.depthFirst("r",10,8,children,n->!n.equals("a")).equals(java.util.List.of("r","b","d")));
        check(com.yagay.hook.BoundedTree.depthFirst("r",3,8,children,n->true).equals(java.util.List.of("r","a","c")));
        check(com.yagay.hook.BoundedTree.ancestor("c",2,n->n.equals("c")?"a":"r",n->n.equals("a")).equals("a"));
        var q=new com.yagay.hook.DeadlineQueue<String,String>();
        var earliest=com.yagay.hook.DeadlineQueue.Policy.EARLIEST;
        var latest=com.yagay.hook.DeadlineQueue.Policy.LATEST;
        q.put("a",10,"old",earliest);q.put("a",20,"new",earliest);
        check(q.nextAt()==10L);check(q.takeEarliestReady(9)==null);check(q.takeEarliestReady(10).equals("new"));
        q.put("a",10,"old",latest);var stale=q.ready(10).get(0);q.put("a",20,"new",latest);
        check(!q.claim(stale));check(q.nextAt()==20L);check(q.ready(10).isEmpty());
        q.put("b",20,"other",latest);q.cancelIf(v->v.equals("new"));check(q.takeEarliestReady(20).equals("other"));
        check(q.nextAt()==null);
        ApkInventoryTest.run();
        System.out.println("Common Hook safety passed");
    }
}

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
        System.out.println("Common Hook safety passed");
    }
}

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
        System.out.println("Common Hook safety passed");
    }
}

package com.yagay.ydouyin;

/** Compatibility adapter for the independent common Hook circuit breaker. */
final class HookFuse {
    private final com.yagay.hook.FailureFuse delegate;
    HookFuse(int threshold) { delegate=new com.yagay.hook.FailureFuse(threshold); }
    boolean open(){return delegate.open();}
    boolean failure(){return delegate.failure();}
    void success(){delegate.success();}
}

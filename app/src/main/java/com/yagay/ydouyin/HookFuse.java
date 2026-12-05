package com.yagay.ydouyin;

/** Per-feature consecutive-failure circuit breaker; never wraps the host invocation. */
final class HookFuse {
    private final int threshold;
    private int failures;
    HookFuse(int threshold) { if(threshold<1) throw new IllegalArgumentException(); this.threshold=threshold; }
    synchronized boolean open(){return failures>=threshold;}
    synchronized boolean failure(){if(failures>=threshold)return false;return ++failures==threshold;}
    synchronized void success(){if(!open())failures=0;}
}

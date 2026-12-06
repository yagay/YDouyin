# Runtime consolidation (phases 30–34)

- 30: terminal process ownership uses shared OwnedResources, reverse-order detach/release and named failure evidence. Hook registry shutdown stays before resource release; native UI cleanup remains host-owned.
- 31: lifecycle and preference delivery share ordered ListenerFanout with independent exception isolation; uncertain physical listener removal is quarantined instead of silently reused. Android listener registration and activity visibility tracking remain host-specific.
- 32: CallbackLifetime rejects new work immediately on close request, performs cleanup once on the main thread, cancels queued work and detaches listener references. Already running callbacks are not forcibly interrupted.
- 33: ModuleCallbackGuard owns fuse, scalar counters and callback release; closed diagnostic entries no longer retain cleanup callbacks. Fatal VM errors propagate. Runtime guard diagnostics remain host-specific.
- 34: OwnedDeadlineQueue scopes work by owner and task identity, prevents stale ticket consumption, and prevents rearming after terminal stop. Main-thread Android scheduling and feature cadence remain unchanged.

YCommon 0.1.8 is pinned in independent builds; local library sources/API inventory are synchronized. New shared JVM regression tests exercise all five primitives. This batch is a public-core migration, not a claim that every Douyin business feature is complete or that all device leaks are eliminated. Xhongguo is unchanged. True code hot reload, APK-dependent hook coverage and device effect verification require separate work.

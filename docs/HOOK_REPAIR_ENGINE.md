# Hook repair engine (phase 25)

YCommon 0.1.3 owns logical registration, per-generation failure signals, one repair permit, old-handle release before replacement and process close. YDouyin HookRegistryCore delegates to it in independent and local source/AAR builds. Host-specific verification, Dex scanning/resolvers, physical dispatch, feature guards and scheduler remain in YDouyin; no new host method guesses. A replacement is reported as registered, not verified effective. Failed unhook retains ownership and prevents duplicate install. Old generation signals are invalidated before unhook. Xhongguo is not migrated in this change.

Regression coverage: duplicate keys, single repair, late failure, explicit unhook, close, release failure, install failure, early failure. Android build and device verification are separate.

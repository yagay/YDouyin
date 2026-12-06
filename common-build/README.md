# YCommon 0.1.0 (experimental)

Independent Android library build of the existing source trees. No copy of the
implementation and no changes to the app's source-set integration. Compile with
JDK 17, Gradle wrapper 9.4.1 and installed Android 37.0.

    bash gradlew -p common-build :ui:assembleRelease :hook:assembleRelease
    python3 common-build/check_api.py

The AARs are CI artifacts, not published Maven releases. API inventory checks
selected public classes and method names; consumer builds verify real call
signatures. This is not a complete binary ABI comparison. No host-specific
Hook rules or package IDs are moved. Xhongguo still uses the source overlay
until its AAR consumer and resource compatibility have been verified.
Version 0.x permits API evolution; increment version and update the inventory
when intentionally changing the shared API. Pin an exact Git commit for
reproducible consumers; version metadata is supplementary.

## Optional AAR consumer (0.1.1)
Build both libraries from the same checkout, run `python3 common-build/aar_manifest.py write`, then `bash gradlew -PuseCommonAar=true :app:testDebugUnitTest :app:assembleDebug`. The manifest binds exact checkout commit and local AAR SHA-256 digests; it is not a cryptographic signature. Default remains source mode. The consumer CI compiles against the AARs and checks packaged startup classes.

## Independent YCommon checkout
Use `git clone https://github.com/yagay/YCommon.git common-independent` and check out the exact commit in `common-independent.lock.json`. `-PuseIndependentCommon=true` selects the verified independent source; combine with `-PuseCommonAar=true` after building its AARs and manifest. Existing defaults remain unchanged. The manual Independent YCommon consumer workflow needs repository secret `YCOMMON_READ_TOKEN` with read-only YCommon Contents access.

## Public YCommon repository
YCommon is now public. No cross-repository PAT or `YCOMMON_READ_TOKEN` is required. Independent consumer CI uses the default read-only GitHub Actions token, checks out the exact locked commit, and automatically runs on dependency/integration changes. Existing build defaults and rollback modes remain unchanged.

## Consumer resource namespace compatibility
App-owned `yd_nav_*` drawable aliases reference the shared icons in both source and AAR builds. The app no longer assumes that non-transitive R exposes AAR-owned drawable identifiers. Both consumer workflows validate changes to app sources as well as library integration.

## Default source dependency (current)
The independently pinned public YCommon is now the default app source dependency. Run `python3 tools/checkout_independent_common.py` once in a fresh checkout, then `bash gradlew :app:assembleDebug`. CI fetches the exact locked revision automatically. The setup script never overwrites an existing checkout. For a dependency update, explicitly fetch and check out the new locked revision in a clean common-independent directory. `-PuseIndependentCommon=false` selects the preserved embedded source, including the old AAR consumer check. `-PuseCommonAar=true` selects independent AARs after their build/manifest verification. No automatic fallback on mismatch. Earlier private-token and opt-in descriptions above are historical.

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

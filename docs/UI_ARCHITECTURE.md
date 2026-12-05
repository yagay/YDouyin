# YDouyin 1.1 · UI / architecture

Reference: Xhongguo test branch. The existing Java package remains com.yagay.ydouyin;
physical directories are grouped by responsibility, without changing JNI names,
LSPosed entry metadata, or reflection contracts.

- app: four-tab dashboard, startup isolation, service bridge, analyzer export.
- ui: shared settings renderer, theme, compact density, search history, ordered favorites, saved page/scroll and lazy single-expanded groups.
- settings: catalog, registry, field validation and serial transaction writer.
- hooks: core registry, discovery, runtime, playback, quality, audio, gestures,
  cleanup, feed, media and cache. Existing implementations are retained.
- data/media: local records, media operations and conversions.
- diagnostics: runtime analyzer and explicit in-host evidence.

Standalone and compact panel both run in the module process. The host opens the
panel by explicit Activity; libxposed remote preferences in hooked apps are read-only.
No exported preference-write provider is added. This is not a native Douyin dialog
container reuse, and it does not modify the host video Surface. Android may pause
or reconfigure the host while the panel is visible; real-device verification is required.

All old remote setting keys, defaults, profile file and JSON schema 1 are retained.
The added moduleEnabled defaults true and applies at target process startup;
restart required when toggled. Local appearance (system/light/dark/pure black, density, accent and panel height)/favorites are independent of
remote feature configuration and are not included in remote backup.
Status separates configured switches and framework connection from in-host runtime
evidence. Native analysis and ZIP export remain available through the existing
host long-press diagnostics entry. No claim of new playback/background capability.

AGP 9.2.1, Gradle 9.4.1, Java 17, API 37, ARM64 and API 102 unchanged.
JVM, schema, source boundary, DEX RecordTag and synthetic validation remain enabled.

# YDouyin 1.0.0-analyzer

Based on 1.0.0-migration3. Existing functions and setting keys retained; no AI. The goal of this build is evidence collection rather than more speculative feature hooks. The official APK itself is not distributed in this archive.

## Runtime Analyzer

- `AnalyzerProbes`: 110 version-checked DEX method signatures in 10 trace categories, plus two runtime-snapshot categories. Exact known-build matching, stable named contracts, and unique structural candidates for changed obfuscated signatures; unknown/ambiguous matches do not become active feature hooks. See `tests/evidence/analyzer-apk-contracts.txt` for exact DEX evidence and APK SHA-256. Existence is not runtime verification.
- `RuntimeAnalyzer`: manually started main-process diagnostic session, shared `HookRegistry` / `PhysicalHooks` dispatch; records bounded read-only observations, does not change original method arguments or return values. Installs on the shared worker, stops after five minutes or manually; each probe has a separate lease and release status. Failed release blocks another session until host process restart. The ordinary module remains active.
- `AnalyzerTrace`: exact hit/return/error counters while running, sampled first four and most recent four completed calls per probe, relative timing, same-thread nesting, bounded ephemeral model correlation, selected playback scalar values. Known-build-only clean-command primitive fields and voice model presence. Never logs actual VID, message text, URLs, strings, credentials, Intent extras or arbitrary object `toString()`. Other enabled hooks can alter observed return values. Sampling, identity collisions and asynchronous boundaries limit inference.
- `AnalyzerExportActivity`: explicit cross-package Intent with capped metadata report, user preview and Storage Access Framework ZIP save. No automatic upload, no storage of account credentials. The report is lost if the host process dies before export.
- Runtime resource / reload categories capture registry/guard/resource before/after snapshots; do not perform full module unloading or code hot reload. `ListenMainProcessService` is declared in `:push`; this build only observes the main process. Main-process `ListenAwemeAudioService`, `ListenAwemeServiceImpl`, and `OfflineDownloadForegroundService` are included. See `ANALYZER-GUIDE.md` for collection steps.

## Build

- Version code 24; app id com.yagay.ydouyin; LSPosed API 102; ARM64; Java 17.
- AGP 9.2.0 / Gradle 9.4.1; explicit compile SDK 37.0. GitHub Actions workflow `.github/workflows/android-debug.yml` runs tests and builds/uploads debug APK on main push or manual dispatch. No release signing or LAME native library is supplied; default debug APK excludes optional MP3 native dependency, as before.
- GitHub connector returned `yagay/YDouyin` as empty. Direct Git access failed DNS resolution (`Could not resolve host: github.com`). Source and workflow are delivered together; neither was uploaded nor executed remotely. The local build attempt failed at Gradle distribution download (`UnknownHostException: services.gradle.org`), before Android compilation. No Android APK or device verification is claimed.

## Tests

- 989 JVM assertions, including 29 new analyzer tests (API test doubles used by existing hook tests).
- 53 existing desktop SQL/settings checks.
- 110 verified APK signature rows and 9 static analyzer integration checks.
- 97 production Java files parsed for syntax only (no Android type check).
- Results under `tests/evidence/`.

## Outstanding acceptance

Final native quality lock, preload parity, original clean-mode inheritance, native background audio, arbitrary authorized voice resolution, vendor-specific motion photo compatibility, independent IM management, hard cache capacity, full dynamic repair and real code hot reload remain unverified/incomplete. This diagnostic build gathers evidence for those paths; it does not implement their missing behavior. Manufacturer gallery compatibility also needs separate device testing. Main-process-only observation cannot cover native code or other processes. Collect a baseline trace on the specified host APK, then use the evidence to implement and validate actual feature behavior. Do not mark features complete based only on probe registration or calls.

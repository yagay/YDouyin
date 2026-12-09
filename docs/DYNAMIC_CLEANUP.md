# Dynamic cleanup — current APK contract baseline
Static evidence: Douyin 41.4.0 / 410401, tests/evidence/analyzer-apk-contracts.txt. No new old-version-specific adapter. This increment covers verified navigation list contracts and long-press/share dialog scopes only; no claim of latest APK re-decompilation or runtime confirmation.

Enable 界面清理 → 动态清理管理入口, open native top/bottom navigation and long-press/share menus, then choose 动态清理管理 from the native video long-press tools. Check exact observed components to hide. Uncheck or restore the group to revert. Fixed rules remain independent. Navigation changes take effect on next native list load; menu rules on next open. No background polling. Discovered candidates are bounded and process-local; selected rules are persisted in the host private preferences, not the module export. Share labels may be personal, so never exported or logged. New candidates default visible. The selected label must be unique within a recognized menu root; mandatory controls protected. Existing fixed menu rules use existing reversible GONE ownership.

Remaining: actual data-source menu action IDs, player anchor/whole container, profile/side menu/comment/search/live/popup structural contracts, persistent discovery metadata, configuration transfer into module UI, device verification of the bounded pre-draw flash mitigation and other device tests. No fabricated signatures. Do not treat text matching as a general data-model contract.

## Foreground view and promotion increment

`PAGE` discovers optional named resource IDs on foreground native activity roots, with parent resource and exact class identity. Only small, unique components with no renderer, editor, list, Compose or Lynx subtree are eligible. No free-text or coordinate rules; unknown and obfuscated resource names stay visible. MainActivity can host several fragments: rules are activity scoped, not proven per-fragment. Select discovered candidates in the existing management dialog or the new current-page entry. Detach/pause releases owned visibility and scanning. Known registry-backed promotion and splash gates now feed the same dynamic rules; unknown registries are not blocked. Fixed flags remain independent. Runtime diagnostics include redacted per-scene counts. Player GONE is limited to confirmed linear layouts and simple icon/count rows; other layouts retain safe icon-only hiding. This is a source increment, not APK-wide coverage or device proof.

## Management and registry discovery

Dynamic management supports search, selected-only filter, alphabetic display, select/unselect filtered items, current Activity scope and restore scope. Non-text structural discoveries are retained locally; menu text is not persisted as discovery history. Page selections and discoveries are invalidated when host installation version/update time changes. Runtime promotion discovery uses current installed DEX `getTask(): BaseStateTask` contracts and constructor ownership, rejects shared/ambiguous/generic or sensitive classes, and is capped. New candidates are only displayed after an actual native gate invocation; discovery should be enabled before restarting the host. No generic popup suppression. Page scanner can traverse native attached list children but never hide a list/renderer/editor container; hybrid surfaces remain excluded. Not a guarantee of any particular new registry or resource on the target device.

## Player controls

Four independent count flags for like/comment/share/collect, using only a verified two-child icon + numeric non-clickable label layout. Existing hide choice prioritizes safe whole-row collapse; a new icon-only choice preserves layout. First attachment is applied at pre-draw with one-shot listener ownership, not a background polling loop. Other custom layouts fail open to existing icon behavior. Navigation discovery now flushes through the host-local persistence adapter. No assertion of all official controls matched.

## Fragment isolation and backup

Foreground component keys now include the actual visible resumed AndroidX Fragment class when available. The shared MainActivity refuses Activity-only component matching; previous unscoped MainActivity rules are quarantined locally when the scope schema changes, and discovery must identify the fragment again. Sensitive, unknown, hidden, conflicting and unresolved fragment roots are not eligible. Other standalone activities retain the validated activity fallback. Backup management provides one local complete dynamic-rule snapshot, structure-only text export/import, validated whole-profile restore, cross-build page rule rejection, and a reset of dynamic rules without modifying fixed switches. Raw menu labels are not included in exported text or diagnostics. Fixed settings backup remains the existing module-side workflow; no unsupported write through host remote preferences. Runtime fragment coverage and render behavior still need device validation.

### Scene boundary verification

Current-page management can select an actually observed Fragment scope. Fragment roots, sensitive descendant resources and cross-scope containers cannot themselves be hidden. A capped or incomplete menu scan fails open. Diagnostic ZIP includes bounded structural resource/class identities for eligible native candidates and counts of ambiguous identities, unresolved scopes, scan budgets and skipped hybrid surfaces; no free text or hybrid contents. This supplies actual runtime evidence for the next component-specific work, not a fabricated Compose/Lynx adapter.

## Official APK 410401 native contracts

Actual historical APK SHA-256 c9233ff255f6e44d59b82639653d69de71866039a38d116bd35102e22bedbfa5; 53 DEX, 573033 class definitions, 2202918 encoded method definitions, 1696497 encoded field definitions. The entire DEX inventory was indexed; targeted method bytecode was inspected, not every method decompiled.

Native long-press module visibility and feed module visibility use verified Kiwi contracts and exact module/route identities. Share action and channel use the actual typed share builder, discovered from CommonShareDialog constructor wrapper, uniquely validated by List.add invocation. No fixed obfuscated owner/method name. These are independent dynamic categories; prior view fallback remains. Static evidence does not establish runtime hit or complete scene coverage.

### Native sidebar and anchor gates

The sidebar's real cell eligibility contract is derived from the sole abstract boolean/no-argument method and its typed constructor configuration. Live concrete classes are registered once as they appear; rules use `isHomeSideBar + getBusinessId + getBusinessType`, with explicit optional-business allowlist and sensitive entries protected. No network interception. Common anchor provider eligibility is derived from the unique boolean `(VideoItemParams, CommonAnchorBasicInfoStruct, enum)` contract, then matched against current DEX; selected rules use feed event type, numeric type/subtype, and provider class. No per-content IDs or titles. Payment and generic provider adapters are not targeted. These are candidate implementations pending device validation.

## Generic Kiwi lifecycle discovery

The fixed concrete module array is removed. The final typed `QUIModule.init(Context, QUIManager, QUIModule)` is the single discovery entry; eligible actual subclasses resolve their concrete or inherited `visibility(QModel):int` implementation, and each method is registered only once with bounded discovery. The visibility callback preserves native non-visible results, checks leaf status and actual model or parent chain, then uses a common native decision helper shared with sidebar, anchor, and share. Optional cross-page Kiwi candidates require same named business family and an actual parent scope; no core container, editor, hybrid renderer, unknown model or sensitive entry is forced hidden. This is discovery, not proof that every runtime page has Kiwi modules.

Menu/feed route resolution is independent of the common Kiwi lifecycle, so a missing route does not disable other scenes. Anchor eligibility registration validates the typed interface even on inherited/obfuscated method owners; actual receiver class and model are still checked before suppression. Sidebar registers eligible component gates on construction independent of whether discovery is currently enabled, and native callbacks short-circuit when neither discovery nor selections are active. No full background view scan.

## Remaining page-framework adapters

NativePageContracts installs independent search, profile, UI2 comment, Rips IM and live Widget routes. Search and profile use native decision/list boundaries; comment, IM and live preserve host binding/lifecycle and apply reversible GONE to a verified independently owned view. This does not suppress conversation/message data, comment input, core playback, safety or payment UI. Actual render family must be matched at runtime; opaque hybrid renderers are supported only when a proven optional business owner wraps the whole view, not as arbitrary internal child manipulation. Source coverage is not equivalent to complete device coverage.

### Hybrid business card and owned view refinements

Search mixed cards are now filtered at a proven full-list presentation boundary (only actual search adapters and homogeneous SearchMixFeed lists). Native-owned comment/IM/live view guards track layout dirtiness, not a bounded tree walk on every frame; detach releases visibility and observers, reattach rebinds without a global scan. Selection counters are counted only when a profile/search list actually changes. Hybrid internals remain opaque unless a business-specific verified owner supplies a component boundary.

### Pagination and consolidated runtime status

Full refresh and incremental search-card routes use independently validated signatures and native notification contracts. A filtered append/prepend must preserve the previously bound list by reference identity and order, otherwise fail open. Dynamic management shows selected/candidate and hit counts; diagnostics list exact guard registration/call states for native contracts and protected skips. No claim of complete real-device effects or arbitrary Compose/Lynx child coverage.

## Shared module dashboard
The standalone home/status/tools routes now follow YToutiao's Xhongguo-derived common dashboard. Feature settings and compact host settings retain their existing typed storage and renderer. Independent status displays configuration counts only; host evidence remains available from the actual Douyin menu diagnostic export.

## Shared catalog migration (0.2.23)
The standalone feature page uses CommonCatalogHost directly, with native Boolean/Integer/String values, dependencies, search, favorites, grouped bulk selection, and the original SettingsStore validation. The injected compact panel retains its existing renderer and validated storage. No direct unvalidated preference writes are introduced.

## Fixed cleanup catalog expansion
63 independent default-off options expose the existing native contracts in the standalone and host settings catalog. Exact class names for APK-observed components and scoped optional business-ID families feed the same native selection decision as dynamic rules. Existing report/security/input/playback protection and native lifecycle checks stay intact. No requirement to discover before using fixed options. Native visibility/model gates re-evaluate on the next original bind or rebuild. Owned views refresh on configuration changes. No global view scan or raw text match added. Dynamic rules remain separate.

## Further optional component coverage
58 additional default-off fixed options, including verified out-of-package Kiwi leaves, exact optional UI2/Rips/LiveWidget classes and a separate sidebar component route. Only existing verified business boundaries are extended; no raw message or comment filtering, no disabling safety prompts, no whole player/root deletion. Comment GIF uses a typed widget lifecycle; JustSaw waits for lazy view inflation via attached layout events. Search/profile semantic ID families remain runtime-dependent.

Added four more fixed options for fans group assistant, notification promotion, live visual task banners, and live share/group guidance. Fixed options are indexed by scene and native action counts are tracked independently. No discovery persistence from pre-draw. Native lists count only committed changes, owned views count only GONE transitions. The verified optional widget roots may contain dedicated carousel or GIF lists; nested children are still checked against playback/input guards. Exact Kiwi leaves can use typed view ownership fallback. Nonvisual countdown reporting and broadcast startup controls remain untouched.

### Category organization
Fixed cleanup choices use business subpages; host-local dynamic management uses the same business category titles where a scene has a known scope. Shared dynamic framework scenes remain separate. The dynamic picker displays all overlapping fixed-option names without changing native selection semantics or stored rules. Module appearance and local settings panel are canonical settings pages with tool shortcuts.

### Unified right-side controls
Likes, comments, shares and collects have one canonical opacity/hide setting each. Native FeedDigg/Comment/Share/Collect visibility is the primary whole-component hide boundary; the fallback applies opacity/visibility to a proven icon/count pair only. Old count-only flags and option 6 are read as whole-control hide; writing the canonical setting removes the deprecated count flag. Schema-1 backup imports also normalize old values. Avatar and follow remain one FeedAvatarModule setting. Native gate is disabled for the opacity rules when pause-restore is enabled, leaving the reversible paired-view fallback responsible. No changes to dynamic rule identities.

### Canonical settings revision
Comment search and external sharing each expose a single switch while retaining both original native match routes. Ordinary live banners and task banners are independent; old broad-banner preferences migrate on the first relevant write. Playback completion uses a single native/pause/next mode, and speed includes inherit as an exclusive choice. Schema 2 backup writes canonical values; schema 1 imports preserve old precedence. Ads can be enabled independently without activating other filters. Added twelve opt-in native menu/feed candidates from the prior APK inventory; the existing actual ancestry/model/leaf checks remain mandatory. Runtime effectiveness needs device evidence.

### Reversible pause restoration
When enabled in the ordinary recommendation feed, validated Kiwi leaf bindings retain their native construction and use a proven private view root for reversible GONE. The typed final setter and actual model route establish ownership; shared parent roots and unsafe trees are rejected. Confirmed playback pause restores selected owned roots; resume reapplies them. Legacy paired-view fallback yields to owned feed roots. No new periodic task: the existing active playback state poll drives updates. Other feeds retain original gate behavior. First binding and device compatibility must be verified.

### Native background audio reference contract
APK 410401 classes21/34: KeepBgPlayServiceImpl implements IKeepBgPlayService. LIZJ reads `enable_keep_bg_play` after the LIZLLL availability gate; LJ reads `enable_keep_bg_play_new` and scene state. LIZIZ is the official persistent setter; LJII reads `bg_play_switch_scene`; neither is modified. A default-off module policy resolves both getters by unique DEX literals/Keva signatures on the reference build, preserves capability gate and scene selection, and conflicts atomically with the module's background-pause policy. The original KeepBgPlayComponent, MediaSessionComponent and AudioFocusControllerService retain control. No separate media session, foreground service or persistent host preference write; lock-screen/audio-focus behavior requires device verification. Other APK builds fail closed until verified.

### Duplicate scope and custom intro
The former independent same-page/across-page flags map to a single four-state range without losing the legacy cross-only combination. Custom intro time (0–300 seconds) passes the existing verified seek boundary and retains at least five seconds of content. Fixed reference background registration also catches PackageManager.NameNotFoundException.

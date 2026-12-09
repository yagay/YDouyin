# Official Douyin APK 41.4.0 / 410401 — static cleanup evidence

Original user upload 2026-12-05; 356347552 bytes. SHA-256 c9233ff255f6e44d59b82639653d69de71866039a38d116bd35102e22bedbfa5. 53 DEX; full encoded definition inventory (573033 classes, 2202918 methods, 1696497 fields); 1610 direct/indirect QUIModule descendants. These are static counts, not runtime coverage.

| DEX | Observed contract | Bytecode / implementation evidence |
| --- | --- | --- |
| classes44.dex | QUIModule.init(Context, QUIManager, QUIModule):void | Calls subModules(), stores returned List; getSubModules() reads cached List. |
| classes27.dex | LongPressPanelAbsModule.visibility(QModel):int | Final method, uses native 8 visibility and LJIJ(LongPressPanelParams). |
| classes27.dex | LongPressPanelAbsModule.subModules():List | Calls child-list method then records class mapping; do not blindly remove cached lists. |
| classes27.dex | LPPDouPlusModule.moduleName():String | Constant LPPDouPlusModule. |
| classes48.dex | FeedDiggModule.visibility(QModel):int | Own native visibility result; FeedAvatar/Collect/Comment/Share modules also declare visibility. |
| classes21.dex | FeedEntryModule.visibility(QModel):int | Calls eligibility, checks entry conflicts and child visibility; FeedBottomBaseModule uses VideoItemParams.getEventType. |
| classes9.dex | CommonShareDialog constructor(Activity, wrapper) | Wrapper exposes typed builder with add methods; observed X.0VY0 / X.0VY2 in this APK only. |
| classes9.dex | builder add(SheetAction), add(Channel):void | Separate List.add operations; action/channel both expose key():String. Resolve by structure and invoke, not obfuscated names. |
| classes17.dex | HomeSideBarDataViewModel.wF(List,boolean):void | Fetches dynamic business IDs; network fetch is not UI list binding, do not filter here. |
| classes17.dex | BaseSideBarCellComponent.LJIILIIL():String | Reads business identity using current bottom tab; more call-chain work required before changing visibility. |

Additional actual named modules: LPPDouShopModule, LPPAiNoteModule, LPPRewardModule, LPPLocalPromotionModule, LPPScanQrCodeModule, LPPShootDuetModule, LPPCreateGroupShareModule, LPPAddWatchLaterModule, LPPListenAwemeModule. FeedNormalSearchBarModule and FeedCommonPrioritySearchBarModule derive FeedBottomBaseModule; FeedAnchorFrameworkModule derives FeedEntryModule. AnchorContainerComponentRegister.LLJIJIL(Aweme):List is a null-return stub in this build and is not a valid list filter. Sidebar has BaseSideBarCellComponent, BaseSideBarLynxComponent, HomeSideBarBean and distinct business components. APK includes AndroidX Compose and Lynx surfaces, but no verified semantic child deletion contract yet.

Implemented first native data/visibility adapters; remaining: individual anchor business providers and sidebar model-to-view binding, native comment/message/search/live per-scene contracts, hybrid template business identity. No blanket interception of Compose, Lynx or network fetching. No real-device verification.

## Additional bytecode-confirmed business gates

- classes17.dex: `HomeSideBarLogicManager.LJII(List,List,List)` enumerates group `getItems`, reads `getBusinessId/getBusinessType`, creates `BaseSideBarCellComponent` via typed constructor and checks its abstract zero-argument boolean gate before adding component. `HomeSideBarContainerViewModel.YF` uses the same gate. Configuration provides `getBusinessId`, `getBusinessType`, `isHomeSideBar`. 82 static descendants; 46 gate overrides. Hook derives constructor/gate/getter structurally, discovers live subclasses, not hard-coded obfuscated names.
- classes12.dex: `FeedAnchorFrameworkModule` calls framework eligibility helper; classes47.dex helper reads `Aweme.commonAnchor.basicInfo`, resolves provider by `type`, invokes `IFeedAnchorFrameworkService` typed boolean gate. 36 DEX method definitions matching interface signature (including abstract declaration). Model public fields `type/subType` verified. Examples: ECFeedGoodsAnchor, ECShopStoreAnchorImpl, BookFeedAnchorImpl, FilmFeedAnchorImpl, MiniAppFeedAnchorImpl, GamePromoteFeedAnchorImpl, LiveReserveAnchorImpl. Provider gate is preferred to mutating Aweme. Unsafe/ambiguous or generic providers excluded; no blanket mutation of anchorList or hybrid views.

### Generic initialization contract

In classes44.dex, QUIModule.init(Context, QUIManager, QUIModule) is public final (flags 17); bytecode stores parent, calls init(Context), presenter(), then subModules() and caches it. getParent/getSubModules are final. visibility(QModel):int is public and non-final, so intercept actual implementation at runtime, not an array of known classes. The actual descendant inventory includes TabLandGuideModule, QuickSwipeGuideModule, LPPAskAIEntranceModule (search), VisualCardAnchorModule and VisualCardNativeAnchorModule (visual search); these motivate optional generic business-family matching, not claims of runtime hits. The APK also contains sensitive group/renderer modules that are not candidates.

## Remaining native page frameworks

- classes49.dex SearchService.shouldBlockSearchEntrance(String):boolean delegates to SearchServiceDelegate. classes13.dex CommentPageSearchModule uses `half_screen_top_loupe` and native result drives GONE. Hook respects native true, limits IDs to optional entrances.
- classes22.dex ICardEntryContainer typed `(Scene,List):void`; PandaCardEntriesServiceV3 implementation removes existing views and iterates Kotlin Pair.second before adding View. BaseCardEntryView.getCardId/getCardType provide structural business identity. Filter a copied list only in actual display scenes, not edit/management or account data, preserving unknown and last entries.
- classes13.dex arch.ui2.UIModule unique `(View):void` binder stores shared root; CommentAnchorModule and CommentProfileAnchorModule override it and populate a nested set of View fields. Outer owned child is derived from actual field containment (not hard-coded f). CommentPageSearchModule similarly binds FrameLayout and image. No shared-root deletion.
- classes33.dex RipsUI.onViewCreated(View):void, final getRootView():View. Message recommendation/guide UI can use proven owned root; individual message cells and security warnings excluded.
- classes11.dex WidgetManager unique `(Widget,ViewGroup,View):void` calls addView and lifecycle.addObserver; Widget.contentView/containerView are assigned. Preserve lifecycle and hide only verified optional live widget content. KMP/Compose/Lynx are opaque within independently identified business widget; no raw template/semantic-tree interception.

- classes14.dex SearchVideoMixFeedAdapter and SearchCellFeedAdapter call BaseAdapter.setData(List); classes25.dex BaseAdapter stores list and notifyDataSetChanged. SearchMixFeed.getGeneralCardName delegates SearchCardTypeId.getCardName, and DynamicPatch.cardTypeName/hasVideo are typed fields. New scoped full replacement filter recognizes optional mixed card business types, including dynamic patches without video, preserving user/video results and unknown identities. Incremental range notification path is intentionally not hooked until its index invariants are independently verified. No raw template URLs/JSON or renderer child manipulation.

- classes25.dex BaseAdapter.getData returns current backing list; getBasicItemCount returns its size; setDataAfterLoadMore/setDataAfterLoadLatest both assign the new list and branch to notifyDataSetChanged or notifyItemRangeInserted. Incremental filtering now uses separate typed, DEX-validated routes and checks old visible object-identity prefix (append) or suffix (prepend) before changing input. Unknown/index-unsafe transitions retain the original host result and increment protected-skip diagnostics.

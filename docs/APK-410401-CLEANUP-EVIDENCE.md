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

## Fixed catalog follow-up
Re-read the original APK class-definition inventory (573033 definitions, 53 DEX). The following named classes exist under the verified ancestry/contract families; class existence is not proof of a runtime hit. All newly added options default off, are independent from discovery and share the original scene validation, owned-root checks and native gate. Business-ID families match only identifiers accepted by the existing runtime scene validator; their concrete IDs remain runtime-discovered, not statically asserted.

- 隐藏 AI 笔记: `NATIVE_MENU` / class / `LPPAiNoteModule`
- 隐藏问 AI: `NATIVE_MENU` / class / `LPPAskAIEntranceModule`
- 隐藏添加稍后再看: `NATIVE_MENU` / class / `LPPAddWatchLaterModule`
- 隐藏听视频: `NATIVE_MENU` / class / `LPPListenAwemeModule`
- 隐藏抖店入口: `NATIVE_MENU` / class / `LPPDouShopModule`
- 隐藏本地推广: `NATIVE_MENU` / class / `LPPLocalPromotionModule`
- 隐藏打赏入口: `NATIVE_MENU` / class / `LPPRewardModule`
- 隐藏建群分享: `NATIVE_MENU` / class / `LPPCreateGroupShareModule`
- 隐藏收藏为表情: `NATIVE_MENU` / class / `LPPCollectToEmojiModule`
- 隐藏共享相册: `NATIVE_MENU` / class / `LPPIMSharedAlbumModule`
- 隐藏后台播放分享入口: `NATIVE_MENU` / class / `LPPFeedShareBgPlayModule`
- 隐藏作者头像与关注区域: `FEED_MODULE` / class / `FeedAvatarModule`
- 隐藏视频底部搜索推荐: `FEED_MODULE` / class / `FeedNormalSearchBarModule,FeedCommonPrioritySearchBarModule`
- 隐藏地点商品卡: `FEED_MODULE` / class / `FeedPoiSpuCardModule`
- 隐藏地点评分与点评: `FEED_MODULE` / class / `FeedPoiRatingInfoModule,FeedPoiUserRateModule,FeedPoiCommentCardModule`
- 隐藏地点热门标签: `FEED_MODULE` / class / `FeedPoiDouHotTagModule`
- 隐藏地点达人引导卡: `FEED_MODULE` / class / `FeedPoiKeyUserGuideCardModule`
- 隐藏滑动及切换引导: `FEED_MODULE` / class / `QuickSwipeGuideModule,TabLandGuideModule,FeedC2InternalGuideModule`
- 隐藏分享完成提示: `FEED_MODULE` / class / `FeedBottomShareCompleteModule`
- 隐藏商品、店铺锚点: `ANCHOR` / token / `goods,shop,store,order`
- 隐藏地点与本地生活锚点: `ANCHOR` / token / `poi`
- 隐藏游戏与小游戏锚点: `ANCHOR` / token / `game`
- 隐藏小程序锚点: `ANCHOR` / token / `miniapp`
- 隐藏小说与图书锚点: `ANCHOR` / token / `book`
- 隐藏电影与剧场锚点: `ANCHOR` / token / `film,theater,movie`
- 隐藏音乐业务锚点: `ANCHOR` / token / `music`
- 隐藏特效与合拍锚点: `ANCHOR` / token / `effect,duet`
- 隐藏直播预约锚点: `ANCHOR` / token / `reserve`
- 隐藏公益锚点: `ANCHOR` / token / `welfare`
- 隐藏评论顶部搜索入口: `SEARCH_ENTRANCE` / exact / `half_screen_top_loupe`
- 隐藏评论区业务锚点: `COMMENT_MODULE` / class / `CommentAnchorModule`
- 隐藏评论区主页锚点: `COMMENT_MODULE` / class / `CommentProfileAnchorModule`
- 隐藏评论顶部搜索组件: `COMMENT_MODULE` / class / `CommentPageSearchModule`
- 隐藏私信常见问题推荐: `IM_COMPONENT` / class / `InputFaqRecommendUI,SingleInputFaqRecommendUI,RecommendQuestionWidgetUI`
- 隐藏私信智能回复建议: `IM_COMPONENT` / class / `SmartAssistantSuggestMsgUI`
- 隐藏私信表情推荐: `IM_COMPONENT` / class / `RecommendEmojiUI`
- 隐藏私信灵感引导卡: `IM_COMPONENT` / class / `DSInspireGuideCardUI`
- 隐藏直播运营横幅: `LIVE_WIDGET` / class / `BottomRightBannerWidget,TopRightBannerWidget,TopLeftActivityBannerWidget,ActivityTopBannerWidget,TaskBannerKmpWidget`
- 隐藏直播切换推荐: `LIVE_WIDGET` / class / `RecommendSwipeWidget`
- 隐藏直播关注引导: `LIVE_WIDGET` / class / `FollowGuideWidget`
- 隐藏直播游戏推荐: `LIVE_WIDGET` / class / `GameSuggestionWidget`
- 隐藏直播公益卡片: `LIVE_WIDGET` / class / `WelfareProjectCardWidget,WelfareProjectBottomRightCardWidget`
- 隐藏搜索推荐词及相关搜索卡: `SEARCH_CARD` / token / `recommend_word,recom_word,related_search,hot_search,guess_word,search_suggest`
- 隐藏搜索商品与购物卡: `SEARCH_CARD` / token / `goods,commodity,shop_card,mall_card`
- 隐藏搜索推广及优惠券卡: `SEARCH_CARD` / token / `promotion,coupon,advert,ad_card`
- 隐藏搜索游戏与小程序卡: `SEARCH_CARD` / token / `game_card,miniapp,mini_app`
- 隐藏搜索活动及引导卡: `SEARCH_CARD` / token / `welfare,questionnaire,guide_card,activity_card,banner`
- 隐藏推荐、热点与相关搜索入口: `SEARCH_ENTRANCE` / token / `recommend,suggest,guess,hotspot,hot_search,related_search,visual_search,search_picture,search_tag,search_bubble,search_guide,search_card`
- 隐藏侧边栏购物、订单入口: `SIDEBAR` / token / `shop,mall,order`
- 隐藏侧边栏推广、优惠券与福利: `SIDEBAR` / token / `coupon,promotion,douplus,welfare,benefit,activity,banner`
- 隐藏侧边栏游戏、小程序入口: `SIDEBAR` / token / `game,miniapp,mini_app,microapp`
- 隐藏侧边栏短剧、影院、铃声入口: `SIDEBAR` / token / `playlet,cinema,ringtone,musician`
- 隐藏侧边栏历史、收藏、稍后再看: `SIDEBAR` / token / `history,collect,watch_later,watchlater,recent`
- 隐藏个人主页购物、订单功能卡: `PROFILE_CARD` / token / `shop,mall,order`
- 隐藏个人主页推广、福利及活动卡: `PROFILE_CARD` / token / `promotion,douplus,coupon,welfare,benefit,activity`
- 隐藏个人主页游戏及小程序卡: `PROFILE_CARD` / token / `game,miniapp,mini_app,microapp`
- 隐藏个人主页短剧、影院、铃声卡: `PROFILE_CARD` / token / `playlet,cinema,ringtone,musician`
- 隐藏个人主页历史、收藏及稍后再看: `PROFILE_CARD` / token / `history,collect,watch_later,watchlater`
- 隐藏微信、QQ、微博等外部分享渠道: `SHARE_CHANNEL` / exact / `weixin,weixin_friend,weixin_moments,wechat,wechat_moments,qq,qzone,weibo`
- 隐藏建群与共享相册分享操作: `SHARE_ACTION` / exact / `create_group,create_group_share,shared_album,im_shared_album`
- 隐藏分享面板作品推广操作: `SHARE_ACTION` / exact / `douplus,dou_plus,promote,promotion`
- 隐藏搜同款、视觉搜索锚点: `KIWI_COMPONENT` / class / `VisualCardAnchorModule,VisualCardNativeAnchorModule`
- 隐藏新增推广、优惠券、红包任务: `POPUP` / token / `promotion,coupon,redpacket,goldbooster`

### Further fixed catalog entries
- 隐藏添加离线缓存: `NATIVE_MENU` / `LPPAddCacheVideoModule`
- 隐藏投屏入口: `NATIVE_MENU` / `LPPCastIconModule`
- 隐藏跨设备续播: `NATIVE_MENU` / `LPPMultiDeviceResumeModule,LPPPCResumeModule`
- 隐藏自动播放入口: `NATIVE_MENU` / `LPPAutoPlayModule`
- 隐藏定时关闭入口: `NATIVE_MENU` / `LPPTimingCloseModule`
- 隐藏特别关注入口: `NATIVE_MENU` / `LPPSpecialFollowModule`
- 隐藏转发给好友: `NATIVE_MENU` / `LPPForward2FriendModule`
- 隐藏发布日常与回忆入口: `NATIVE_MENU` / `LPPStory25AutoFilmModule,LPPPublishMemoryModule,LPPLiveForward2StoryModule,LongPressPanelStoryDynamicModule,LongPressPanelStrangeStoryModule`
- 隐藏更新提醒入口: `NATIVE_MENU` / `LPPUpdateReminderModule`
- 隐藏金色点赞入口: `NATIVE_MENU` / `LPPGoldLikeVideoModule`
- 隐藏弹幕开关入口: `NATIVE_MENU` / `LPPDanmakuSwitchModule`
- 隐藏清晰度入口: `NATIVE_MENU` / `LPPResolutionChangeModule`
- 隐藏倍速入口: `NATIVE_MENU` / `LPPControlSpeedModule`
- 隐藏关注商品入口: `NATIVE_MENU` / `LongPressPanelLifeFollowSpuCardModule`
- 隐藏视频文案区域（独立叶组件）: `FEED_MODULE` / `FeedTitleModule`
- 隐藏视频底部音乐信息: `FEED_MODULE` / `FeedVideoMusicBlockModule`
- 隐藏视频详情面板入口: `FEED_MODULE` / `DetailPagePanelAnchorModule`
- 隐藏搜同款与视频截图搜索: `NATIVE_MENU` / `LPPSearchPictureModule,LPPSearchVideoSnapshotModule`

Confirmed names exist in the class definition index; the leaf and typed native gate still determine eligibility. New dynamic promotion contracts are registered during the existing DEX startup scan, not a background poll. Their fixed flag goes through the same native decision.

## Further verified 410401 classes and routes

Class-definition ancestry re-read from the original 53 DEX files (573033 entries). Video group/format entrances and playlet/paused search tag are Kiwi modules outside feed.*; share-fission leaf modules have a dedicated root hierarchy and the TopGuide container includes a BackUIModule, which is deliberately protected. Discover stagger cards and SearchAi entrance classes derive SearchBaseUIModule -> QUIModule; DetailPagePanel playlet description derives DetailPagePanelAbsModule. Comments: UI2 quick emoji binder resolves a dedicated ViewGroup (resource 0x7f0a56b6); EasterEgg binds its own ViewGroup (0x7f0a4249); AiClone resolves a DuxImageView (0x7f0a0658); JustSaw stores a ViewStub (0x7f0a641c) and a shared comment list container which must never be hidden. QuickGifWidget derives BaseCommentJediWidget -> com.bytedance.widget.Widget, with separate View and ViewGroup fields; final create$widget_release is the widget lifecycle boundary. IM PigeonDaren and B2C guide top bars are actual RipsUI subclasses. RedirectTrafficTipsUI lives under safetywarning, deliberately protected. LiveHotSpot, SimpleRankEntrance, LiveHashtag and LiveCommerceTips have LiveWidget ancestry. Sidebar named classes inherit BaseSideBarCellComponent; new route qualifies by actual type and home/profile config, even if server IDs are opaque.

- 隐藏进群入口: `FEED_MODULE` / class / `FeedEnterGroupEntranceModule`
- 隐藏互动格式入口: `FEED_MODULE` / class / `FeedEnterFormatEntranceModule`
- 隐藏分享裂变底部按钮: `KIWI_COMPONENT` / class / `BottomShareButtonUIModule`
- 隐藏分享裂变挂件和引导: `KIWI_COMPONENT` / class / `PendantBottomUIModule,PendantClickUIModule,PendantFirstGuideUIModule,PendantTopUIModule,SloganUIModule`
- 隐藏视频短剧推荐入口: `FEED_MODULE` / class / `FeedPlayletRecommendEntranceModule,PlayletRecommendUIModule`
- 隐藏暂停搜同款标签: `FEED_MODULE` / class / `FeedSearchTagModule`
- 隐藏视频详情推荐短剧文案: `KIWI_COMPONENT` / class / `PlayletRecommendDescModule`
- 隐藏评论 GIF 表情推荐: `COMMENT_MODULE` / class / `QuickGifWidget`
- 隐藏评论彩蛋组件: `COMMENT_MODULE` / class / `CommentEasterEggModule`
- 隐藏评论刚刚看过提示: `COMMENT_MODULE` / class / `CommentJustSawModule`
- 隐藏评论快捷表情推荐: `COMMENT_MODULE` / class / `QuickEmojiCommentModule`
- 隐藏评论底部分享入口: `COMMENT_MODULE` / class / `BottomShareModule`
- 隐藏评论 AI 分身入口: `COMMENT_MODULE` / class / `CommentAiCloneSwitchModule`
- 隐藏搜索 AI 顶部入口: `KIWI_COMPONENT` / class / `SearchAiBarEntranceUiModule`
- 隐藏搜索 AI 底部悬浮入口: `KIWI_COMPONENT` / class / `SearchAiBottomEntranceUiModule`
- 隐藏搜索结果调查问卷: `KIWI_COMPONENT` / class / `StaggerCardQuestionnaireModule,StaggerCardQuestionnaireV2Module`
- 隐藏搜索结果推荐理由: `KIWI_COMPONENT` / class / `StaggerCardRecommendReasonModule`
- 隐藏搜索结果用户标签: `KIWI_COMPONENT` / class / `StaggerCardUserTagModule`
- 隐藏搜索结果推荐标记: `KIWI_COMPONENT` / class / `StaggerCardRecommendModule,StaggerCardRecommendForUnQuickCardModule`
- 隐藏商家达人推广提示: `IM_COMPONENT` / class / `PigeonDarenTipUI,SinglePigeonDarenTipUI`
- 隐藏商家会话引导: `IM_COMPONENT` / class / `PigeonGuideTopBarUI,B2CGuideTipTopBarUI`
- 隐藏陌生人互动引导: `IM_COMPONENT` / class / `GagasStrangerA2AGuideCardUI`
- 隐藏自动问候与群聊表情推荐: `IM_COMPONENT` / class / `AutoGreetingEmojiBarUI,GroupGreetingEmojiBarUI,AutoEmojiUI`
- 隐藏私信 AI 聊天引导: `IM_COMPONENT` / class / `GuideUI`
- 隐藏直播购物提示: `LIVE_WIDGET` / class / `LiveCommerceTipsWidget`
- 隐藏直播热点榜单: `LIVE_WIDGET` / class / `LiveHotSpotWidget`
- 隐藏直播排行榜入口: `LIVE_WIDGET` / class / `SimpleRankEntranceWidget`
- 隐藏直播热门话题标签: `LIVE_WIDGET` / class / `LiveHashtagWidget`
- 隐藏直播普通操作引导: `LIVE_WIDGET` / class / `CommonGuideWidget`
- 隐藏侧边栏抖店推荐: `SIDEBAR_COMPONENT` / class / `ProfileDouShopRecommendComponent`
- 隐藏侧边栏自助广告: `SIDEBAR_COMPONENT` / class / `ProfileSelfHelpAdComponent`
- 隐藏侧边栏本地推广: `SIDEBAR_COMPONENT` / class / `ProfileLocalPromotionComponent`
- 隐藏侧边栏抖加推广: `SIDEBAR_COMPONENT` / class / `ProfileDouPlusComponent`
- 隐藏侧边栏金币中心: `SIDEBAR_COMPONENT` / class / `CoinCenterSideBarCellComponent`
- 隐藏侧边栏公益与福利卡: `SIDEBAR_COMPONENT` / class / `ProfilePublicBenefitComponent,ProfileFreeCardComponent`
- 隐藏侧边栏创作者中心: `SIDEBAR_COMPONENT` / class / `ProfileCreatorCenterComponent,ProfileSideBarCcmComponent`
- 隐藏侧边栏企业服务: `SIDEBAR_COMPONENT` / class / `ProfileEnterpriseComponent`
- 隐藏侧边栏邀请码: `SIDEBAR_COMPONENT` / class / `ProfileInviteCodeComponent`
- 隐藏侧边栏伙伴列表: `SIDEBAR_COMPONENT` / class / `ProfilePartnerListComponent`
- 隐藏侧边栏我的热点: `SIDEBAR_COMPONENT` / class / `ProfileMyVeryHotComponent`
- 隐藏侧边栏最近浏览用户: `SIDEBAR_COMPONENT` / class / `RecentlyUsersComponent`
- 隐藏侧边栏天气: `SIDEBAR_COMPONENT` / class / `WeatherDiffViewCellComponent`
- 隐藏侧边栏出行服务: `SIDEBAR_COMPONENT` / class / `HostTripSideBarComponent`
- 隐藏侧边栏听视频: `SIDEBAR_COMPONENT` / class / `ProfileListenVideoComponent`
- 隐藏侧边栏离线模式及缓存入口: `SIDEBAR_COMPONENT` / class / `ProfileOfflineModeComponent,ProfileCacheComponent`
- 隐藏侧边栏宝藏学校: `SIDEBAR_COMPONENT` / class / `ProfileTreasureSchoolComponent`
- 隐藏侧边栏社区建设入口: `SIDEBAR_COMPONENT` / class / `ProfileCommunityBuildingComponent`
- 隐藏侧边栏最近使用小程序: `SIDEBAR_COMPONENT` / class / `RecentlyUseAppsComponent,ProfileMicroAppListComponent`
- 隐藏侧边栏开放服务入口: `SIDEBAR_COMPONENT` / class / `ProfileOpenServiceComponent`
- 隐藏个人主页创作者服务卡: `PROFILE_CARD` / token / `creator`
- 隐藏个人主页企业服务卡: `PROFILE_CARD` / token / `enterprise`
- 隐藏个人主页邀请、伙伴卡: `PROFILE_CARD` / token / `invite,partner`
- 隐藏个人主页金币中心卡: `PROFILE_CARD` / token / `coin`
- 隐藏个人主页自助广告卡: `PROFILE_CARD` / token / `self_help_ad,advertising`
- 隐藏个人主页热点卡: `PROFILE_CARD` / token / `hotspot,very_hot`
- 隐藏个人主页天气、出行卡: `PROFILE_CARD` / token / `weather,trip,travel`
- 隐藏个人主页听视频及离线卡: `PROFILE_CARD` / token / `listen,offline,cache`
- 隐藏个人主页最近浏览用户卡: `PROFILE_CARD` / token / `recent_user,visited_user`

### Final targeted follow-up
- Rips FansGroupAssistantEntry/FansGroupAssistantLayoutUI (classes27) and NoticePushGuideUI (classes40), DuoshanNoticePushBannerUI (classes33) are independent optional business UIs; no OS notification permission changes.
- ShareGuideWidget (classes8) has a unique void(FrameLayout) presentation routine calling Dialog.getWindow/isShowing and creating its own ShareGuideDialog. Hook this dedicated presentation boundary, not global Dialog.show. CountdownTaskWidget (classes11) is nonvisual countdown/token reporting business logic, ShowCountDownWidget (classes8) is broadcast startup countdown; both intentionally protected. TaskBannerKmpWidget is the separately hideable visual task banner.
- Final QUIModule.setView(View)/getView() are verified ownership fields; fallback applies only to the exact optional Kiwi leaves and rejects shared parent views. The UI2 binder name has at most 120 method references across the full APK, within the existing discovery budget. Exact bind contracts and counters are not a device-effect guarantee.
- Search StaggerCardMaskModule has subModules and mixes metadata; no blanket removal. CommentWaterMarkUIModule attribution purpose remains unverified and is preserved.

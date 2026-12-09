package com.yagay.ydouyin;

/** Standalone settings metadata. No host or LSPosed API class dependencies. */
final class SettingsMetadata {
    private SettingsMetadata() {}
    static final String[] ZONES = {"TopLeft", "TopRight", "BottomLeft", "BottomRight"};
    static final String[] CONTROL_ALPHA_LABELS = {"跟随统一设置", "100%（原样）", "75%", "50%", "25%", "隐藏控件（优先整行）", "仅隐藏图标"};
    static final String[] BAR_KEYS = {"alphaTopTab", "alphaBottomTab"};
    static final String[] BAR_LABELS = {"首页顶部栏", "首页底部栏"};
    static final String[] BAR_ALPHA_LABELS = {"跟随抖音", "100%（原样）", "75%", "50%", "25%", "隐藏"};
    static final String[] CONTROL_KEYS = {"alphaLike", "alphaComment", "alphaShare", "alphaCollect", "alphaMusic"};
    static final String[] CONTROL_LABELS = {"点赞图标", "评论图标", "分享图标", "收藏图标", "音乐封面"};
    static final String[] MENU_KEYS = {"hideMenuReport", "hideMenuDislike", "hideMenuDuet", "hideMenuTemplate", "hideMenuWallpaper", "hideMenuQRCode", "hideMenuShareTargets", "hideMenuPromote"};
    static final String[] MENU_LABELS = {"举报", "不感兴趣", "合拍", "拍同款", "设为壁纸", "二维码", "外部分享渠道", "作品推广"};
    static final String[] PROMOTION_KEYS = {"hideRedPacketPromotion", "hideReturningRedPacketPromotion", "hideShareCouponPromotion", "hidePoiCouponPromotion", "hideRedPacketCompensation", "hideReturningRedPacketCompensation"};
    static final String[] PROMOTION_LABELS = {"红包推广", "回流红包推广", "分享优惠券推广", "地点优惠券推广", "红包补偿推广", "回流红包补偿推广"};
    /** Fixed options reuse the same scene validation and native contract as dynamic rules. */
    record CleanupOption(String key,String title,String group,String scene,String match,String values){
        boolean matches(String identity){
            if(identity==null)return false;
            String[] parts=identity.split("\\|",-1);
            String last=parts[parts.length-1];
            if(match.equals("class")){last=last.substring(last.lastIndexOf('.')+1);for(String v:values.split(","))if(last.equals(v))return true;return false;}
            if(match.equals("exact")){for(String v:values.split(","))if(last.equalsIgnoreCase(v))return true;return false;}
            String subject=switch(scene){
                case "SIDEBAR"->parts.length==3?parts[1]+"_"+parts[2]:"";
                case "PROFILE_CARD"->parts.length==3?parts[1]:"";
                case "ANCHOR"->last.substring(last.lastIndexOf('.')+1);
                case "POPUP"->last.substring(last.lastIndexOf('.')+1);
                default->last;
            };
            subject=subject.toLowerCase(java.util.Locale.ROOT);
            for(String v:values.split(","))if(subject.contains(v))return true;
            return false;
        }
    }
    static final java.util.List<CleanupOption> CLEANUP_OPTIONS=java.util.List.of(
        new CleanupOption("hideNativeAiNote","隐藏 AI 笔记","原生长按菜单","NATIVE_MENU","class","LPPAiNoteModule"),
        new CleanupOption("hideNativeAskAi","隐藏问 AI","原生长按菜单","NATIVE_MENU","class","LPPAskAIEntranceModule"),
        new CleanupOption("hideNativeWatchLater","隐藏添加稍后再看","原生长按菜单","NATIVE_MENU","class","LPPAddWatchLaterModule"),
        new CleanupOption("hideNativeListen","隐藏听视频","原生长按菜单","NATIVE_MENU","class","LPPListenAwemeModule"),
        new CleanupOption("hideNativeShop","隐藏抖店入口","原生长按菜单","NATIVE_MENU","class","LPPDouShopModule"),
        new CleanupOption("hideNativeLocalPromote","隐藏本地推广","原生长按菜单","NATIVE_MENU","class","LPPLocalPromotionModule"),
        new CleanupOption("hideNativeReward","隐藏打赏入口","原生长按菜单","NATIVE_MENU","class","LPPRewardModule"),
        new CleanupOption("hideNativeGroupShare","隐藏建群分享","原生长按菜单","NATIVE_MENU","class","LPPCreateGroupShareModule"),
        new CleanupOption("hideNativeEmojiCollect","隐藏收藏为表情","原生长按菜单","NATIVE_MENU","class","LPPCollectToEmojiModule"),
        new CleanupOption("hideNativeSharedAlbum","隐藏共享相册","原生长按菜单","NATIVE_MENU","class","LPPIMSharedAlbumModule"),
        new CleanupOption("hideNativeBgShare","隐藏后台播放分享入口","原生长按菜单","NATIVE_MENU","class","LPPFeedShareBgPlayModule"),
        new CleanupOption("hideFeedAvatar","隐藏作者头像与关注区域","播放器控件","FEED_MODULE","class","FeedAvatarModule"),
        new CleanupOption("hideFeedSearch","隐藏视频底部搜索推荐","视频底部与引导","FEED_MODULE","class","FeedNormalSearchBarModule,FeedCommonPrioritySearchBarModule"),
        new CleanupOption("hideFeedPoiGoods","隐藏地点商品卡","视频底部与引导","FEED_MODULE","class","FeedPoiSpuCardModule"),
        new CleanupOption("hideFeedPoiRating","隐藏地点评分与点评","视频底部与引导","FEED_MODULE","class","FeedPoiRatingInfoModule,FeedPoiUserRateModule,FeedPoiCommentCardModule"),
        new CleanupOption("hideFeedPoiHot","隐藏地点热门标签","视频底部与引导","FEED_MODULE","class","FeedPoiDouHotTagModule"),
        new CleanupOption("hideFeedPoiGuide","隐藏地点达人引导卡","视频底部与引导","FEED_MODULE","class","FeedPoiKeyUserGuideCardModule"),
        new CleanupOption("hideFeedSwipeGuide","隐藏滑动及切换引导","视频底部与引导","FEED_MODULE","class","QuickSwipeGuideModule,TabLandGuideModule,FeedC2InternalGuideModule"),
        new CleanupOption("hideFeedShareComplete","隐藏分享完成提示","视频底部与引导","FEED_MODULE","class","FeedBottomShareCompleteModule"),
        new CleanupOption("hideAnchorGoods","隐藏商品、店铺锚点","视频业务锚点","ANCHOR","token","goods,shop,store,order"),
        new CleanupOption("hideAnchorPoi","隐藏地点与本地生活锚点","视频业务锚点","ANCHOR","token","poi"),
        new CleanupOption("hideAnchorGames","隐藏游戏与小游戏锚点","视频业务锚点","ANCHOR","token","game"),
        new CleanupOption("hideAnchorMiniApp","隐藏小程序锚点","视频业务锚点","ANCHOR","token","miniapp"),
        new CleanupOption("hideAnchorBooks","隐藏小说与图书锚点","视频业务锚点","ANCHOR","token","book"),
        new CleanupOption("hideAnchorFilm","隐藏电影与剧场锚点","视频业务锚点","ANCHOR","token","film,theater,movie"),
        new CleanupOption("hideAnchorMusic","隐藏音乐业务锚点","视频业务锚点","ANCHOR","token","music"),
        new CleanupOption("hideAnchorEffect","隐藏特效与合拍锚点","视频业务锚点","ANCHOR","token","effect,duet"),
        new CleanupOption("hideAnchorReserve","隐藏直播预约锚点","视频业务锚点","ANCHOR","token","reserve"),
        new CleanupOption("hideAnchorWelfare","隐藏公益锚点","视频业务锚点","ANCHOR","token","welfare"),
        new CleanupOption("hideCommentSearch","隐藏评论顶部搜索入口","评论区清理","SEARCH_ENTRANCE","exact","half_screen_top_loupe"),
        new CleanupOption("hideCommentAnchor","隐藏评论区业务锚点","评论区清理","COMMENT_MODULE","class","CommentAnchorModule"),
        new CleanupOption("hideCommentProfileAnchor","隐藏评论区主页锚点","评论区清理","COMMENT_MODULE","class","CommentProfileAnchorModule"),
        new CleanupOption("hideCommentSearchModule","隐藏评论顶部搜索组件","评论区清理","COMMENT_MODULE","class","CommentPageSearchModule"),
        new CleanupOption("hideImFaq","隐藏私信常见问题推荐","消息页清理","IM_COMPONENT","class","InputFaqRecommendUI,SingleInputFaqRecommendUI,RecommendQuestionWidgetUI"),
        new CleanupOption("hideImSuggest","隐藏私信智能回复建议","消息页清理","IM_COMPONENT","class","SmartAssistantSuggestMsgUI"),
        new CleanupOption("hideImEmoji","隐藏私信表情推荐","消息页清理","IM_COMPONENT","class","RecommendEmojiUI"),
        new CleanupOption("hideImInspire","隐藏私信灵感引导卡","消息页清理","IM_COMPONENT","class","DSInspireGuideCardUI"),
        new CleanupOption("hideLiveBanners","隐藏直播运营横幅","直播间清理","LIVE_WIDGET","class","BottomRightBannerWidget,TopRightBannerWidget,TopLeftActivityBannerWidget,ActivityTopBannerWidget,TaskBannerKmpWidget"),
        new CleanupOption("hideLiveSwipe","隐藏直播切换推荐","直播间清理","LIVE_WIDGET","class","RecommendSwipeWidget"),
        new CleanupOption("hideLiveFollow","隐藏直播关注引导","直播间清理","LIVE_WIDGET","class","FollowGuideWidget"),
        new CleanupOption("hideLiveGame","隐藏直播游戏推荐","直播间清理","LIVE_WIDGET","class","GameSuggestionWidget"),
        new CleanupOption("hideLiveWelfare","隐藏直播公益卡片","直播间清理","LIVE_WIDGET","class","WelfareProjectCardWidget,WelfareProjectBottomRightCardWidget"),
        new CleanupOption("hideSearchRecommendations","隐藏搜索推荐词及相关搜索卡","搜索页清理","SEARCH_CARD","token","recommend_word,recom_word,related_search,hot_search,guess_word,search_suggest"),
        new CleanupOption("hideSearchCommerce","隐藏搜索商品与购物卡","搜索页清理","SEARCH_CARD","token","goods,commodity,shop_card,mall_card"),
        new CleanupOption("hideSearchPromotion","隐藏搜索推广及优惠券卡","搜索页清理","SEARCH_CARD","token","promotion,coupon,advert,ad_card"),
        new CleanupOption("hideSearchGame","隐藏搜索游戏与小程序卡","搜索页清理","SEARCH_CARD","token","game_card,miniapp,mini_app"),
        new CleanupOption("hideSearchActivity","隐藏搜索活动及引导卡","搜索页清理","SEARCH_CARD","token","welfare,questionnaire,guide_card,activity_card,banner"),
        new CleanupOption("hideSearchOptionalEntrances","隐藏推荐、热点与相关搜索入口","搜索页清理","SEARCH_ENTRANCE","token","recommend,suggest,guess,hotspot,hot_search,related_search,visual_search,search_picture,search_tag,search_bubble,search_guide,search_card"),
        new CleanupOption("hideSidebarCommerce","隐藏侧边栏购物、订单入口","侧边栏清理","SIDEBAR","token","shop,mall,order"),
        new CleanupOption("hideSidebarPromotion","隐藏侧边栏推广、优惠券与福利","侧边栏清理","SIDEBAR","token","coupon,promotion,douplus,welfare,benefit,activity,banner"),
        new CleanupOption("hideSidebarGames","隐藏侧边栏游戏、小程序入口","侧边栏清理","SIDEBAR","token","game,miniapp,mini_app,microapp"),
        new CleanupOption("hideSidebarEntertainment","隐藏侧边栏短剧、影院、铃声入口","侧边栏清理","SIDEBAR","token","playlet,cinema,ringtone,musician"),
        new CleanupOption("hideSidebarHistory","隐藏侧边栏历史、收藏、稍后再看","侧边栏清理","SIDEBAR","token","history,collect,watch_later,watchlater,recent"),
        new CleanupOption("hideProfileCommerce","隐藏个人主页购物、订单功能卡","个人主页清理","PROFILE_CARD","token","shop,mall,order"),
        new CleanupOption("hideProfilePromotion","隐藏个人主页推广、福利及活动卡","个人主页清理","PROFILE_CARD","token","promotion,douplus,coupon,welfare,benefit,activity"),
        new CleanupOption("hideProfileGames","隐藏个人主页游戏及小程序卡","个人主页清理","PROFILE_CARD","token","game,miniapp,mini_app,microapp"),
        new CleanupOption("hideProfileEntertainment","隐藏个人主页短剧、影院、铃声卡","个人主页清理","PROFILE_CARD","token","playlet,cinema,ringtone,musician"),
        new CleanupOption("hideProfileHistory","隐藏个人主页历史、收藏及稍后再看","个人主页清理","PROFILE_CARD","token","history,collect,watch_later,watchlater"),
        new CleanupOption("hideShareExternal","隐藏微信、QQ、微博等外部分享渠道","分享面板清理","SHARE_CHANNEL","exact","weixin,weixin_friend,weixin_moments,wechat,wechat_moments,qq,qzone,weibo"),
        new CleanupOption("hideShareGroup","隐藏建群与共享相册分享操作","分享面板清理","SHARE_ACTION","exact","create_group,create_group_share,shared_album,im_shared_album"),
        new CleanupOption("hideSharePromote","隐藏分享面板作品推广操作","分享面板清理","SHARE_ACTION","exact","douplus,dou_plus,promote,promotion"),
        new CleanupOption("hideVisualSearchAnchor","隐藏搜同款、视觉搜索锚点","搜索页清理","KIWI_COMPONENT","class","VisualCardAnchorModule,VisualCardNativeAnchorModule"),
        new CleanupOption("hideDynamicPromotion","隐藏新增推广、优惠券、红包任务","推广动态清理","POPUP","token","promotion,coupon,redpacket,goldbooster"),
        new CleanupOption("hideNativeCacheVideo","隐藏添加离线缓存","原生长按菜单","NATIVE_MENU","class","LPPAddCacheVideoModule"),
        new CleanupOption("hideNativeCast","隐藏投屏入口","原生长按菜单","NATIVE_MENU","class","LPPCastIconModule"),
        new CleanupOption("hideNativeMultiDevice","隐藏跨设备续播","原生长按菜单","NATIVE_MENU","class","LPPMultiDeviceResumeModule,LPPPCResumeModule"),
        new CleanupOption("hideNativeAutoPlay","隐藏自动播放入口","原生长按菜单","NATIVE_MENU","class","LPPAutoPlayModule"),
        new CleanupOption("hideNativeTimingClose","隐藏定时关闭入口","原生长按菜单","NATIVE_MENU","class","LPPTimingCloseModule"),
        new CleanupOption("hideNativeSpecialFollow","隐藏特别关注入口","原生长按菜单","NATIVE_MENU","class","LPPSpecialFollowModule"),
        new CleanupOption("hideNativeForwardFriend","隐藏转发给好友","原生长按菜单","NATIVE_MENU","class","LPPForward2FriendModule"),
        new CleanupOption("hideNativeStory","隐藏发布日常与回忆入口","原生长按菜单","NATIVE_MENU","class","LPPStory25AutoFilmModule,LPPPublishMemoryModule,LPPLiveForward2StoryModule,LongPressPanelStoryDynamicModule,LongPressPanelStrangeStoryModule"),
        new CleanupOption("hideNativeUpdateReminder","隐藏更新提醒入口","原生长按菜单","NATIVE_MENU","class","LPPUpdateReminderModule"),
        new CleanupOption("hideNativeGoldLike","隐藏金色点赞入口","原生长按菜单","NATIVE_MENU","class","LPPGoldLikeVideoModule"),
        new CleanupOption("hideNativeDanmakuSwitch","隐藏弹幕开关入口","原生长按菜单","NATIVE_MENU","class","LPPDanmakuSwitchModule"),
        new CleanupOption("hideNativeResolution","隐藏清晰度入口","原生长按菜单","NATIVE_MENU","class","LPPResolutionChangeModule"),
        new CleanupOption("hideNativeSpeed","隐藏倍速入口","原生长按菜单","NATIVE_MENU","class","LPPControlSpeedModule"),
        new CleanupOption("hideNativeFollowGoods","隐藏关注商品入口","原生长按菜单","NATIVE_MENU","class","LongPressPanelLifeFollowSpuCardModule"),
        new CleanupOption("hideFeedTitle","隐藏视频文案区域（独立叶组件）","视频底部与引导","FEED_MODULE","class","FeedTitleModule"),
        new CleanupOption("hideFeedMusicBlock","隐藏视频底部音乐信息","视频底部与引导","FEED_MODULE","class","FeedVideoMusicBlockModule"),
        new CleanupOption("hideFeedDetailAnchor","隐藏视频详情面板入口","视频底部与引导","FEED_MODULE","class","DetailPagePanelAnchorModule"),
        new CleanupOption("hideNativeVisualSearch","隐藏搜同款与视频截图搜索","原生长按菜单","NATIVE_MENU","class","LPPSearchPictureModule,LPPSearchVideoSnapshotModule")
    );
    static CleanupOption cleanupOption(String key){for(var option:CLEANUP_OPTIONS)if(option.key().equals(key))return option;return null;}
    static final String[] WATCH_LABELS = {"关闭","15 分钟","30 分钟","45 分钟","60 分钟","90 分钟","120 分钟"};
    static final String[] IDLE_LABELS = {"关闭","5 分钟","10 分钟","15 分钟","30 分钟","60 分钟"};
    static final String DEFAULT_FOLDER = "YDouyin";
    static String folder(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        if (trimmed.isEmpty()) return DEFAULT_FOLDER;
        if (trimmed.length() > 40 || trimmed.equals(".") || trimmed.equals("..")
                || trimmed.indexOf('/') >= 0 || trimmed.indexOf('\\') >= 0
                || trimmed.chars().anyMatch(Character::isISOControl)) return null;
        return trimmed;
    }
}

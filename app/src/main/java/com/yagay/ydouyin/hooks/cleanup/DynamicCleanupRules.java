package com.yagay.ydouyin;

import java.util.*;

/** Exact, scene-qualified rules; no old-build tables or wildcard text matches. */
final class DynamicCleanupRules {
    enum Scene {
        TOP("顶部导航"), BOTTOM("底部导航"), LONG_PRESS("视频长按菜单"), SHARE("分享菜单"), PAGE("页面动态组件"), POPUP("推广弹窗任务"), NATIVE_MENU("长按菜单 · 原生模块"), FEED_MODULE("视频控件 · 原生模块"), SHARE_ACTION("分享 · 原生操作"), SHARE_CHANNEL("分享 · 原生渠道"), SIDEBAR("侧边栏 · 原生业务"), ANCHOR("视频锚点 · 原生业务"), KIWI_COMPONENT("页面 · 原生 Kiwi 组件"), SEARCH_ENTRANCE("搜索 · 原生入口"), PROFILE_CARD("个人主页 · 功能卡片"), COMMENT_MODULE("评论 · 原生组件"), IM_COMPONENT("消息 · 原生组件"), LIVE_WIDGET("直播 · 原生挂件"), SEARCH_CARD("搜索 · 混合业务卡片"), SIDEBAR_COMPONENT("侧边栏 · 原生组件");
        final String title;
        Scene(String title){this.title=title;}
        boolean navigation(){return this==TOP||this==BOTTOM;}
        String category(){return switch(this){
            case TOP,BOTTOM->"首页与导航";
            case FEED_MODULE,ANCHOR->"视频播放界面";
            case LONG_PRESS,SHARE,NATIVE_MENU,SHARE_ACTION,SHARE_CHANNEL->"原生菜单";
            case SIDEBAR,SIDEBAR_COMPONENT,PROFILE_CARD->"个人主页与侧边栏";
            case COMMENT_MODULE,IM_COMPONENT->"评论与消息";
            case SEARCH_ENTRANCE,SEARCH_CARD->"搜索页面";
            case LIVE_WIDGET->"直播间";
            case POPUP->"广告与推广";
            case PAGE,KIWI_COMPONENT->"其他动态页面组件";
        };}
    }
    static final int LIMIT=160;
    private static final EnumMap<Scene,Long> HITS=new EnumMap<>(Scene.class), SKIPS=new EnumMap<>(Scene.class);
    static synchronized void skip(Scene s){SKIPS.merge(s,1L,Long::sum);}
    static synchronized long hits(Scene s){return HITS.getOrDefault(s,0L);}
    static synchronized long skips(Scene s){return SKIPS.getOrDefault(s,0L);}
    static synchronized void hit(Scene scene,int n){if(n>0)HITS.merge(scene,(long)n,Long::sum);}
    static synchronized String summary(){
        var out=new StringBuilder("\nDynamic cleanup (counts only; not device verification)\n");
        for(Scene s:Scene.values())out.append(s.name()).append(" observed=").append(FOUND.getOrDefault(s,new LinkedHashSet<>()).size()).append(" selected=").append(selected(s).size()).append(" applied=").append(hits(s)).append(" protectedSkip=").append(skips(s)).append('\n');
        return out.toString();
    }
    private static final Set<String> OPTIONAL=Set.of("anchor","banner","promotion","coupon","redpacket","red_packet","guide","bubble","badge","hot_search","related_search","search_suggest","follow_button","follow_btn","follow_icon","ad_card","advert","shop_card","goods_card","task_entry","game_entry","mall_entry","ai_entry","live_entry","activity_entry","poi_entry","miniapp","mini_app","shortcut","benefit","welfare","rank_entry","top_search","guess_search","share_recommend","friend_recommend");
    private static final Set<String> CRITICAL=Set.of("root","recycler","pager","surface","video_player","input","login","password","security","verify","permission","privacy","report","navigation","titlebar","toolbar","confirm","payment","checkout","conversation_list","message_list","chat_input","settings");
    static boolean protectedResource(String name){
        if(name==null)return false;
        String normalized="_"+name.replaceAll("([a-z0-9])([A-Z])","$1_$2").toLowerCase(Locale.ROOT)+"_";
        for(String token:CRITICAL)if(normalized.contains("_"+token+"_"))return true;
        return false;
    }
    static boolean optionalResource(String name){
        if(name==null||!name.matches("[A-Za-z0-9_]{3,100}"))return false;
        String normalized="_"+name.replaceAll("([a-z0-9])([A-Z])","$1_$2").toLowerCase(Locale.ROOT)+"_";
        if(protectedResource(name))return false;
        for(String token:OPTIONAL)if(normalized.contains("_"+token+"_"))return true;
        return false;
    }
    static boolean pageOwner(String name){
        if(name==null||!name.startsWith("com.ss.android.ugc.aweme.")||!name.matches("[A-Za-z0-9_.$]{1,180}"))return false;
        return !name.toLowerCase(Locale.ROOT).matches(".*(?:login|security|verify|captcha|permission|privacy|payment|checkout|password|account|setting|report).*");
    }
    static boolean scopeOwner(String owner){
        if(owner==null)return false;
        String[] parts=owner.split("#",-1);
        return (parts.length==1||parts.length==2)&&pageOwner(parts[0])&&(parts.length==1||pageOwner(parts[1]));
    }
    static String fragmentScope(String activity,String fragment){
        return pageOwner(activity)&&pageOwner(fragment)?activity+"#"+fragment:null;
    }
    static boolean sharedActivity(String owner){return "com.ss.android.ugc.aweme.main.MainActivity".equals(owner);}
    static String pageKey(String owner,String resource,String parent,String type){
        if(!scopeOwner(owner)||!optionalResource(resource)||parent==null||!parent.matches("[A-Za-z0-9_]{1,100}")||type==null||!type.matches("[A-Za-z0-9_.$]{1,160}"))return null;
        return owner+"|"+resource+"|"+parent+"|"+type;
    }
    static String scopeOf(String key){int separator=key==null?-1:key.indexOf('|');return separator>0?key.substring(0,separator):null;}
    static boolean belongs(String key,String owner){return key!=null&&owner!=null&&(key.startsWith(owner+"|")||key.startsWith(owner+"#"));}
    static boolean popupRegistry(String name){
        if(name==null||!name.startsWith("com.ss.android.ugc.aweme.")||!name.matches("[A-Za-z0-9_.$]{1,180}"))return false;
        String n=name.toLowerCase(Locale.ROOT);
        return n.endsWith("registry")&&n.matches(".*(?:redpacket|coupon|promotion|goldbooster).*")&&!n.matches(".*(?:login|security|verify|captcha|payment|checkout|privacy|permission|password|account|report).*");
    }
    // JVM-only scene state; host persistence and UI are adapters, not required by settings schema.
    private static final EnumMap<Scene,Set<String>> SELECTED=new EnumMap<>(Scene.class);
    private static final EnumMap<Scene,LinkedHashSet<String>> FOUND=new EnumMap<>(Scene.class);
    static synchronized void select(Scene scene,Collection<String> values){SELECTED.put(scene,sanitize(scene,values));}
    static synchronized Set<String> selected(Scene scene){return SELECTED.getOrDefault(scene,Set.of());}
    static synchronized void observe(Scene scene,Collection<String> values){
        var set=FOUND.computeIfAbsent(scene,k->new LinkedHashSet<>());
        for(String value:values){String k=key(scene,value);if(k==null)continue;set.remove(k);set.add(k);if(set.size()>LIMIT)set.remove(set.iterator().next());}
    }
    static synchronized Map<Scene,Set<String>> snapshot(){
        var out=new EnumMap<Scene,Set<String>>(Scene.class);
        for(Scene s:Scene.values())out.put(s,selected(s));
        return Collections.unmodifiableMap(out);
    }
    static synchronized List<String> discovered(Scene scene){return new ArrayList<>(FOUND.getOrDefault(scene,new LinkedHashSet<>()));}
    static boolean persistentDiscovery(Scene scene){return scene!=Scene.LONG_PRESS&&scene!=Scene.SHARE;}
    static synchronized List<String> choices(Scene scene){
        var all=new LinkedHashSet<String>(selected(scene));all.addAll(FOUND.getOrDefault(scene,new LinkedHashSet<>()));
        return new ArrayList<>(all);
    }
    private static final Set<String> PROTECTED=Set.of("首页","推荐","设置","YDouyin 设置","动态清理管理","识别当前页面","导出日志 ZIP","原生功能分析","功能运行状态","本进程停用","举报","取消","关闭","复制链接");
    static String key(Scene scene,String value){
        if(value==null)return null;
        String s=value.trim();
        if(s.isEmpty()||s.codePoints().anyMatch(Character::isISOControl))return null;
        if(scene==Scene.PAGE){
            if(s.length()>750)return null;
            String[] parts=s.split("\\|",-1);
            return parts.length==4?pageKey(parts[0],parts[1],parts[2],parts[3]):null;
        }
        if(scene==Scene.KIWI_COMPONENT){String[] p=s.split("\\|",-1);return p.length==2?kiwiKey(p[0],p[1]):null;}
        if(scene==Scene.SEARCH_CARD){String[] p=s.split("\\|",-1);return p.length==4&&searchCard(p[0],p[1],p[2],p[3])?s:null;}
        if(scene==Scene.SEARCH_ENTRANCE)return searchEntrance(s)?s:null;
        if(scene==Scene.PROFILE_CARD){String[] p=s.split("\\|",-1);return p.length==3&&profileCard(p[0],p[1],p[2])?s:null;}
        if(scene==Scene.COMMENT_MODULE)return commentModule(s)?s:null;
        if(scene==Scene.IM_COMPONENT)return imComponent(s)?s:null;
        if(scene==Scene.LIVE_WIDGET)return liveWidget(s)?s:null;
        if(scene==Scene.NATIVE_MENU)return nativeMenu(s)?s:null;
        if(scene==Scene.FEED_MODULE){
            String[] parts=s.split("\\|",-1);
            return parts.length==2&&parts[0].matches("[a-zA-Z0-9_]{1,64}")&&feedModule(parts[1])?s:null;
        }
        if(scene==Scene.SHARE_ACTION||scene==Scene.SHARE_CHANNEL)return shareKey(s)?s:null;
        if(scene==Scene.SIDEBAR_COMPONENT){String[] p=s.split("\\|",-1);return p.length==2&&Set.of("home","profile").contains(p[0])&&sidebarComponent(p[1])?s:null;}
        if(scene==Scene.SIDEBAR){
            String[] p=s.split("\\|",-1);
            return p.length==3&&(p[0].equals("home")||p[0].equals("profile"))&&sidebarBusiness(p[1],p[2])?s:null;
        }
        if(scene==Scene.ANCHOR){
            String[] p=s.split("\\|",-1);
            return p.length==4&&p[0].matches("[a-zA-Z0-9_]{1,64}")&&p[1].matches("[0-9]{1,9}")&&p[2].matches("[0-9]{1,9}")&&anchorProvider(p[3])?s:null;
        }
        if(scene==Scene.POPUP)return popupRegistry(s)||s.equals("splash_ad_enter")||s.equals("splash_ad_foreground")?s:null;
        if(s.length()>80)return null;
        if(scene.navigation()){
            if(!s.matches("homepage_[A-Za-z0-9_]{1,64}"))return null;
            if(Set.of("homepage_hot","homepage_home","homepage_home_tab","homepage_recommend").contains(s))return null;
        }else if(PROTECTED.contains(s)||s.startsWith("YDouyin"))return null;
        return s;
    }
    private static final String AWEME="com.ss.android.ugc.aweme.";
    private static boolean sensitive(String s){
        return s.toLowerCase(Locale.ROOT).matches(".*(?:security|login|logout|password|verify|permission|privacy|report|authority|account|teen|payment|checkout|delete|remove|cancel|feedback|debug|clear|copy_link|copylink).*");
    }
    static boolean nativeMenu(String type){
        return type!=null&&type.length()<=180&&(type.startsWith(AWEME+"feed.long_press_panel.modules.business.")||type.startsWith(AWEME+"search.entrance.visual.lpp.")&&Set.of("LPPSearchPictureModule","LPPSearchVideoSnapshotModule").contains(type.substring(type.lastIndexOf('.')+1)))
            &&type.substring(type.lastIndexOf('.')+1).matches("(?i)(?:LPP[A-Za-z0-9]+Module|LongPressPanel[A-Za-z0-9]+Module)")
            &&!type.contains("$")&&!sensitive(type)&&(!type.matches(".*(?:Root|BatchOperation|Config|TopModule|DefaultItem|Setting|Settings).*")||Set.of("LPPCleanModeSettingModule","LPPDanmakuSettingModule","LPPBgPlaySettingsModule").contains(simple(type)));
    }
    private static final Set<String> FEED_EXACT=Set.of(
        "FeedAvatarModule","FeedCollectModule","FeedCommentModule","FeedDiggModule","FeedShareModule",
        "FeedVideoMusicBlockModule","FeedCommonPrioritySearchBarModule","FeedNormalSearchBarModule",
        "FeedPoiDouHotTagModule","FeedPoiRatingInfoModule","FeedPoiUserRateModule","FeedPoiSpuCardModule",
        "FeedPoiCommentCardModule","FeedPoiKeyUserGuideCardModule","FeedBottomShareCompleteModule","FeedC2InternalGuideModule","FeedTitleModule","DetailPagePanelAnchorModule","FeedBottomProgressModule","FeedSubtitleModule");
    private static String simple(String type){return type.substring(type.lastIndexOf('.')+1);}
    private static boolean exactFamily(String type,String prefix,Set<String> names){return type!=null&&type.startsWith(AWEME+prefix)&&!type.contains("$")&&!sensitive(type)&&names.contains(simple(type));}
    private static final Set<String> GROUP_ENTRANCES=Set.of("FeedEnterGroupEntranceModule","FeedEnterFormatEntranceModule");
    private static final Set<String> PLAYLET_ENTRANCES=Set.of("FeedPlayletRecommendEntranceModule","PlayletRecommendUIModule");
    private static final Set<String> FISSION_LEAVES=Set.of("BottomShareButtonUIModule","PendantBottomUIModule","PendantClickUIModule","PendantFirstGuideUIModule","PendantTopUIModule","SloganUIModule");
    private static final Set<String> STAGGER_LEAVES=Set.of("StaggerCardQuestionnaireModule","StaggerCardQuestionnaireV2Module","StaggerCardRecommendReasonModule","StaggerCardUserTagModule","StaggerCardRecommendModule","StaggerCardRecommendForUnQuickCardModule");
    static boolean exactKiwi(String type){
        return exactFamily(type,"share_fission.feed.quick.root.",FISSION_LEAVES)||
            exactFamily(type,"discover.mixfeed.viewholder.stagger.quick.module.",STAGGER_LEAVES)||
            exactFamily(type,"search.ai.specificbiz.bizmodule.mix.searchfloat.",Set.of("SearchAiBottomEntranceUiModule"))||
            exactFamily(type,"search.general.cot.bar.",Set.of("SearchAiBarEntranceUiModule"))||
            exactFamily(type,"feed.detail_page_panel.quick.double_column.module.playlet.",Set.of("PlayletRecommendDescModule"));
    }
    static boolean feedModule(String type){
        if(exactFamily(type,"im.feed.group.module.",GROUP_ENTRANCES)||exactFamily(type,"playlet.feed.",PLAYLET_ENTRANCES)||
            exactFamily(type,"search.entrance.visual.pause_tag.",Set.of("FeedSearchTagModule")))return true;
        if(type==null||!type.startsWith(AWEME+"feed.")||type.contains("$")||sensitive(type))return false;
        String simple=type.substring(type.lastIndexOf('.')+1);
        return FEED_EXACT.contains(simple)||!kiwiBlocked(type)&&
            (type.startsWith(AWEME+"feed.quick.uimodule.")||type.startsWith(AWEME+"feed.uimodule.")||type.startsWith(AWEME+"feed.plato.business."))&&
            simple.matches("(?:Feed|Quick|TabLand)[A-Za-z0-9]*(?:SearchBar|Promotion|Coupon|Guide|GuideCard|PoiTag|RecommendCard|FollowButton|GameAnchor|MiniAppAnchor|Bubble|PoiSpuCard|PoiRatingInfo|PoiUserRate|PoiDouHotTag)Module");
    }
    static boolean safeKiwiAncestor(String type){return type!=null&&!sensitive(type);}
    static boolean kiwiBlocked(String type){
        if(type==null)return true;
        String simple=type.substring(type.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        return sensitive(type)||simple.matches(".*(?:root|container|group|manager|renderer|player|surface|toolbar|titlebar|navigation|input|editor|composer|dialog|setting|searchbox|searchinput|commentlist|messagelist|chatlist|header|footer|panel|placeholder|skeleton|loading|empty|error|retry|refresh|mute|close|back|base|adapter).*");
    }
    static String kiwiScene(String type){
        if(type==null||!type.startsWith(AWEME)||type.length()>180||type.contains("$")||sensitive(type))return null;
        String rest=type.substring(AWEME.length());
        if(rest.startsWith("discover.mixfeed.viewholder.stagger.")||rest.startsWith("base.card."))return "search";
        if(rest.startsWith("share_fission.feed.quick.root."))return "share_fission";
        if(rest.startsWith("feed.detail_page_panel."))return "detail_panel";
        for(String p:List.of("search","comment","profile","im","live"))if(rest.startsWith(p+"."))return p;
        return null;
    }
    static boolean optionalKiwi(String type){
        if(exactKiwi(type))return true;
        if(kiwiScene(type)==null||kiwiBlocked(type))return false;
        String simple=type.substring(type.lastIndexOf('.')+1);
        return simple.matches("[A-Za-z0-9]*(?:Banner|RecommendCard|Promotion|Coupon|GuideCard|Shortcut|NativeAnchor|CardAnchor|HotSearch|RelatedSearch|SearchSuggest|GameEntry|MallEntry|AiEntry|WelfareEntry)Module");
    }
    static String kiwiKey(String owner,String type){
        String scene=kiwiScene(type);
        return scene!=null&&scene.equals(kiwiScene(owner))&&optionalKiwi(type)&&(!owner.equals(type)||exactKiwi(type))?owner+"|"+type:null;
    }
    static boolean searchCard(String route,String feed,String card,String name){
        if(!Set.of("mix_video","mix_cell").contains(route)||feed==null||!feed.matches("[0-9]{1,9}")||card==null||!card.matches("[0-9]{1,9}")||name==null||!name.matches("[A-Za-z][A-Za-z0-9_.-]{1,79}")||sensitive(name))return false;
        String n=name.toLowerCase(Locale.ROOT);
        return !n.matches(".*(?:video|aweme|photo|image|user_result|account_result|search_result|loadmore|load_more|empty|error|retry|skeleton|history|security|feedback|report|input|player|live_result).*")&&
            n.matches(".*(?:recommend_word|recom_word|related_search|hot_search|guess_word|search_suggest|promotion|coupon|advert|ad_card|goods|commodity|shop_card|mall_card|game_card|miniapp|mini_app|welfare|questionnaire|guide_card|activity_card|banner).*");
    }
    static boolean searchEntrance(String id){
        if(id==null||!id.matches("[A-Za-z][A-Za-z0-9_]{1,79}")||sensitive(id))return false;
        String n=id.toLowerCase(Locale.ROOT);
        // Do not remove the primary search box, user search, history or safety entry.
        return n.equals("half_screen_top_loupe")||
            n.matches(".*(?:anchor|recommend|suggest|guess|hotspot|hot_search|related_search|comment_search|visual_search|search_picture|search_tag|search_bubble|search_guide|search_card|search_entrance_feed).*")&&
            !n.matches(".*(?:main_search|search_box|search_input|history|search_history|search_button|search_result_tab|search_result_page|search_home|search_bar_home|search_submit).*");
    }
    static boolean profileCard(String scene,String id,String type){
        if(!Set.of("ALL_FUNCTION_LAYOUT_DISPLAY","ALL_SERVICE_LAYOUT_DISPLAY").contains(scene)||id==null||!id.matches("[A-Za-z][A-Za-z0-9_.-]{1,79}")||type==null||!type.matches("[0-9]{1,9}")||sensitive(id))return false;
        String n=id.toLowerCase(Locale.ROOT);
        return !n.matches(".*(?:setting|help|personal_info|protection|notification|customer|edit|manage|more|all_function|all_service).*")&&
            n.matches(".*(?:activity|coupon|game|shop|mall|order|wallet|douplus|promotion|recommend|microapp|miniapp|mini_app|playlet|cinema|coin|welfare|benefit|ringtone|musician|creator|invite|listen|collect|watch_later|watchlater|history|weather|enterprise|free_card|paid_content|asset_info|self_help_ad|selfhelpad|advertising|partner|hotspot|very_hot|veryhot|recent_user|recentuser|visited_user|trip|travel|offline|cache).*");
    }
    static boolean commentModule(String type){
        if(exactFamily(type,"comment.keyboard.refactor.quickcomment.",Set.of("QuickEmojiCommentModule"))||
            exactFamily(type,"comment.ui.page.easteregg.",Set.of("CommentEasterEggModule"))||
            exactFamily(type,"comment.commentlist.listcontainer.justsaw.",Set.of("CommentJustSawModule"))||
            exactFamily(type,"comment.commentlist.inputcontainer.inputbar.aiclone.",Set.of("CommentAiCloneSwitchModule"))||
            exactFamily(type,"comment.ui.component.",Set.of("BottomShareModule"))||
            exactFamily(type,"social.gif.",Set.of("QuickGifWidget")))return true;
        if(type==null||type.length()>180||type.contains("$")||sensitive(type)||!(type.startsWith(AWEME+"comment.")||type.startsWith(AWEME+"search.entrance.")&&type.contains(".comment.")))return false;
        String simple=type.substring(type.lastIndexOf('.')+1);
        return !kiwiBlocked(type)&&simple.matches("[A-Za-z0-9]*(?:Anchor|ProfileAnchor|PageSearch|GuideCard|RecommendCard|Promotion|Coupon|SearchSuggest)Module");
    }
    static boolean imComponent(String type){
        if(exactFamily(type,"im.sdk.module.session.rips.titlebar.fans.",Set.of("FansGroupAssistantEntry","FansGroupAssistantLayoutUI"))||
            exactFamily(type,"im.sdk.module.session.rips.noticepush.",Set.of("NoticePushGuideUI"))||
            exactFamily(type,"im.sdk.module.session.rips.sessionheader.tips.",Set.of("DuoshanNoticePushBannerUI")))return true;
        if(exactFamily(type,"im.business.chat.feature.b2c.pigeondaren.",Set.of("PigeonDarenTipUI","SinglePigeonDarenTipUI","PigeonGuideTopBarUI"))||
            exactFamily(type,"im.business.chat.feature.b2c.topbar.",Set.of("B2CGuideTipTopBarUI"))||
            exactFamily(type,"im.business.chat.feature.gagasstrangera2a.",Set.of("GagasStrangerA2AGuideCardUI"))||
            exactFamily(type,"im.business.chat.feature.emojihorizontal.",Set.of("AutoGreetingEmojiBarUI","GroupGreetingEmojiBarUI","AutoEmojiUI"))||
            exactFamily(type,"im.business.chat.feature.aichat.",Set.of("GuideUI")))return true;
        if(type==null||type.length()>180||!type.startsWith(AWEME+"im.")||type.contains("$")||sensitive(type))return false;
        String n=type.toLowerCase(Locale.ROOT),simple=type.substring(type.lastIndexOf('.')+1);
        return !n.matches(".*(?:msgcell|/cell/|\\.cell\\.|conversationlist|sessionlist|security|warning|permission|pushbanner|noticepush|enableim|titlebar|topbar|composer|inputbox|inputpanel|container|toolbar|navigation).*")&&
            simple.matches("[A-Za-z0-9]*(?:Recommend|RecommendQuestionWidget|RecommendEmoji|SuggestMsg|GuideCard|Promotion|Coupon|GameEntry|MallEntry|WelfareEntry)UI");
    }
    static boolean liveWidget(String type){
        if("com.bytedance.android.livesdk.share.ShareGuideWidget".equals(type))return true;
        if(type==null||type.length()>180||type.contains("$")||sensitive(type)||
            !(type.startsWith("com.bytedance.android.livesdk.chatroom.")||type.startsWith("com.bytedance.android.live.room.discovery.")||type.startsWith("com.bytedance.android.live.liveinteract.banner.")))return false;
        String simple=type.substring(type.lastIndexOf('.')+1),n=type.toLowerCase(Locale.ROOT);
        if(Set.of("LiveCommerceTipsWidget","LiveHotSpotWidget","SimpleRankEntranceWidget","LiveHashtagWidget","CommonGuideWidget").contains(simple))return true;
        return !n.matches(".*(?:broadcast|preview|replay|player|gesture|control|container|composite|manager|service|dialog|gift|recharge|paid|linkmic|anchorstate|safety|security|permission|comment|chatinput|close|toolbar).*")&&
            simple.matches("[A-Za-z0-9]*(?:Banner(?:Kmp)?|RecommendSwipe|FollowGuide|GameSuggestion|WelfareProject(?:BottomRight)?Card|PromotionCard|CouponCard|GuideCard)Widget");
    }
    private static final Set<String> SIDEBAR_LEAVES=Set.of("ProfileDouShopRecommendComponent","ProfileSelfHelpAdComponent","ProfileLocalPromotionComponent",
        "ProfileDouPlusComponent","CoinCenterSideBarCellComponent","ProfilePublicBenefitComponent","ProfileFreeCardComponent","ProfileCreatorCenterComponent","ProfileSideBarCcmComponent",
        "ProfileEnterpriseComponent","ProfileInviteCodeComponent","ProfilePartnerListComponent","ProfileMyVeryHotComponent","RecentlyUsersComponent","WeatherDiffViewCellComponent",
        "HostTripSideBarComponent","ProfileListenVideoComponent","ProfileOfflineModeComponent","ProfileCacheComponent","ProfileTreasureSchoolComponent","ProfileCommunityBuildingComponent",
        "RecentlyUseAppsComponent","ProfileMicroAppListComponent","ProfileOpenServiceComponent");
    static boolean sidebarComponent(String type){
        return exactFamily(type,"sidebar.",SIDEBAR_LEAVES)||exactFamily(type,"miniapp_impl.sidebar.",SIDEBAR_LEAVES);
    }
    static boolean sidebarBusiness(String id,String type){
        if(id==null||type==null||!id.matches("[a-zA-Z][a-zA-Z0-9_.-]{0,79}")||!type.matches("[a-zA-Z][a-zA-Z0-9_.-]{0,79}"))return false;
        String n=(id+"_"+type).toLowerCase(Locale.ROOT);
        return !sensitive(n)&&!n.matches(".*(?:setting|help|personal_info|algorithm_proof|manage_time|protection|notification|more_function|customer).*")&&
            n.matches(".*(?:activity|banner|coupon|game|shop|mall|order|wallet|douplus|promotion|recommend|recent|microapp|miniapp|mini_app|playlet|cinema|coin|welfare|benefit|ringtone|musician|creator|invite|listen|school|collect|watch_later|watchlater|history|weather|enterprise|free_card|freecard|paidcontent|paid_content|assetinfo|asset_info).*");
    }
    static boolean anchorProvider(String name){
        if(name==null||name.length()>180||!name.matches("[a-zA-Z0-9_.$]+")||name.contains("$")||sensitive(name))return false;
        if(!(name.startsWith(AWEME)||name.startsWith("com.bytedance.android.gamecp_business_impl.")||name.startsWith("com.bytedance.ies.ugc.aweme.")))return false;
        String simple=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        return !simple.startsWith("base")&&!simple.contains("delegate")&&!simple.contains("adapter")&&
            simple.matches(".*(?:anchor|anchors).*")&&simple.matches(".*(?:goods|shop|store|order|mark|poi|game|miniapp|music|book|film|theater|movie|effect|duet|memory|reserve|interest|welfare|vega|xigua|hamlet|jingxuan|medium|ugfeed|openplatform|sicily|instant|member).*");
    }
    static boolean shareKey(String key){
        return key!=null&&key.matches("[a-zA-Z][a-zA-Z0-9_.-]{0,63}")&&!sensitive(key)&&
            !key.toLowerCase(Locale.ROOT).matches(".*(?:confirm|close|back|settings|setting|save|download).*");
    }
    static Set<String> sanitize(Scene scene,Collection<String> values){
        var result=new LinkedHashSet<String>();
        for(String value:values){String k=key(scene,value);if(k!=null)result.add(k);if(result.size()>=LIMIT)break;}
        return Collections.unmodifiableSet(result);
    }
    static boolean matches(Scene scene,Set<String> selected,String value,int occurrences){
        String k=key(scene,value);return occurrences==1&&k!=null&&selected.contains(k);
    }
    static boolean preservesEdge(List<?> previous,List<?> next,boolean prepend){
        if(previous==null||next==null||previous.size()>next.size())return false;
        int offset=prepend?next.size()-previous.size():0;
        for(int i=0;i<previous.size();i++)if(previous.get(i)!=next.get(offset+i))return false;
        return true;
    }
    static List<?> filterTabs(Scene scene,List<?> tabs,Set<String> fixed,Set<String> dynamic){
        if(!scene.navigation()||tabs.stream().anyMatch(v->!(v instanceof String)))return tabs;
        var out=new ArrayList<>(tabs);
        out.removeIf(v->key(scene,(String)v)!=null&&(fixed.contains(v)||matches(scene,dynamic,(String)v,Collections.frequency(tabs,v))));
        if(out.isEmpty()||out.size()==tabs.size())return tabs;
        hit(scene,tabs.size()-out.size());return out;
    }
}

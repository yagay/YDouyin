package com.yagay.ydouyin;

import java.util.*;
/** All existing remote settings are rendered from this catalog, never duplicated in Activity code. */
final class SettingsCatalog {
    enum Page {
        PLAYER("播放与阅读增强","画质、倍速、手势、播放控制","play"),
        AUDIO("后台与音频","前后台切换、暂停恢复","headphones"),
        DISPLAY("播放器显示","播放时间、弹幕、视频比例","display"),
        CLEANUP("界面清理","控件、导航、原生菜单","eye-off"),
        ADS("广告与推广","开屏广告、推广弹窗及运营规则","shield-off"),
        FILTER("内容过滤","直播、广告、内容条件","filter"),
        MEDIA("媒体与下载","视频、图片、音频、离线缓存","download"),
        MODULE("模块设置","模块入口、诊断与外观","tune");
        final String title,summary,icon;
        Page(String title,String summary,String icon){this.title=title;this.summary=summary;this.icon=icon;}
    }
    enum Kind { FLAG, CHOICE, FIELD }
    record Item(String key,String title,String hint,Page page,String group,Kind kind,String parent){}
    record GroupInfo(String summary,String icon){}
    static GroupInfo groupInfo(String group){return switch(group){
        case "画质与倍速"->new GroupInfo("播放画质候选、默认倍速与继承","display");
        case "播放控制"->new GroupInfo("跳过片头、自动暂停与切换","play");
        case "手势操作"->new GroupInfo("双击、长按与分区手势","hand");
        case "观看时间"->new GroupInfo("定时退出、累计观看时间","clock");
        case "前后台切换"->new GroupInfo("后台暂停与前台恢复","headphones");
        case "视频与进度"->new GroupInfo("视频比例、刷新率、播放时间与系统栏","display");
        case "弹幕与清屏"->new GroupInfo("清屏保留弹幕、彩虹弹幕","message-circle");
        case "播放器控件"->new GroupInfo("右侧图标与可见度","panel-right");
        case "首页导航"->new GroupInfo("顶部及底部导航清理","panel-bottom");
        case "菜单与消息角标"->new GroupInfo("原生菜单、通知角标、分享链接","bell");
        case "原生长按菜单"->new GroupInfo("固定清理与动态原生业务识别","menu");
        case "视频运营与引导"->new GroupInfo("视频分享裂变、活动及推广引导","megaphone");
        case "视频底部与引导"->new GroupInfo("固定清理与动态原生业务识别","panel-bottom");
        case "视频业务锚点"->new GroupInfo("固定清理与动态原生业务识别","anchor");
        case "评论区清理"->new GroupInfo("固定清理与动态原生业务识别","message-circle");
        case "消息页清理"->new GroupInfo("固定清理与动态原生业务识别","messages");
        case "直播间清理"->new GroupInfo("固定清理与动态原生业务识别","radio");
        case "搜索页清理"->new GroupInfo("固定清理与动态原生业务识别","search");
        case "侧边栏清理"->new GroupInfo("固定清理与动态原生业务识别","panel-left");
        case "个人主页清理"->new GroupInfo("固定清理与动态原生业务识别","user");
        case "分享面板清理"->new GroupInfo("固定清理与动态原生业务识别","share");
        case "推广动态清理"->new GroupInfo("固定清理与动态原生业务识别","window");
        case "推荐流"->new GroupInfo("广告、直播、图文与重复内容","filter");
        case "作者与内容条件"->new GroupInfo("作者、关键词、点赞数与时长","user");
        case "开屏与推广"->new GroupInfo("开屏广告及推广弹窗","shield-off");
        case "保存与下载"->new GroupInfo("下载画质、命名与媒体保存","download");
        case "观看历史与缓存"->new GroupInfo("本地观看记录及离线缓存","history");
        case "模块状态"->new GroupInfo("模块总开关与启动状态","status");
        case "长按菜单入口"->new GroupInfo("模块设置、播放工具与媒体功能","menu");
        case "诊断"->new GroupInfo("运行记录与过滤统计","scan");
        case "高级透明度"->new GroupInfo("统一可见度及单项高级透明度；普通清理只需显示或隐藏","display");
        case "视频右侧控件"->new GroupInfo("点赞、评论、分享、收藏均整组控制；作者头像与关注按钮一起隐藏","panel-right");
        case "视频信息区域"->new GroupInfo("文案、音乐信息","info");
        case "视频业务卡片"->new GroupInfo("地点及视频详情业务卡片","layers");
        case "暂停与浮层控件"->new GroupInfo("暂停搜同款及恢复控件","window");
        case "消息与角标"->new GroupInfo("消息通知与通用角标","bell");
        case "分享增强"->new GroupInfo("分享链接处理","share");
        case "下载与缓存"->new GroupInfo("下载设置与离线缓存","download");
        case "媒体工具"->new GroupInfo("评论语音及媒体保存","video");
        case "观看记录"->new GroupInfo("本地观看历史","history");
        case "模块入口"->new GroupInfo("模块入口和宿主动态发现","bell");
        case "设置面板"->new GroupInfo("长按菜单高度","panel-bottom");
        case "播放时间管理"->new GroupInfo("定时退出及观看时长","clock");
        case "信息流广告"->new GroupInfo("独立推荐流广告过滤","shield-off");
        case "推广弹窗"->new GroupInfo("开屏及固定、动态推广任务","shield-off");
        default->throw new IllegalArgumentException("Unknown settings group "+group);
    };}
    static boolean master(Item item){return item.key().equals("moduleEnabled")||all().stream().anyMatch(i->item.key().equals(i.parent()));}
    /** Only independent cleanup flags are eligible. No controls with numeric modes or global masters. */
    static boolean bulk(Item i){
        String k=i.key();
        if(i.kind()!=Kind.FLAG||master(i)||Set.of("filterWatched","allowEmpty","cleanShareLink","nativePanelSettings","nativePanelDiagnostics","nativePanelCleanup","hideMenuReport","hideMenuDislike","hideDuxBadges","metadataAll","watchHistory","forceOfflineEnabled","restoreControlsWhenPaused").contains(k))return false;
        if(SettingsMetadata.cleanupOption(k)!=null)return true;
        if(Arrays.asList(SettingsMetadata.MENU_KEYS).contains(k)||Arrays.asList(SettingsMetadata.PROMOTION_KEYS).contains(k))return true;
        return i.group().equals("首页导航")||k.equals("hideSplashAds")||
            i.group().equals("推荐流")&&"enabled".equals(i.parent())||
            i.group().equals("长按菜单入口")&&k.startsWith("nativePanel");
    }
    static String subsection(Item i){
        String k=i.key();
        return switch(i.group()){
            case "手势操作"->k.startsWith("double")||k.equals("zonedGestures")?"双击操作":k.startsWith("long")||k.equals("zonedLongPress")?"长按操作":"全屏手势";
            case "首页导航"->topNavigation(k)?"顶部导航":"底部导航";
            case "原生长按菜单"->menuSection(k);
            case "侧边栏清理","个人主页清理"->profileSection(k);
            case "搜索页清理"->k.contains("Ai")||k.contains("Entrance")||k.contains("Visual")?"搜索入口":k.contains("Reason")||k.contains("Badge")||k.contains("Tag")?"结果附加信息":"搜索结果与推荐";
            case "直播间清理"->k.contains("Banner")||k.contains("Commerce")||k.contains("Welfare")?"运营推广":k.contains("Guide")||k.contains("Follow")||k.contains("Swipe")?"操作引导":"推荐与互动";
            case "消息页清理"->k.contains("Merchant")||k.contains("FansGroup")||k.contains("Notice")?"会话及运营入口":"私信建议与引导";
            case "视频右侧控件"->"";
            default->"";
        };
    }
    static String subsectionIcon(String name){return switch(name){
        case "顶部导航"->"panel-top";case "底部导航"->"panel-bottom";
        case "双击操作","长按操作","全屏手势","操作引导"->"hand";
        case "推广与商业","运营推广","会话及运营入口"->"megaphone";
        case "播放工具"->"play";case "分享与互动"->"share";
        case "反馈与其他"->"shield";case "历史与个人工具"->"history";
        case "创作与服务"->"tools";case "娱乐与推荐","推荐与互动"->"radio";
        case "搜索入口","搜索结果与推荐"->"search";case "结果附加信息","数字标签"->"info";
        case "私信建议与引导"->"messages";default->"grid";
    };}
    private static String menuSection(String k){
        if(k.matches(".*(Promote|Shop|Goods|Reward|Promotion).*"))return "推广与商业";
        if(k.matches(".*(Cache|Cast|Device|AutoPlay|Timing|Speed|Resolution|Danmaku|Listen|WatchLater|BgShare).*"))return "播放工具";
        if(k.matches(".*(Share|Album|Emoji|Story|Forward|Duet|Template|GoldLike|Follow|Reminder).*"))return "分享与互动";
        return "反馈与其他";
    }
    private static String profileSection(String k){
        if(k.matches(".*(Commerce|Promotion|DouShop|SelfAd|DouPlus|Coin|Benefit).*"))return "推广与商业";
        if(k.matches(".*(Creator|Enterprise|Invite|Partners|School|Community|Services).*"))return "创作与服务";
        if(k.matches(".*(History|RecentUsers|Offline|Listen|Weather|Travel).*"))return "历史与个人工具";
        return "娱乐与推荐";
    }
    record Route(String id,String title,String summary,String icon){}
    static Route cleanupRoute(String group){return switch(group){
        case "首页导航","消息与角标"->new Route("cleanup_navigation","首页与导航","顶部、底部导航及角标","home");
        case "高级透明度","视频右侧控件","视频信息区域","视频业务卡片","暂停与浮层控件","视频底部与引导","视频业务锚点","视频运营与引导"->new Route("cleanup_video","视频播放界面","控件、信息、业务锚点与引导","video");
        case "原生长按菜单","分享面板清理"->new Route("cleanup_menus","原生菜单","长按菜单与分享面板","menu");
        case "个人主页清理","侧边栏清理"->new Route("cleanup_profile","个人主页与侧边栏","主页功能卡与侧边入口","user");
        case "评论区清理","消息页清理"->new Route("cleanup_messages","评论与消息","评论区、消息与私信会话","messages");
        case "搜索页清理"->new Route("cleanup_search","搜索页面","搜索入口、结果与推荐","search");
        case "直播间清理"->new Route("cleanup_live","直播间","直播运营、推荐及互动","radio");
        default->throw new IllegalArgumentException("Unclassified cleanup group "+group);
    };}
    static String commonId(Page p){return switch(p){case PLAYER->"playback";case AUDIO->"audio";case DISPLAY->"display";case CLEANUP->"cleanup";case ADS->"ads";case FILTER->"filter";case MEDIA->"media";case MODULE->"module";};}
    private static Item classify(Item i){
        String k=i.key(),g=i.group();Page p=i.page();String hint=i.hint();
        if(g.equals("播放器控件"))g=k.equals("restoreControlsWhenPaused")?"暂停与浮层控件":k.equals("controlAlpha")?"高级透明度":"视频右侧控件";
        if(g.equals("菜单与消息角标")){
            if(Arrays.asList(SettingsMetadata.MENU_KEYS).contains(k)){g=k.equals("hideMenuShareTargets")?"分享面板清理":"原生长按菜单";}
            else if(k.equals("nativePanelCleanup")){p=Page.MODULE;g="模块入口";}
            else if(k.equals("cleanShareLink")){p=Page.MEDIA;g="分享增强";}
            else g="消息与角标";
        }
        if(g.equals("视频底部与引导")){
            if(Set.of("hideFeedTitle","hideFeedMusicBlock").contains(k))g="视频信息区域";
            else if(k.equals("hideFeedPauseSearchTag"))g="暂停与浮层控件";
            else if(k.startsWith("hideFeedPoi")||k.equals("hideFeedDetailAnchor")||k.equals("hideDetailPlayletRecommend"))g="视频业务卡片";
            else if(Set.of("hideFeedSwipeGuide","hideFeedShareComplete","hideFeedGroupEntrance","hideFeedFormatEntrance").contains(k))g="视频运营与引导";
        }
        if(g.equals("开屏与推广")||g.equals("推广动态清理")){p=Page.ADS;g="推广弹窗";}
        // The feed advertisement filter still depends on the content-filter master; keep that master reachable in its original page.
        if(k.equals("ads")){p=Page.ADS;g="信息流广告";hint="独立广告过滤，不依赖内容过滤总开关；保留整页保护";}
        if(g.equals("观看历史与缓存"))g=k.equals("watchHistory")?"观看记录":"下载与缓存";
        if(g.equals("保存与下载"))g=Set.of("sharePanelSave","saveCommentMedia","copyVoiceId","saveLoadedVoice").contains(k)?"媒体工具":"下载与缓存";
        if(g.equals("观看时间"))g="播放时间管理";
        if(g.equals("长按菜单入口")&&k.equals("nativePanelHeight"))g="设置面板";
        if(k.equals("nativePanelDiagnostics"))g="诊断";
        if(k.equals("hideLiveBanners"))hint="仅普通运营横幅，不包含动态任务横幅";
        if(k.equals("hideLiveTaskBanner"))hint="仅控制动态任务横幅；旧版运营横幅配置自动迁移";
        if(k.equals("hideCommentSearch"))hint="同时处理原生搜索入口和评论顶部搜索组件";
        if(k.equals("hideShareExternal"))hint="同时处理原生分享渠道及旧版菜单回退";
        if(k.equals("hideMenuReport")||k.equals("hideMenuDislike"))hint="独立手动设置，不参加批量清理；建议保留原生反馈入口";
        if(k.startsWith("hideSidebar")||k.startsWith("hideProfile"))hint+="；同类业务规则与独立组件开关可能共同命中，恢复时需同时关闭相关规则";
        return new Item(k,i.title(),hint,p,g,i.kind(),i.parent());
    }
    private static boolean topNavigation(String key){if(key.equals("alphaTopTab"))return true;for(var o:HomeTabRules.TOP)if(o.key().equals(key))return true;return false;}
    private static final Map<String,Item> ITEMS=build();
    static Collection<Item> all(){return ITEMS.values();}
    static Item item(String key){return ITEMS.get(key);}
    static List<Item> page(Page page){return ITEMS.values().stream().filter(i->i.page()==page).collect(java.util.stream.Collectors.toList());}
    static List<Item> search(String query){
        String q=query.trim().toLowerCase(Locale.ROOT);
        return ITEMS.values().stream().filter(i->(i.title()+" "+i.hint()+" "+i.key()+" "+i.page().title+" "+i.group()).toLowerCase(Locale.ROOT).contains(q)).collect(java.util.stream.Collectors.toList());
    }
    static SettingsFields.Spec field(String key){for(var f:SettingsFields.ALL)if(f.key().equals(key))return f;throw new IllegalArgumentException(key);}
    private static void add(Map<String,Item> items,String key,String title,String hint,Page page,String group,Kind kind,String parent){
        if(items.put(key,new Item(key,title,hint,page,group,kind,parent))!=null)throw new IllegalStateException("Duplicate catalog item "+key);
    }
    private static Map<String,Item> build(){
        var items=new LinkedHashMap<String,Item>();
        add(items,"moduleEnabled","模块总开关","变更后完全重启抖音；关闭不清除设置",Page.MODULE,"模块状态",Kind.FLAG,null);
        add(items,"playbackQuality","默认画质策略","优先匹配原生可用画质；指定分辨率不可用时选择最近候选，实际效果待检测",Page.PLAYER,"画质与倍速",Kind.CHOICE,null);
        add(items,"engineQuality","高级画质策略：同步引擎候选","统一筛选播放引擎及预加载的原生码率候选；跟随抖音时不筛选，不保证最终 ABR 锁定",Page.PLAYER,"画质与倍速",Kind.FLAG,null);
        add(items,"defaultSpeed","播放倍速策略","跟随原生、指定倍速或继承上一次倍速；实际能力以原生播放器为准",Page.PLAYER,"画质与倍速",Kind.CHOICE,null);
        add(items,"skipIntro","自动跳过片头","需进度跳转校准；短视频仍保留至少5秒",Page.PLAYER,"播放控制",Kind.CHOICE,null);
        add(items,"customIntroSeconds","自定义片头时长（秒）","选择自定义时生效，0–300；0 关闭",Page.PLAYER,"播放控制",Kind.FIELD,null);
        add(items,"calibrateSeek","进度跳转（候选：先在原生进度条拖动两次校准）","",Page.PLAYER,"播放控制",Kind.FLAG,null);
        add(items,"completionMode","播放结束行为","自动下一条仅适用于推荐流；A-B 循环优先",Page.PLAYER,"播放控制",Kind.CHOICE,null);
        add(items,"fullScreenGestures","双指全屏手势（横向进度、左亮度、右音量；实验）","",Page.PLAYER,"手势操作",Kind.FLAG,null);
        add(items,"doubleTap","双击视频","",Page.PLAYER,"手势操作",Kind.CHOICE,null);
        add(items,"zonedGestures","按屏幕四个区域设置双击","",Page.PLAYER,"手势操作",Kind.FLAG,null);
        add(items,"doubleTopLeft","左上角双击","",Page.PLAYER,"手势操作",Kind.CHOICE,"zonedGestures");
        add(items,"doubleTopRight","右上角双击","",Page.PLAYER,"手势操作",Kind.CHOICE,"zonedGestures");
        add(items,"doubleBottomLeft","左下角双击","",Page.PLAYER,"手势操作",Kind.CHOICE,"zonedGestures");
        add(items,"doubleBottomRight","右下角双击","",Page.PLAYER,"手势操作",Kind.CHOICE,"zonedGestures");
        add(items,"zonedLongPress","按屏幕四个区域设置长按","",Page.PLAYER,"手势操作",Kind.FLAG,null);
        add(items,"longTopLeft","左上角长按","",Page.PLAYER,"手势操作",Kind.CHOICE,"zonedLongPress");
        add(items,"longTopRight","右上角长按","",Page.PLAYER,"手势操作",Kind.CHOICE,"zonedLongPress");
        add(items,"longBottomLeft","左下角长按","",Page.PLAYER,"手势操作",Kind.CHOICE,"zonedLongPress");
        add(items,"longBottomRight","右下角长按","",Page.PLAYER,"手势操作",Kind.CHOICE,"zonedLongPress");
        add(items,"watchTimer","首页连续观看定时退出","",Page.PLAYER,"观看时间",Kind.CHOICE,null);
        add(items,"watchCumulative","累计首页观看时间（同一进程，切后台不清零）","",Page.PLAYER,"观看时间",Kind.FLAG,null);
        add(items,"watchWarn","退出前 1 分钟提醒","",Page.PLAYER,"观看时间",Kind.FLAG,null);
        add(items,"idleTimer","无触摸操作自动退出","",Page.PLAYER,"观看时间",Kind.CHOICE,null);
        add(items,"nativeKeepBackground","原生后台音频（实验）","请求官方后台播放开关；保留官方支持范围、场景设置、系统媒体会话和音频焦点；与后台暂停互斥",Page.AUDIO,"前后台切换",Kind.FLAG,null);
        add(items,"pauseWhenBackground","离开抖音到后台时暂停当前视频（候选）","与原生后台音频互斥",Page.AUDIO,"前后台切换",Kind.FLAG,null);
        add(items,"resumeWhenForeground","回到前台仅恢复模块暂停的同一作品（候选，需开启后台暂停）","",Page.AUDIO,"前后台切换",Kind.FLAG,"pauseWhenBackground");
        add(items,"originalAspect","原比例显示视频（实验，仅匹配的播放容器）","",Page.DISPLAY,"视频与进度",Kind.FLAG,null);
        add(items,"highRefreshRate","优先使用屏幕最高刷新率（系统可能限制）","",Page.DISPLAY,"视频与进度",Kind.FLAG,null);
        add(items,"nativeSeekTimes","在原生进度区域显示播放时间","",Page.DISPLAY,"视频与进度",Kind.FLAG,null);
        add(items,"hideStatusBar","在抖音首页隐藏系统状态栏","",Page.DISPLAY,"视频与进度",Kind.FLAG,null);
        add(items,"hideNavigationBar","在抖音首页隐藏系统导航栏","",Page.DISPLAY,"视频与进度",Kind.FLAG,null);
        add(items,"cleanModeDanmaku","清屏时保留已开启的弹幕","",Page.DISPLAY,"弹幕与清屏",Kind.FLAG,null);
        add(items,"rainbowDanmaku","纯文字弹幕逐字彩虹色（候选，重新加载弹幕生效）","",Page.DISPLAY,"弹幕与清屏",Kind.FLAG,null);
        add(items,"controlAlpha","右侧控件统一可见度","0–100；点赞、评论、收藏、分享按整组控制；100 为抖音默认",Page.CLEANUP,"播放器控件",Kind.FIELD,null);
        add(items,"restoreControlsWhenPaused","暂停时恢复播放器控件（候选）","推荐流已确认的独立控件支持可逆恢复；首次切换建议重新进入播放页；未知状态不会推断为暂停",Page.CLEANUP,"播放器控件",Kind.FLAG,null);
        add(items,"alphaLike","点赞","同时控制图标与数字",Page.CLEANUP,"播放器控件",Kind.CHOICE,null);
        add(items,"alphaComment","评论","同时控制图标与数字",Page.CLEANUP,"播放器控件",Kind.CHOICE,null);
        add(items,"alphaShare","分享","同时控制图标与数字",Page.CLEANUP,"播放器控件",Kind.CHOICE,null);
        add(items,"alphaCollect","收藏","同时控制图标与数字",Page.CLEANUP,"播放器控件",Kind.CHOICE,null);
        add(items,"alphaMusic","音乐封面","",Page.CLEANUP,"播放器控件",Kind.CHOICE,null);
        add(items,"alphaTopTab","首页顶部栏","",Page.CLEANUP,"首页导航",Kind.CHOICE,null);
        add(items,"alphaBottomTab","首页底部栏","",Page.CLEANUP,"首页导航",Kind.CHOICE,null);
        for(var opt:HomeTabRules.TOP)add(items,opt.key(),opt.label(),"需重新打开抖音",Page.CLEANUP,"首页导航",Kind.FLAG,null);for(var opt:HomeTabRules.BOTTOM)add(items,opt.key(),opt.label(),"需重新打开抖音",Page.CLEANUP,"首页导航",Kind.FLAG,null);
        add(items,"nativePanelCleanup","动态清理管理入口","开启后从抖音视频长按菜单打开；发现实际出现的导航、原生模块、分享渠道、侧边栏、锚点及页面组件，规则在宿主本地保存",Page.CLEANUP,"菜单与消息角标",Kind.FLAG,null);
        add(items,"hideNoticeBadges","隐藏消息通知数字角标（指定原生控件）","",Page.CLEANUP,"菜单与消息角标",Kind.FLAG,null);
        add(items,"hideDuxBadges","隐藏 Dux 通用数字及圆点角标（候选，影响多个页面）","",Page.CLEANUP,"菜单与消息角标",Kind.FLAG,null);
        add(items,"cleanShareLink","复制分享链接时仅保留链接","",Page.CLEANUP,"菜单与消息角标",Kind.FLAG,null);
        for(int i=0;i<SettingsMetadata.MENU_KEYS.length;i++)if(SettingsMetadata.canonicalFlag(SettingsMetadata.MENU_KEYS[i]).equals(SettingsMetadata.MENU_KEYS[i]))add(items,SettingsMetadata.MENU_KEYS[i],"隐藏"+SettingsMetadata.MENU_LABELS[i],"候选",Page.CLEANUP,"菜单与消息角标",Kind.FLAG,null);
        for(var option:SettingsMetadata.CLEANUP_OPTIONS)if(SettingsMetadata.canonicalFlag(option.key()).equals(option.key()))add(items,option.key(),option.title(),
            "基于当前 APK 原生结构或业务身份；无需先发现，实际命中待验证；关闭后下次绑定恢复",Page.CLEANUP,option.group(),Kind.FLAG,null);
        add(items,"enabled","启用内容过滤","",Page.FILTER,"推荐流",Kind.FLAG,null);
        add(items,"live","直播","",Page.FILTER,"推荐流",Kind.FLAG,"enabled");
        add(items,"ads","平台广告","",Page.FILTER,"推荐流",Kind.FLAG,null);
        add(items,"shopping","带货与购物卡片","",Page.FILTER,"推荐流",Kind.FLAG,"enabled");
        add(items,"images","图文","",Page.FILTER,"推荐流",Kind.FLAG,"enabled");
        for(int i=0;i<FeedRules.EXTRA_KEYS.size();i++)add(items,FeedRules.EXTRA_KEYS.get(i),FeedRules.EXTRA_NAMES.get(i),"",Page.FILTER,"推荐流",Kind.FLAG,"enabled");
        add(items,"noCaption","空文案","",Page.FILTER,"推荐流",Kind.FLAG,"enabled");
        add(items,"duplicateScope","重复作品过滤范围","跨页仅在连续且已验证的推荐请求中有效",Page.FILTER,"推荐流",Kind.CHOICE,"enabled");
        add(items,"filterWatched","过滤本地观看历史中的作品（需开启观看历史）","同时依赖推荐流过滤与观看历史",Page.FILTER,"推荐流",Kind.FLAG,"watchHistory");
        add(items,"allowEmpty","高级：允许过滤整页","关闭时保留整页，避免空数据停止继续加载",Page.FILTER,"推荐流",Kind.FLAG,"enabled");
        add(items,"minLikes","最低点赞数","0 表示关闭",Page.FILTER,"作者与内容条件",Kind.FIELD,"enabled");
        add(items,"keywords","屏蔽文案关键词","每行一个关键词",Page.FILTER,"作者与内容条件",Kind.FIELD,"enabled");
        add(items,"captionRegex","高级文案正则","每行一条 RE2 正则，留空停用",Page.FILTER,"作者与内容条件",Kind.FIELD,"enabled");
        add(items,"authorRules","作者过滤","每行一个作者昵称关键词或 UID",Page.FILTER,"作者与内容条件",Kind.FIELD,"enabled");
        add(items,"topicRules","话题过滤","每行一个话题名称",Page.FILTER,"作者与内容条件",Kind.FIELD,"enabled");
        add(items,"durationMin","最短时长（秒）","0 不限制",Page.FILTER,"作者与内容条件",Kind.FIELD,"enabled");
        add(items,"durationMax","最长时长（秒）","0 不限制",Page.FILTER,"作者与内容条件",Kind.FIELD,"enabled");
        add(items,"metadataAll","全部元数据条件匹配才过滤","关闭为任一条件匹配；仅影响作者、话题、时长",Page.FILTER,"作者与内容条件",Kind.FLAG,"enabled");
        add(items,"hideSplashAds","跳过开屏及返回前台广告任务（候选）","",Page.FILTER,"开屏与推广",Kind.FLAG,null);
        for(int i=0;i<SettingsMetadata.PROMOTION_KEYS.length;i++)add(items,SettingsMetadata.PROMOTION_KEYS[i],"隐藏"+SettingsMetadata.PROMOTION_LABELS[i]+"弹窗","候选",Page.FILTER,"开屏与推广",Kind.FLAG,null);
        add(items,"downloadQuality","下载画质","",Page.MEDIA,"保存与下载",Kind.CHOICE,null);
        add(items,"downloadNaming","下载文件命名","",Page.MEDIA,"保存与下载",Kind.CHOICE,null);
        add(items,"downloadPrefix","自定义文件名前缀","仅自定义命名模式生效",Page.MEDIA,"保存与下载",Kind.FIELD,null);
        add(items,"downloadFolder","Download 内保存文件夹","YDouyin",Page.MEDIA,"保存与下载",Kind.FIELD,null);
        add(items,"downloadWifiOnly","新下载及重试仅使用 Wi-Fi","",Page.MEDIA,"保存与下载",Kind.FLAG,null);
        add(items,"downloadDeduplicate","跳过已有的相同下载地址","",Page.MEDIA,"保存与下载",Kind.FLAG,null);
        add(items,"sharePanelSave","分享面板显示保存媒体按钮","",Page.MEDIA,"保存与下载",Kind.FLAG,null);
        add(items,"saveCommentMedia","评论长按菜单显示媒体保存按钮","",Page.MEDIA,"保存与下载",Kind.FLAG,null);
        add(items,"copyVoiceId","语音评论长按菜单显示复制语音 ID","",Page.MEDIA,"保存与下载",Kind.FLAG,null);
        add(items,"saveLoadedVoice","保存已加载的原生语音评论（候选，先播放语音）","",Page.MEDIA,"保存与下载",Kind.FLAG,null);
        add(items,"watchHistory","记录本地观看历史（仅视频，最多 1000 条）","",Page.MEDIA,"观看历史与缓存",Kind.FLAG,null);
        add(items,"offlineCount","离线缓存条数","0 跟随抖音，最大 10000",Page.MEDIA,"观看历史与缓存",Kind.FIELD,null);
        add(items,"forceOfflineEnabled","同时覆盖原生缓存开关（需设置非零缓存条数）","",Page.MEDIA,"观看历史与缓存",Kind.FLAG,null);
        add(items,"nativePanelSettings","显示 YDouyin 设置入口","在抖音长按菜单打开模块设置面板",Page.MODULE,"长按菜单入口",Kind.FLAG,null);
        add(items,"nativePanelHeight","长按菜单高度上限","0 跟随抖音，或输入 30–95",Page.MODULE,"长按菜单入口",Kind.FIELD,null);
        add(items,"nativePanelSave","显示保存媒体","",Page.MODULE,"长按菜单入口",Kind.FLAG,null);
        add(items,"nativePanelTools","显示播放工具","",Page.MODULE,"长按菜单入口",Kind.FLAG,null);
        add(items,"nativePanelHistory","长按菜单显示本地观看历史","",Page.MODULE,"长按菜单入口",Kind.FLAG,null);
        add(items,"nativePanelDownloads","长按菜单显示下载管理","",Page.MODULE,"长按菜单入口",Kind.FLAG,null);
        add(items,"nativePanelMusic","长按菜单显示保存背景音乐","",Page.MODULE,"长按菜单入口",Kind.FLAG,null);
        add(items,"nativePanelPrivacy","长按菜单显示原生消息与隐私设置","",Page.MODULE,"长按菜单入口",Kind.FLAG,null);
        add(items,"nativePanelOfflineStatus","长按菜单显示离线缓存状态","",Page.MODULE,"长按菜单入口",Kind.FLAG,null);
        add(items,"nativePanelDiagnostics","长按菜单显示诊断、原生功能分析及 ZIP 导出","",Page.MODULE,"长按菜单入口",Kind.FLAG,null);
        add(items,"diagnostics","记录过滤统计到 LSPosed 日志","",Page.MODULE,"诊断",Kind.FLAG,null);
        items.replaceAll((key,item)->classify(item));
        var flags=new HashSet<String>();var choices=new HashSet<String>();var fields=new HashSet<String>();
        for(Item i:items.values())switch(i.kind()){case FLAG->flags.add(i.key());case CHOICE->choices.add(i.key());case FIELD->fields.add(i.key());}
        SettingsRegistry.assertBindings(flags,choices);
        var expected=new HashSet<String>();for(var f:SettingsFields.ALL)expected.add(f.key());
        if(!fields.equals(expected))throw new IllegalStateException("Catalog field mismatch");
        return Collections.unmodifiableMap(items);
    }
}

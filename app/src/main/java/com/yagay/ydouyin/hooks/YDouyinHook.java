package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;

public final class YDouyinHook extends XposedModule {
    private static final String TAG = "YDouyin";
    private static final String MODEL_PACKAGE = "com.ss.android.ugc.aweme.feed.model.";
    private static final String PRESENTER_PACKAGE = "com.ss.android.ugc.aweme.feed.presenter.";
    private final AtomicBoolean started = new AtomicBoolean();
    private NoticeBadgeHook noticeBadgeHook;
    private final AtomicLong lastReport = new AtomicLong(-10_000L);
    private volatile FeedRules rules;
    private final FeedPageLedger pageLedger=new FeedPageLedger();
    private volatile HomeTabRules homeTabs;
    private SharedPreferences preferences;
    private android.content.Context hostContext;
    private android.app.Application hostApplication;
    private ClassLoader hostLoader;
    @Override public void onModuleLoaded(ModuleLoadedParam param){
        String process=param.getProcessName();
        if(param.isSystemServer()||process==null||!Options.TARGET.equals(process))return;
        ProcessDiagnostics.initEarly(process);
        DiagnosticEvents.record("HOST module loaded process="+process);
        log(Log.INFO,TAG,"YDouyin HOST module loaded");
    }
    @Override public void onPackageLoaded(PackageLoadedParam param){
        if(Options.TARGET.equals(param.getPackageName()))DiagnosticEvents.record("HOST package loaded first="+param.isFirstPackage());
    }
    @Override public boolean onHotReloading(HotReloadingParam param){
        DiagnosticEvents.record("HOST hot reload requested");
        if(!Options.TARGET.equals(android.app.Application.getProcessName())||hostApplication==null||hostLoader==null)return false;
        if(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper()){HookDiagnostics.record(5,"Hot reload deferred: callback not on main thread");return false;}
        if(!MediaTasks.idleForReload()){DiagnosticEvents.record("HOST hot reload deferred: media tasks active");return false;}
        Object[] state={hostApplication,hostLoader,HostEvents.resumedSnapshot(hostApplication)};
        param.setSavedInstanceState(state);
        return !HostResources.active()||HostResources.stop();
    }
    @Override public void onHotReloaded(HotReloadedParam param){
        if(Options.TARGET.equals(param.getProcessName())){ProcessDiagnostics.initEarly(param.getProcessName());DiagnosticEvents.record("HOST hot reload callback");}
        super.onHotReloaded(param);
        if(!Options.TARGET.equals(param.getProcessName())||!(param.getSavedInstanceState() instanceof Object[] state)||state.length!=3||!(state[0] instanceof android.app.Application app)||!(state[1] instanceof ClassLoader loader)||!(state[2] instanceof android.app.Activity[] resumed))return;
        if(!started.compareAndSet(false,true))return;
        Runnable init=()->{initialize(app,loader,app);HostEvents.restoreResumed(app,resumed);HookDiagnostics.record(4,"Hot reload: new generation initialized");};
        if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())init.run();else new android.os.Handler(android.os.Looper.getMainLooper()).post(init);
    }
    private final SharedPreferences.OnSharedPreferenceChangeListener listener =
            (prefs, key) -> {if(key!=null&&SettingsCatalog.item(key)!=null)DiagnosticEvents.record("HOST setting changed "+key);refreshRules(prefs);};

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!Options.TARGET.equals(param.getPackageName())) return;
        DiagnosticEvents.record("HOST package ready first="+param.isFirstPackage());
        if(!param.isFirstPackage())return;
        if (!started.compareAndSet(false, true)){DiagnosticEvents.record("HOST package ready already initialized");return;}
        try {
            Method attach = android.app.Application.class.getDeclaredMethod("attach", android.content.Context.class);
            var handle = new java.util.concurrent.atomic.AtomicReference<HookRegistryCore.Handle>();
            handle.set(HookRegistry.external(this,attach,GuardedHook.wrap("YDouyinHook-1", chain -> {
                DiagnosticEvents.record("HOST Application.attach enter");
                Object result = chain.proceed();
                DiagnosticEvents.record("HOST Application.attach returned");
                android.content.Context context = (android.content.Context) chain.getArg(0);
                if (Options.TARGET.equals(context.getPackageName())) {
                    var installed = handle.getAndSet(null);
                    if (installed != null) installed.unhook();
                    initialize(context, param.getClassLoader(), (android.app.Application) chain.getThisObject());
                }
                return result;
            })));
            DiagnosticEvents.record("HOST Application.attach hook registered");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            HookDiagnostics.log(this, Log.ERROR, TAG, "无法加载抖音进程入口", error);
        }
    }

    private void initialize(android.content.Context context, ClassLoader loader, android.app.Application application) {
        if (!Options.TARGET.equals(android.app.Application.getProcessName())) return;
        android.content.Context appContext=context.getApplicationContext();
        hostContext=appContext==null?context:appContext;hostApplication=application;hostLoader=loader;
        ProcessDiagnostics.init(context);
        HookDiagnostics.record(4,"HOST init");
        long build;
        try {
            build = context.getPackageManager().getPackageInfo(Options.TARGET, 0).getLongVersionCode();
        } catch (android.content.pm.PackageManager.NameNotFoundException error) {
            HookDiagnostics.log(this, Log.WARN, TAG, "无法读取抖音版本，过滤未加载");
            return;
        }
        try {
            DiagnosticEvents.record("HOST build="+build+" reference="+Options.BUILD);
            preferences = getRemotePreferences(Options.GROUP);
            DiagnosticEvents.record("HOST remote preferences connected");
            isolated("运行证据快照",()->HostRuntimeSnapshot.install(application,preferences,build));
            // Master switch applies at target process startup; do not half-unhook a running player.
            if(!SettingsRegistry.flag(preferences,"moduleEnabled")){HookDiagnostics.record(4,"HOST disabled");HookDiagnostics.log(this,Log.INFO,TAG,"模块总开关已关闭，本进程不安装功能 Hook");return;}
            DownloadHistory.bind(preferences);
            HostEvents.add(preferences,listener);
            HostResources.own("feed/preferences",()->{HostEvents.remove(preferences,listener);pageLedger.clear();});
            HostResources.own("download/preferences",()->DownloadHistory.bind(null));
            refreshRules(preferences);
        } catch (RuntimeException error) {
            HookDiagnostics.record(5,"HOST preferences-unavailable");
            HookDiagnostics.log(this, Log.ERROR, TAG, "无法连接远程设置，Hook 未加载", error);
            return;
        }
        isolated("动态清理规则",()->DynamicCleanup.init(context));
        isolated("页面动态清理",()->ScopedViewCleanup.install(application,preferences));
        isolated("原生功能分析",()->RuntimeAnalyzer.initialize(this,loader,build));
        isolated("原生服务观察",()->NativeObservations.install(this,loader,preferences));
        isolated("播放控件",()->new FeedAppearance(preferences).install(application, loader, this));
        isolated("弹幕颜色",()->RainbowDanmakuHook.install(this, loader, preferences));
        isolated("刷新率",()->new RefreshRateHook(preferences).install(application));
        isolated("播放器会话",()->PlaybackSession.install(this, loader, preferences));
        isolated("双指全屏手势",()->FullScreenGestures.install(this,loader,preferences));
        isolated("后台暂停",()->new BackgroundPause(preferences).install(application));
        isolated("原比例",()->new OriginalAspectHook(preferences).install(application));
        isolated("菜单清理",()->MenuCleanup.install(this, loader, preferences));
        isolated("原生模块清理",()->NativeModuleCleanup.install(this,loader,preferences));
        isolated("侧边栏业务清理",()->NativeSidebarCleanup.install(this,loader,preferences));
        isolated("分享净化",()->ShareClipboardHook.install(this, preferences));
        isolated("定时退出",()->new WatchTimer(preferences).install(application, this, loader));
        isolated("开屏广告",()->SplashGate.install(this, loader, preferences));
        isolated("通知角标",()->{noticeBadgeHook=new NoticeBadgeHook(preferences);noticeBadgeHook.install(this,loader);});
        isolated("评论媒体",()->CommentMediaHook.install(this, context, loader, preferences));
        isolated("长按菜单",()->new HostLongPress().install(this, context, loader, preferences));
        isolated("分享媒体",()->new ShareMediaHook().install(this, context, loader, preferences));
        isolated("首页标签",()->installLiveTab(loader, build));
        var scan = installRecommendFeed(loader, build);
        isolated("动态扫描",()->new ExtendedHooks(this, context, loader, preferences, scan).install());
        HookDiagnostics.record(4,"HOST ready");
        HostRuntimeSnapshot.checkpoint();
    }
    private void isolated(String name,Runnable task){
        DiagnosticEvents.record("HOST feature init "+name);
        try{task.run();DiagnosticEvents.record("HOST feature init returned "+name);}catch(RuntimeException|LinkageError e){DiagnosticEvents.record("HOST feature init failed "+name+" "+e.getClass().getSimpleName());HookDiagnostics.log(this,Log.WARN,TAG,name+" 初始化失败，继续其他功能",e);}
    }

    private java.util.function.BiConsumer<HostDexSearch,MappingCache> installRecommendFeed(ClassLoader loader, long build) {
        try {
            Class<?> feed = Class.forName(MODEL_PACKAGE + "FeedItemList", false, loader);
            Class<?> model = Class.forName(PRESENTER_PACKAGE + "RecommendFeedFetchModelV2", false, loader);
            Class<?> aweme = Class.forName(MODEL_PACKAGE + "Aweme", false, loader);
            Class<?> stats = Class.forName(MODEL_PACKAGE + "AwemeStatistics", false, loader);
            Access access = new Access(feed.getMethod("getItemsP"),
                    feed.getMethod("setItemsP", List.class), aweme, aweme.getMethod("isLive"),
                    aweme.getField("isAd"), aweme.getMethod("getAwemeRawAd"),
                    aweme.getMethod("isProductCard"), aweme.getMethod("isShoppingCardAweme"),
                    aweme.getMethod("getPromotionProductId"), aweme.getMethod("isImage"),
                    aweme.getField("desc"), aweme.getMethod("getStatistics"),
                    serializedField(stats, "digg_count", build == Options.BUILD ? "d" : null), extendedRules(aweme), new MetadataFilter(aweme));

            Method primary = uniqueMethod(model, feed);
            install(primary, access, build,()->uniqueMethod(model,feed),true);
            return (bridge,cache) -> installSupplementalFeed(bridge, loader, access, build,cache);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            HookDiagnostics.log(this, Log.ERROR, TAG, "构建 " + build + " 的 Hook 初始化未完成", error);
            return (ignored,cache) -> {};
        }
    }

    private void installSupplementalFeed(HostDexSearch bridge, ClassLoader loader, Access access, long build,MappingCache cache) {
        String owner = PRESENTER_PACKAGE + "msghandler.HandlerQueryTypeHandler";
        String feed = "Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;->";
        for (String invoked : List.of("getMinCursor()J", "clone()Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;")) {
            try {
                var matcher = MethodMatcher.create().declaredClass(owner).returnType("void")
                        .paramTypes(MODEL_PACKAGE + "FeedItemList", PRESENTER_PACKAGE + "RecommendFeedFetchModelV2")
                        .addInvoke(feed + "getItemsP()Ljava/util/List;").addInvoke(feed + invoked);
                String key="feed-supplemental-"+invoked;
                Class<?> expectedOwner=Class.forName(owner,false,loader);
                Class<?> expectedFeed=Class.forName(MODEL_PACKAGE+"FeedItemList",false,loader);
                Class<?> expectedModel=Class.forName(PRESENTER_PACKAGE+"RecommendFeedFetchModelV2",false,loader);
                java.util.function.Predicate<Method> valid=m->m!=null&&m.getDeclaringClass()==expectedOwner&&m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{expectedFeed,expectedModel});
                Method target=cache==null?bridge.unique(FindMethod.create().matcher(matcher),loader,valid):cache.resolveUnique(bridge,key,matcher,valid);
                install(target,access,build,()->{
                    if(cache!=null)return cache.rescanUnique(key,matcher,valid);
                    try(var fresh=HostDexSearch.open(hostContext)){return fresh.unique(FindMethod.create().matcher(matcher),loader,valid);}
                });
            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                HookDiagnostics.log(this, Log.WARN, TAG, "推荐流补充入口未匹配 " + invoked);
            }
        }
    }

    private void installLiveTab(ClassLoader loader, long build) {
        try {
            Class<?> contract = Class.forName(
                    "com.ss.android.ugc.aweme.homepage.service.IHomeTabDataSourceProxy", false, loader);
            Class<?> implementation = Class.forName(
                    "com.ss.android.ugc.aweme.homepage.tab.data.HomeTabDataSourceProxyImpl", false, loader);
            if (!contract.isAssignableFrom(implementation)) return;
            int installed = 0;
            for (Method method : contract.getDeclaredMethods()) {
                if (method.getParameterCount() != 0 || !isStringList(method)) continue;
                Method target = implementation.getDeclaredMethod(method.getName());
                if (target.getReturnType() != List.class) continue;
                HookRegistry.contract(this,target,GuardedHook.wrap("YDouyinHook-2", chain -> {
                    Object result = chain.proceed();
                    HomeTabRules current = homeTabs;
                    if(current==null||!(result instanceof List<?> tabs))return result;
                    Object filtered=current.filter(tabs);
                    if(SettingsRegistry.flag(preferences,"nativePanelCleanup")){
                        DynamicCleanup.observe(DynamicCleanupRules.Scene.TOP,List.of());
                        DynamicCleanup.observe(DynamicCleanupRules.Scene.BOTTOM,List.of());
                    }
                    return filtered;
                }),()->{Method declared=contract.getDeclaredMethod(method.getName());if(!isStringList(declared))throw new NoSuchMethodException();return HostMethods.named(implementation,declared.getName(),List.class);});
                installed++;
            }
            HookDiagnostics.log(this, Log.INFO, TAG, build + " 首页标签候选入口已安装=" + installed);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            HookDiagnostics.log(this, Log.WARN, TAG, build + " 首页标签入口无法匹配", error);
        }
    }

    private static boolean isStringList(Method method) {
        return method.getGenericReturnType() instanceof java.lang.reflect.ParameterizedType type
                && type.getRawType() == List.class
                && Arrays.equals(type.getActualTypeArguments(), new Object[]{String.class});
    }

    private synchronized void refreshRules(SharedPreferences prefs) {
        pageLedger.clear();
        try {
            homeTabs = new HomeTabRules(prefs);
            rules = FeedRules.read(prefs);
        } catch (RuntimeException invalid) {
            rules = null;
            HookDiagnostics.log(this, Log.WARN, TAG, "过滤设置读取失败，已停用过滤");
        }
    }

    private void install(Method target, Access access, long build) {
        install(target,access,build,null);
    }
    private void install(Method target, Access access, long build,HookRegistry.Resolver resolver) {install(target,access,build,resolver,false);}
    private void install(Method target, Access access, long build,HookRegistry.Resolver resolver,boolean primary) {
        var spec=GuardedHook.wrap("YDouyinHook-3", chain -> {
            FeedRules current = rules;
            Object feed = chain.getArg(0);
            if (current != null && current.enabled() && feed != null) filter(feed, access, current,primary?chain.getThisObject():null);
            return chain.proceed();
        });
        if(resolver==null)HookRegistry.install(this,target,spec);else HookRegistry.resolved(this,target,spec,resolver);
        HookDiagnostics.log(this, Log.INFO, TAG, build + " 已安装 " + target.getDeclaringClass().getSimpleName() + "." + target.getName());
    }

    private synchronized void filter(Object feed, Access access, FeedRules current,Object source) throws ReflectiveOperationException {
        if(current!=rules||!HostResources.active())return;
        Object value = access.getItems().invoke(feed);
        if (!(value instanceof List<?> items) || items.isEmpty()) return;
        ArrayList<Object> kept = new ArrayList<>(items.size());
        int[] counts = new int[8 + FeedRules.EXTRA_KEYS.size()];
        boolean dedup=current.duplicates(), watched=current.watched();
        FeedPageLedger.Stamp stamp=null;
        if(source!=null&&current.acrossPages())try{
            Object request=feed.getClass().getMethod("getRequestIdP").invoke(feed);
            Object incoming=feed.getClass().getMethod("getRequestItemCursor").invoke(feed);
            Object outgoing=feed.getClass().getMethod("getCursorP").invoke(feed);
            if(request instanceof String r&&incoming instanceof Long i&&outgoing instanceof Long o)stamp=new FeedPageLedger.Stamp(r,i,o,SystemClock.elapsedRealtime());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){pageLedger.clear();}
        java.util.Set<String> previous=stamp==null?java.util.Set.of():pageLedger.prior(source,stamp);
        java.util.HashSet<String> seen=new java.util.HashSet<>();
        java.util.Set<String> watchedIds=watched?WatchHistoryStore.ids(hostContext):java.util.Set.of();
        Method getAid=dedup||watched||stamp!=null?AwemeAdapter.idMethod(access.aweme()):null;
        int localRemoved=0;
        for (Object item : items) {
            int reason = access.aweme().isInstance(item) ? reason(access, item, current) : 0;
            if(reason==0&&getAid!=null&&access.aweme().isInstance(item)&&getAid.invoke(item) instanceof String id&&PlaybackPolicy.validId(id)){
                if((dedup&&!seen.add(id))||(watched&&watchedIds.contains(id))||previous.contains(id)){localRemoved++;continue;}
            }
            if (reason == 0) kept.add(item);
            else counts[reason]++;
        }
        int removed = items.size() - kept.size();
        boolean protectedPage = kept.isEmpty() && !current.allowEmpty();
        if (removed > 0 && !protectedPage) access.setItems().invoke(feed, kept);
        if(stamp!=null&&getAid!=null){var accepted=new java.util.ArrayList<String>();
            for(Object item:protectedPage?items:kept)if(access.aweme().isInstance(item)&&getAid.invoke(item) instanceof String id)accepted.add(id);
            pageLedger.commit(source,stamp,accepted);
        }
        DiagnosticFeedCounts.add(items.size(),removed,localRemoved,protectedPage,counts);
        if (current.diagnostics()) {
            long now = SystemClock.elapsedRealtime();
            long last = lastReport.get();
            if (now - last >= 2000 && lastReport.compareAndSet(last, now)) {
                HookDiagnostics.log(this, Log.INFO, TAG, "推荐页=" + items.size() + " 命中=" + removed
                        + " 本地重复/已观看=" + localRemoved + " 保留整页=" + protectedPage + " 直播=" + counts[1] + " 广告=" + counts[2]
                        + " 购物=" + counts[3] + " 图文=" + counts[4] + " 文案=" + counts[5]
                        + " 低赞=" + counts[6] + " 扩展分类="
                        + Arrays.toString(Arrays.copyOfRange(counts, 7, counts.length - 1))
                        + " 元数据=" + counts[counts.length - 1]);
            }
        }
    }

    private static int reason(Access access, Object item, FeedRules current) throws ReflectiveOperationException {
        if (current.live() && truth(access.isLive(), item)) return 1;
        if (current.ads() && (access.isAd().getBoolean(item) || access.rawAd().invoke(item) != null)) return 2;
        if (current.shopping() && (truth(access.isProductCard(), item)
                || truth(access.isShoppingCard(), item)
                || hasProductId(access.productId().invoke(item)))) return 3;
        if (current.images() && truth(access.isImage(), item)) return 4;
        for (int index = 0; index < access.extra().size(); index++) {
            if ((current.extra() & 1 << index) != 0 && access.extra().get(index).matches(item)) {
                return 7 + index;
            }
        }
        if ((current.noCaption() || !current.keywords().isEmpty() || !current.regex().isEmpty())
                && current.matchesCaption((String) access.caption().get(item))) return 5;
        if (current.minLikes() > 0 && access.diggCount() != null && !truth(access.isLive(), item)) {
            Object stats = access.getStats().invoke(item);
            if (stats != null) {
                long count = access.diggCount().getLong(stats);
                if (count >= 0 && count < current.minLikes()) return 6;
            }
        }
        if (access.metadata() != null && access.metadata().matches(item, current.metadata())) {
            return 7 + FeedRules.EXTRA_KEYS.size();
        }
        return 0;
    }

    private static Method uniqueMethod(Class<?> owner, Class<?>... parameters) throws NoSuchMethodException {
        List<Method> candidates = Arrays.stream(owner.getDeclaredMethods())
                .filter(method -> !method.isSynthetic() && !Modifier.isStatic(method.getModifiers()))
                .filter(method -> method.getReturnType() == void.class)
                .filter(method -> Arrays.equals(method.getParameterTypes(), parameters))
                .collect(java.util.stream.Collectors.toList());
        if (candidates.size() != 1) {
            throw new NoSuchMethodException(owner.getSimpleName() + " 的推荐流入口候选数=" + candidates.size());
        }
        return candidates.get(0);
    }

    private Field serializedField(Class<?> owner, String property, String knownName) {
        Field match = null;
        try {
            for (Field field : owner.getFields()) {
                if (field.getType() != long.class || Modifier.isStatic(field.getModifiers())) continue;
                for (Annotation annotation : field.getDeclaredAnnotations()) {
                    Class<? extends Annotation> type = annotation.annotationType();
                    if (!type.getName().equals("com.google.gson.annotations.SerializedName")) continue;
                    if (!property.equals(type.getMethod("value").invoke(annotation))) continue;
                    if (match != null) return null;
                    match = field;
                }
            }
            if (match != null) return match;
            if (knownName != null) {
                Field field = owner.getField(knownName);
                if (field.getType() == long.class && !Modifier.isStatic(field.getModifiers())) return field;
            }
        } catch (ReflectiveOperationException | LinkageError error) {
            HookDiagnostics.log(this, Log.WARN, TAG, "无法解析点赞数字段");
        }
        return null;
    }

    private static boolean truth(Method method, Object target) throws ReflectiveOperationException {
        return Boolean.TRUE.equals(method.invoke(target));
    }

    private static boolean hasProductId(Object value) {
        return value instanceof String id && !id.trim().isEmpty() && !"0".equals(id);
    }

    private record Access(Method getItems, Method setItems, Class<?> aweme, Method isLive,
                          Field isAd, Method rawAd, Method isProductCard, Method isShoppingCard,
                          Method productId, Method isImage, Field caption, Method getStats,
                          Field diggCount, List<ItemRule> extra, MetadataFilter metadata) {}

    private static List<ItemRule> extendedRules(Class<?> aweme) {
        return List.of(
                flagMethod(aweme, "isCopyRightLongVideo"),
                fieldRule(aweme, "recommendCardType", int.class),
                fieldRule(aweme, "feedShopCardStruct", Object.class),
                fieldRule(aweme, "itemAigcFollowShot", int.class),
                flagMethod(aweme, "isMusicVideo"),
                flagMethod(aweme, "isPanoramicVideo"),
                flagMethod(aweme, "isPureText"),
                fieldRule(aweme, "articleInfo", Object.class),
                flagMethod(aweme, "isStory"),
                flagMethod(aweme, "isWithPromotionalMusic"));
    }

    private static ItemRule flagMethod(Class<?> owner, String name) {
        try {
            Method method = owner.getMethod(name);
            if (method.getReturnType() == boolean.class && !Modifier.isStatic(method.getModifiers())) {
                return item -> truth(method, item);
            }
        } catch (NoSuchMethodException ignored) {
            // This category is unavailable for this host build.
        }
        return item -> false;
    }

    private static ItemRule fieldRule(Class<?> owner, String name, Class<?> expected) {
        try {
            Field field = owner.getField(name);
            if (Modifier.isStatic(field.getModifiers())) return item -> false;
            if (expected == int.class && field.getType() == int.class) {
                return item -> field.getInt(item) > 0;
            }
            if (expected == Object.class && !field.getType().isPrimitive()) {
                return item -> field.get(item) != null;
            }
        } catch (NoSuchFieldException ignored) {
            // This category is unavailable for this host build.
        }
        return item -> false;
    }

    private interface ItemRule {
        boolean matches(Object item) throws ReflectiveOperationException;
    }
}

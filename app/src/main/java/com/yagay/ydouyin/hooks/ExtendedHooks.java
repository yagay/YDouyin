package com.yagay.ydouyin;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.view.MotionEvent;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;

import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.enums.StringMatchType;
import org.luckypray.dexkit.query.matchers.MethodMatcher;

final class ExtendedHooks {
    private static final String TAG = "YDouyin";
    private static final String PREFIX = "com.ss.android.ugc.aweme.feed.";
    private static final String PANEL = PREFIX + "panel.BaseListFragmentPanel";
    private static final String CACHE = PREFIX + "cache.offlinemode.OfflineKevaUtils";
    private final XposedInterface module;
    private final Context context;
    private MappingCache mappings;
    private final ClassLoader loader;
    private final SharedPreferences preferences;
    private final java.util.function.BiConsumer<HostDexSearch,MappingCache> onScan;

    ExtendedHooks(XposedInterface module, Context context, ClassLoader loader, SharedPreferences preferences,
                  java.util.function.BiConsumer<HostDexSearch,MappingCache> onScan) {
        this.module = module;
        this.context = context;
        this.loader = loader;
        this.preferences = preferences;
        this.onScan = onScan;
    }

    void install() {
        installSpeed();
        HookRegistry.scan(this::scan);
    }

    private void installSpeed() {
        try {
            Class<?> aweme = type(PREFIX + "model.Aweme");
            Class<?> speed = type(PREFIX + "plato.business.contentconsumption.speed.CompilationSpeedInheritComponent");
            Method target = Arrays.stream(speed.getDeclaredMethods())
                    .filter(m -> !Modifier.isStatic(m.getModifiers()) && m.getReturnType() == boolean.class)
                    .filter(m -> Arrays.equals(m.getParameterTypes(), new Class<?>[]{aweme, boolean.class}))
                    .reduce((a, b) -> { throw new IllegalStateException("倍速入口存在多个候选"); })
                    .orElseThrow(NoSuchMethodException::new);
            HookRegistry.install(module,target,GuardedHook.wrap("ExtendedHooks-1", chain -> {
                Object original = chain.proceed();
                return PlaybackPolicy.inheritSpeed(Boolean.TRUE.equals(original),SettingsRegistry.flag(preferences,"inheritSpeed"),SettingsRegistry.choice(preferences,"defaultSpeed"));
            }));
            HookDiagnostics.log(module, Log.INFO, TAG, "已定位播放倍速继承");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            HookDiagnostics.log(module, Log.WARN, TAG, "倍速继承入口未匹配", error);
        }
    }

    private void scan() {
        try {
            System.loadLibrary("dexkit");
        } catch (UnsatisfiedLinkError first) {
            try {
                System.load(module.getModuleApplicationInfo().sourceDir + "!/lib/arm64-v8a/libdexkit.so");
            } catch (UnsatisfiedLinkError missing) {
                HookDiagnostics.log(module, Log.WARN, TAG, "DexKit 无法加载，跳过缓存与手势入口扫描", missing);
                return;
            }
        }
        try (HostDexSearch bridge = HostDexSearch.open(context)) {
            try { mappings=new MappingCache(context,loader,preferences); } catch(RuntimeException e){HookDiagnostics.log(module,Log.WARN,TAG,"映射缓存不可用，继续扫描",e);}
            isolated("推荐流补充",()->onScan.accept(bridge,mappings));
            isolated("离线缓存",()->installCache(bridge));
            isolated("双击手势",()->installGesture(bridge));
            isolated("播放结束",()->installPauseOnCompletion(bridge));
            isolated("官方后台播放",()->NativeBackgroundPolicy.install(module,bridge,context,loader,preferences));
            isolated("清屏弹幕",()->CleanModeHooks.install(module, bridge, loader, preferences, mappings));
            isolated("原生时间",()->NativeTimeHook.install(module, bridge, loader, preferences, mappings));
            isolated("画质候选",()->PlaybackQualityHook.install(module, bridge, loader, preferences, mappings));
            isolated("引擎画质候选",()->EngineQualityHook.install(module, bridge, loader, preferences,mappings));
            isolated("预加载画质候选",()->PreloadQualityHook.install(module,context,loader,preferences,bridge));
            isolated("推广弹窗",()->PromotionHooks.install(module, bridge, loader, preferences, mappings,context));
            isolated("分享数据源清理",()->NativeShareCleanup.install(module,bridge,loader,preferences,mappings,context));
            isolated("锚点业务清理",()->NativeAnchorCleanup.install(module,bridge,loader,preferences));
            isolated("原生页面清理",()->NativePageContracts.install(module,bridge,loader,preferences));
            isolated("搜索混合卡片清理",()->NativeSearchCardCleanup.install(module,bridge,loader,preferences));
            isolated("语音评论媒体",()->VoiceMediaResolver.install(module, bridge, loader, preferences, mappings));
            isolated("缓存容量统计",()->OfflineCapacity.install(module, bridge, loader, mappings));
            isolated("缓存准入",()->CacheAdmission.install(module,context,loader));
        } catch (RuntimeException | LinkageError failure) {
            HookDiagnostics.log(module, Log.WARN, TAG, "DexKit 扫描失败", failure);
        } finally {
            HostRuntimeSnapshot.checkpoint();
        }
    }

    private void isolated(String feature,Runnable install){
        if(!HostResources.active()||Thread.currentThread().isInterrupted())return;
        try{install.run();}catch(RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,TAG,feature+" 安装失败，继续其他功能",e);}
    }
    private void installCache(HostDexSearch bridge) {
        for(String key:List.of("cache_count","true_cache_count","cache_btn_status","user_enable")){
            try{
                MethodMatcher matcher=MethodMatcher.create().declaredClass(CACHE).paramCount(0)
                        .returnType("int").addUsingString(key,StringMatchType.Equals)
                        .addInvoke("Lcom/bytedance/keva/Keva;->getInt(Ljava/lang/String;I)I");
                String mapping="offline-"+key;
                Method target=lookup(bridge,matcher,mapping,false);
                if(!validCache(target)){invalidate(mapping);target=lookup(bridge,matcher,mapping,true);}
                if(!validCache(target))throw new NoSuchMethodException();
                var spec=GuardedHook.wrap("OfflineCache/"+key,()->invalidate(mapping),chain->{
                    int value=SettingsFields.number(preferences,"offlineCount");
                    if(value<1||value>10000)return chain.proceed();
                    if(key.equals("cache_count")||key.equals("true_cache_count"))return value;
                    Object original=chain.proceed();
                    if(!SettingsRegistry.flag(preferences,"forceOfflineEnabled")||!(original instanceof Integer result))return original;
                    if(key.equals("cache_btn_status")&&result==-1)return 0;
                    if(key.equals("user_enable")&&result==0)return 1;
                    return original;
                });
                HookRegistry.resolved(module,target,spec,()->{
                    if(mappings!=null)return mappings.rescanUnique(mapping,matcher,ExtendedHooks::validCache);
                    try(var fresh=HostDexSearch.open(context)){return fresh.unique(FindMethod.create().matcher(matcher),loader,ExtendedHooks::validCache);}
                });
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){invalidate("offline-"+key);HookDiagnostics.log(module,Log.WARN,TAG,"离线缓存入口未匹配: "+key,e);}
        }
    }
    private static boolean validCache(Method m){return m!=null&&m.getDeclaringClass().getName().equals(CACHE)&&m.getReturnType()==int.class&&m.getParameterCount()==0;}

    private void installGesture(HostDexSearch bridge) {
        try {
            var likeMatcher=MethodMatcher.create().declaredClass(PANEL)
                    .returnType("void").paramTypes(MotionEvent.class.getName(),PREFIX + "adapter.IFeedViewHolder", PREFIX + "model.Aweme")
                    .addUsingString("click_double_like", StringMatchType.Equals);
            Method like=lookup(bridge,likeMatcher,"gesture-like");
            Class<?> likeOwner=like.getDeclaringClass();Class<?>[] likeParams=like.getParameterTypes();
            java.util.function.Predicate<Method> likeValid=m->m!=null&&m.getDeclaringClass()==likeOwner&&!Modifier.isStatic(m.getModifiers())&&m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),likeParams);
            Method eventDispatch = null;
            Constructor<?> commentEvent = null;
            MediaSaver saver = null;
            try {
                Class<?> event = type(PREFIX + "event.VideoEvent");
                eventDispatch = lookup(bridge, MethodMatcher.create().declaredClass(PANEL)
                        .returnType("void").paramTypes(event.getName())
                        .addUsingString("handleVideoEvent", StringMatchType.Equals),"gesture-event");
                commentEvent = event.getConstructor(int.class, Object.class);
            } catch (ReflectiveOperationException | RuntimeException failure) {
                HookDiagnostics.log(module, Log.WARN, TAG, "双击评论分发入口未匹配");
            }
            try {
                saver = HostAdapters.media(context, preferences, loader);
            } catch (ReflectiveOperationException missing) {
                HookDiagnostics.log(module, Log.WARN, TAG, "媒体保存模型未匹配");
            }
            var comments = new java.util.concurrent.atomic.AtomicReference<>(eventDispatch);
            Constructor<?> constructor = commentEvent;
            MediaSaver mediaSaver = saver;
            Method hostActivity = null;
            PlaybackTools playbackTools = null;
            try {
                hostActivity = like.getDeclaringClass().getMethod("getActivityP");
                playbackTools = HostAdapters.tools(type(PREFIX + "model.Aweme"));
            } catch (ReflectiveOperationException missing) {
                HookDiagnostics.log(module, Log.WARN, TAG, "播放工具所需模型未匹配");
            }
            Method activity = hostActivity;
            PlaybackTools tools = playbackTools;
            var spec=GuardedHook.wrap("ExtendedHooks-3", ()->invalidate("gesture-like","gesture-event"), chain -> {
                int gesture = doubleTapAction((MotionEvent) chain.getArg(0));
                if (gesture == 1) return null;
                Method commentAction=comments.get();
                if (gesture == 2 && commentAction != null && constructor != null) {
                    Object item = chain.getArg(2);
                    if (item != null) {
                        commentAction.invoke(chain.getThisObject(), constructor.newInstance(7, item));
                        return null;
                    }
                }
                if (gesture == 3 && mediaSaver != null && chain.getArg(2) != null) {
                    mediaSaver.save(chain.getArg(2));
                    return null;
                }
                if (gesture == 4 && tools != null && activity != null && chain.getArg(2) != null
                        && activity.invoke(chain.getThisObject()) instanceof android.app.Activity owner) {
                    tools.show(owner, chain.getArg(2));
                    return null;
                }
                return chain.proceed();
            });
            HookRegistry.resolved(module,like,spec,()->{
                invalidate("gesture-like","gesture-event");
                try(var fresh=HostDexSearch.open(context)){
                    Method replacement=mappings==null?fresh.unique(FindMethod.create().matcher(likeMatcher),loader,likeValid):mappings.resolveUnique(fresh,"gesture-like",likeMatcher,likeValid);
                    if(constructor!=null){
                        try{comments.set(lookup(fresh,MethodMatcher.create().declaredClass(PANEL).returnType("void").paramTypes(constructor.getDeclaringClass().getName()).addUsingString("handleVideoEvent",StringMatchType.Equals),"gesture-event",true));}
                        catch(ReflectiveOperationException|RuntimeException e){comments.set(null);}
                    }
                    return replacement;
                }
            });
            HookDiagnostics.log(module, Log.INFO, TAG, "已定位播放双击操作");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            invalidate("gesture-like","gesture-event");
            HookDiagnostics.log(module, Log.WARN, TAG, "播放双击入口未匹配", failure);
        }
    }

    private void installPauseOnCompletion(HostDexSearch bridge) {
        try {
            Class<?> panel = type(PANEL);
            Method event=HostMethods.playerEvent(panel);
            Class<?> status = event.getParameterTypes()[0];
            Method code = status.getMethod("getStatus");
            if (code.getReturnType() != int.class) throw new NoSuchMethodException("播放器状态类型不匹配");
            var pauseMatcher=MethodMatcher.create().declaredClass(PANEL).returnType("void").paramTypes("boolean").addUsingString("handlePause#showIvPlay",StringMatchType.Contains);
            var pause=new java.util.concurrent.atomic.AtomicReference<>(runtimeTarget(bridge,pauseMatcher,"播放结束暂停"));
            PlaybackSession.setBackgroundPause(pause.get());
            Method pager=panel.getMethod("feedViewPagerContext");
            var nextMatcher=MethodMatcher.create().declaredClass(pager.getReturnType().getName()).returnType("boolean").paramTypes("java.lang.String","boolean").addUsingString("moveViewPagerToNext, source=",StringMatchType.Equals);
            var next=new java.util.concurrent.atomic.AtomicReference<>(runtimeTarget(bridge,nextMatcher,"自动下一条"));
            Method activity = panel.getMethod("getActivityP");
            Method page = panel.getMethod("getEventType");
            Method current = panel.getMethod("getCurrentAweme");
            Method aid = AwemeAdapter.idMethod(current.getReturnType());
            Method eventAid = status.getMethod("getAwemeId");
            java.util.concurrent.atomic.AtomicReference<String> lastAdvanced =
                    new java.util.concurrent.atomic.AtomicReference<>();
            var spec=GuardedHook.wrap("ExtendedHooks-4", ()->invalidate("runtime-播放结束暂停","runtime-自动下一条"), chain -> {
                Object original = chain.proceed();
                    Object payload = chain.getArg(0);
                    if (payload == null || (Integer) code.invoke(payload) != 7) return original;
                    Object owner = chain.getThisObject();
                    if(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper()||!(activity.invoke(owner) instanceof android.app.Activity active)||!active.hasWindowFocus())return original;
                    Object selected=current.invoke(owner);
                    if(selected==null||!java.util.Objects.equals(aid.invoke(selected),eventAid.invoke(payload))||eventAid.invoke(payload)==null)return original;
                    if(PlaybackSession.loopOwnsCompletion(active,(String)eventAid.invoke(payload)))return original;
                    if (SettingsRegistry.choice(preferences,"completionMode")==1) {
                        Method action=pause.get();if(action!=null)action.invoke(owner,true);
                        return original;
                    }
                    Method advance=next.get();
                    if (advance != null && SettingsRegistry.choice(preferences,"completionMode")==2
                            && "homepage_hot".equals(page.invoke(owner))
                            && activity.invoke(owner) instanceof android.app.Activity screen
                            && screen.hasWindowFocus()
                            && android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                        Object aweme = current.invoke(owner);
                        Object currentAid = aweme == null ? null : aid.invoke(aweme);
                        if (currentAid instanceof String id && !id.isEmpty()
                                && id.equals(eventAid.invoke(payload)) && !id.equals(lastAdvanced.get())) {
                            Object pagerContext = pager.invoke(owner);
                            if (pagerContext != null) {
                                if (Boolean.TRUE.equals(advance.invoke(pagerContext, "YDouyin", true))) {
                                    lastAdvanced.set(id);
                                }
                            }
                        }
                    }
                return original;
            });
            HookRegistry.resolved(module,event,spec,()->{
                invalidate("runtime-播放结束暂停","runtime-自动下一条");
                try(var fresh=HostDexSearch.open(context)){
                    Method newPause=runtimeTarget(fresh,pauseMatcher,"播放结束暂停");
                    Method newNext=runtimeTarget(fresh,nextMatcher,"自动下一条");
                    if(newPause==null&&newNext==null)throw new NoSuchMethodException("completion actions not matched");
                    pause.set(newPause);next.set(newNext);PlaybackSession.setBackgroundPause(newPause);
                    return HostMethods.playerEvent(panel);
                }
            });
            HookDiagnostics.log(module, Log.INFO, TAG, "已定位播放器结束事件");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            invalidate("runtime-播放结束暂停","runtime-自动下一条");
            HookDiagnostics.log(module, Log.WARN, TAG, "播放器结束事件未匹配");
        }
    }

    private void invalidate(String... keys){
        if(mappings!=null)for(String key:keys)mappings.remove(key);
    }
    private Method runtimeTarget(HostDexSearch bridge, MethodMatcher matcher, String label) {
        try {
            return lookup(bridge, matcher, "runtime-"+label);
        } catch (ReflectiveOperationException | RuntimeException missing) {
            HookDiagnostics.log(module, Log.WARN, TAG, "动态入口未匹配：" + label);
            return null;
        }
    }

    private int doubleTapAction(MotionEvent event) {
        int fallback = SettingsRegistry.choice(preferences,"doubleTap");
        if (event == null || !SettingsRegistry.flag(preferences,"zonedGestures")) return fallback;
        var metrics = context.getResources().getDisplayMetrics();
        boolean right = event.getRawX() >= metrics.widthPixels / 2f;
        boolean bottom = event.getRawY() >= metrics.heightPixels / 2f;
        String region = bottom ? (right ? "doubleBottomRight" : "doubleBottomLeft")
                : (right ? "doubleTopRight" : "doubleTopLeft");
        int configured = SettingsRegistry.choice(preferences,region);
        return configured == 0 ? fallback : configured - 1;
    }


    private Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name, false, loader);
    }

    private Method lookup(HostDexSearch bridge, MethodMatcher matcher,String key) throws NoSuchMethodException {
        return lookup(bridge,matcher,key,false);
    }
    private Method lookup(HostDexSearch bridge,MethodMatcher matcher,String key,boolean forceScan) throws NoSuchMethodException {
        Method cached=forceScan||mappings==null?null:mappings.get(key);
        if(cached!=null){HookDiagnostics.log(module,Log.INFO,TAG,"使用同版本动态映射："+key);return cached;}
        var results = bridge.findMethod(FindMethod.create().searchPackages(PREFIX.substring(0, PREFIX.length() - 1))
                .matcher(matcher));
        if (results.size() != 1) throw new NoSuchMethodException("候选数=" + results.size());
        Method method = results.get(0).getMethodInstance(loader);
        method.setAccessible(true);
        if(mappings!=null)mappings.put(key,method);
        return method;
    }
}

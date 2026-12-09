package com.yagay.ydouyin;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Discover the actual concrete visibility implementation at final Kiwi module init.
 * Current APK evidence: QUIModule.init(Context, QUIManager, QUIModule) assigns parent
 * and cached subModules; visibility(QModel) is called by the native manager.
 * No concrete feed module table, global View interception or background scan.
 */
final class NativeModuleCleanup {
    private static final String P="com.ss.android.ugc.aweme.";
    private static final String BASE=P+"kiwi.ui.QUIModule",MODEL=P+"kiwi.model.QModel",MANAGER=P+"kiwi.ui.QUIManager";
    private static final String MENU=P+"feed.long_press_panel.modules.LongPressPanelAbsModule";
    private static final String ROOT=P+"feed.long_press_panel.base.LongPressPanelRootModule";
    private static final String VIDEO=P+"feed.model.VideoItemParams";
    private static final int CLASS_LIMIT=512,METHOD_LIMIT=192;

    static void install(XposedInterface module,ClassLoader loader,SharedPreferences prefs){
        try{
            Class<?> base=Class.forName(BASE,false,loader),model=Class.forName(MODEL,false,loader),manager=Class.forName(MANAGER,false,loader);
            Method parent=base.getMethod("getParent"),children=base.getMethod("getSubModules");
            if(parent.getReturnType()!=base||children.getReturnType()!=List.class)throw new NoSuchMethodException("module metadata");
            MenuContract menu=menuContract(loader,base);
            FeedContract feed=feedContract(loader,model);
            Method init=HostMethods.named(base,"init",void.class,Context.class,manager,base);
            if(!Modifier.isFinal(init.getModifiers()))throw new NoSuchMethodException("nonfinal initialization contract");
            var discovery=new Discovery(module,prefs,base,model,menu,feed,parent,children);
            HookRegistry.contract(module,init,GuardedHook.wrap("NativeModuleCleanup-discover",chain->{
                Object item=chain.getThisObject();
                if(item!=null&&base.isInstance(item))discovery.observeType(item.getClass());
                return chain.proceed();
            }),()->HostMethods.named(base,"init",void.class,Context.class,manager,base));
            // Some exact optional modules inherit default visibility and attach through direct UI
            // initialization. Use the final typed view setter as a scoped owned-root fallback.
            installOwnedLeaves(module,prefs,base,parent,children,discovery);
            HookDiagnostics.record(4,"NativeModuleCleanup generic Kiwi lifecycle registered");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeModuleCleanup lifecycle unavailable "+e.getClass().getSimpleName());}
    }
    private static void installOwnedLeaves(XposedInterface module,SharedPreferences prefs,Class<?> base,Method parent,Method children,Discovery discovery){
        try{
            Method setter=HostMethods.named(base,"setView",void.class,View.class),getter=base.getMethod("getView");
            if(!Modifier.isFinal(setter.getModifiers())||!Modifier.isFinal(getter.getModifiers())||getter.getReturnType()!=View.class)throw new NoSuchMethodException("Kiwi owned view");
            HookRegistry.contract(module,setter,GuardedHook.wrap("NativeModuleCleanup-owned",chain->{
                Object item=chain.getThisObject();
                String feedKey=discovery.feedKeys.get(item);
                if(item!=null&&android.os.Looper.myLooper()==android.os.Looper.getMainLooper()&&getter.invoke(item) instanceof View old&&old!=chain.getArg(0))
                    NativeOwnedViewCleanup.releaseModuleView(old);
                Object original=chain.proceed();
                if(item==null||!(chain.getArg(0) instanceof View v)||getter.invoke(item)!=v||!leaf(item,children))return original;
                if(feedKey!=null){
                    discovery.trackFeed(item,v,feedKey,getter);return original;
                }
                if(!DynamicCleanupRules.optionalKiwi(item.getClass().getName())||!safeChain(item,parent,base))return original;
                Object outer=parent.invoke(item);
                for(int depth=0;outer!=null&&depth<24;depth++,outer=parent.invoke(outer))if(getter.invoke(outer)==v)return original;
                if(outer!=null)return original;
                String owner=scope(item,parent,base),identity=DynamicCleanupRules.kiwiKey(owner,item.getClass().getName());
                if(identity!=null)NativeOwnedViewCleanup.track(v,Scene.KIWI_COMPONENT,identity,prefs);
                return original;
            }),()->HostMethods.named(base,"setView",void.class,View.class));
            discovery.ownedGetter=getter;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeModuleCleanup owned leaves unavailable "+e.getClass().getSimpleName());}
    }
    private record MenuContract(Class<?> type,Class<?> root){}
    private record FeedContract(Class<?> type,Method event){}
    private static MenuContract menuContract(ClassLoader loader,Class<?> base){
        try{
            Class<?> menu=Class.forName(MENU,false,loader),root=Class.forName(ROOT,false,loader);
            if(base.isAssignableFrom(menu)&&base.isAssignableFrom(root))return new MenuContract(menu,root);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeModuleCleanup menu contract unavailable "+e.getClass().getSimpleName());}
        return null;
    }
    private static FeedContract feedContract(ClassLoader loader,Class<?> model){
        try{
            Class<?> video=Class.forName(VIDEO,false,loader);
            Method event=video.getMethod("getEventType");
            if(model.isAssignableFrom(video)&&event.getReturnType()==String.class)return new FeedContract(video,event);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeModuleCleanup feed contract unavailable "+e.getClass().getSimpleName());}
        return null;
    }
    private static final class Discovery {
        final XposedInterface module;final SharedPreferences prefs;
        final Class<?> base,model;
        final MenuContract menu;final FeedContract feed;
        final Method parent,children;
        final Set<Class<?>> seen=new HashSet<>();
        final Set<Method> registered=new HashSet<>();
        final com.yagay.hook.WeakIdentityStore<Object,String> feedKeys=new com.yagay.hook.WeakIdentityStore<>();
        volatile Method ownedGetter;
        void forgetFeed(Object item)throws ReflectiveOperationException{
            String previous=feedKeys.remove(item);Method getter=ownedGetter;
            if(previous!=null&&getter!=null&&android.os.Looper.myLooper()==android.os.Looper.getMainLooper()&&getter.invoke(item) instanceof View v)
                NativeOwnedViewCleanup.releaseFeedView(v);
        }
        void trackFeed(Object item,View view,String key,Method getter)throws ReflectiveOperationException{
            if(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper()||
                !safeChain(item,parent,base)||!leaf(item,children)||getter.invoke(item)!=view)return;
            // Never hide a root shared by another module or its ancestors.
            Object outer=parent.invoke(item);
            for(int depth=0;outer!=null&&depth<24;depth++,outer=parent.invoke(outer))if(getter.invoke(outer)==view)return;
            if(outer!=null)return;
            NativeOwnedViewCleanup.track(view,Scene.FEED_MODULE,key,prefs);
        }
        Discovery(XposedInterface module,SharedPreferences prefs,Class<?> base,Class<?> model,MenuContract menu,FeedContract feed,Method parent,Method children){
            this.module=module;this.prefs=prefs;this.base=base;this.model=model;this.menu=menu;this.feed=feed;this.parent=parent;this.children=children;
        }
        void observeType(Class<?> type){
            String name=type.getName();
            if(!(menu!=null&&menu.type().isAssignableFrom(type)&&DynamicCleanupRules.nativeMenu(name))&&!(feed!=null&&DynamicCleanupRules.feedModule(name))&&!DynamicCleanupRules.optionalKiwi(name))return;
            synchronized(this){
                if(seen.contains(type)||seen.size()>=CLASS_LIMIT||registered.size()>=METHOD_LIMIT||!HostResources.active())return;
                try{
                    Method target=resolve(type,base,model);
                    if(registered.contains(target)){seen.add(type);return;}
                    HookRegistry.contract(module,target,GuardedHook.wrap("NativeModuleCleanup-visibility",chain->{
                        Object original=chain.proceed(),item=chain.getThisObject();
                        if(!(original instanceof Integer visibility)||item==null||!base.isInstance(item))return original;
                        if(visibility!=View.VISIBLE){forgetFeed(item);return original;}
                        if(!NativeCleanupDecision.enabled(prefs,Scene.NATIVE_MENU,Scene.FEED_MODULE,Scene.KIWI_COMPONENT)&&!SettingsRegistry.flag(prefs,"restoreControlsWhenPaused")){forgetFeed(item);return original;}
                        Object data=chain.getArg(0);
                        String actual=item.getClass().getName();
                        if(!leaf(item,children)){forgetFeed(item);return original;}
                        if(menu!=null&&menu.type().isInstance(item)&&DynamicCleanupRules.nativeMenu(actual)&&inRoot(item,parent,menu.root()))
                            return NativeCleanupDecision.hide(prefs,Scene.NATIVE_MENU,actual)?View.GONE:original;
                        if(feed!=null&&feed.type().isInstance(data)&&DynamicCleanupRules.feedModule(actual)){
                            if(!safeChain(item,parent,base)){forgetFeed(item);return original;}
                            Object route=feed.event().invoke(data);
                            if(!(route instanceof String page)){forgetFeed(item);return original;}
                            String key=DynamicCleanupRules.key(Scene.FEED_MODULE,page+"|"+actual);
                            if(key==null){forgetFeed(item);return original;}
                            Method getter=ownedGetter;
                            FeatureEvidence.observe(Scene.FEED_MODULE,key);
                            if(page.equals("homepage_hot")&&getter!=null&&SettingsRegistry.flag(prefs,"restoreControlsWhenPaused")||getter!=null&&DynamicCleanupRules.selected(Scene.FEED_MODULE).contains(key)){
                                // Preserve native construction; reversible ownership controls GONE instead.
                                if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper()){
                                    String oldKey=feedKeys.get(item);
                                    if(oldKey!=null&&!oldKey.equals(key))forgetFeed(item);
                                    feedKeys.put(item,key);feedKeys.trimOldest(320);
                                    if(getter.invoke(item) instanceof View v)trackFeed(item,v,key,getter);
                                }
                                return original;
                            }
                            forgetFeed(item);
                            if(NativeCleanupDecision.hide(prefs,Scene.FEED_MODULE,key))return View.GONE;
                            return original;
                        }
                        forgetFeed(item);
                        if(!model.isInstance(data)||!DynamicCleanupRules.optionalKiwi(actual))return original;
                        String owner=scope(item,parent,base);
                        String identity=DynamicCleanupRules.kiwiKey(owner,actual);
                        if(identity!=null&&NativeCleanupDecision.hide(prefs,Scene.KIWI_COMPONENT,identity))return View.GONE;
                        return original;
                    }),()->resolve(target.getDeclaringClass(),base,model));
                    registered.add(target);seen.add(type);
                    HookDiagnostics.record(4,"NativeModuleCleanup registered native visibility method count="+registered.size());
                }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
                    HookDiagnostics.record(5,"NativeModuleCleanup class discovery rejected "+e.getClass().getSimpleName());
                }
            }
        }
    }
    private static Method resolve(Class<?> type,Class<?> base,Class<?> model)throws NoSuchMethodException{
        Method m=type.getMethod("visibility",model);
        if(!base.isAssignableFrom(m.getDeclaringClass())||m.getReturnType()!=int.class||Modifier.isStatic(m.getModifiers())||Modifier.isAbstract(m.getModifiers())||m.isBridge()||m.isSynthetic())throw new NoSuchMethodException("visibility");
        m.setAccessible(true);return m;
    }
    private static boolean leaf(Object item,Method children)throws ReflectiveOperationException{
        Object value=children.invoke(item);return value==null||value instanceof List<?> list&&list.isEmpty();
    }
    private static boolean inRoot(Object item,Method parent,Class<?> root)throws ReflectiveOperationException{
        var seen=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
        for(int i=0;item!=null&&i<24&&seen.add(item);i++){if(root.isInstance(item))return true;item=parent.invoke(item);}
        return false;
    }
    private static boolean safeChain(Object item,Method parent,Class<?> base)throws ReflectiveOperationException{
        var seen=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
        for(int i=0;item!=null&&i<24&&seen.add(item);i++){
            if(!base.isInstance(item)||!DynamicCleanupRules.safeKiwiAncestor(item.getClass().getName()))return false;
            item=parent.invoke(item);
        }
        return item==null;
    }
    private static String scope(Object item,Method parent,Class<?> base)throws ReflectiveOperationException{
        var seen=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
        Object node=item;String outer=null;
        for(int i=0;node!=null&&i<24&&seen.add(node);i++){
            if(!base.isInstance(node))return null;
            String name=node.getClass().getName();
            if(!DynamicCleanupRules.safeKiwiAncestor(name))return null;
            if(node!=item&&Objects.equals(DynamicCleanupRules.kiwiScene(name),DynamicCleanupRules.kiwiScene(item.getClass().getName())))outer=name;
            node=parent.invoke(node);
            if(node==null)return outer!=null?outer:DynamicCleanupRules.exactKiwi(item.getClass().getName())?item.getClass().getName():null;
        }
        return null;
    }
}

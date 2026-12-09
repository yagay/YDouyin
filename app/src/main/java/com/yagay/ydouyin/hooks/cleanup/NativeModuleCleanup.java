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
            Class<?> menu=Class.forName(MENU,false,loader),root=Class.forName(ROOT,false,loader),video=Class.forName(VIDEO,false,loader);
            if(!base.isAssignableFrom(menu)||!base.isAssignableFrom(root)||!model.isAssignableFrom(video))throw new NoSuchMethodException("module inheritance");
            Method parent=base.getMethod("getParent"),children=base.getMethod("getSubModules"),event=video.getMethod("getEventType");
            if(parent.getReturnType()!=base||children.getReturnType()!=List.class||event.getReturnType()!=String.class)throw new NoSuchMethodException("module metadata");
            Method init=HostMethods.named(base,"init",void.class,Context.class,manager,base);
            if(!Modifier.isFinal(init.getModifiers()))throw new NoSuchMethodException("nonfinal initialization contract");
            var discovery=new Discovery(module,prefs,base,model,menu,root,video,parent,children,event);
            HookRegistry.contract(module,init,GuardedHook.wrap("NativeModuleCleanup-discover",chain->{
                Object item=chain.getThisObject();
                if(item!=null&&base.isInstance(item))discovery.observeType(item.getClass());
                return chain.proceed();
            }),()->HostMethods.named(base,"init",void.class,Context.class,manager,base));
            HookDiagnostics.record(4,"NativeModuleCleanup generic Kiwi lifecycle registered");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeModuleCleanup lifecycle unavailable "+e.getClass().getSimpleName());}
    }
    private static final class Discovery {
        final XposedInterface module;final SharedPreferences prefs;
        final Class<?> base,model,menu,root,video;
        final Method parent,children,event;
        final Set<Class<?>> seen=new HashSet<>();
        final Set<Method> registered=new HashSet<>();
        Discovery(XposedInterface module,SharedPreferences prefs,Class<?> base,Class<?> model,Class<?> menu,Class<?> root,Class<?> video,Method parent,Method children,Method event){
            this.module=module;this.prefs=prefs;this.base=base;this.model=model;this.menu=menu;this.root=root;this.video=video;this.parent=parent;this.children=children;this.event=event;
        }
        void observeType(Class<?> type){
            String name=type.getName();
            if(!(menu.isAssignableFrom(type)&&DynamicCleanupRules.nativeMenu(name))&&!DynamicCleanupRules.feedModule(name)&&!DynamicCleanupRules.optionalKiwi(name))return;
            synchronized(this){
                if(seen.contains(type)||seen.size()>=CLASS_LIMIT||registered.size()>=METHOD_LIMIT||!HostResources.active())return;
                seen.add(type);
                try{
                    Method target=resolve(type,base,model);
                    if(registered.contains(target))return;
                    HookRegistry.contract(module,target,GuardedHook.wrap("NativeModuleCleanup-visibility",chain->{
                        Object original=chain.proceed(),item=chain.getThisObject();
                        if(!(original instanceof Integer visibility)||visibility!=View.VISIBLE||item==null||!base.isInstance(item))return original;
                        if(!NativeCleanupDecision.enabled(prefs,Scene.NATIVE_MENU,Scene.FEED_MODULE,Scene.KIWI_COMPONENT))return original;
                        Object data=chain.getArg(0);
                        String actual=item.getClass().getName();
                        if(!leaf(item,children))return original;
                        if(menu.isInstance(item)&&DynamicCleanupRules.nativeMenu(actual)&&inRoot(item,parent,root))
                            return NativeCleanupDecision.hide(prefs,Scene.NATIVE_MENU,actual)?View.GONE:original;
                        if(video.isInstance(data)&&DynamicCleanupRules.feedModule(actual)){
                            Object route=event.invoke(data);
                            if(route instanceof String page&&NativeCleanupDecision.hide(prefs,Scene.FEED_MODULE,page+"|"+actual))return View.GONE;
                            return original;
                        }
                        if(!model.isInstance(data)||!DynamicCleanupRules.optionalKiwi(actual))return original;
                        String owner=scope(item,parent,base);
                        String identity=DynamicCleanupRules.kiwiKey(owner,actual);
                        if(identity!=null&&NativeCleanupDecision.hide(prefs,Scene.KIWI_COMPONENT,identity))return View.GONE;
                        return original;
                    }),()->resolve(target.getDeclaringClass(),base,model));
                    registered.add(target);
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
    private static String scope(Object item,Method parent,Class<?> base)throws ReflectiveOperationException{
        var seen=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
        Object node=item;String outer=null;
        for(int i=0;node!=null&&i<24&&seen.add(node);i++){
            if(!base.isInstance(node))return null;
            String name=node.getClass().getName();
            if(!DynamicCleanupRules.safeKiwiAncestor(name))return null;
            if(node!=item&&DynamicCleanupRules.kiwiScene(name)!=null)outer=name;
            node=parent.invoke(node);
            if(node==null)return outer;
        }
        return null;
    }
}

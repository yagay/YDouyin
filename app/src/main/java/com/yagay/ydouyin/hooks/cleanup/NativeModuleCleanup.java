package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.view.View;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Native Kiwi visibility contracts extracted from official 410401 APK.
 * Stable class/method/type contracts; no old-version or obfuscated method-name adapter.
 */
final class NativeModuleCleanup {
    private static final String P="com.ss.android.ugc.aweme.";
    private static final String BASE=P+"kiwi.ui.QUIModule";
    private static final String MODEL=P+"kiwi.model.QModel";
    private static final String MENU=P+"feed.long_press_panel.modules.LongPressPanelAbsModule";
    private static final String ROOT=P+"feed.long_press_panel.base.LongPressPanelRootModule";
    private static final String ENTRY=P+"feed.quick.uimodule.entry.FeedEntryModule";
    private static final String VIDEO=P+"feed.model.VideoItemParams";
    private static final String FUNCTION=P+"feed.quick.uimodule.function.";
    private static final String QUICK=P+"feed.quick.uimodule.";
    private static final String[] CONFIRMED={
        FUNCTION+"FeedAvatarModule",FUNCTION+"FeedCollectModule",FUNCTION+"FeedCommentModule",
        FUNCTION+"FeedDiggModule",FUNCTION+"FeedShareModule",
        QUICK+"poi.FeedPoiDouHotTagModule",QUICK+"poi.FeedPoiRatingInfoModule",
        QUICK+"poi.FeedPoiUserRateModule",QUICK+"poi.FeedPoiSpuCardModule",
        QUICK+"FeedVideoMusicBlockModule",P+"feed.uimodule.FeedPoiCommentCardModule",
        P+"feed.uimodule.FeedPoiKeyUserGuideCardModule",QUICK+"FeedBottomShareCompleteModule"
    };
    static void install(XposedInterface module,ClassLoader loader,SharedPreferences prefs){
        try{
            Class<?> base=Class.forName(BASE,false,loader),model=Class.forName(MODEL,false,loader);
            Class<?> menu=Class.forName(MENU,false,loader),root=Class.forName(ROOT,false,loader);
            Method parent=base.getMethod("getParent"),children=base.getMethod("getSubModules");
            Method target=visibility(menu,model);
            if(!base.isAssignableFrom(menu)||!base.isAssignableFrom(root)||parent.getReturnType()!=base||children.getReturnType()!=List.class)throw new NoSuchMethodException();
            HookRegistry.contract(module,target,GuardedHook.wrap("NativeModuleCleanup-menu",chain->{
                Object result=chain.proceed(),item=chain.getThisObject();
                if(!(result instanceof Integer nativeValue)||nativeValue!=View.VISIBLE||item==null)return result;
                String name=item.getClass().getName();
                if(!DynamicCleanupRules.nativeMenu(name)||!inRoot(item,parent,root)||!leaf(item,children))return result;
                return filter(prefs,Scene.NATIVE_MENU,name,result);
            }),()->visibility(menu,model));
            HookDiagnostics.record(4,"NativeModuleCleanup menu visibility contract matched");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeModuleCleanup menu unavailable "+e.getClass().getSimpleName());}
        try{
            Class<?> base=Class.forName(BASE,false,loader),model=Class.forName(MODEL,false,loader),video=Class.forName(VIDEO,false,loader);
            Method children=base.getMethod("getSubModules"),event=video.getMethod("getEventType");
            if(children.getReturnType()!=List.class||event.getReturnType()!=String.class)throw new NoSuchMethodException();
            var targets=new LinkedHashSet<Method>();
            for(String name:CONFIRMED){
                try{
                    Class<?> type=Class.forName(name,false,loader);
                    if(!base.isAssignableFrom(type))continue;
                    Method method=type.getMethod("visibility",model);
                    if(valid(method,model)&&method.getDeclaringClass()!=base)targets.add(method);
                }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            }
            Class<?> entry=Class.forName(ENTRY,false,loader);
            if(base.isAssignableFrom(entry))targets.add(visibility(entry,model));
            for(Method method:targets){
                HookRegistry.contract(module,method,GuardedHook.wrap("NativeModuleCleanup-feed",chain->{
                    Object result=chain.proceed(),item=chain.getThisObject(),data=chain.getArg(0);
                    if(!(result instanceof Integer nativeValue)||nativeValue!=View.VISIBLE||item==null||!video.isInstance(data))return result;
                    String name=item.getClass().getName();
                    if(!DynamicCleanupRules.feedModule(name)||!leaf(item,children))return result;
                    Object route=event.invoke(data);
                    if(!(route instanceof String scene))return result;
                    return filter(prefs,Scene.FEED_MODULE,scene+"|"+name,result);
                }),()->visibility(method.getDeclaringClass(),model));
            }
            HookDiagnostics.record(4,"NativeModuleCleanup feed visibility contracts="+targets.size());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeModuleCleanup feed unavailable "+e.getClass().getSimpleName());}
    }
    private static Object filter(SharedPreferences p,Scene scene,String id,Object original){
        String key=DynamicCleanupRules.key(scene,id);if(key==null)return original;
        if(SettingsRegistry.flag(p,"nativePanelCleanup"))DynamicCleanup.observe(scene,List.of(key));
        if(DynamicCleanupRules.selected(scene).contains(key)){DynamicCleanupRules.hit(scene,1);return View.GONE;}
        return original;
    }
    private static boolean valid(Method m,Class<?> model){
        return m.getReturnType()==int.class&&!Modifier.isStatic(m.getModifiers())&&!Modifier.isAbstract(m.getModifiers())
            &&Arrays.equals(m.getParameterTypes(),new Class<?>[]{model});
    }
    private static Method visibility(Class<?> type,Class<?> model)throws NoSuchMethodException{
        Method m=type.getDeclaredMethod("visibility",model);if(!valid(m,model))throw new NoSuchMethodException();m.setAccessible(true);return m;
    }
    private static boolean leaf(Object item,Method children)throws ReflectiveOperationException{
        Object value=children.invoke(item);return value==null||value instanceof List<?> list&&list.isEmpty();
    }
    private static boolean inRoot(Object item,Method parent,Class<?> root)throws ReflectiveOperationException{
        var seen=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
        for(int i=0;item!=null&&i<16&&seen.add(item);i++){if(root.isInstance(item))return true;item=parent.invoke(item);}
        return false;
    }
}

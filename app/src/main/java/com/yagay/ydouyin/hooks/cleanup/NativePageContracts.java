package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.view.*;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.*;
import java.util.*;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Separate current-APK framework adapters. No old build tables, no raw user text or message filtering. */
final class NativePageContracts {
    private static final String P="com.ss.android.ugc.aweme.";
    static void install(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs){
        isolated("search",()->search(module,loader,prefs));
        isolated("profile",()->profile(module,bridge,loader,prefs));
        isolated("comment",()->comment(module,bridge,loader,prefs));
        isolated("comment GIF widget",()->commentGif(module,loader,prefs));
        isolated("im",()->im(module,loader,prefs));
        isolated("live",()->live(module,bridge,loader,prefs));
        isolated("live share guide",()->liveShareGuide(module,bridge,loader,prefs));
    }
    private interface Install{void run()throws ReflectiveOperationException;}
    private static void isolated(String route,Install action){
        try{action.run();}catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativePageContracts "+route+" unavailable "+e.getClass().getSimpleName());}
    }
    private static void search(XposedInterface module,ClassLoader loader,SharedPreferences prefs)throws ReflectiveOperationException{
        Class<?> owner=Class.forName(P+"search.SearchService",false,loader);
        Method gate=HostMethods.named(owner,"shouldBlockSearchEntrance",boolean.class,String.class);
        HookRegistry.contract(module,gate,GuardedHook.wrap("NativePageContracts-search",chain->{
            Object original=chain.proceed();
            if(!Boolean.FALSE.equals(original)||!(chain.getArg(0) instanceof String id))return original;
            return NativeCleanupDecision.hide(prefs,Scene.SEARCH_ENTRANCE,id)?true:original;
        }),()->HostMethods.named(owner,"shouldBlockSearchEntrance",boolean.class,String.class));
    }
    private static void profile(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs)throws ReflectiveOperationException{
        Class<?> contract=Class.forName(P+"profile.cardentry.ICardEntryContainer",false,loader),
            owner=Class.forName(P+"profile.panda.PandaCardEntriesServiceV3",false,loader),
            scene=Class.forName(P+"profile.cardentry.Scene",false,loader),
            card=Class.forName(P+"profile.cardentry.BaseCardEntryView",false,loader),
            pair=Class.forName("kotlin.Pair",false,loader);
        if(!contract.isAssignableFrom(owner)||!scene.isEnum()||!View.class.isAssignableFrom(card))throw new NoSuchMethodException("profile contract");
        Method api=HostMethods.unique(contract,m->m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{scene,List.class}));
        Method first=pair.getMethod("getFirst"),second=pair.getMethod("getSecond"),id=card.getMethod("getCardId"),type=card.getMethod("getCardType");
        if(id.getReturnType()!=String.class||type.getReturnType()!=int.class)throw new NoSuchMethodException("card identity");
        var matcher=MethodMatcher.create().declaredClass(owner.getName()).name(api.getName()).returnType("void").paramTypes(scene.getName(),List.class.getName())
            .addInvoke("Landroid/view/ViewGroup;->removeAllViews()V").addInvoke("Lkotlin/Pair;->getSecond()Ljava/lang/Object;");
        Method target=bridge.unique(FindMethod.create().matcher(matcher),loader,m->m.getDeclaringClass()==owner&&Arrays.equals(m.getParameterTypes(),api.getParameterTypes())&&m.getReturnType()==void.class);
        HookRegistry.contract(module,target,GuardedHook.wrap("NativePageContracts-profile",chain->{
            if(!NativeCleanupDecision.enabled(prefs,Scene.PROFILE_CARD)||!(chain.getArg(0) instanceof Enum<?> route)||!scene.isInstance(route)||!(chain.getArg(1) instanceof List<?> rows)||rows.size()>160)return chain.proceed();
            // The original list is not mutated. Only remove well-formed unique native cards at presentation boundary.
            var keys=new ArrayList<String>();var counts=new HashMap<String,Integer>();
            for(Object row:rows){
                if(!pair.isInstance(row)||!(first.invoke(row) instanceof Number))return chain.proceed();
                Object v=second.invoke(row);if(!card.isInstance(v))return chain.proceed();
                Object raw=id.invoke(v),t=type.invoke(v);
                String key=raw instanceof String s&&t instanceof Integer n?DynamicCleanupRules.key(Scene.PROFILE_CARD,route.name()+"|"+s+"|"+n):null;
                keys.add(key);if(key!=null)counts.merge(key,1,Integer::sum);
            }
            var out=new ArrayList<Object>();var removed=new ArrayList<String>();
            for(int i=0;i<rows.size();i++){
                String key=keys.get(i);
                if(key==null||counts.get(key)!=1||!NativeCleanupDecision.selected(prefs,Scene.PROFILE_CARD,key))out.add(rows.get(i));else removed.add(key);
            }
            // Preserve the last entry to avoid destroying the entire profile surface.
            if(out.isEmpty()||out.size()==rows.size())return chain.proceed();
            Object original=chain.proceed(new Object[]{route,out});
            for(String key:removed)NativeCleanupDecision.applied(prefs,Scene.PROFILE_CARD,key);
            return original;
        }),()->HostMethods.named(owner,api.getName(),void.class,scene,List.class));
    }
    private static void comment(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs)throws ReflectiveOperationException{
        Class<?> base=Class.forName(P+"arch.ui2.UIModule",false,loader);
        Method bind=HostMethods.unique(base,m->m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{View.class}));
        // Match actual overriding view binding methods, not a fixed concrete class table.
        var matcher=MethodMatcher.create().name(bind.getName()).returnType("void").paramTypes(View.class.getName());
        var matches=bridge.findMethod(FindMethod.create().matcher(matcher));
        if(matches.size()>512){HookDiagnostics.record(5,"NativePageContracts comment discovery budget exceeded");return;}
        var targets=new LinkedHashSet<Method>();
        for(var data:matches)try{
            Method m=data.getMethodInstance(loader);
            if(base.isAssignableFrom(m.getDeclaringClass())&&DynamicCleanupRules.commentModule(m.getDeclaringClass().getName())&&m.getReturnType()==void.class&&!Modifier.isStatic(m.getModifiers())&&!Modifier.isAbstract(m.getModifiers())&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{View.class}))targets.add(m);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        for(Method target:targets){
            target.setAccessible(true);
            HookRegistry.contract(module,target,GuardedHook.wrap("NativePageContracts-comment",chain->{
                Object original=chain.proceed(),item=chain.getThisObject();
                if(item==null||!(chain.getArg(0) instanceof View shared)||!DynamicCleanupRules.commentModule(item.getClass().getName()))return original;
                // UI2 bind argument is a shared page root. Derive the module's unique outer child
                // from fields populated by the native binder; never hide the shared argument.
                View own=ownedChild(item,shared,base);
                if(own==null&&Set.of("CommentJustSawModule","CommentAiCloneSwitchModule").contains(item.getClass().getSimpleName())&&NativeCleanupDecision.enabled(prefs,Scene.COMMENT_MODULE))watchLateComment(item,shared,base,prefs);
                if(own!=null)NativeOwnedViewCleanup.track(own,Scene.COMMENT_MODULE,item.getClass().getName(),prefs);
                return original;
            }),()->HostMethods.named(target.getDeclaringClass(),bind.getName(),void.class,View.class));
        }
        HookDiagnostics.record(4,"NativePageContracts comment binding candidates="+targets.size());
    }
    private static View ownedChild(Object item,View shared,Class<?> base)throws ReflectiveOperationException{
        var candidates=Collections.newSetFromMap(new IdentityHashMap<View,Boolean>());
        int fields=0;
        for(Class<?> c=item.getClass();c!=base&&c!=null&&base.isAssignableFrom(c);c=c.getSuperclass())for(Field field:c.getDeclaredFields()){
            if(!View.class.isAssignableFrom(field.getType())||Modifier.isStatic(field.getModifiers()))continue;
            if(++fields>48)return null;
            field.setAccessible(true);
            if(field.get(item) instanceof View v&&v!=shared&&under(v,shared))candidates.add(v);
        }
        // These exact APK classes populate a dedicated field via a resource lookup.
        // JustSaw.h is the shared comment list container: never treat that field as owned.
        String simple=item.getClass().getSimpleName();
        if(simple.equals("CommentJustSawModule")){
            View chosen=null;
            for(View v:candidates)if(v.getClass().getName().equals("androidx.constraintlayout.widget.ConstraintLayout")&&v.getId()!=View.NO_ID&&shared.findViewById(v.getId())==v){
                if(chosen!=null)return null;chosen=v;
            }
            return chosen;
        }
        if(candidates.size()==1&&Set.of("CommentAiCloneSwitchModule","QuickEmojiCommentModule","CommentEasterEggModule").contains(simple)){
            View v=candidates.iterator().next();
            if(v.getId()!=View.NO_ID&&shared.findViewById(v.getId())==v)return v;
        }
        if(candidates.size()<2)return null;
        View selected=null;
        for(View v:candidates){
            if(!NativeOwnedViewCleanup.eligible(v)||!(v instanceof ViewGroup))continue;
            boolean containsAll=true;
            for(View other:candidates)if(!under(other,v)){containsAll=false;break;}
            if(containsAll){if(selected!=null)return null;selected=v;}
        }
        return selected;
    }
    private static final Map<View,ViewTreeObserver.OnGlobalLayoutListener> LATE_COMMENT=new WeakHashMap<>();
    private static void watchLateComment(Object item,View shared,Class<?> base,SharedPreferences prefs){
        if(LATE_COMMENT.containsKey(shared)||LATE_COMMENT.size()>=32)return;
        var ref=new java.lang.ref.WeakReference<>(item);var rootRef=new java.lang.ref.WeakReference<>(shared);
        class Watch implements ViewTreeObserver.OnGlobalLayoutListener,View.OnAttachStateChangeListener{
            int attempts;
            void close(View root){
                var observer=root.getViewTreeObserver();if(observer.isAlive())observer.removeOnGlobalLayoutListener(this);
                root.removeOnAttachStateChangeListener(this);LATE_COMMENT.remove(root);
            }
            @Override public void onGlobalLayout(){
                View root=rootRef.get();Object module=ref.get();
                if(root==null)return;
                if(module==null||!HostResources.active()||++attempts>32){close(root);return;}
                try{View own=ownedChild(module,root,base);if(own!=null){NativeOwnedViewCleanup.track(own,Scene.COMMENT_MODULE,module.getClass().getName(),prefs);close(root);}}
                catch(ReflectiveOperationException|RuntimeException|LinkageError e){close(root);}
            }
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){close(v);}
        }
        Watch watch=new Watch();LATE_COMMENT.put(shared,watch);
        shared.addOnAttachStateChangeListener(watch);shared.getViewTreeObserver().addOnGlobalLayoutListener(watch);
    }
    private static void commentGif(XposedInterface module,ClassLoader loader,SharedPreferences prefs)throws ReflectiveOperationException{
        Class<?> widget=Class.forName("com.bytedance.widget.Widget",false,loader),gif=Class.forName(P+"social.gif.QuickGifWidget",false,loader);
        if(!widget.isAssignableFrom(gif))throw new NoSuchMethodException("GIF widget inheritance");
        Field content=null,parent=null;
        for(Field field:widget.getDeclaredFields()){
            if(Modifier.isStatic(field.getModifiers()))continue;
            if(field.getType()==View.class){if(content!=null)throw new NoSuchFieldException("widget content");content=field;}
            if(field.getType()==ViewGroup.class){if(parent!=null)throw new NoSuchFieldException("widget container");parent=field;}
        }
        if(content==null||parent==null)throw new NoSuchFieldException("widget view identity");
        final Field viewField=content,containerField=parent;viewField.setAccessible(true);containerField.setAccessible(true);
        Method target=HostMethods.named(widget,"create$widget_release",void.class);
        if(!Modifier.isFinal(target.getModifiers()))throw new NoSuchMethodException("widget create contract");
        HookRegistry.contract(module,target,GuardedHook.wrap("NativePageContracts-commentGif",chain->{
            Object original=chain.proceed(),item=chain.getThisObject();
            if(gif.isInstance(item)&&viewField.get(item) instanceof View v&&containerField.get(item) instanceof ViewGroup group&&v!=group&&under(v,group))
                NativeOwnedViewCleanup.track(v,Scene.COMMENT_MODULE,item.getClass().getName(),prefs);
            return original;
        }),()->HostMethods.named(widget,"create$widget_release",void.class));
    }
    private static boolean under(View child,View root){
        for(View v=child;v!=null;){if(v==root)return true;ViewParent p=v.getParent();v=p instanceof View parent?parent:null;}return false;
    }
    private static void im(XposedInterface module,ClassLoader loader,SharedPreferences prefs)throws ReflectiveOperationException{
        Class<?> base=Class.forName(P+"rips.RipsUI",false,loader);
        Method root=base.getMethod("getRootView"),bind=HostMethods.named(base,"onViewCreated",void.class,View.class);
        if(root.getReturnType()!=View.class||!Modifier.isFinal(root.getModifiers()))throw new NoSuchMethodException("rips root");
        HookRegistry.contract(module,bind,GuardedHook.wrap("NativePageContracts-im",chain->{
            Object original=chain.proceed(),item=chain.getThisObject();
            if(item==null||!DynamicCleanupRules.imComponent(item.getClass().getName())||!(chain.getArg(0) instanceof View view))return original;
            if(root.invoke(item)==view)NativeOwnedViewCleanup.track(view,Scene.IM_COMPONENT,item.getClass().getName(),prefs);
            return original;
        }),()->HostMethods.named(base,"onViewCreated",void.class,View.class));
    }
    private static void liveShareGuide(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs)throws ReflectiveOperationException{
        Class<?> owner=Class.forName("com.bytedance.android.livesdk.share.ShareGuideWidget",false,loader),
            live=Class.forName("com.bytedance.android.live.core.tetris.widgets.LiveWidget",false,loader);
        if(!live.isAssignableFrom(owner))throw new NoSuchMethodException("share guide inheritance");
        Class<?> frame=android.widget.FrameLayout.class;
        var matcher=MethodMatcher.create().declaredClass(owner.getName()).returnType("void").paramTypes(frame.getName())
            .addInvoke("Landroid/app/Dialog;->isShowing()Z").addInvoke("Landroid/app/Dialog;->getWindow()Landroid/view/Window;");
        Method target=bridge.unique(FindMethod.create().matcher(matcher),loader,m->m.getDeclaringClass()==owner&&m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{frame}));
        HookRegistry.contract(module,target,GuardedHook.wrap("NativePageContracts-liveShareGuide",chain->{
            if(owner.isInstance(chain.getThisObject())&&frame.isInstance(chain.getArg(0))&&NativeCleanupDecision.hide(prefs,Scene.LIVE_WIDGET,owner.getName()))return null;
            return chain.proceed();
        }),()->HostMethods.named(owner,target.getName(),void.class,frame));
    }
    private static void live(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs)throws ReflectiveOperationException{
        Class<?> manager=Class.forName("com.bytedance.ies.sdk.widgets.WidgetManager",false,loader),
            widget=Class.forName("com.bytedance.ies.sdk.widgets.Widget",false,loader),
            live=Class.forName("com.bytedance.android.live.core.tetris.widgets.LiveWidget",false,loader);
        if(!widget.isAssignableFrom(live))throw new NoSuchMethodException("live inheritance");
        Field content=widget.getField("contentView"),container=widget.getField("containerView");
        if(content.getType()!=View.class||container.getType()!=ViewGroup.class)throw new NoSuchMethodException("widget view fields");
        var matcher=MethodMatcher.create().declaredClass(manager.getName()).returnType("void").paramTypes(widget.getName(),ViewGroup.class.getName(),View.class.getName())
            .addInvoke("Landroid/view/ViewGroup;->addView(Landroid/view/View;)V").addInvoke("Landroidx/lifecycle/Lifecycle;->addObserver(Landroidx/lifecycle/LifecycleObserver;)V");
        Method target=bridge.unique(FindMethod.create().matcher(matcher),loader,m->m.getDeclaringClass()==manager&&m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{widget,ViewGroup.class,View.class}));
        HookRegistry.contract(module,target,GuardedHook.wrap("NativePageContracts-live",chain->{
            Object original=chain.proceed(),item=chain.getArg(0);
            if(!live.isInstance(item)||!DynamicCleanupRules.liveWidget(item.getClass().getName()))return original;
            Object raw=content.get(item),parent=container.get(item);
            // Preserve initialization and lifecycle; act only on actual independently attached widget content.
            if(raw instanceof View v&&parent instanceof ViewGroup group&&v!=group&&v.getParent()==group)
                NativeOwnedViewCleanup.track(v,Scene.LIVE_WIDGET,item.getClass().getName(),prefs);
            return original;
        }),()->HostMethods.named(manager,target.getName(),void.class,widget,ViewGroup.class,View.class));
    }
}

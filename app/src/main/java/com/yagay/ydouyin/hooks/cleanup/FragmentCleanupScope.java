package com.yagay.ydouyin;

import android.app.Activity;
import android.view.View;
import android.view.ViewParent;
import java.util.*;

/** Resolve actual attached AndroidX fragment roots by the framework's public lifecycle contract.
 * No host fragment class list and no inference from screen text. Unknown/ambiguous roots deny hiding.
 */
final class FragmentCleanupScope {
    private static final String BLOCKED="";
    record Snapshot(Map<View,String> roots,boolean uncertain){
        String owner(View v,String activity){
            for(View x=v;x!=null;){
                if(roots.containsKey(x)){String name=roots.get(x);return BLOCKED.equals(name)?null:DynamicCleanupRules.fragmentScope(activity,name);}
                ViewParent p=x.getParent();x=p instanceof View parent?parent:null;
            }
            return DynamicCleanupRules.sharedActivity(activity)?null:activity;
        }
    }
    static Snapshot capture(Activity activity,View content){
        var roots=new IdentityHashMap<View,String>();
        try{
            java.lang.reflect.Method getter;
            try{getter=activity.getClass().getMethod("getSupportFragmentManager");}
            catch(NoSuchMethodException absent){return new Snapshot(roots,DynamicCleanupRules.sharedActivity(activity.getClass().getName()));}
            Object manager=getter.invoke(activity);
            var seen=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
            int[] budget={96};
            if(!visit(manager,content,roots,seen,budget,0))return new Snapshot(Map.of(),true);
            return new Snapshot(roots,false);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return new Snapshot(Map.of(),true);}
    }
    private static boolean visit(Object manager,View content,Map<View,String> roots,Set<Object> seen,int[] budget,int depth)throws ReflectiveOperationException{
        if(manager==null||depth>8||!seen.add(manager))return false;
        Object result=manager.getClass().getMethod("getFragments").invoke(manager);
        if(!(result instanceof List<?> list))return false;
        for(Object fragment:list){
            if(--budget[0]<0)return false;if(fragment==null)continue;
            var type=fragment.getClass();
            Object raw=type.getMethod("getView").invoke(fragment);
            if(!(raw instanceof View root)||!root.isAttachedToWindow()||!under(root,content))continue;
            boolean active=Boolean.TRUE.equals(type.getMethod("isResumed").invoke(fragment))&&Boolean.TRUE.equals(type.getMethod("isVisible").invoke(fragment));
            String name=active&&DynamicCleanupRules.pageOwner(type.getName())?type.getName():BLOCKED;
            String previous=roots.putIfAbsent(root,name);
            if(previous!=null)roots.put(root,BLOCKED);
            if(!active)continue;
            Object child=type.getMethod("getChildFragmentManager").invoke(fragment);
            if(!visit(child,content,roots,seen,budget,depth+1))return false;
        }
        return true;
    }
    private static boolean under(View child,View root){
        for(View x=child;x!=null;){if(x==root)return true;ViewParent p=x.getParent();x=p instanceof View parent?parent:null;}return false;
    }
}

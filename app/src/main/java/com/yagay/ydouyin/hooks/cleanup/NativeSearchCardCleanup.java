package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.os.Looper;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.*;
import java.util.*;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Scoped mixed-search presentation contract. Full data changes and index-preserving
 * incremental changes are independent native routes. No raw template JSON or user data. */
final class NativeSearchCardCleanup {
    private static final String P="com.ss.android.ugc.aweme.";
    static void install(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs){
        try{
            Class<?> base=Class.forName(P+"common.adapter.BaseAdapter",false,loader),
                mixVideo=Class.forName(P+"discover.adapter.SearchVideoMixFeedAdapter",false,loader),
                mixCell=Class.forName(P+"discover.adapter.SearchCellFeedAdapter",false,loader),
                model=Class.forName(P+"discover.mixfeed.SearchMixFeed",false,loader),
                patch=Class.forName(P+"discover.mixfeed.DynamicPatch",false,loader);
            if(!base.isAssignableFrom(mixVideo)||!base.isAssignableFrom(mixCell))throw new NoSuchMethodException("search adapter inheritance");
            Method name=model.getMethod("getGeneralCardName"),feedType=model.getMethod("getFeedType"),cardType=model.getMethod("getCardType"),
                aweme=model.getMethod("getAweme"),dynamic=model.getMethod("getDynamicPatch"),users=model.getMethod("getUsers"),
                getData=base.getMethod("getData"),getCount=base.getMethod("getBasicItemCount");
            Field patchName=patch.getField("cardTypeName"),hasVideo=patch.getField("hasVideo");
            if(name.getReturnType()!=String.class||feedType.getReturnType()!=int.class||cardType.getReturnType()!=int.class||
                !patch.isAssignableFrom(dynamic.getReturnType())||patchName.getType()!=String.class||hasVideo.getType()!=boolean.class||
                users.getReturnType()!=List.class||getData.getReturnType()!=List.class||getCount.getReturnType()!=int.class)throw new NoSuchMethodException("search card model");
            for(String methodName:List.of("setData","setDataAfterLoadMore","setDataAfterLoadLatest")){
                try{
                    boolean incremental=!methodName.equals("setData"),prepend=methodName.equals("setDataAfterLoadLatest");
                    var matcher=MethodMatcher.create().declaredClass(base.getName()).name(methodName).returnType("void").paramTypes(List.class.getName())
                        .addInvoke("Landroidx/recyclerview/widget/RecyclerView$Adapter;->notifyDataSetChanged()V");
                    if(incremental)matcher.addInvoke("Landroidx/recyclerview/widget/RecyclerView$Adapter;->notifyItemRangeInserted(II)V");
                    Method target=bridge.unique(FindMethod.create().matcher(matcher),loader,m->m.getDeclaringClass()==base&&m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{List.class}));
                    HookRegistry.contract(module,target,GuardedHook.wrap("NativeSearchCardCleanup-"+methodName,chain->{
                        Object adapter=chain.getThisObject();
                        String route=mixVideo.isInstance(adapter)?"mix_video":mixCell.isInstance(adapter)?"mix_cell":null;
                        if(route==null||Looper.myLooper()!=Looper.getMainLooper()||!NativeCleanupDecision.enabled(prefs,Scene.SEARCH_CARD)||
                            !(chain.getArg(0) instanceof List<?> rows)||rows.size()>500)return chain.proceed();
                        for(Object row:rows)if(!model.isInstance(row))return chain.proceed();
                        List<?> previous=null;
                        if(incremental){
                            Object old=getData.invoke(adapter),count=getCount.invoke(adapter);
                            if(!(old instanceof List<?> list)||old==rows||!(count instanceof Integer n)||n!=list.size()||list.size()>500){
                                DynamicCleanupRules.skip(Scene.SEARCH_CARD);return chain.proceed();
                            }
                            previous=new ArrayList<>(list);
                        }
                        var out=new ArrayList<Object>(rows.size());var removed=new ArrayList<String>();
                        for(Object row:rows){
                            String key=null;
                            Object content=aweme.invoke(row),people=users.invoke(row);
                            if(content==null&&(people==null||people instanceof List<?> list&&list.isEmpty())){
                                Object p=dynamic.invoke(row),raw=name.invoke(row);
                                if(p==null||patch.isInstance(p)&&!hasVideo.getBoolean(p)){
                                    String candidate=raw instanceof String s?s:"";
                                    if(candidate.isEmpty()&&patch.isInstance(p)&&patchName.get(p) instanceof String label)candidate=label;
                                    Object f=feedType.invoke(row),c=cardType.invoke(row);
                                    if(f instanceof Integer fi&&c instanceof Integer ci)key=DynamicCleanupRules.key(Scene.SEARCH_CARD,route+"|"+fi+"|"+ci+"|"+candidate);
                                }
                            }
                            if(key==null||!NativeCleanupDecision.selected(prefs,Scene.SEARCH_CARD,key))out.add(row);else removed.add(key);
                        }
                        if(out.isEmpty()||out.size()==rows.size())return chain.proceed();
                        // Appending/prepending may only insert new entries. Reject reordered, replaced,
                        // or removed previously bound entries; the original notify ranges stay valid.
                        if(incremental&&!DynamicCleanupRules.preservesEdge(previous,out,prepend)){
                            DynamicCleanupRules.skip(Scene.SEARCH_CARD);return chain.proceed();
                        }
                        Object original=chain.proceed(new Object[]{out});
                        for(String key:removed)NativeCleanupDecision.applied(prefs,Scene.SEARCH_CARD,key);
                        return original;
                    }),()->HostMethods.named(base,methodName,void.class,List.class));
                    HookDiagnostics.record(4,"NativeSearchCardCleanup presentation route matched "+methodName);
                }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeSearchCardCleanup route unavailable "+methodName+" "+e.getClass().getSimpleName());}
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeSearchCardCleanup unavailable "+e.getClass().getSimpleName());}
    }
}

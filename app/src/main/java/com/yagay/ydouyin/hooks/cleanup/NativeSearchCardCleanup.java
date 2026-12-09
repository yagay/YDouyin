package com.yagay.ydouyin;

import android.content.SharedPreferences;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.*;
import java.util.*;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** The actual mixed search adapter receives native SearchMixFeed lists, including dynamic patch
 * cards. Filter a copied presentation list by semantic business name, not raw template JSON.
 * Preserve ordinary video/user content and never touch a generic Lynx/Compose renderer. */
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
                aweme=model.getMethod("getAweme"),dynamic=model.getMethod("getDynamicPatch"),users=model.getMethod("getUsers");
            Field patchName=patch.getField("cardTypeName"),hasVideo=patch.getField("hasVideo");
            if(name.getReturnType()!=String.class||feedType.getReturnType()!=int.class||cardType.getReturnType()!=int.class||
                !patch.isAssignableFrom(dynamic.getReturnType())||patchName.getType()!=String.class||hasVideo.getType()!=boolean.class||users.getReturnType()!=List.class)throw new NoSuchMethodException("search card model");
            Method target=HostMethods.named(base,"setData",void.class,List.class);
            // Full replacement explicitly notifies data set change in this APK. Incremental
            // range notifications are not intercepted, since they depend on prior adapter indexes.
            var matcher=MethodMatcher.create().declaredClass(base.getName()).name(target.getName()).returnType("void").paramTypes(List.class.getName())
                .addInvoke("Landroidx/recyclerview/widget/RecyclerView$Adapter;->notifyDataSetChanged()V");
            target=bridge.unique(FindMethod.create().matcher(matcher),loader,m->m.getDeclaringClass()==base&&m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{List.class}));
            HookRegistry.contract(module,target,GuardedHook.wrap("NativeSearchCardCleanup-list",chain->{
                Object adapter=chain.getThisObject();
                String route=mixVideo.isInstance(adapter)?"mix_video":mixCell.isInstance(adapter)?"mix_cell":null;
                if(route==null||!NativeCleanupDecision.enabled(prefs,Scene.SEARCH_CARD)||!(chain.getArg(0) instanceof List<?> rows)||rows.size()>500)return chain.proceed();
                // Prove homogeneous model before changing anything.
                for(Object row:rows)if(!model.isInstance(row))return chain.proceed();
                var out=new ArrayList<Object>(rows.size());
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
                    if(key==null||!NativeCleanupDecision.selected(prefs,Scene.SEARCH_CARD,key))out.add(row);
                }
                if(out.isEmpty()||out.size()==rows.size())return chain.proceed();
                DynamicCleanupRules.hit(Scene.SEARCH_CARD,rows.size()-out.size());
                return chain.proceed(new Object[]{out});
            }),()->HostMethods.named(base,"setData",void.class,List.class));
            HookDiagnostics.record(4,"NativeSearchCardCleanup full presentation list contract matched");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeSearchCardCleanup unavailable "+e.getClass().getSimpleName());}
    }
}

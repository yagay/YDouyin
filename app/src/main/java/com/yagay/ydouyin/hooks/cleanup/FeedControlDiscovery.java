package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import java.util.*;

/** Bounded fallback for a named independent right-side row in a verified active feed fragment.
 * Resource roles are resolved from the actual installed host; no raw ID, screen text or coordinate guessing. */
final class FeedControlDiscovery {
    private final SharedPreferences prefs;
    private final Map<View,State> owned=new WeakHashMap<>();
    private final Set<String> reported=new HashSet<>();
    private record State(String role,float alpha,float applied,boolean hidden){}
    FeedControlDiscovery(SharedPreferences prefs){this.prefs=prefs;}
    static boolean enabled(SharedPreferences prefs){
        if(SettingsRegistry.flag(prefs,"hideFeedAvatar"))return true;
        for(String key:SettingsMetadata.CONTROL_KEYS)if(SettingsRegistry.controlOpacity(prefs,key)<100)return true;
        return false;
    }
    private static String id(View v){
        try{if(v.getId()==View.NO_ID||!Options.TARGET.equals(v.getResources().getResourcePackageName(v.getId())))return "";
            return v.getResources().getResourceEntryName(v.getId()).toLowerCase(Locale.ROOT);
        }catch(RuntimeException e){return "";}
    }
    private static final Map<String,String> ROWS=Map.ofEntries(
        Map.entry("digg_layout","alphaLike"),Map.entry("like_layout","alphaLike"),Map.entry("digg_container","alphaLike"),Map.entry("like_container","alphaLike"),
        Map.entry("comment_layout","alphaComment"),Map.entry("comment_container","alphaComment"),
        Map.entry("share_layout","alphaShare"),Map.entry("share_container","alphaShare"),
        Map.entry("collect_layout","alphaCollect"),Map.entry("collect_container","alphaCollect"),
        Map.entry("music_cover_layout","alphaMusic"),Map.entry("music_cover_container","alphaMusic"),
        Map.entry("avatar_layout","hideFeedAvatar"),Map.entry("avatar_container","hideFeedAvatar"));
    static String role(View v,FragmentCleanupScope.Snapshot scopes,String activity){
        if(!(v instanceof ViewGroup g)||g.getChildCount()==0||g.getChildCount()>8||scopes.boundary(v))return null;
        String scope=scopes.owner(v,activity);
        if(scope==null||!scope.contains("#com.ss.android.ugc.aweme.feed."))return null;
        String role=ROWS.get(id(v));if(role==null)return null;
        // A role-specific resource alone is insufficient; require an enclosing named right-control rail.
        boolean rail=false;View node=v;
        for(int depth=0;depth<6&&node.getParent() instanceof View parent;depth++){
            node=parent;String name=id(node),type=node.getClass().getName().toLowerCase(Locale.ROOT);
            if(Set.of("right_container","right_layout","right_view","right_controls","feed_right_container","feed_right_layout","video_right_container","right_button_container").contains(name)||
                type.startsWith("com.ss.android.ugc.aweme.feed.")&&(type.contains(".widget.right.")||type.endsWith("rightcontrolslayout")||type.endsWith("rightviewcontainer"))){rail=true;break;}
        }
        if(!rail)return null;
        var pending=new ArrayDeque<View>();pending.add(v);int count=0,icons=0;
        while(!pending.isEmpty()){
            View child=pending.removeFirst();if(++count>32||!NativeOwnedViewCleanup.eligible(child))return null;
            if(child instanceof android.widget.ImageView)icons++;
            String childRole=ROWS.get(id(child));if(child!=v&&childRole!=null&&!childRole.equals(role))return null;
            if(child instanceof ViewGroup group){for(int n=0;n<group.getChildCount();n++)pending.add(group.getChildAt(n));}
        }
        return icons>0?role:null;
    }
    boolean ownsRoot(View v){return owned.containsKey(v);}
    boolean owns(View v){for(int n=0;v!=null&&n<16;n++,v=v.getParent() instanceof View p?p:null)if(owned.containsKey(v))return true;return false;}
    private int amount(View v,String role){
        if(FeedAppearance.restoreOwnedFeed(v))return 100;
        return role.equals("hideFeedAvatar")?(SettingsRegistry.flag(prefs,role)?0:100):SettingsRegistry.controlOpacity(prefs,role);
    }
    boolean reconcile(Map<View,String> candidates){
        boolean changed=false;
        var counts=new HashMap<String,Integer>();for(String role:candidates.values())counts.merge(role,1,Integer::sum);
        for(View v:new ArrayList<>(owned.keySet())){
            State state=owned.get(v);String role=candidates.get(v);
            if(state==null||!state.role.equals(role)||counts.getOrDefault(role,0)!=1||amount(v,state.role)>=100||NativeOwnedViewCleanup.ownsFeedView(v)||FeedAppearance.ownsWithin(v))changed|=restore(v);
        }
        for(var candidate:candidates.entrySet()){
            View v=candidate.getKey();String role=candidate.getValue();
            if(counts.get(role)!=1||NativeOwnedViewCleanup.ownsFeedView(v)||FeedAppearance.ownsWithin(v))continue;
            if(reported.add(role)){FeatureEvidence.seen(role);HookDiagnostics.record(4,"Feed row structural match "+role+" resource="+id(v));}
            int amount=amount(v,role);if(amount>=100)continue;
            State old=owned.get(v);
            if(old!=null&&Float.compare(old.applied,old.alpha*amount/100f)==0&&(amount!=0||v.getVisibility()==View.GONE))continue;
            if(old!=null)changed|=restore(v);
            if(v.getVisibility()!=View.VISIBLE)continue;
            float alpha=v.getAlpha(),applied=alpha*amount/100f;
            v.setAlpha(applied);boolean hidden=amount==0;if(hidden)v.setVisibility(View.GONE);
            owned.put(v,new State(role,alpha,applied,hidden));
            if(hidden||Float.compare(alpha,applied)!=0){NativeCleanupDecision.recordAction(role);FeatureEvidence.applied(role);changed=true;}
        }return changed;
    }
    private boolean restore(View v){
        State state=owned.remove(v);if(state==null)return false;
        boolean changed=false;
        if(Float.compare(v.getAlpha(),state.applied)==0){v.setAlpha(state.alpha);changed=true;}
        if(state.hidden&&v.getVisibility()==View.GONE){v.setVisibility(View.VISIBLE);changed=true;}
        return changed;
    }
    boolean clear(){boolean changed=false;for(View v:new ArrayList<>(owned.keySet()))changed|=restore(v);return changed;}
}

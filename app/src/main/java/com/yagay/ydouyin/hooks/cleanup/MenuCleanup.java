package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Scoped to known native menu dialogs. Exact text only; no global view or click interception. */
final class MenuCleanup implements ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
    static final String[] KEYS = SettingsMetadata.MENU_KEYS;
    static final String[] LABELS = SettingsMetadata.MENU_LABELS;
    private static final String[][] MATCH = {{"举报"},{"不感兴趣"},{"合拍"},{"拍同款","使用同款"},{"设为壁纸","动态壁纸"},{"二维码","分享二维码"},{"微信好友","朋友圈","QQ好友","QQ空间","微博","分享到微信","分享到QQ"},{"上热门","DOU+","作品推广"}};
    private static final Map<View, java.lang.ref.WeakReference<MenuCleanup>> ACTIVE = new java.util.WeakHashMap<>();
    private final View root;
    private final SharedPreferences prefs;
    private final DynamicCleanupRules.Scene scene;
    private static final String MENU_OWNER="native-menu";
    private final com.yagay.xhongguo.hooks.VisibilityLedger<View> hidden=
        new com.yagay.xhongguo.hooks.VisibilityLedger<>(View.VISIBLE,(desired,claims)->
            claims.contains(View.GONE)?View.GONE:desired);
    private boolean busy,closed,scanPending=true,changedSinceDraw,skipUsed;
    private final HookFuse fuse=new HookFuse(3);
    private MenuCleanup(View root, SharedPreferences prefs, DynamicCleanupRules.Scene scene) { this.root = root; this.prefs = prefs; this.scene=scene; }
    static void install(io.github.libxposed.api.XposedInterface module,ClassLoader loader,SharedPreferences prefs) {
        for (String name: new String[]{"com.ss.android.ugc.aweme.feed.long_press_panel.impl.LongPressPanelFragmentImpl","com.ss.android.ugc.aweme.refactor.douyin.share.improve.CommonShareDialog"}) {
            try {
                Class<?> type=Class.forName(name,false,loader);
                boolean isDialog=android.app.Dialog.class.isAssignableFrom(type);
                java.lang.reflect.Method target=type.getDeclaredMethod(isDialog?"show":"onStart");
                if(target.getReturnType()!=void.class)continue;
                java.lang.reflect.Method getDialog=isDialog?null:type.getMethod("getDialog");
                HookRegistry.install(module,target,GuardedHook.wrap("MenuCleanup-1", chain -> {
                    Object result=chain.proceed();
                    if(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper())return result;
                    Object object=getDialog==null?chain.getThisObject():getDialog.invoke(chain.getThisObject());
                    if(object instanceof android.app.Dialog d&&d.getWindow()!=null){View root=d.getWindow().findViewById(android.R.id.content);if(root!=null)attach(root,prefs,name.contains("long_press_panel")?DynamicCleanupRules.Scene.LONG_PRESS:DynamicCleanupRules.Scene.SHARE);}
                    return result;
                }));
                HookDiagnostics.log(module,android.util.Log.INFO,"YDouyin","菜单净化入口已匹配："+type.getSimpleName());
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,android.util.Log.WARN,"YDouyin","菜单净化入口未匹配："+name,e);}
        }
    }
    static void refreshAll(){
        if(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper())return;
        for(var ref:new ArrayList<>(ACTIVE.values())){var s=ref.get();if(s!=null&&!s.closed){s.scanPending=true;s.root.invalidate();}}
    }
    static void closeAll(){
        for(var ref:new ArrayList<>(ACTIVE.values())){var session=ref.get();if(session!=null)session.onViewDetachedFromWindow(session.root);}
        ACTIVE.clear();
    }
    static void attach(View root, SharedPreferences prefs) { attach(root,prefs,DynamicCleanupRules.Scene.LONG_PRESS); }
    static void attach(View root, SharedPreferences prefs, DynamicCleanupRules.Scene scene) {
        if(!HostResources.active())return;
        var previous = ACTIVE.get(root);
        if (previous != null && previous.get() != null) { previous.get().onGlobalLayout(); return; }
        boolean enabled = false;
        for (String key:KEYS) if (SettingsRegistry.flag(prefs,key)) { enabled=true; break; }
        if (!enabled && !SettingsRegistry.flag(prefs,"nativePanelCleanup") && DynamicCleanup.selected(scene).isEmpty()) return;
        var session = new MenuCleanup(root,prefs,scene);
        ACTIVE.put(root,new java.lang.ref.WeakReference<>(session));
        root.addOnAttachStateChangeListener(session);
        root.getViewTreeObserver().addOnGlobalLayoutListener(session);
        root.getViewTreeObserver().addOnPreDrawListener(session);
        session.scanNow();
    }
    @Override public void onGlobalLayout() {
        if(!closed)scanPending=true;
    }
    @Override public boolean onPreDraw(){
        if(closed||!HostResources.active())return true;
        if(scanPending){scanPending=false;scanNow();}
        // A visibility mutation may require another measure/layout. Cancel at most one frame.
        if(changedSinceDraw&&!skipUsed){changedSinceDraw=false;skipUsed=true;return false;}
        changedSinceDraw=false;skipUsed=false;return true;
    }
    private void scanNow() {
        if(busy||closed||!HostResources.active())return;
        busy=true;
        try {
            var wanted = new java.util.HashSet<String>();
            for (int i=0;i<KEYS.length;i++) if (SettingsRegistry.flag(prefs,KEYS[i])) java.util.Collections.addAll(wanted,MATCH[i]);
            var candidates = java.util.Collections.newSetFromMap(new IdentityHashMap<View,Boolean>());
            collect(wanted,candidates);
            // Restore previously modified rows whose recycled content no longer matches.
            for (View row : hidden.snapshot(MENU_OWNER)) if (!candidates.contains(row)) restore(row);
            for (View row:candidates) if (row.getVisibility()==View.VISIBLE) {
                row.setVisibility(hidden.claim(row,MENU_OWNER,View.GONE,View.VISIBLE));changedSinceDraw=true;DynamicCleanupRules.hit(scene,1);
            }
            fuse.success();
        } catch(RuntimeException | LinkageError e) {
            HookDiagnostics.record(android.util.Log.WARN,"菜单净化失败："+e.getClass().getSimpleName());
            for(View row:hidden.snapshot(MENU_OWNER))try{restore(row);}catch(RuntimeException|LinkageError ignored){}
            if(fuse.failure())onViewDetachedFromWindow(root);
        } finally { busy=false; }
    }
    private void collect(Set<String> wanted, Set<View> out) {
        var dynamic=DynamicCleanup.selected(scene);
        boolean discover=SettingsRegistry.flag(prefs,"nativePanelCleanup");
        if(wanted.isEmpty()&&dynamic.isEmpty()&&!discover)return;
        // A truncated scan cannot prove uniqueness. Fail open instead of hiding one of several identical labels.
        var nodes=new ArrayList<View>();
        record Node(View view,int depth){}
        var pending=new java.util.ArrayDeque<Node>();pending.add(new Node(root,0));
        int visited=0;
        while(!pending.isEmpty()){
            Node item=pending.removeFirst();View v=item.view();
            if(++visited>600)return;
            if(moduleRow(v)||v.getVisibility()==View.GONE&&!hidden.owns(v,MENU_OWNER))continue;
            nodes.add(v);
            if(v instanceof ViewGroup g){
                if(g.getChildCount()>0&&(item.depth()>=18||visited+pending.size()+g.getChildCount()>600))return;
                for(int i=0;i<g.getChildCount();i++)pending.add(new Node(g.getChildAt(i),item.depth()+1));
            }
        }
        var byLabel=new java.util.LinkedHashMap<String,Set<View>>();
        for(View v:nodes)if(v instanceof TextView text && !moduleRow(v)) {
            String label=text.getText().toString().trim();
            if(!wanted.contains(label)&&DynamicCleanupRules.key(scene,label)==null)continue;
            View candidate=com.yagay.hook.BoundedTree.ancestor(v,4,
                node->node==root?null:node.getParent() instanceof View parent?parent:null,
                node->node!=root&&!moduleRow(node)&&node.isClickable()&&labels(node,0)==1);
            if(candidate==null)continue;
            byLabel.computeIfAbsent(label,k->java.util.Collections.newSetFromMap(new IdentityHashMap<View,Boolean>())).add(candidate);
        }
        var discovered=new ArrayList<String>();
        byLabel.forEach((label,rows)->{
            if(rows.size()==1)discovered.add(label);
            if(wanted.contains(label)||DynamicCleanupRules.matches(scene,dynamic,label,rows.size()))out.addAll(rows);
        });
        if(discover)DynamicCleanup.observe(scene,discovered);
    }
    private static boolean moduleRow(View view){
        for(int i=0;i<18&&view!=null;i++){
            if("ydouyin.longpress.actions".equals(view.getTag()))return true;
            view=view.getParent() instanceof View parent?parent:null;
        }
        return false;
    }
    private static Iterable<View> children(View view){
        if(!(view instanceof ViewGroup group))return java.util.List.of();
        return new java.util.AbstractList<View>(){
            public View get(int i){return group.getChildAt(i);}
            public int size(){return group.getChildCount();}
        };
    }
    private int labels(View v,int depth) {
        if(depth>6) return 2;
        int n=v instanceof TextView t && !t.getText().toString().trim().isEmpty()?1:0;
        if(v instanceof ViewGroup g) { if(g.getChildCount()>20) return 2; for(int i=0;i<g.getChildCount() && n<2;i++) n+=labels(g.getChildAt(i),depth+1); }
        return n;
    }
    private void restore(View row) {
        // Do not overwrite a native visibility change made after our claim.
        hidden.release(row,MENU_OWNER,row.getVisibility(),value->{
            if(row.getVisibility()==View.GONE&&value!=View.GONE){row.setVisibility(value);changedSinceDraw=true;}
            return true;
        });
    }
    @Override public void onViewAttachedToWindow(View view) {}
    @Override public void onViewDetachedFromWindow(View view) {
        if(closed)return;closed=true;scanPending=false;
        try{if(root.getViewTreeObserver().isAlive()){root.getViewTreeObserver().removeOnGlobalLayoutListener(this);root.getViewTreeObserver().removeOnPreDrawListener(this);}}catch(RuntimeException|LinkageError ignored){}
        try{root.removeOnAttachStateChangeListener(this);}catch(RuntimeException|LinkageError ignored){}
        ACTIVE.remove(root);
        for(View row:hidden.snapshot(MENU_OWNER))try{restore(row);}catch(RuntimeException|LinkageError ignored){}
    }
}

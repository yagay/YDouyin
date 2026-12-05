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
final class MenuCleanup implements ViewTreeObserver.OnGlobalLayoutListener, View.OnAttachStateChangeListener {
    static final String[] KEYS = {"hideMenuReport", "hideMenuDislike", "hideMenuDuet", "hideMenuTemplate", "hideMenuWallpaper", "hideMenuQRCode", "hideMenuShareTargets", "hideMenuPromote"};
    static final String[] LABELS = {"举报", "不感兴趣", "合拍", "拍同款", "设为壁纸", "二维码", "外部分享渠道", "作品推广"};
    private static final String[][] MATCH = {{"举报"},{"不感兴趣"},{"合拍"},{"拍同款","使用同款"},{"设为壁纸","动态壁纸"},{"二维码","分享二维码"},{"微信好友","朋友圈","QQ好友","QQ空间","微博","分享到微信","分享到QQ"},{"上热门","DOU+","作品推广"}};
    private static final Map<View, java.lang.ref.WeakReference<MenuCleanup>> ACTIVE = new java.util.WeakHashMap<>();
    private final View root;
    private final SharedPreferences prefs;
    private final Map<View,Integer> hidden = new IdentityHashMap<>();
    private boolean busy,closed;
    private final HookFuse fuse=new HookFuse(3);
    private int budget;
    private MenuCleanup(View root, SharedPreferences prefs) { this.root = root; this.prefs = prefs; }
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
                    if(object instanceof android.app.Dialog d&&d.getWindow()!=null){View root=d.getWindow().findViewById(android.R.id.content);if(root!=null)attach(root,prefs);}
                    return result;
                }));
                HookDiagnostics.log(module,android.util.Log.INFO,"YDouyin","菜单净化入口已匹配："+type.getSimpleName());
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,android.util.Log.WARN,"YDouyin","菜单净化入口未匹配："+name,e);}
        }
    }
    static void closeAll(){
        for(var ref:new ArrayList<>(ACTIVE.values())){var session=ref.get();if(session!=null)session.onViewDetachedFromWindow(session.root);}
        ACTIVE.clear();
    }
    static void attach(View root, SharedPreferences prefs) {
        if(!HostResources.active())return;
        var previous = ACTIVE.get(root);
        if (previous != null && previous.get() != null) { previous.get().onGlobalLayout(); return; }
        boolean enabled = false;
        for (String key:KEYS) if (SettingsRegistry.flag(prefs,key)) { enabled=true; break; }
        if (!enabled) return;
        var session = new MenuCleanup(root,prefs);
        ACTIVE.put(root,new java.lang.ref.WeakReference<>(session));
        root.addOnAttachStateChangeListener(session);
        root.getViewTreeObserver().addOnGlobalLayoutListener(session);
        session.onGlobalLayout();
    }
    @Override public void onGlobalLayout() {
        if (busy||closed) return;
        busy=true;
        try {
            var wanted = new java.util.HashSet<String>();
            for (int i=0;i<KEYS.length;i++) if (SettingsRegistry.flag(prefs,KEYS[i])) java.util.Collections.addAll(wanted,MATCH[i]);
            var candidates = new java.util.HashSet<View>(); budget=600;
            collect(root,wanted,candidates,0);
            // Restore previously modified rows whose recycled content no longer matches.
            for (View row : new ArrayList<>(hidden.keySet())) if (!candidates.contains(row)) restore(row);
            for (View row:candidates) if (row.getVisibility()==View.VISIBLE) {
                hidden.putIfAbsent(row,View.VISIBLE); row.setVisibility(View.GONE);
            }
            fuse.success();
        } catch(RuntimeException | LinkageError e) {
            HookDiagnostics.record(android.util.Log.WARN,"菜单净化失败："+e.getClass().getSimpleName());
            for(View row:new ArrayList<>(hidden.keySet()))try{restore(row);}catch(RuntimeException|LinkageError ignored){}
            if(fuse.failure())onViewDetachedFromWindow(root);
        } finally { busy=false; }
    }
    private void collect(View v, Set<String> wanted, Set<View> out, int depth) {
        if (--budget<0 || depth>18 || v.getVisibility()==View.GONE && !hidden.containsKey(v)) return;
        if (v instanceof TextView text && wanted.contains(text.getText().toString().trim())) {
            View candidate=v;
            // Hide only the nearest clickable action with exactly one nonempty text label.
            for(int i=0;i<4 && candidate!=root;i++) {
                if(candidate.isClickable() && labels(candidate,0)==1) {out.add(candidate); break;}
                if (!(candidate.getParent() instanceof View parent)) break;
                candidate=parent;
            }
        }
        if (v instanceof ViewGroup g) for(int i=0;i<g.getChildCount() && budget>0;i++) collect(g.getChildAt(i),wanted,out,depth+1);
    }
    private int labels(View v,int depth) {
        if(depth>6) return 2;
        int n=v instanceof TextView t && !t.getText().toString().trim().isEmpty()?1:0;
        if(v instanceof ViewGroup g) { if(g.getChildCount()>20) return 2; for(int i=0;i<g.getChildCount() && n<2;i++) n+=labels(g.getChildAt(i),depth+1); }
        return n;
    }
    private void restore(View row) { Integer previous=hidden.remove(row); if(previous!=null && row.getVisibility()==View.GONE) row.setVisibility(previous); }
    @Override public void onViewAttachedToWindow(View view) {}
    @Override public void onViewDetachedFromWindow(View view) {
        if(closed)return;closed=true;
        try{if(root.getViewTreeObserver().isAlive())root.getViewTreeObserver().removeOnGlobalLayoutListener(this);}catch(RuntimeException|LinkageError ignored){}
        try{root.removeOnAttachStateChangeListener(this);}catch(RuntimeException|LinkageError ignored){}
        ACTIVE.remove(root);
        for(View row:new ArrayList<>(hidden.keySet()))try{restore(row);}catch(RuntimeException|LinkageError ignored){}
    }
}

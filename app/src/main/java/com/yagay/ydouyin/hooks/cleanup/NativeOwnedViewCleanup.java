package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.os.Looper;
import android.view.*;
import java.lang.ref.WeakReference;
import java.util.*;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** The host has already proved the widget/module owns this small, independent view.
 * No global visibility hook. Only selected views retain a pre-draw listener. */
final class NativeOwnedViewCleanup {
    private static final int LIMIT=160;
    private static final Map<View,Entry> LIVE=new WeakHashMap<>();
    private static boolean owned;
    private static RuntimeCallbacks callbacks;
    static void track(View view,Scene scene,String key,SharedPreferences prefs){
        if(view==null||Looper.myLooper()!=Looper.getMainLooper()||!HostResources.active())return;
        if(DynamicCleanupRules.key(scene,key)==null)return;
        if(scene==Scene.FEED_MODULE&&!safeTree(view,scene,key))return;
        if(!owned){
            owned=true;callbacks=new RuntimeCallbacks("NativeOwnedViewCleanup",NativeOwnedViewCleanup::closeAll);
            callbacks.register(prefs,(p,k)->{if(k==null||k.equals("nativePanelCleanup")||k.equals("restoreControlsWhenPaused")||k.equals("controlAlpha")||k.startsWith("alpha")||SettingsMetadata.cleanupOption(k)!=null)refresh();});
        }
        Entry old=LIVE.get(view);
        if(old!=null&&(old.closed||!old.key.equals(key)||old.scene!=scene)){old.close();LIVE.remove(view);old=null;}
        if(old==null){
            if(LIVE.size()>=LIMIT){
                for(var entry:new ArrayList<>(LIVE.entrySet())){View candidate=entry.getKey();Entry record=entry.getValue();if(record.closed||candidate==null||!candidate.isAttachedToWindow()){record.close();LIVE.remove(candidate);if(LIVE.size()<LIMIT)break;}}
                if(LIVE.size()>=LIMIT){DynamicCleanupRules.skip(scene);return;}
            }
            old=new Entry(view,scene,key,prefs);LIVE.put(view,old);view.addOnAttachStateChangeListener(old);

        }
        old.sync();
    }
    static void refresh(){
        if(Looper.myLooper()!=Looper.getMainLooper()){HostResources.post(NativeOwnedViewCleanup::refresh);return;}
        for(Entry e:new ArrayList<>(LIVE.values()))e.sync();
    }
    static void closeAll(){
        for(Entry e:new ArrayList<>(LIVE.values()))try{e.close();}catch(RuntimeException|LinkageError error){HostResources.releaseFailed("native component",error);}
        LIVE.clear();
    }
    static void releaseModuleView(View v){
        if(Looper.myLooper()!=Looper.getMainLooper())return;
        Entry old=LIVE.get(v);
        if(old!=null&&(old.scene==Scene.FEED_MODULE||old.scene==Scene.KIWI_COMPONENT)){old.close();LIVE.remove(v);}
    }
    static void releaseFeedView(View v){
        if(Looper.myLooper()!=Looper.getMainLooper())return;
        Entry old=LIVE.get(v);
        if(old!=null&&old.scene==Scene.FEED_MODULE){old.close();LIVE.remove(v);}
    }
    static boolean ownsFeedView(View v){
        if(Looper.myLooper()!=Looper.getMainLooper())return false;
        for(int i=0;v!=null&&i<16;i++){
            Entry entry=LIVE.get(v);
            if(entry!=null&&entry.scene==Scene.FEED_MODULE&&!entry.closed&&NativeCleanupDecision.selectedOwned(entry.prefs,entry.scene,entry.key))return true;
            v=v.getParent() instanceof View parent?parent:null;
        }
        return false;
    }
    static boolean eligible(View v){
        if(v==null||v instanceof android.view.SurfaceView||v instanceof android.view.TextureView||v instanceof android.widget.EditText||v instanceof android.widget.AdapterView)return false;
        String name=v.getClass().getName().toLowerCase(Locale.ROOT);
        return !name.contains("recyclerview")&&!name.contains("viewpager")&&!name.contains("player");
    }
    private static boolean safeTree(View root,Scene scene,String key){
        boolean optionalList=scene==Scene.COMMENT_MODULE&&(key.endsWith(".QuickGifWidget")||key.endsWith(".QuickEmojiCommentModule"))||
            scene==Scene.LIVE_WIDGET&&(key.endsWith(".ActivityTopBannerWidget")||key.endsWith(".TopRightBannerWidget")||key.endsWith(".BottomRightBannerWidget"));
        var pending=new ArrayDeque<View>();pending.add(root);int count=0;
        while(!pending.isEmpty()){
            View v=pending.removeFirst();if(++count>96)return false;
            String className=v.getClass().getName().toLowerCase(Locale.ROOT);
            boolean dedicatedList=optionalList&&(className.contains("recyclerview")||className.contains("viewpager"));
            if(!dedicatedList&&!eligible(v))return false;
            // A business-owned Compose/Lynx root is permitted as an opaque leaf, never inspect its semantic tree.
            String n=v.getClass().getName().toLowerCase(Locale.ROOT);
            if(n.contains("lynx")||n.contains("compose")||v instanceof android.webkit.WebView)continue;
            if(v instanceof ViewGroup g){if(count+pending.size()+g.getChildCount()>96)return false;for(int i=0;i<g.getChildCount();i++)pending.add(g.getChildAt(i));}
        }
        return true;
    }
    private static final class Entry implements View.OnAttachStateChangeListener,ViewTreeObserver.OnPreDrawListener,ViewTreeObserver.OnGlobalLayoutListener{
        final WeakReference<View> ref;final Scene scene;final String key;final SharedPreferences prefs;
        ViewTreeObserver observer;boolean hidden,cancelled,closed,dirty=true,lastSafe,feedOwned,unsafeReported;final HookFuse fuse=new HookFuse(3);
        Entry(View v,Scene s,String k,SharedPreferences p){ref=new WeakReference<>(v);scene=s;key=k;prefs=p;}
        void sync(){
            View v=ref.get();if(v==null||closed)return;
            try{
                boolean selected=NativeCleanupDecision.selectedOwned(prefs,scene,key);
                if(scene==Scene.FEED_MODULE){
                    if(selected&&!feedOwned)FeedAppearance.releaseWithin(v);
                    feedOwned=selected;
                }
                boolean discover=SettingsRegistry.flag(prefs,"nativePanelCleanup");
                if(v.getVisibility()==View.VISIBLE&&discover&&safeTree(v,scene,key))DynamicCleanup.observe(scene,List.of(key));
                if(!selected||!HostResources.active()||scene==Scene.FEED_MODULE&&FeedAppearance.restoreOwnedFeed(v)){unbind();restore(v);return;}
                if(v.isAttachedToWindow()){
                    var current=v.getViewTreeObserver();
                    if(observer!=current){unbind();if(current.isAlive()){observer=current;observer.addOnPreDrawListener(this);observer.addOnGlobalLayoutListener(this);}}
                    dirty=true;
                    v.invalidate();
                }
            }catch(RuntimeException|LinkageError e){if(fuse.failure())close();}
        }
        @Override public void onGlobalLayout(){dirty=true;}
        @Override public boolean onPreDraw(){
            View v=ref.get();if(v==null||closed)return true;
            try{
                if(!HostResources.active()||!NativeCleanupDecision.selectedOwned(prefs,scene,key)||scene==Scene.FEED_MODULE&&FeedAppearance.restoreOwnedFeed(v)){unbind();restore(v);return true;}
                if(dirty){dirty=false;lastSafe=safeTree(v,scene,key);if(lastSafe)unsafeReported=false;}
                if(!lastSafe){restore(v);if(dirtyUnsafe()){DynamicCleanupRules.skip(scene);}return true;}
                if(v.getVisibility()==View.VISIBLE){v.setVisibility(View.GONE);hidden=true;NativeCleanupDecision.applied(prefs,scene,key);
                    if(!cancelled){cancelled=true;return false;}}
                cancelled=false;fuse.success();return true;
            }catch(RuntimeException|LinkageError e){restore(v);if(fuse.failure())close();return true;}
        }
        private boolean dirtyUnsafe(){if(unsafeReported)return false;unsafeReported=true;return true;}
        void restore(View v){if(hidden&&v.getVisibility()==View.GONE){v.setVisibility(View.VISIBLE);FeatureEvidence.restore(scene,key);}hidden=false;}
        void unbind(){if(observer!=null&&observer.isAlive()){observer.removeOnPreDrawListener(this);observer.removeOnGlobalLayoutListener(this);}observer=null;dirty=true;}
        public void onViewAttachedToWindow(View v){sync();}
        public void onViewDetachedFromWindow(View v){unbind();restore(v);cancelled=false;}
        void close(){if(closed)return;closed=true;try{unbind();}finally{View v=ref.get();if(v!=null){v.removeOnAttachStateChangeListener(this);restore(v);}}}
    }
}

package com.yagay.ydouyin;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.Toast;
import java.util.*;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Foreground-only native view adapter. Identity is activity + named resource + parent resource + class.
 * No text, coordinates, obfuscated numeric IDs, global setVisibility hook or background polling.
 * Unknown and ambiguous nodes stay visible. This is an activity-scoped fallback, not a fragment contract.
 */
final class ScopedViewCleanup implements Application.ActivityLifecycleCallbacks {
    private static ScopedViewCleanup instance;
    private final SharedPreferences prefs;
    private final RuntimeCallbacks callbacks=new RuntimeCallbacks("ScopedViewCleanup",this::release);
    private final Set<Activity> resumed=Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<Activity,Session> sessions=new WeakHashMap<>();
    private ScopedViewCleanup(SharedPreferences p){prefs=p;}
    static void install(Application a,SharedPreferences p){
        var value=new ScopedViewCleanup(p);instance=value;
        value.callbacks.register(a,value);
        value.callbacks.register(p,(s,k)->{if(k==null||k.equals("nativePanelCleanup")||k.startsWith("alpha")||k.equals("controlAlpha")||k.equals("hideFeedAvatar")||k.equals("restoreControlsWhenPaused"))value.callbacks.run(value::sync);});
    }
    static boolean ownsFeedControl(View v){var i=instance;if(i==null)return false;for(var s:i.sessions.values())if(s.feedControls.owns(v))return true;return false;}
    static void refresh(){var value=instance;if(value!=null&&value.callbacks.active())value.callbacks.run(value::sync);}
    static void inspect(Activity a){
        var value=instance;
        if(value==null||!value.callbacks.active()){Toast.makeText(a,"页面识别未初始化",Toast.LENGTH_SHORT).show();return;}
        value.ensure(a);Session session=value.sessions.get(a);
        if(session!=null){session.scan();DynamicCleanup.showPageScopes(a,a.getClass().getName(),session.observedScopes);}
        else DynamicCleanup.showScene(a,Scene.PAGE,a.getClass().getName());
    }
    private boolean discovering(){return SettingsRegistry.flag(prefs,"nativePanelCleanup");}
    private void sync(){for(Activity a:new ArrayList<>(resumed))ensure(a);}
    private void ensure(Activity a){
        if(!resumed.contains(a)||a.isDestroyed()||a.isFinishing())return;
        String owner=a.getClass().getName();
        boolean enabled=DynamicCleanupRules.pageOwner(owner)&&(discovering()||FeedControlDiscovery.enabled(prefs)||DynamicCleanupRules.selected(Scene.PAGE).stream().anyMatch(k->DynamicCleanupRules.belongs(k,owner)));
        View root=enabled?a.findViewById(android.R.id.content):null;
        Session old=sessions.get(a);
        if(old!=null&&(old.closed||root==null||old.root!=root)){old.close();sessions.remove(a);old=null;}
        if(root==null)return;
        if(old==null){old=new Session(root,owner,a);sessions.put(a,old);old.install();}
        old.dirty=true;root.invalidate();
    }
    private void remove(Activity a){resumed.remove(a);Session s=sessions.remove(a);if(s!=null)s.close();}
    private void release(){for(Session s:new ArrayList<>(sessions.values()))s.close();sessions.clear();resumed.clear();if(instance==this)instance=null;}
    public void onActivityCreated(Activity a,Bundle b){}
    public void onActivityStarted(Activity a){}
    public void onActivityResumed(Activity a){resumed.add(a);ensure(a);}
    public void onActivityPaused(Activity a){remove(a);}
    public void onActivityStopped(Activity a){remove(a);}
    public void onActivitySaveInstanceState(Activity a,Bundle b){}
    public void onActivityDestroyed(Activity a){remove(a);}

    private final class Session implements ViewTreeObserver.OnGlobalLayoutListener,ViewTreeObserver.OnPreDrawListener,View.OnAttachStateChangeListener {
        final View root;final String owner;
        final java.lang.ref.WeakReference<Activity> activity;
        FragmentCleanupScope.Snapshot scopes;
        Set<String> observedScopes=Set.of();
        final Set<View> hidden=Collections.newSetFromMap(new WeakHashMap<>());
        final FeedControlDiscovery feedControls=new FeedControlDiscovery(prefs);
        final HookFuse fuse=new HookFuse(3);
        ViewTreeObserver observer;
        boolean dirty=true,closed,skipUsed,changed;
        Session(View root,String owner,Activity a){this.root=root;this.owner=owner;this.activity=new java.lang.ref.WeakReference<>(a);}
        void install(){
            root.addOnAttachStateChangeListener(this);bind();
        }
        void bind(){
            observer=root.getViewTreeObserver();
            if(observer.isAlive()){observer.addOnGlobalLayoutListener(this);observer.addOnPreDrawListener(this);}
        }
        void unbind(){
            if(observer!=null&&observer.isAlive()){observer.removeOnGlobalLayoutListener(this);observer.removeOnPreDrawListener(this);}
            ViewTreeObserver current=root.getViewTreeObserver();
            if(current!=observer&&current.isAlive()){current.removeOnGlobalLayoutListener(this);current.removeOnPreDrawListener(this);}
            observer=null;
        }
        public void onViewAttachedToWindow(View v){unbind();bind();dirty=true;}
        public void onViewDetachedFromWindow(View v){close();}
        public void onGlobalLayout(){if(!closed)dirty=true;}
        public boolean onPreDraw(){
            if(closed||!callbacks.active())return true;
            if(dirty){dirty=false;scan();}
            if(changed&&!skipUsed){skipUsed=true;changed=false;return false;}
            skipUsed=false;changed=false;return true;
        }
        void scan(){
            if(closed||!callbacks.active()||!root.isAttachedToWindow())return;
            try{
                var selected=DynamicCleanupRules.selected(Scene.PAGE);
                if(!discovering()&&!FeedControlDiscovery.enabled(prefs)&&selected.stream().noneMatch(k->DynamicCleanupRules.belongs(k,owner))){restoreAll();return;}
                Activity a=activity.get();if(a==null){restoreAll();return;}
                scopes=FragmentCleanupScope.capture(a,root);
                if(scopes.uncertain()){observedScopes=Set.of();CleanupStructureEvidence.uncertain();restoreAll();return;}
                var nodes=new ArrayDeque<View>();nodes.add(root);
                var feedRows=new LinkedHashMap<View,String>();
                var candidates=new LinkedHashMap<String,List<View>>();
                int examined=0,hybrid=0,duplicates=0;
                while(!nodes.isEmpty()){
                    if(++examined>1600){CleanupStructureEvidence.budget();observedScopes=Set.of();restoreAll();return;} // fail open on incomplete uniqueness evidence
                    View v=nodes.removeFirst();
                    if(v!=root&&(v.getVisibility()!=View.VISIBLE&&!hidden.contains(v)&&!feedControls.ownsRoot(v)))continue;
                    if(v!=root&&opaque(v)){if(hybrid(v))hybrid++;continue;}
                    if(v!=root){
                        if(FeedControlDiscovery.enabled(prefs)){String role=FeedControlDiscovery.role(v,scopes,owner);if(role!=null&&safeSize(v)&&safeSubtree(v))feedRows.put(v,role);}
                        String key=identity(v);
                        if(key!=null&&safeSize(v)&&safeSubtree(v))candidates.computeIfAbsent(key,k->new ArrayList<>()).add(v);
                    }
                    if(v instanceof ViewGroup g){if(examined+nodes.size()+g.getChildCount()>1600){CleanupStructureEvidence.budget();observedScopes=Set.of();restoreAll();return;}for(int i=0;i<g.getChildCount();i++)nodes.addLast(g.getChildAt(i));}
                }
                changed|=feedControls.reconcile(feedRows);
                var wanted=Collections.newSetFromMap(new IdentityHashMap<View,Boolean>());
                var observed=new ArrayList<String>();
                candidates.forEach((k,views)->{if(views.size()==1){observed.add(k);if(selected.contains(k)&&!feedControls.owns(views.get(0)))wanted.add(views.get(0));}});
                for(var entry:candidates.values())if(entry.size()!=1)duplicates++;
                var scopeSet=new LinkedHashSet<String>();for(String key:observed){String s=DynamicCleanupRules.scopeOf(key);if(s!=null)scopeSet.add(s);}
                observedScopes=Set.copyOf(scopeSet);
                if(discovering()){DynamicCleanup.observe(Scene.PAGE,observed);CleanupStructureEvidence.observe(observed,examined,hybrid,duplicates);}
                // Do not hide both an outer component and a descendant independently.
                wanted.removeIf(v->{for(android.view.ViewParent p=v.getParent();p instanceof View x;p=x.getParent())if(wanted.contains(x))return true;return false;});
                for(View old:new ArrayList<>(hidden))if(!wanted.contains(old))restore(old);
                for(View v:wanted)if(v.getVisibility()==View.VISIBLE){v.setVisibility(View.GONE);hidden.add(v);changed=true;DynamicCleanupRules.hit(Scene.PAGE,1);}
                fuse.success();
            }catch(RuntimeException|LinkageError e){
                restoreAll();HookDiagnostics.record(5,"ScopedViewCleanup scan error "+e.getClass().getSimpleName());if(fuse.failure())close();
            }
        }
        String identity(View v){
            String resource=resource(v);
            if(!DynamicCleanupRules.optionalResource(resource)||scopes==null||scopes.boundary(v))return null;
            String parent=null;
            for(android.view.ViewParent p=v.getParent();p instanceof View x&&x!=root;p=x.getParent()){parent=resource(x);if(parent!=null)break;}
            String scope=scopes.owner(v,owner);
            if(scope==null)return null;
            return DynamicCleanupRules.pageKey(scope,resource,parent==null?"content":parent,v.getClass().getName());
        }
        String resource(View v){
            if(v.getId()==View.NO_ID)return null;
            try{
                if(!Options.TARGET.equals(v.getResources().getResourcePackageName(v.getId())))return null;
                return v.getResources().getResourceEntryName(v.getId());
            }catch(android.content.res.Resources.NotFoundException e){return null;}
        }
        boolean safeSize(View v){
            if(hidden.contains(v)||feedControls.ownsRoot(v))return true;
            long area=(long)v.getWidth()*v.getHeight(),total=(long)root.getWidth()*root.getHeight();
            return area>0&&total>0&&area*3<total;
        }
        boolean safeSubtree(View v){
            var queue=new ArrayDeque<View>();queue.add(v);int n=0;
            String scope=scopes==null?null:scopes.owner(v,owner);if(scope==null)return false;
            while(!queue.isEmpty()){
                View x=queue.removeFirst();if(++n>48||critical(x)||scopes.boundary(x)||!scope.equals(scopes.owner(x,owner))||DynamicCleanupRules.protectedResource(resource(x)))return false;
                if(x instanceof ViewGroup g){if(n+queue.size()+g.getChildCount()>48)return false;for(int i=0;i<g.getChildCount();i++)queue.addLast(g.getChildAt(i));}
            }
            return true;
        }
        boolean hybrid(View v){String n=v.getClass().getName().toLowerCase(Locale.ROOT);return n.contains("lynx")||n.contains("compose");}
        boolean opaque(View v){
            if(v instanceof android.view.SurfaceView||v instanceof android.view.TextureView||v instanceof android.webkit.WebView||v instanceof android.widget.EditText)return true;
            String n=v.getClass().getName().toLowerCase(Locale.ROOT);
            return n.contains("lynx")||n.contains("compose")||n.contains("surface");
        }
        boolean critical(View v){
            if(v instanceof android.view.SurfaceView||v instanceof android.view.TextureView||v instanceof android.webkit.WebView||v instanceof android.widget.EditText||v instanceof android.widget.AdapterView)return true;
            String n=v.getClass().getName().toLowerCase(Locale.ROOT);
            return n.contains("recyclerview")||n.contains("viewpager")||n.contains("lynx")||n.contains("compose")||n.contains("surface")||n.contains("player");
        }
        void restore(View v){if(hidden.remove(v)&&v.getVisibility()==View.GONE){v.setVisibility(View.VISIBLE);changed=true;}}
        void restoreAll(){changed|=feedControls.clear();for(View v:new ArrayList<>(hidden))try{restore(v);}catch(RuntimeException|LinkageError e){HostResources.releaseFailed("page cleanup",e);}}
        void close(){if(closed)return;closed=true;try{unbind();root.removeOnAttachStateChangeListener(this);}finally{restoreAll();}}
    }
}

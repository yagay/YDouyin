package com.yagay.ydouyin;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedInterface;

final class FeedAppearance implements Application.ActivityLifecycleCallbacks {
    private static final String MAIN = "com.ss.android.ugc.aweme.main.MainActivity";
    private static final String PREFIX = "com.ss.android.ugc.aweme.feed.";
    private static final List<String> WIDGETS = List.of("ui.VideoDiggView",
            "widget.right.FeedCommentImageView", "widget.right.FeedShareImageView",
            "ui.FeedShareIconView", "widget.right.FeedCollectAnimationView", "ui.musiccover.MusicCoverView");
    static final String[] ALPHA_LABELS = SettingsMetadata.CONTROL_ALPHA_LABELS;
    static final String TOP = "com.ss.android.ugc.aweme.homepage.tab.top.ui.titlebar.MainTitleBarContainer";
    static final String BOTTOM = "com.ss.android.ugc.aweme.homepage.tab.bottom.ui.tabbar.container.MainBottomTabContainer";
    static final String[] BAR_KEYS = SettingsMetadata.BAR_KEYS;
    static final String[] BAR_LABELS = SettingsMetadata.BAR_LABELS;
    static final String[] BAR_ALPHA_LABELS = SettingsMetadata.BAR_ALPHA_LABELS;
    static final String[] CONTROL_KEYS = SettingsMetadata.CONTROL_KEYS;
    static final String[] CONTROL_LABELS = SettingsMetadata.CONTROL_LABELS;
    private static final int[] ALPHA_VALUES = {-1, 100, 75, 50, 25, 0};

    private static FeedAppearance installed;
    private final WeakHashMap<Activity,Boolean> cleanSessions=new WeakHashMap<>();
    private final SharedPreferences prefs;
    private final RuntimeCallbacks callbacks=new RuntimeCallbacks("FeedAppearance",this::release);
    private final Handler main=callbacks.handler;
    private final com.yagay.hook.WeakIdentityStore<View, ControlState> controls = new com.yagay.hook.WeakIdentityStore<>();
    private final WeakHashMap<Activity, Bars> active = new WeakHashMap<>();
    private Boolean playing;
    private final Runnable pausePoll = new Runnable(){public void run(){
        if(!SettingsRegistry.flag(prefs,"restoreControlsWhenPaused")||active.isEmpty()){playing=null;return;}
        Boolean state=null;
        for(Activity a:active.keySet())if(a.hasWindowFocus()){state=PlaybackSession.isPlaying(a);break;}
        if(!java.util.Objects.equals(playing,state)){playing=state;NativeOwnedViewCleanup.refresh();refreshControls();}
        PlaybackPulse.schedule(callbacks,this,600);
    }};
    private void restartPausePoll(){PlaybackPulse.cancel(pausePoll);playing=null;if(callbacks.active()&&SettingsRegistry.flag(prefs,"restoreControlsWhenPaused")&&!active.isEmpty())PlaybackPulse.schedule(callbacks,pausePoll,0);}

    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (ignored, key) -> {
        if (key == null || key.equals("controlAlpha") || key.equals("hideStatusBar")
                || key.equals("hideNavigationBar") || key.startsWith("alpha") || key.equals("restoreControlsWhenPaused") || key.endsWith("ControlCount")) main.post(()->{restartPausePoll();refresh();});
    };

    FeedAppearance(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    void install(Application application, ClassLoader loader, XposedInterface module) {
        callbacks.register(application,this);
        installed=this;
        callbacks.register(prefs,listener);
        int types = 0;
        var candidates = new java.util.ArrayList<String>();
        for(String suffix:WIDGETS)candidates.add(PREFIX+suffix);
        candidates.add(TOP);candidates.add(BOTTOM);
        for (String suffix : candidates) {
            try {
                Class<? extends View> type = Class.forName(suffix, false, loader).asSubclass(View.class);
                if (Modifier.isAbstract(type.getModifiers())) continue;
                for (Constructor<?> constructor : type.getDeclaredConstructors()) {
                    HookRegistry.install(module,constructor,GuardedHook.wrap("FeedAppearance-1", chain -> {
                                Object result = chain.proceed();
                                View view = (View) chain.getThisObject();
                                if (view != null && callbacks.active()) main.post(() -> track(view));
                                return result;
                            }));
                }
                types++;
            } catch (ClassNotFoundException | RuntimeException | LinkageError absent) {
                HookDiagnostics.log(module, Log.WARN, "YDouyin", "播放控件入口未匹配 " + suffix);
            }
        }
        HookDiagnostics.log(module, Log.INFO, "YDouyin", "已匹配播放控件类型=" + types);
    }

    private void track(View view) {
        if (controls.containsKey(view)) return;
        String key=keyFor(view);if(key==null)return;
        FeatureEvidence.seen(key);
        controls.put(view, new ControlState());
        var attachment=new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View attached) {
                main.post(() -> firstDraw(attached));
            }
            @Override public void onViewDetachedFromWindow(View detached) {
                callbacks.run(()->{cancelFirstDraw(detached);restoreOpacity(detached);});
            }
        };
        controls.get(view).listener=attachment;
        view.addOnAttachStateChangeListener(attachment);
        if (view.isAttachedToWindow()) firstDraw(view);
    }

    private static final class ControlState {
        View.OnAttachStateChangeListener listener;
        Float originalAlpha, appliedAlpha;
        int hiddenVisibility=-1;
        java.lang.ref.WeakReference<View> hiddenTarget,alphaTarget;
        android.view.ViewTreeObserver.OnPreDrawListener first;
        android.view.ViewTreeObserver firstObserver;
    }

    private static String keyFor(View view) {
        String key = null;
        for (Class<?> type = view.getClass(); type != null; type = type.getSuperclass()) {
            String name = type.getName();
            if (name.equals(PREFIX + WIDGETS.get(0))) key = CONTROL_KEYS[0];
            else if (name.equals(PREFIX + WIDGETS.get(1))) key = CONTROL_KEYS[1];
            else if (name.equals(PREFIX + WIDGETS.get(2)) || name.equals(PREFIX + WIDGETS.get(3))) key = CONTROL_KEYS[2];
            else if (name.equals(PREFIX + WIDGETS.get(4))) key = CONTROL_KEYS[3];
            else if (name.equals(PREFIX + WIDGETS.get(5))) key = CONTROL_KEYS[4];
            else if(name.equals(TOP))key=BAR_KEYS[0];
            else if(name.equals(BOTTOM))key=BAR_KEYS[1];
            if (key != null) break;
        }
        return key;
    }
    private int configured(String key) {
        int selected = key == null ? 0 : SettingsRegistry.choice(prefs,key);
        return selected > 0 && selected < ALPHA_VALUES.length ? ALPHA_VALUES[selected] : (key!=null&&(key.equals(BAR_KEYS[0])||key.equals(BAR_KEYS[1]))?100:SettingsFields.number(prefs,"controlAlpha"));
    }

    private static boolean isBar(View view){
        for(Class<?> type=view.getClass();type!=null;type=type.getSuperclass())if(type.getName().equals(TOP)||type.getName().equals(BOTTOM))return true;
        return false;
    }
    static boolean toggleSessionClean(Activity activity){
        FeedAppearance instance=installed;
        if(instance==null||!isFeedHome(activity)||Looper.myLooper()!=Looper.getMainLooper())return false;
        if(Boolean.TRUE.equals(instance.cleanSessions.get(activity)))instance.cleanSessions.remove(activity);
        else instance.cleanSessions.put(activity,true);
        NativeOwnedViewCleanup.refresh();instance.refreshControls();
        return true;
    }
    static boolean isSessionClean(Activity activity){return installed!=null&&Boolean.TRUE.equals(installed.cleanSessions.get(activity));}
    private static Activity viewActivity(View view){
        android.content.Context context=view.getContext();
        for(int depth=0;depth<12;depth++){
            if(context instanceof Activity a)return a;
            if(!(context instanceof android.content.ContextWrapper wrapper)||wrapper.getBaseContext()==context)break;
            context=wrapper.getBaseContext();
        }
        return null;
    }
    static boolean restoreOwnedFeed(View view){
        FeedAppearance i=installed;Activity a=viewActivity(view);
        return i!=null&&a!=null&&i.active.containsKey(a)&&a.hasWindowFocus()&&Boolean.FALSE.equals(i.playing)&&!i.sessionClean(view);
    }
    static boolean ownsWithin(View root){FeedAppearance i=installed;if(i==null)return false;for(View v:i.controls.keys()){var s=i.controls.get(v);View target=s==null||s.alphaTarget==null?null:s.alphaTarget.get();for(int n=0;target!=null&&n<16;n++,target=target.getParent() instanceof View p?p:null)if(target==root)return true;}return false;}
    static void releaseWithin(View root){
        FeedAppearance i=installed;if(i==null)return;
        for(View v:i.controls.keys().toArray(new View[0])){
            View node=v;
            for(int depth=0;node!=null&&depth<16;depth++){
                if(node==root){i.restoreOpacity(v);break;}
                node=node.getParent() instanceof View parent?parent:null;
            }
        }
    }
    private boolean sessionClean(View view){
        android.content.Context context=view.getContext();
        for(int depth=0;depth<12;depth++){
            if(context instanceof Activity a)return active.containsKey(a)&&Boolean.TRUE.equals(cleanSessions.get(a));
            if(!(context instanceof android.content.ContextWrapper wrapper)||wrapper.getBaseContext()==context)break;
            context=wrapper.getBaseContext();
        }
        return false;
    }
    private void firstDraw(View view){
        if(!callbacks.active()||!view.isAttachedToWindow())return;
        ControlState state=controls.get(view);
        if(state==null||state.first!=null)return;
        var observer=view.getViewTreeObserver();
        if(!observer.isAlive()){applyOpacity(view);return;}
        state.firstObserver=observer;
        state.first=()->{
            cancelFirstDraw(view);
            callbacks.run(()->applyOpacity(view));
            return !view.isLayoutRequested()||!callbacks.active();
        };
        observer.addOnPreDrawListener(state.first);view.invalidate();
    }
    private void cancelFirstDraw(View view){
        ControlState state=controls.get(view);if(state==null||state.first==null)return;
        var listener=state.first;var previous=state.firstObserver;state.first=null;state.firstObserver=null;
        if(previous!=null&&previous.isAlive())previous.removeOnPreDrawListener(listener);
        var current=view.getViewTreeObserver();if(current!=previous&&current.isAlive())current.removeOnPreDrawListener(listener);
    }
    private void applyOpacity(View view) {
        ControlState state = controls.get(view);
        if (state == null) return;
        String key=keyFor(view);
        boolean temporary=sessionClean(view),paused=!isBar(view)&&SettingsRegistry.flag(prefs,"restoreControlsWhenPaused")&&Boolean.FALSE.equals(playing);
        int configured=temporary?0:paused?100:configured(key);
        restoreOpacity(view);
        if(NativeOwnedViewCleanup.ownsFeedView(view)||ScopedViewCleanup.ownsFeedControl(view)||configured<0||configured>=100)return;
        boolean paired=SettingsRegistry.legacyCountKey(key==null?"":key)!=null;
        // Do not create a floating number or orphaned icon. Native modules are
        // the primary full-row gate; the fallback must prove a paired layout.
        View row=paired?compactControlRow(view):null;
        if(paired&&row==null){FeatureEvidence.unresolved(key);return;}
        View target=row==null?view:row;
        if(ScopedViewCleanup.ownsFeedControl(target))return;
        state.originalAlpha=target.getAlpha();
        state.appliedAlpha=state.originalAlpha*configured/100f;
        state.alphaTarget=new java.lang.ref.WeakReference<>(target);
        target.setAlpha(state.appliedAlpha);
        boolean changed=Float.compare(state.originalAlpha,state.appliedAlpha)!=0;
        if(configured==0&&target.getVisibility()==View.VISIBLE){
            int visibility=!isBar(view)&&!temporary&&(row!=null||view.getParent() instanceof android.widget.LinearLayout)?View.GONE:View.INVISIBLE;
            target.setVisibility(visibility);
            state.hiddenTarget=new java.lang.ref.WeakReference<>(target);
            state.hiddenVisibility=visibility;changed=true;
        }
        if(changed&&!temporary){NativeCleanupDecision.recordAction(key);FeatureEvidence.applied(key);}
    }

    private void restoreOpacity(View view) {
        ControlState state = controls.get(view);
        if (state == null) return;
        View alpha=state.alphaTarget==null?null:state.alphaTarget.get();
        if(alpha!=null&&state.originalAlpha!=null&&state.appliedAlpha!=null
                &&com.yagay.hook.ReversibleValue.owns(alpha.getAlpha(),state.appliedAlpha))alpha.setAlpha(state.originalAlpha);
        View target=state.hiddenTarget==null?null:state.hiddenTarget.get();
        if(target!=null&&state.hiddenVisibility>=0&&com.yagay.hook.ReversibleValue.owns(target.getVisibility(),state.hiddenVisibility))target.setVisibility(View.VISIBLE);
        state.alphaTarget=null;state.originalAlpha=null;state.appliedAlpha=null;state.hiddenTarget=null;state.hiddenVisibility=-1;
    }

    private static View compactControlRow(View icon){
        return compactCount(icon)!=null&&icon.getParent() instanceof android.widget.LinearLayout row&&row.getParent() instanceof android.widget.LinearLayout?row:null;
    }
    private static View compactCount(View icon){
        if(!(icon.getParent() instanceof android.widget.LinearLayout row)||row.getChildCount()!=2)return null;
        View other=row.getChildAt(0)==icon?row.getChildAt(1):row.getChildAt(0);
        if(!(other instanceof android.widget.TextView text)||other.isClickable()||other.isLongClickable())return null;
        CharSequence raw=text.getText();if(raw==null||!raw.toString().trim().matches("[0-9０-９.,+万亿wWkK]+"))return null;
        return other;
    }

    private void refreshControls() {
        for (View view : controls.keys().toArray(new View[0])) {
            ControlState state=controls.get(view);
            if (view.isAttachedToWindow()&&state!=null&&state.first==null) applyOpacity(view);
        }
    }
    private void refresh() {
        refreshControls();
        for (var entry : active.entrySet()) applyBars(entry.getKey(), entry.getValue());
    }

    private void applyBars(Activity activity, Bars previous) {
        View decor = activity.getWindow().getDecorView();
        WindowInsetsController controller = decor.getWindowInsetsController();
        WindowInsets insets = decor.getRootWindowInsets();
        if (controller == null) return;
        int requested = (SettingsRegistry.flag(prefs,"hideStatusBar") ? WindowInsets.Type.statusBars() : 0)
                | (SettingsRegistry.flag(prefs,"hideNavigationBar") ? WindowInsets.Type.navigationBars() : 0);
        int released = previous.controlled & ~requested;
        if (released != 0) {
            if ((released & previous.visible) != 0) controller.show(released & previous.visible);
            if ((released & ~previous.visible) != 0) controller.hide(released & ~previous.visible);
        }
        int added = requested & ~previous.controlled;
        if (added != 0 && insets == null) return;
        if (added != 0 && previous.controlled == 0) previous.behavior = controller.getSystemBarsBehavior();
        for (int bar : new int[]{WindowInsets.Type.statusBars(), WindowInsets.Type.navigationBars()}) {
            if ((added & bar) != 0) {
                if (insets.isVisible(bar)) previous.visible |= bar;
                else previous.visible &= ~bar;
            }
        }
        previous.controlled = requested;
        if (requested != 0) {
            controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(requested);
        } else if (released != 0) controller.setSystemBarsBehavior(previous.behavior);
    }

    private static boolean isFeedHome(Activity activity) {
        for (Class<?> type = activity.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().equals(MAIN)) return true;
        }
        return false;
    }

    @Override public void onActivityResumed(Activity activity) {
        if (!isFeedHome(activity)||active.containsKey(activity)) return;
        Bars bars = new Bars();
        active.put(activity, bars);
        restartPausePoll();
        refreshControls();
        main.post(() -> {
            if (active.get(activity) == bars) applyBars(activity, bars);
        });
    }

    @Override public void onActivityPaused(Activity activity) {
        Bars bars = active.remove(activity);
        restartPausePoll();
        refreshControls();
        if (bars == null || bars.controlled == 0) return;
        WindowInsetsController controller = activity.getWindow().getDecorView().getWindowInsetsController();
        if (controller == null) return;
        int visible = bars.controlled & bars.visible;
        if (visible != 0) controller.show(visible);
        if ((bars.controlled & ~visible) != 0) controller.hide(bars.controlled & ~visible);
        controller.setSystemBarsBehavior(bars.behavior);
    }

    @Override public void onActivityCreated(Activity activity, Bundle state) {}
    @Override public void onActivityStarted(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
    @Override public void onActivityDestroyed(Activity activity) {cleanSessions.remove(activity);onActivityPaused(activity);}

    private static final class Bars {
        int controlled;
        int visible;
        int behavior;
    }
    private void release(){
        cleanSessions.clear();
        for(Activity a:active.keySet().toArray(new Activity[0]))try{onActivityPaused(a);}catch(RuntimeException|LinkageError e){HookDiagnostics.record(Log.WARN,"系统栏恢复失败");}
        for(View v:controls.keys().toArray(new View[0])){
            try{cancelFirstDraw(v);restoreOpacity(v);}catch(RuntimeException|LinkageError e){HookDiagnostics.record(Log.WARN,"控件恢复失败");}
            try{ControlState s=controls.get(v);if(s!=null&&s.listener!=null)v.removeOnAttachStateChangeListener(s.listener);}catch(RuntimeException|LinkageError e){HookDiagnostics.record(Log.WARN,"控件监听解绑失败");}
        }
        controls.clear();active.clear();if(installed==this)installed=null;
    }
}

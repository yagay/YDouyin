package com.yagay.ydouyin;

import android.app.Activity;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import io.github.libxposed.api.XposedInterface;

/** Capture only an identified current playback session; never seek an unrelated player. */
final class PlaybackSession {
    private static Method activity, current, aid, manager;
    private static WeakReference<Object> panel = new WeakReference<>(null);
    private static String eventId;
    private static final com.yagay.xhongguo.hooks.PlaybackStateCore<Activity,String> playback=new com.yagay.xhongguo.hooks.PlaybackStateCore<>("page");
    private static final com.yagay.xhongguo.hooks.RecoveryCommandReservation<ResumeTicket> resumeCommands=new com.yagay.xhongguo.hooks.RecoveryCommandReservation<>();
    private static WeakReference<Object> sessionPlayer=new WeakReference<>(null);
    private static final RuntimeCallbacks callbacks=new RuntimeCallbacks("PlaybackSession",PlaybackSession::release);
    private static final android.os.Handler main = callbacks.handler;
    // Presentation only: these projections cannot authorize transport commands.
    private static final com.yagay.xhongguo.hooks.MediaEngineProjection mediaIdentity=new com.yagay.xhongguo.hooks.MediaEngineProjection();
    private static final com.yagay.xhongguo.hooks.MediaTimelineProjection mediaTimeline=new com.yagay.xhongguo.hooks.MediaTimelineProjection();
    private static long mediaSampleAt=-1L;
    private static final SeekScale scale = new SeekScale();
    private static final HookFuse seekFuse = new HookFuse(3);
    private static long seekGeneration;
    private static long nativeSeekObservedAt=-1;
    private static boolean moduleSeeking;
    private static Class<?> calibratedClass;
    private static android.content.SharedPreferences settings;
    private static XposedInterface hookModule;
    private static Method seekMethod;
    private static String policyId, loopId;
    private static WeakReference<Object> policyPlayer=new WeakReference<>(null);
    private static long loopA=-1,loopB=-1,loopDuration=-1,lastPolicySeek;
    private static int appliedSpeed=-1;
    private static final HookFuse policyFuse=new HookFuse(3);
    private static boolean introAttempted;
    private static long lastPolicyTick;
    private static boolean policyQueued;
    private static void release(){
        var committed=playback.getCurrent();if(committed!=null&&committed.getEngine().get()!=null)playback.end(committed.getEngine().get(),true);
        playback.cancel(playback.getPending());resumeCommands.cancel();clearMediaProjection();
        seekGeneration++;nativeSeekObservedAt=-1;scale.reset();panel.clear();sessionPlayer.clear();eventId=null;policyPlayer.clear();policyId=null;
        loopId=null;loopA=loopB=loopDuration=-1;policyQueued=false;introAttempted=false;appliedSpeed=-1;lastPolicySeek=lastPolicyTick=0;calibratedClass=null;moduleSeeking=false;settings=null;seekMethod=null;backgroundPause=null;
    }
    private static boolean policyEnabled(){return settings!=null&&(SettingsRegistry.flag(settings,"watchHistory")||PlaybackPolicy.speed(SettingsRegistry.choice(settings,"defaultSpeed"))>0||SettingsRegistry.choice(settings,"skipIntro")!=0||loopB>=0);}
    private static final Runnable POLICY_TICK=()->{policyQueued=false;policyTick();try{if(active()!=null)queuePolicy();}catch(ReflectiveOperationException|RuntimeException|LinkageError e){if(policyFuse.failure())HookDiagnostics.record(5,"播放策略轮询停用");}};
    private static void queuePolicy(){
        if(policyQueued||!callbacks.active()||policyFuse.open()||!policyEnabled())return;policyQueued=true;
        PlaybackPulse.schedule(callbacks,POLICY_TICK,550);
    }
    static void markLoop(Activity owner,String id,Position position,boolean end){
        if(position==null||!PlaybackPolicy.validId(id)){toast(owner,"当前进度无法确认");return;}
        if(!end){seekGeneration++;loopId=id;loopA=position.currentMs();loopB=-1;loopDuration=position.durationMs();toast(owner,"已设置 A 点："+loopA/1000+" 秒");return;}
        if(!id.equals(loopId)||loopDuration!=position.durationMs()||!PlaybackPolicy.validLoop(loopA,position.currentMs(),loopDuration)){toast(owner,"先设置同一视频 A 点，区间至少 2 秒，B 点须早于结尾");return;}
        if(!seekReady()){toast(owner,"请先完成 seek 校准");return;}
        loopB=position.currentMs();queuePolicy();toast(owner,"已设置 B 点："+loopB/1000+" 秒");
    }
    static boolean loopOwnsCompletion(Activity owner,String id){
        if(!PlaybackPolicy.suppressCompletion(id!=null&&id.equals(loopId),seekReady(),loopA,loopB,loopDuration))return false;
        try{Active a=active();if(a==null||a.owner()!=owner||!id.equals(a.id())||a.position().durationMs()!=loopDuration||a.player().getClass()!=calibratedClass)return false;requestSeek(owner,id,loopA,loopDuration);return true;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){return false;}
    }
    static void clearLoop(Activity owner){seekGeneration++;loopId=null;loopA=loopB=loopDuration=-1;toast(owner,"已关闭区间循环");}
    private static void toast(Activity a,String msg){android.widget.Toast.makeText(a,msg,android.widget.Toast.LENGTH_SHORT).show();}
    private static void policyTick(){
        long now=SystemClock.elapsedRealtime();if(policyFuse.open()||now-lastPolicyTick<500)return;lastPolicyTick=now;
        if(!policyEnabled())return;
        try{
            Active a=active();if(a==null||!Boolean.TRUE.equals(a.player().getClass().getMethod("isPlaying").invoke(a.player())))return;
            if(!a.id().equals(policyId)||policyPlayer.get()!=a.player()){policyId=a.id();policyPlayer=new WeakReference<>(a.player());introAttempted=false;appliedSpeed=-1;if(loopId!=null&&!loopId.equals(a.id())){loopId=null;loopA=loopB=loopDuration=-1;}}
            if(SettingsRegistry.flag(settings,"watchHistory")){Object p=panel.get();Object item=p==null?null:current.invoke(p);Object rawTitle=item==null?null:item.getClass().getField("desc").get(item);String title=rawTitle instanceof String text?text:"";WatchHistory.record(a.owner(),a.id(),title,a.position().currentMs(),a.position().durationMs());}
            int choice=SettingsRegistry.choice(settings,"defaultSpeed");float speed=PlaybackPolicy.speed(choice);
            if(choice!=appliedSpeed&&(speed==0||Boolean.TRUE.equals(a.player().getClass().getMethod("isPrepared").invoke(a.player())))){if(speed>0)a.player().getClass().getMethod("setSpeed",float.class).invoke(a.player(),speed);appliedSpeed=choice;}
            if(!seekReady()||now-lastPolicySeek<2200||(nativeSeekObservedAt>=0&&now-nativeSeekObservedAt<2200)||a.player().getClass()!=calibratedClass){policyFuse.success();return;}
            long dest=-1;
            if(a.id().equals(loopId)&&loopDuration==a.position().durationMs())dest=PlaybackPolicy.loopTarget(loopA,loopB,loopDuration,a.position().currentMs());
            if(dest<0&&!introAttempted&&!(a.id().equals(loopId)&&PlaybackPolicy.validLoop(loopA,loopB,loopDuration))){
                int introChoice=SettingsRegistry.choice(settings,"skipIntro");
                if(introChoice!=0){
                    dest=PlaybackPolicy.intro(introChoice,SettingsFields.number(settings,"customIntroSeconds"),a.position().durationMs(),a.position().currentMs());
                    if(dest>=0||a.position().currentMs()>=2000)introAttempted=true;
                }
            }
            if(dest>=0){lastPolicySeek=now;requestSeek(a.owner(),a.id(),dest,a.position().durationMs());}
            policyFuse.success();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){if(policyFuse.failure())HookDiagnostics.record(5,"播放策略连续异常，已停用: "+e.getClass().getSimpleName());}
    }
    record Position(long currentMs,long durationMs) {}
    static void install(XposedInterface module,ClassLoader loader,android.content.SharedPreferences prefs) {
        settings=prefs;hookModule=module;
        callbacks.register(prefs,(changed,key)->{
            if(key==null||"defaultSpeed".equals(key)||"skipIntro".equals(key)||"customIntroSeconds".equals(key)||"watchHistory".equals(key)||"calibrateSeek".equals(key)){
                if(key==null||"calibrateSeek".equals(key)){seekGeneration++;if(!SettingsRegistry.flag(prefs,"calibrateSeek")){scale.reset();calibratedClass=null;loopId=null;loopA=loopB=loopDuration=-1;}}
                if(key==null||"defaultSpeed".equals(key))appliedSpeed=-1;
                queuePolicy();
            }
        });
        try {
            Class<?> type=Class.forName("com.ss.android.ugc.aweme.feed.panel.BaseListFragmentPanel",false,loader);
            Class<?> mgr=Class.forName("com.ss.android.ugc.aweme.video.IPlayerManager",false,loader);
            Method getter=HostMethods.unique(type,m->m.getParameterCount()==0&&m.getReturnType()==mgr);
            getter.setAccessible(true);
            Method event=HostMethods.playerEvent(type);
            Method eventAid=event.getParameterTypes()[0].getMethod("getAwemeId");
            activity=type.getMethod("getActivityP"); current=type.getMethod("getCurrentAweme"); aid=AwemeAdapter.idMethod(current.getReturnType()); manager=getter;
            HookRegistry.contract(module,event,GuardedHook.wrap("PlaybackSession-1", chain -> {
                Object original=chain.proceed();
                if(Looper.myLooper()!=Looper.getMainLooper())return original;
                Object p=chain.getThisObject(), payload=chain.getArg(0), item=current.invoke(p);
                if(payload!=null&&item!=null&&aid.invoke(item) instanceof String id&&id.equals(eventAid.invoke(payload))&&activity.invoke(p) instanceof Activity a&&!a.isFinishing()&&!a.isDestroyed()&&HostEvents.captureEligible(a)) {
                    Object player=manager.invoke(p);
                    if(player!=null){
                        var previous=playback.getCurrent();
                        if(previous!=null&&(previous.getEngine().get()!=player||previous.getOwner().get()!=a||!id.equals(previous.getVideoId()))) {
                            Object old=previous.getEngine().get();if(old!=null)playback.end(old,true);
                            resumeCommands.cancel();
                        }
                        if(sessionPlayer.get()!=player||panel.get()!=p||!id.equals(eventId)){
                            seekGeneration++;nativeSeekObservedAt=-1;clearMediaProjection();lastPolicySeek=0;
                            policyId=id;policyPlayer=new WeakReference<>(player);introAttempted=false;appliedSpeed=-1;
                            loopId=null;loopA=loopB=loopDuration=-1;
                        }
                        panel=new WeakReference<>(p);sessionPlayer=new WeakReference<>(player);eventId=id;
                        isPlaying(a);queuePolicy();
                    }
                }
                return original;
            }), ()->HostMethods.playerEvent(type));
            HookDiagnostics.log(module, Log.INFO,"YDouyin","播放进度会话入口已匹配");
            installSeekObserver(module,loader);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module, Log.WARN,"YDouyin","播放进度会话未匹配："+e.getClass().getSimpleName());}
    }
    private record Active(Activity owner,String id,Object player,Position position) {}
    private record Identity(Activity owner,Object panel,Object item,Object player,String id) {}
    /** All callers must prove the same live panel, player and bound work; elapsed time alone is not identity. */
    private static Identity identity(Activity expected,String id)throws ReflectiveOperationException{
        if(Looper.myLooper()!=Looper.getMainLooper()||!callbacks.active()||eventId==null||(id!=null&&!id.equals(eventId)))return null;
        Object p=panel.get(),captured=sessionPlayer.get();if(p==null||captured==null||!(activity.invoke(p) instanceof Activity a)||a.isDestroyed()||a.isFinishing()||(expected!=null&&a!=expected))return null;
        Object item=current.invoke(p);if(item==null||!eventId.equals(aid.invoke(item)))return null;
        Object player=manager.invoke(p);if(player!=captured)return null;
        // Check the actually bound holder rather than trusting only a cached event ID.
        Object holder=p.getClass().getMethod("getCurrentViewHolderP").invoke(p);if(holder==null)return null;
        Object bound=holder.getClass().getMethod("getAweme").invoke(holder);if(bound==null||!eventId.equals(aid.invoke(bound)))return null;
        return new Identity(a,p,item,player,eventId);
    }
    private static boolean ordinaryVideo(Object item)throws ReflectiveOperationException{
        return !Boolean.TRUE.equals(item.getClass().getMethod("isLive").invoke(item))&&!Boolean.TRUE.equals(item.getClass().getMethod("isImage").invoke(item))&&!item.getClass().getField("isAd").getBoolean(item);
    }
    private static Active active() throws ReflectiveOperationException {
        Identity i=identity(null,null);if(i==null||!i.owner().hasWindowFocus()||!ordinaryVideo(i.item()))return null;
        Position position=readPosition(i.player());
        return position==null?null:new Active(i.owner(),i.id(),i.player(),position);
    }
    private static void installSeekObserver(XposedInterface module,ClassLoader loader){
        try{
            Class<?> type=Class.forName("com.ss.android.ugc.aweme.video.PlayerManager",false,loader);
            Method target=type.getDeclaredMethod("seek",float.class);
            if(target.getReturnType()!=void.class)throw new NoSuchMethodException();
            seekMethod=target;
            HookRegistry.install(module,target,GuardedHook.wrap("PlaybackSession-2", chain -> {
                Active before=null;float raw=0;long start=SystemClock.elapsedRealtime(),gen=0;
                try{
                    if(!moduleSeeking&&callbacks.active()&&settings!=null&&Looper.myLooper()==Looper.getMainLooper()){
                        Active nativeActive=active();
                        if(nativeActive!=null&&nativeActive.player()==chain.getThisObject()){
                            ++seekGeneration;nativeSeekObservedAt=SystemClock.elapsedRealtime();
                            introAttempted=true;
                        }
                    }
                    if(!moduleSeeking&&settings!=null&&SettingsRegistry.flag(settings,"calibrateSeek")&&!seekFuse.open()&&Looper.myLooper()==Looper.getMainLooper()){
                        before=active();
                        if(before!=null&&before.player()==chain.getThisObject()&&chain.getArg(0) instanceof Float f){raw=f;gen=++seekGeneration;}
                        else before=null;
                    }
                }catch(ReflectiveOperationException|RuntimeException|LinkageError e){seekFailure(e);}
                Object original=chain.proceed();
                if(before!=null){
                    final Active sample=before;final float value=raw;final long sequence=gen;
                    main.postDelayed(()->{
                        try{
                            if(sequence!=seekGeneration||!SettingsRegistry.flag(settings,"calibrateSeek")||seekFuse.open())return;
                            Active after=active();if(after==null||after.owner()!=sample.owner()||after.player()!=sample.player()||!after.id().equals(sample.id())||after.position().durationMs()!=sample.position().durationMs())return;
                            if(calibratedClass!=after.player().getClass()){scale.reset();calibratedClass=after.player().getClass();}
                            SeekScale.Unit old=scale.verified();
                            SeekScale.Unit now=scale.observe(value,sample.position().currentMs(),after.position().currentMs(),after.position().durationMs(),SystemClock.elapsedRealtime()-start);
                            if(old!=now)HookDiagnostics.log(module,Log.INFO,"YDouyin",now==null?"原生 seek 单位需要重新校准":"原生 seek 单位已校准："+now);
                            seekFuse.success();
                        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){seekFailure(e);}
                    },1000);
                }
                return original;
            }));
            HookDiagnostics.log(module,Log.INFO,"YDouyin","原生 seek 观察入口已匹配；等待用户实际拖动进度条");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,"YDouyin","原生 seek 观察入口未匹配",e);}
    }
    private static void seekFailure(Throwable e){if(seekFuse.failure()){scale.reset();HookDiagnostics.log(hookModule,Log.WARN,"YDouyin","seek 候选连续失败，进程内停用",e);}}
    static boolean seekReady(){return callbacks.active()&&settings!=null&&SettingsRegistry.flag(settings,"calibrateSeek")&&seekMethod!=null&&!seekFuse.open()&&scale.verified()!=null;}
    static void requestSeek(Activity owner,String expected,long ms,long savedDuration){
        // The menu is dismissed before the underlying activity regains focus.
        final long generation=++seekGeneration;
        main.postDelayed(()->{
            try{
                if(generation!=seekGeneration)return;
                Active a=active();
                if(!seekReady()||a==null||a.owner()!=owner||!a.id().equals(expected)||a.player().getClass()!=calibratedClass||!seekMethod.getDeclaringClass().isInstance(a.player())||Math.abs(a.position().durationMs()-savedDuration)>500||ms<0||ms>=a.position().durationMs()){
                    android.widget.Toast.makeText(owner,"当前播放器或 seek 单位未确认，请拖动两次进度条后重试",android.widget.Toast.LENGTH_SHORT).show();return;
                }
                moduleSeeking=true;
                try{seekMethod.invoke(a.player(),SeekScale.encode(scale.verified(),ms,a.position().durationMs()));}finally{moduleSeeking=false;}
                seekFuse.success();
                main.postDelayed(()->{
                    try{
                        if(generation!=seekGeneration)return;
                        Active after=active();if(after==null||after.player()!=a.player()||!after.id().equals(expected))return;
                        if(Math.abs(after.position().currentMs()-ms)>2500){scale.reset();HookDiagnostics.log(hookModule,Log.WARN,"YDouyin","seek 结果未确认，已清除校准");android.widget.Toast.makeText(owner,"跳转未确认，需要重新校准",android.widget.Toast.LENGTH_SHORT).show();}
                    }catch(ReflectiveOperationException|RuntimeException|LinkageError e){seekFailure(e);}
                },1200);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){seekFailure(e);android.widget.Toast.makeText(owner,"跳转失败，保留原生播放",android.widget.Toast.LENGTH_SHORT).show();}
        },350);
    }
    private static volatile Method backgroundPause;
    private static final HookFuse backgroundFuse=new HookFuse(3);
    static void setBackgroundPause(Method method){if(HostResources.active())backgroundPause=method;}
    record ResumeTicket(WeakReference<Activity> owner,WeakReference<Object> panel,WeakReference<Object> player,String id,long position,long duration,long created,long sessionGeneration) {}
    static ResumeTicket pauseInBackground(Activity owner){
        if(backgroundPause==null||backgroundFuse.open()||!Boolean.TRUE.equals(isPlaying(owner)))return null;
        try{
            Identity live=identity(owner,eventId);if(live==null||!ordinaryVideo(live.item()))return null;
            Object p=live.panel(),player=live.player();Position before=readPosition(player);if(before==null)return null;
            backgroundPause.invoke(p,true);backgroundFuse.success();
            HookDiagnostics.record(Log.INFO,"后台暂停已请求");
            if(player==null||before==null||!Boolean.FALSE.equals(isPlaying(owner)))return null;
            Position after=position(owner,eventId);
            if(after==null)return null;
            var committed=playback.getCurrent();
            if(committed==null||committed.getPlaying()||committed.getEngine().get()!=player||committed.getOwner().get()!=owner||!eventId.equals(committed.getVideoId()))return null;
            return new ResumeTicket(new WeakReference<>(owner),new WeakReference<>(p),new WeakReference<>(player),eventId,after.currentMs(),after.durationMs(),SystemClock.elapsedRealtime(),committed.getGeneration());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){if(backgroundFuse.failure())HookDiagnostics.log(hookModule,Log.WARN,"YDouyin","后台暂停连续失败，进程内停用",e);}
        return null;
    }
    static void resumeOnForeground(Activity owner,ResumeTicket ticket){
        if(ticket==null||backgroundFuse.open()||settings==null||!SettingsRegistry.flag(settings,"resumeWhenForeground")||!SettingsRegistry.flag(settings,"pauseWhenBackground"))return;
        try{
            if(!owner.hasWindowFocus()||owner.isFinishing()||owner.isDestroyed()||owner.isInPictureInPictureMode())return;
            var keyguard=owner.getSystemService(android.app.KeyguardManager.class);
            var audio=owner.getSystemService(android.media.AudioManager.class);
            if(keyguard==null||keyguard.isDeviceLocked()||audio==null||audio.getMode()!=android.media.AudioManager.MODE_NORMAL||audio.isMusicActive())return;
            Active a=active();
            if(a==null||a.owner()!=owner||ticket.owner().get()!=owner||ticket.panel().get()!=panel.get()||ticket.player().get()!=a.player()||!Boolean.FALSE.equals(isPlaying(owner)))return;
            if(!ResumeGuard.matches(ticket.id(),a.id(),ticket.position(),a.position().currentMs(),ticket.duration(),a.position().durationMs(),SystemClock.elapsedRealtime()-ticket.created()))return;
            if(!Boolean.TRUE.equals(a.player().getClass().getMethod("isPrepared").invoke(a.player())))return;
            Method resume=a.player().getClass().getMethod("resumePlay");if(resume.getReturnType()!=void.class)return;
            var committed=playback.getCurrent();
            if(committed==null||committed.getPlaying()||committed.getGeneration()!=ticket.sessionGeneration()||committed.getEngine().get()!=a.player()||committed.getOwner().get()!=owner)return;
            var attempt=resumeCommands.reserve(ticket);if(attempt==null)return;
            try{
                resume.invoke(a.player());backgroundFuse.success();HookDiagnostics.record(Log.INFO,"同一作品前台恢复请求已发送");
            }finally{resumeCommands.completeAttempt(attempt);}
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){if(backgroundFuse.failure())HookDiagnostics.log(hookModule,Log.WARN,"YDouyin","前台续播连续失败，进程内停用",e);}
    }
    record RenderTarget(android.widget.FrameLayout container,int width,int height,String id) {}
    static RenderTarget renderTarget(Activity owner) throws ReflectiveOperationException {
        Identity i=identity(owner,null);if(i==null||!ordinaryVideo(i.item()))return null;
        Object holder=i.panel().getClass().getMethod("getCurrentViewHolderP").invoke(i.panel());
        if(holder==null)return null;
        Object container=holder.getClass().getMethod("getPlayViewContainer").invoke(holder);
        if(!(container instanceof android.widget.FrameLayout frame)||!frame.isShown())return null;
        Object player=i.player();
        int w=(Integer)player.getClass().getMethod("getVideoWidth").invoke(player),h=(Integer)player.getClass().getMethod("getVideoHeight").invoke(player);
        if(w<16||h<16||w>16384||h>16384)return null;
        return new RenderTarget(frame,w,h,i.id());
    }
    /** The shared state machine commits only after a positive native state observation.
     * A panel event alone is never confirmation of playing. */
    private static void observePlayback(Activity owner,Object player,String id,boolean playing){
        var old=playback.getCurrent();
        if(playing) {
            if(old==null||old.getEngine().get()!=player||old.getOwner().get()!=owner||!id.equals(old.getVideoId())||!old.getPlaying()) {
                var request=playback.request(player,owner,id);playback.confirm(request,id);
            }
        }else if(old!=null&&old.getEngine().get()==player&&old.getOwner().get()==owner&&id.equals(old.getVideoId()))playback.end(player,false);
        var confirmed=playback.getCurrent();
        if(confirmed==null||confirmed.getEngine().get()!=player||confirmed.getOwner().get()!=owner||!id.equals(confirmed.getVideoId())){
            clearMediaProjection();return;
        }
        if(mediaIdentity.changed(player,id,confirmed.getGeneration())){
            mediaTimeline.reset(true);mediaSampleAt=-1L;
        }
        mediaIdentity.commit(player,id,confirmed.getGeneration());
        mediaIdentity.setPlaying(playing);
    }
    private static void clearMediaProjection(){
        mediaIdentity.clear();mediaTimeline.reset(true);mediaSampleAt=-1L;
    }
    /** Report only a live, current, fresh sample; do not export the work ID or owner. */
    static String mediaSummary(Activity owner){
        if(Looper.myLooper()!=Looper.getMainLooper())return "\nPlayback projection: main-thread sample unavailable\n";
        try{
            Identity i=identity(owner,null);
            var confirmed=playback.getCurrent();
            long age=SystemClock.elapsedRealtime()-mediaSampleAt;
            if(i==null||confirmed==null||confirmed.getOwner().get()!=owner||mediaSampleAt<0||age<0||age>5000L||
                mediaIdentity.changed(i.player(),i.id(),confirmed.getGeneration()))
                return "\nPlayback projection: no recent verified sample\n";
            return "\nPlayback projection: playing="+mediaIdentity.playing()+" positionMs="+mediaTimeline.getPosition()+
                " durationMs="+mediaTimeline.getDuration()+" sampleAgeMs="+age+" (presentation only)\n";
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return "\nPlayback projection: unverified\n";}
    }
    /** Null means that ownership/state cannot be established, not paused. */
    static Boolean isPlaying(Activity owner) {
        try {
            Identity i=identity(owner,null);if(i==null)return null;
            Object playing=i.player().getClass().getMethod("isPlaying").invoke(i.player());
            if(playing instanceof Boolean b){
                observePlayback(i.owner(),i.player(),i.id(),b);
                return b;
            }
            return null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
    }
    static String actualQuality(Activity owner,String expected){
        try{
            if(position(owner,expected)==null)return null;Object p=panel.get(),player=p==null?null:manager.invoke(p);if(player==null||!Boolean.TRUE.equals(player.getClass().getMethod("isPrepared").invoke(player)))return null;
            int width=(Integer)player.getClass().getMethod("getVideoWidth").invoke(player),height=(Integer)player.getClass().getMethod("getVideoHeight").invoke(player);
            if(width<16||height<16||width>16384||height>16384)return null;
            return width+" × "+height+"（播放器报告）";
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
    }
    static Position position(Activity owner,String expected) {
        if(expected==null)return null;
        try {Identity i=identity(owner,expected);return i==null?null:readPosition(i.player());}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
    }
    private static Position readPosition(Object player)throws ReflectiveOperationException{
        Method getPosition=player.getClass().getMethod("getCurrentPosition"), getDuration=player.getClass().getMethod("getDuration");
        Object pos=getPosition.invoke(player),dur=getDuration.invoke(player);
        if(!(pos instanceof Number n)||!(dur instanceof Number d))return null;
        long ms=n.longValue(), total=d.longValue();
        if(!com.yagay.hook.PlaybackSample.exact(ms,total))return null;
        if(Looper.myLooper()==Looper.getMainLooper()&&mediaIdentity.get()==player){
            mediaTimeline.accept(total,ms,null,null);
            mediaSampleAt=SystemClock.elapsedRealtime();
        }
        return new Position(ms,total);
    }
}

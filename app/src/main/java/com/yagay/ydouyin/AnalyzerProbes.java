package com.yagay.ydouyin;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;
/** Explicit 410401 contracts, with exact structural fallback only when unique. Read-only probes. */
final class AnalyzerProbes {
    static final String[] TOPICS={"实际播放画质","视频预加载","原生清屏","后台音频服务","语音评论解析","原生消息管理（仅签名及调用）","缓存读写及清理","原生菜单","播放控制及手势结果","推荐缓存及动态匹配","资源释放（前后快照）","代码热重载（状态证据）"};
    record Spec(int group,String owner,String dex,boolean correlate,boolean scalarResult,int scalarArg) {
        boolean obfuscated(){return dex.substring(0,dex.indexOf('(')).matches("[A-Z][A-Z0-9]*");}
        String label(){return owner+"#"+dex;}
        Method resolve(ClassLoader loader,long build,long knownBuild)throws ReflectiveOperationException {
            Class<?> c=Class.forName(owner,false,loader);String name=dex.substring(0,dex.indexOf('(')), shape=dex.substring(dex.indexOf('('));
            Method exact=null, unique=null;int matches=0;
            for(Method m:c.getDeclaredMethods()){
                if(m.isBridge()||m.isSynthetic()||Modifier.isAbstract(m.getModifiers())||Modifier.isNative(m.getModifiers())||!descriptor(m).equals(shape))continue;
                if(m.getName().equals(name))exact=m;
                unique=m;matches++;
            }
            boolean obfuscated=obfuscated();
            if(exact!=null&&(!obfuscated||build==knownBuild))return exact;
            if(obfuscated&&matches==1)return unique;
            throw new NoSuchMethodException("missing or ambiguous contract");
        }
    }
    static String descriptor(Method m){var b=new StringBuilder("(");var types=m.getParameterTypes();for(int i=0;i<types.length;i++){if(i!=0)b.append(',');b.append(type(types[i]));}return b.append(')').append(type(m.getReturnType())).toString();}
    private static String type(Class<?> c){if(c.isArray())return c.getName().replace('.','/');if(!c.isPrimitive())return "L"+c.getName().replace('.','/')+";";return switch(c.getName()){case "void"->"V";case "boolean"->"Z";case "byte"->"B";case "char"->"C";case "short"->"S";case "int"->"I";case "long"->"J";case "float"->"F";case "double"->"D";default->throw new IllegalArgumentException();};}
    static final List<Spec> ALL=List.of(
        new Spec(0,"com.ss.android.ugc.aweme.video.PlayerManager","LIZ(LX/0EQ2;)V",true,false,-1),
        new Spec(0,"com.ss.android.ugc.aweme.video.PlayerManager","LJJJIL()Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;",true,false,-1),
        new Spec(0,"com.ss.android.ugc.aweme.video.PlayerManager","getBitrate()F",true,true,-1),
        new Spec(0,"com.ss.android.ugc.aweme.video.PlayerManager","getCurrentResolution()LX/0EQ2;",true,true,-1),
        new Spec(0,"com.ss.android.ugc.aweme.video.PlayerManager","getVideoHeight()I",true,true,-1),
        new Spec(0,"com.ss.android.ugc.aweme.video.PlayerManager","getVideoWidth()I",true,true,-1),
        new Spec(0,"com.ss.android.ugc.aweme.video.PlayerManager","isPlaying()Z",true,true,-1),
        new Spec(0,"com.ss.android.ugc.aweme.video.PlayerManager","isPrepared()Z",true,true,-1),
        new Spec(0,"com.ss.android.ugc.aweme.feed.model.VideoUrlModel","LJ()Ljava/util/List;",true,false,-1),
        new Spec(0,"com.ss.android.ugc.aweme.feed.model.VideoUrlModel","LJFF()Ljava/util/List;",true,false,-1),
        new Spec(0,"com.ss.android.ugc.aweme.feed.model.VideoUrlModel","LJIIJJI()Lcom/ss/android/ugc/aweme/feed/model/DashVideoInfo;",true,false,-1),
        new Spec(0,"com.ss.android.ugc.aweme.feed.model.VideoUrlModel","LJIILJJIL()Lcom/ss/android/ugc/aweme/feed/model/BitRate;",true,false,-1),
        new Spec(0,"com.ss.android.ugc.aweme.feed.model.VideoUrlModel","LJJIJ(Lcom/ss/android/ugc/aweme/feed/model/DashVideoInfo;)V",true,false,-1),
        new Spec(0,"com.ss.android.ugc.aweme.feed.model.VideoUrlModel","LJJIJIL(Lcom/ss/android/ugc/aweme/feed/model/BitRate;)V",true,false,-1),
        new Spec(0,"com.ss.android.ugc.playerkit.simapicommon.model.SimVideoUrlModel","LJIJJLI()Ljava/util/List;",true,false,-1),
        new Spec(0,"com.ss.android.ugc.playerkit.simapicommon.model.SimVideoUrlModel","LJIL()Ljava/util/List;",true,false,-1),
        new Spec(0,"com.ss.android.ugc.playerkit.simapicommon.model.SimVideoUrlModel","LJJIIZ()Ljava/util/List;",true,false,-1),
        new Spec(0,"com.ss.android.ugc.playerkit.simapicommon.model.SimVideoUrlModel","LJJJJJ()Ljava/util/List;",true,false,-1),
        new Spec(0,"com.ss.android.ugc.playerkit.simapicommon.model.SimVideoUrlModel","LJJJJLI()Ljava/util/List;",true,false,-1),
        new Spec(0,"com.ss.android.ugc.playerkit.simapicommon.model.SimVideoUrlModel","LJJJJZ()Ljava/util/List;",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","LJLJL(Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;)V",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","LIZ(Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;)Z",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","LIZJ(Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;)Ljava/util/List;",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","LJIIL(Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;)J",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","LJJIIZI(Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;,Ljava/lang/String;,Z,Z,LX/0E67;)V",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","LJJIJ(Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;,J)Z",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","LJJJJ(Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;)V",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","LJJJJJL(Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;)V",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","LJJZ(Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;,J,LX/0EAy;)Z",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","LJLL(Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;,J,LX/0EAy;)Z",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.PlayerManager","LJJIII(Lcom/ss/android/ugc/aweme/feed/model/Video;,Lcom/ss/android/ugc/aweme/player/sdk/api/OnUIPlayListener;,Ljava/lang/String;)Ljava/lang/String;",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.PlayerManager","LJJIJIIJIL(Lcom/ss/android/ugc/aweme/feed/model/Video;,Lcom/ss/android/ugc/aweme/player/sdk/api/OnUIPlayListener;,I,Ljava/lang/String;)Ljava/lang/String;",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.PlayerManager","LJJJIL()Lcom/ss/android/ugc/playerkit/simapicommon/model/SimVideoUrlModel;",true,false,-1),
        new Spec(1,"com.ss.android.ugc.aweme.video.PlayerManager","LJJJJJL(Lcom/ss/android/ugc/aweme/feed/model/Video;)Ljava/lang/String;",true,false,-1),
        new Spec(2,"com.ss.android.ugc.aweme.feed.plato.business.contentconsumption.cleanmode.CleanModeServiceImpl","LJIILIIL(Landroidx/fragment/app/FragmentActivity;)Z",true,true,-1),
        new Spec(2,"com.ss.android.ugc.aweme.feed.plato.business.contentconsumption.cleanmode.CleanModeServiceImpl","LJJIFFI(Landroidx/fragment/app/FragmentActivity;,Ljava/lang/String;,Lcom/ss/android/ugc/aweme/feed/cleanmode/CleanModeCommand;)V",true,false,-1),
        new Spec(2,"com.ss.android.ugc.aweme.feed.plato.business.contentconsumption.cleanmode.CleanModeServiceImpl","LJJIJ(Landroidx/fragment/app/Fragment;,Ljava/lang/String;)Z",true,true,-1),
        new Spec(2,"com.ss.android.ugc.aweme.feed.plato.business.contentconsumption.cleanmode.CleanModeServiceImpl","LJJIJIIJI(Landroidx/fragment/app/Fragment;,Ljava/lang/String;)Lcom/ss/android/ugc/aweme/feed/cleanmode/CleanModeCommand;",true,false,-1),
        new Spec(2,"com.ss.android.ugc.aweme.feed.plato.business.contentconsumption.cleanmode.CleanModeServiceImpl","LJJIJIL(Landroidx/fragment/app/Fragment;,Ljava/lang/String;,Lcom/ss/android/ugc/aweme/feed/cleanmode/CleanModeCommand;)V",true,false,-1),
        new Spec(2,"com.ss.android.ugc.aweme.feed.plato.business.contentconsumption.cleanmode.CleanModeServiceImpl","LJJJ(Landroidx/fragment/app/Fragment;,Ljava/lang/String;,Lcom/ss/android/ugc/aweme/feed/cleanmode/CleanModeCommand;)V",true,false,-1),
        new Spec(2,"com.ss.android.ugc.aweme.feed.cleanmode.CleanModeCommand","LJFF()Z",true,true,-1),
        new Spec(2,"com.ss.android.ugc.aweme.feed.cleanmode.CleanModeCommand","LJI()Z",true,true,-1),
        new Spec(2,"com.ss.android.ugc.aweme.feed.cleanmode.CleanModeCommand","LJII()Z",true,true,-1),
        new Spec(2,"com.ss.android.ugc.aweme.feed.cleanmode.CleanModeCommand","LJIIIIZZ()Z",true,true,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.service.ListenAwemeAudioService","LIZ(Lcom/ss/android/ugc/aweme/listen/datasource/ListenFeedItem;)V",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.service.ListenAwemeAudioService","LIZIZ()V",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.service.ListenAwemeAudioService","onBind(Landroid/content/Intent;)Landroid/os/IBinder;",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.service.ListenAwemeAudioService","onCreate()V",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.service.ListenAwemeAudioService","onDestroy()V",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.service.ListenAwemeAudioService","onStartCommand(Landroid/content/Intent;,I,I)I",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.service.ListenAwemeAudioService","onUnbind(Landroid/content/Intent;)Z",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.impl.ListenMainProcessService","onBind(Landroid/content/Intent;)Landroid/os/IBinder;",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.impl.ListenMainProcessService","onStartCommand(Landroid/content/Intent;,I,I)I",false,false,-1),
        new Spec(4,"com.ss.android.ugc.aweme.comment.audiocomment.component.AudioCommentComponentV2","LJJI(Lcom/ss/android/ugc/aweme/comment/model/Comment;)LX/0dHe;",true,false,-1),
        new Spec(4,"com.ss.android.ugc.aweme.comment.audiocomment.component.AudioCommentComponentV2","LJIJ(LX/0bjD;)V",true,false,-1),
        new Spec(4,"com.ss.android.ugc.aweme.comment.audiocomment.component.AudioCommentComponentV2","LJIJJ(J,Ljava/lang/String;)V",true,false,-1),
        new Spec(4,"com.ss.android.ugc.aweme.comment.audiocomment.component.AudioCommentComponentV2","LJIJJLI()V",true,false,-1),
        new Spec(4,"com.ss.android.ugc.aweme.comment.audiocomment.component.AudioCommentComponentV2","LJIL(Lcom/ss/android/ugc/aweme/comment/model/Comment;,LX/0bjD;)V",true,false,-1),
        new Spec(4,"com.ss.android.ugc.aweme.comment.audiocomment.component.AudioCommentComponentV2","LJJIFFI(Lcom/ss/android/ugc/aweme/comment/model/Comment;)LX/0bgO;",true,false,-1),
        new Spec(4,"com.ss.android.ugc.aweme.comment.audiocomment.component.AudioCommentComponentV2","LJJIIJ()V",true,false,-1),
        new Spec(4,"com.ss.android.ugc.aweme.comment.audiocomment.component.AudioCommentComponentV2","LJJIIJZLJL()V",true,false,-1),
        new Spec(4,"com.ss.android.ugc.aweme.comment.model.CommentAudioStruct","getVid()Ljava/lang/String;",false,false,-1),
        new Spec(5,"com.ss.android.ugc.aweme.im.sdk.privatemessagemanagement.PrivateMessageManagementActivity","buildSessionListOnPhase2()V",false,false,-1),
        new Spec(5,"com.ss.android.ugc.aweme.im.sdk.privatemessagemanagement.PrivateMessageManagementActivity","onCreate(Landroid/os/Bundle;)V",false,false,-1),
        new Spec(5,"com.ss.android.ugc.aweme.im.sdk.privatemessagemanagement.PrivateMessageManagementActivity","onDeleteConversation(Lcom/bytedance/im/core/model/Conversation;,Lcom/bytedance/im/core/model/DeleteConversationInfo;)V",false,false,-1),
        new Spec(5,"com.ss.android.ugc.aweme.im.sdk.privatemessagemanagement.PrivateMessageManagementActivity","onQueryConversationPage(Ljava/util/List;,Z,J,Ljava/lang/String;,Lcom/bytedance/im/core/model/metrics/TraceLog;)V",false,false,-1),
        new Spec(5,"com.ss.android.ugc.aweme.im.sdk.privatemessagemanagement.PrivateMessageManagementActivity","onUpdateConversation(Lcom/bytedance/im/core/model/Conversation;,I)V",false,false,-1),
        new Spec(5,"com.ss.android.ugc.aweme.im.sdk.privatemessagemanagement.PrivateMessageManagementActivity","onUpdateConversation(Lcom/bytedance/im/core/model/Conversation;,Lcom/bytedance/im/core/model/UpdateConversationInfo;)Z",false,false,-1),
        new Spec(5,"com.ss.android.ugc.aweme.im.sdk.privatemessagemanagement.PrivateMessageManagementActivity","refreshData()V",false,false,-1),
        new Spec(5,"com.ss.android.ugc.aweme.im.sdk.messagepageactivity.MessagePageActivity","onCreate(Landroid/os/Bundle;)V",false,false,-1),
        new Spec(5,"com.ss.android.ugc.aweme.im.sdk.messagepageactivity.MessagePageActivity","onResume()V",false,false,-1),
        new Spec(6,"com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineModeManager","LJI()I",false,false,-1),
        new Spec(6,"com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineModeManager","LJIIIZ(I,Lcom/ss/android/ugc/aweme/feed/model/FeedItemList;)V",false,false,-1),
        new Spec(6,"com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineModeManager","LJIIJ()V",false,false,-1),
        new Spec(6,"com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineModeManager","LJFF()J",false,true,-1),
        new Spec(6,"com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineModeManager","delVideoCache(Z,Lkotlin/jvm/functions/Function0;)V",false,false,-1),
        new Spec(6,"com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineModeCacheVideoManager","LIZ(Ljava/util/List;)V",false,false,-1),
        new Spec(6,"com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineModeCacheVideoManager","getLoader()Lcom/ss/android/ugc/aweme/feed/cache/goldhouse/ICacheLoader;",false,false,-1),
        new Spec(6,"com.ss.android.ugc.aweme.video.preload.DVideoPreloadManager","clearCache()V",false,false,-1),
        new Spec(7,"com.ss.android.ugc.aweme.feed.long_press_panel.impl.LongPressPanelFragmentImpl","FJ()Lcom/bytedance/dux/panel/DuxBasePanelDialog;",false,false,-1),
        new Spec(7,"com.ss.android.ugc.aweme.feed.long_press_panel.impl.LongPressPanelFragmentImpl","LLLIIII()LX/1XiZ;",false,false,-1),
        new Spec(7,"com.ss.android.ugc.aweme.feed.long_press_panel.impl.LongPressPanelFragmentImpl","M0()LX/1XiV;",false,false,-1),
        new Spec(7,"com.ss.android.ugc.aweme.feed.long_press_panel.impl.LongPressPanelFragmentImpl","onCreateDialog(Landroid/os/Bundle;)Landroid/app/Dialog;",false,false,-1),
        new Spec(7,"com.ss.android.ugc.aweme.feed.long_press_panel.impl.LongPressPanelFragmentImpl","onCreateView(Landroid/view/LayoutInflater;,Landroid/view/ViewGroup;,Landroid/os/Bundle;)Landroid/view/View;",false,false,-1),
        new Spec(7,"com.ss.android.ugc.aweme.feed.long_press_panel.impl.LongPressPanelFragmentImpl","onStart()V",false,false,-1),
        new Spec(7,"com.ss.android.ugc.aweme.refactor.douyin.share.improve.CommonShareDialog","LLLIIII()LX/1XiZ;",false,false,-1),
        new Spec(7,"com.ss.android.ugc.aweme.refactor.douyin.share.improve.CommonShareDialog","onCreate(Landroid/os/Bundle;)V",false,false,-1),
        new Spec(7,"com.ss.android.ugc.aweme.refactor.douyin.share.improve.CommonShareDialog","show()V",false,false,-1),
        new Spec(8,"com.ss.android.ugc.aweme.video.PlayerManager","getCurrentPosition()J",true,true,-1),
        new Spec(8,"com.ss.android.ugc.aweme.video.PlayerManager","getDuration()J",true,true,-1),
        new Spec(8,"com.ss.android.ugc.aweme.video.PlayerManager","release()V",true,false,-1),
        new Spec(8,"com.ss.android.ugc.aweme.video.PlayerManager","resumePlay()V",true,false,-1),
        new Spec(8,"com.ss.android.ugc.aweme.video.PlayerManager","seek(F)V",true,false,0),
        new Spec(8,"com.ss.android.ugc.aweme.video.PlayerManager","setSpeed(F)V",true,false,0),
        new Spec(8,"com.ss.android.ugc.aweme.video.PlayerManager","stopPlay()V",true,false,-1),
        new Spec(9,"com.ss.android.ugc.aweme.feed.presenter.handler.refresh.FeedLoadCacheHandler","LIZ(LX/0o1T;,Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",false,false,-1),
        new Spec(9,"com.ss.android.ugc.aweme.feed.presenter.handler.refresh.FeedRecreateCacheHandler","LIZ(LX/0o1T;,Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",false,false,-1),
        new Spec(9,"com.ss.android.ugc.aweme.feed.presenter.handler.refresh.RefreshFromCacheHandler","LIZ(LX/0o1T;,Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",false,false,-1),
        new Spec(8,"com.ss.android.ugc.aweme.main.MainActivity","dispatchTouchEvent(Landroid/view/MotionEvent;)Z",false,false,-1),
        new Spec(8,"com.ss.android.ugc.aweme.feed.panel.BaseListFragmentPanel","onVideoPlayerEvent(Lcom/ss/android/ugc/aweme/shortvideo/event/VideoPlayerStatus;)V",false,false,-1),
        new Spec(6,"com.ss.android.ugc.aweme.feed.cache.offlinemode.download_center.foreground_service.OfflineDownloadForegroundService","onCreate()V",false,false,-1),
        new Spec(6,"com.ss.android.ugc.aweme.feed.cache.offlinemode.download_center.foreground_service.OfflineDownloadForegroundService","onDestroy()V",false,false,-1),
        new Spec(6,"com.ss.android.ugc.aweme.feed.cache.offlinemode.download_center.foreground_service.OfflineDownloadForegroundService","onStartCommand(Landroid/content/Intent;,I,I)I",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.ListenAwemeServiceImpl","LIZJ(Lcom/ss/android/ugc/aweme/feed/model/Aweme;,Ljava/lang/String;,Ljava/lang/String;,Ljava/lang/String;)Z",false,true,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.ListenAwemeServiceImpl","LJ(Lcom/ss/android/ugc/aweme/feed/model/Aweme;)Z",false,true,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.ListenAwemeServiceImpl","LJFF()Lcom/ss/android/ugc/aweme/video/IPlayerManager;",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.ListenAwemeServiceImpl","LJII()V",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.ListenAwemeServiceImpl","LJIIIIZZ(Lcom/ss/android/ugc/aweme/feed/model/Aweme;,Ljava/lang/String;,Ljava/lang/String;)V",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.ListenAwemeServiceImpl","LJIIJ(Landroid/content/Context;,LX/0sMW;,Lcom/ss/android/ugc/aweme/feed/param/FeedParam;,Lcom/ss/android/ugc/aweme/video/IPlayerManager;,Ljava/lang/Object;)V",false,false,-1),
        new Spec(3,"com.ss.android.ugc.aweme.listen.ListenAwemeServiceImpl","LJIILIIL(Lcom/ss/android/ugc/aweme/feed/model/Aweme;,Ljava/lang/String;,Ljava/lang/String;)V",false,false,-1)
    );
}

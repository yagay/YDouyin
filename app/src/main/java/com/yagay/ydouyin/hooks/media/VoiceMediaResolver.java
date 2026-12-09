package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.net.Uri;
import android.os.SystemClock;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.ArrayList;

/** Observe only host-loaded comment audio. No private API requests, credentials or decryption. */
final class VoiceMediaResolver {
    private static final String OWNER="com.ss.android.ugc.aweme.comment.audiocomment.component.AudioCommentComponentV2";
    private static final String COMMENT="com.ss.android.ugc.aweme.comment.model.Comment";
    private static final String AUDIO="com.ss.android.ugc.aweme.comment.model.CommentAudioStruct";
    private static final String MODEL="com.ss.ttvideoengine.model.VideoModel";
    private record Loaded(String id, WeakReference<Object> model, long time) { }
    private static final java.util.LinkedHashMap<String,Loaded> loadedModels=new java.util.LinkedHashMap<>(16,.75f,true);
    private static synchronized void clear(){loadedModels.clear();}
    private static synchronized void remember(String id,Object model){
        long now=SystemClock.elapsedRealtime();
        loadedModels.values().removeIf(entry->entry.model().get()==null||now-entry.time()>120_000);
        loadedModels.put(id,new Loaded(id,new WeakReference<>(model),now));
        while(loadedModels.size()>32)loadedModels.remove(loadedModels.keySet().iterator().next());
    }
    private static synchronized Loaded lookup(String id){return loadedModels.get(id);}
    static void install(XposedInterface module,HostDexSearch bridge,ClassLoader loader,SharedPreferences prefs,MappingCache cache){
        final String key="voice-model-v1";
        try{
            Class<?> owner=Class.forName(OWNER,false,loader), comment=Class.forName(COMMENT,false,loader), model=Class.forName(MODEL,false,loader);
            Field selected=uniqueField(owner,comment), video=uniqueField(owner,model);
            Method target=cache==null?null:cache.get(key);
            if(!valid(target,owner)){
                target=resolve(bridge,loader,owner);if(cache!=null)cache.put(key,target);
            }
            var spec=GuardedHook.wrap("VoiceMediaResolver",()->{clear();if(cache!=null)cache.remove(key);},chain->{
                Object result=chain.proceed();
                if(!SettingsRegistry.flag(prefs,"saveLoadedVoice")){clear();return result;}
                Object self=chain.getThisObject();
                String id=VoiceComment.id(selected.get(self));Object loaded=video.get(self);
                if(id!=null&&loaded!=null&&matchesId(loaded,id))remember(id,loaded);
                return result;
            });
            if(cache!=null)HookRegistry.resolved(module,target,spec,()->cache.rescan(key,fresh->resolve(fresh,loader,owner)));
            else HookRegistry.install(module,target,spec);
            HostResources.own("voice/model",VoiceMediaResolver::clear);
            HookDiagnostics.log(module,Log.INFO,"YDouyin","语音评论已加载模型入口已匹配");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){if(cache!=null)cache.remove(key);HookDiagnostics.log(module,Log.WARN,"YDouyin","语音评论模型入口未匹配",e);}
    }
    private static boolean valid(Method target,Class<?> owner){return target!=null&&target.getDeclaringClass()==owner&&target.getReturnType()==void.class&&!Modifier.isStatic(target.getModifiers());}
    private static Method resolve(HostDexSearch bridge,ClassLoader loader,Class<?> owner)throws ReflectiveOperationException{
        var candidates=new ArrayList<Method>();
        var matches=bridge.findMethod(FindMethod.create().matcher(MethodMatcher.create().declaredClass(OWNER).returnType("void")));
        for(var m:matches){
            boolean commentRead=false,modelRead=false;
            for(var called:m.getInvokes()){
                commentRead|=COMMENT.equals(called.getClassName())&&AUDIO.equals(called.getReturnTypeName());
                modelRead|=MODEL.equals(called.getReturnTypeName())&&called.getParamCount()==1&&called.getParamTypeNames().equals(List.of("java.lang.String"));
            }
            if(commentRead&&modelRead){Method found=m.getMethodInstance(loader);if(valid(found,owner))candidates.add(found);}
        }
        if(candidates.size()!=1)throw new NoSuchMethodException("nonunique voice model callback");
        Method target=candidates.get(0);target.setAccessible(true);return target;
    }
    private static Field uniqueField(Class<?> owner,Class<?> type)throws ReflectiveOperationException{
        Field result=null;for(Field f:owner.getDeclaredFields())if(!Modifier.isStatic(f.getModifiers())&&f.getType()==type){if(result!=null)throw new NoSuchFieldException();result=f;}
        if(result==null)throw new NoSuchFieldException();result.setAccessible(true);return result;
    }
    private static Object field(Object object,String name,Class<?> type)throws ReflectiveOperationException{
        if(object==null)throw new NoSuchFieldException();Field f=object.getClass().getDeclaredField(name);if(Modifier.isStatic(f.getModifiers())||f.getType()!=type)throw new NoSuchFieldException();f.setAccessible(true);return f.get(object);
    }
    private static Object ref(Object model)throws ReflectiveOperationException{return model.getClass().getMethod("getVideoRef").invoke(model);}
    private static boolean matchesId(Object model,String id)throws ReflectiveOperationException{
        Object ref=ref(model);return ref!=null&&(id.equals(field(ref,"mVideoId",String.class))||id.equals(field(ref,"mVideoIdVer2",String.class)));
    }
    static MediaSaver.Asset asset(Object comment)throws ReflectiveOperationException{
        String id=VoiceComment.id(comment);Loaded recent=lookup(id);
        if(id==null||recent==null||!id.equals(recent.id())||SystemClock.elapsedRealtime()-recent.time()>120_000)return null;
        Object model=recent.model().get();if(model==null||!matchesId(model,id))return null;
        Object ref=ref(model);
        if(Boolean.TRUE.equals(field(model,"mURLEncrypted",boolean.class))||Boolean.TRUE.equals(field(ref,"mURLEncrypted",boolean.class)))return null;
        if(!"audio".equalsIgnoreCase((String)field(ref,"mMediaType",String.class))&&!"audio".equalsIgnoreCase((String)field(ref,"mMediaTypeVer2",String.class)))return null;
        Object infos=model.getClass().getMethod("getVideoInfoList").invoke(model);
        if(!(infos instanceof List<?> list)||list.size()>64)return null;
        for(Object info:list){
            if(info==null||Boolean.TRUE.equals(field(info,"mEncrypt",boolean.class)))continue;
            for(String name:List.of("mMainUrl","mMainUrlVer2")){
                String url=(String)field(info,name,String.class);if(url==null)continue;
                var selection=VoiceUrlFormat.parse(url);if(selection==null)continue;
                return new MediaSaver.Asset(Uri.parse(url),selection.extension(),selection.mime());
            }
        }
        return null;
    }
}

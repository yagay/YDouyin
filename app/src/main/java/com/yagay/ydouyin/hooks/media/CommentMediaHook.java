package com.yagay.ydouyin;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import io.github.libxposed.api.XposedInterface;

final class CommentMediaHook {
    private static final String DIALOG = "com.ss.android.ugc.aweme.comment.ui.longpress.CommentLongPressDialogFragment";
    private static final String COMMENT = "com.ss.android.ugc.aweme.comment.model.Comment";
    private static final String TAG = "YDouyin";

    static void install(XposedInterface module, Context context, ClassLoader loader, SharedPreferences prefs) {
        try {
            Class<?> panel = Class.forName(DIALOG, false, loader);
            Class<?> comment = Class.forName(COMMENT, false, loader);
            Field holder = null;
            Field value = null;
            for (Field outer : panel.getDeclaredFields()) {
                if (Modifier.isStatic(outer.getModifiers())) continue;
                for (Field inner : outer.getType().getDeclaredFields()) {
                    if (Modifier.isStatic(inner.getModifiers()) || inner.getType() != comment) continue;
                    if (holder != null) throw new NoSuchFieldException("评论载体不唯一");
                    holder = outer;
                    value = inner;
                }
            }
            if (holder == null) throw new NoSuchFieldException("评论载体未匹配");
            holder.setAccessible(true);
            value.setAccessible(true);
            Field dataHolder = holder;
            Field selectedComment = value;
            var getDialog = panel.getMethod("getDialog");
            var target = panel.getDeclaredMethod("onStart");
            MediaSaver possibleSaver=null;
            try{possibleSaver=HostAdapters.media(context,prefs,loader);}catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,TAG,"评论媒体模型不可用，语音 ID 入口独立运行",e);}
            final MediaSaver saver=possibleSaver;
            HookRegistry.install(module,target,GuardedHook.wrap("CommentMediaHook-1", chain -> {
                Object result = chain.proceed();
                if (!SettingsRegistry.flag(prefs,"saveCommentMedia") && !SettingsRegistry.flag(prefs,"copyVoiceId") && !SettingsRegistry.flag(prefs,"saveLoadedVoice")) return result;
                try {
                    Object fragment = chain.getThisObject();
                    Object data = dataHolder.get(fragment);
                    Object item = data == null ? null : selectedComment.get(data);
                    Object object = getDialog.invoke(fragment);
                    if (item == null || !(object instanceof Dialog dialog) || dialog.getWindow() == null) return result;
                    View view = dialog.getWindow().findViewById(android.R.id.content);
                    if (!(view instanceof FrameLayout root)) return result;
                    View old=root.findViewWithTag("ydouyin.comment.actions");
                    if(old!=null && old.getParent()==root)root.removeView(old);
                    var row=new android.widget.LinearLayout(dialog.getContext());
                    row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
                    if(saver!=null&&SettingsRegistry.flag(prefs,"saveCommentMedia"))try{
                        var assets=saver.commentAssets(item);
                        if(!assets.isEmpty()){
                            Button save=new Button(dialog.getContext());save.setText("保存评论媒体");
                            save.setOnClickListener(button->saver.saveComment(assets));row.addView(save);
                        }
                    }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,TAG,"评论媒体解析失败",e);}
                    if(SettingsRegistry.flag(prefs,"copyVoiceId"))try{
                        String voice=VoiceComment.id(item);
                        if(voice!=null){Button copy=new Button(dialog.getContext());copy.setText("复制语音 ID");copy.setOnClickListener(button->VoiceComment.copy(dialog.getContext(),voice));row.addView(copy);}
                    }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,TAG,"语音 ID 未匹配",e);}
                    if(saver!=null&&SettingsRegistry.flag(prefs,"saveLoadedVoice"))try{
                        if(VoiceComment.id(item)!=null){
                            Button voiceSave=new Button(dialog.getContext());voiceSave.setText("保存已加载语音");
                            voiceSave.setOnClickListener(button->{
                                try{var asset=VoiceMediaResolver.asset(item);if(asset==null)android.widget.Toast.makeText(dialog.getContext(),"请先播放这条语音；若仍不可用，原生模型尚未提供可识别地址",android.widget.Toast.LENGTH_LONG).show();else saver.saveComment(java.util.List.of(asset));}
                                catch(ReflectiveOperationException|RuntimeException|LinkageError e){android.widget.Toast.makeText(dialog.getContext(),"语音媒体无法识别",android.widget.Toast.LENGTH_SHORT).show();}
                            });row.addView(voiceSave);
                        }
                    }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,TAG,"已加载语音入口未匹配",e);}
                    if(row.getChildCount()>0){
                        var scroll=new android.widget.HorizontalScrollView(dialog.getContext());scroll.setTag("ydouyin.comment.actions");scroll.addView(row);
                        root.addView(scroll,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));HostResources.view(scroll);
                    }
                } catch (ReflectiveOperationException | RuntimeException failure) {
                    HookDiagnostics.log(module, Log.WARN, TAG, "评论媒体入口已跳过：" + failure.getClass().getSimpleName());
                }
                return result;
            }));
            HookDiagnostics.log(module, Log.INFO, TAG, "已定位评论长按媒体入口");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            HookDiagnostics.log(module, Log.WARN, TAG, "评论媒体入口未匹配", error);
        }
    }
}

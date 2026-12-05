package com.yagay.ydouyin;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Toast;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/** Read only the selected, already loaded comment's native voice identifier. */
final class VoiceComment {
    static String id(Object comment) throws ReflectiveOperationException {
        if(comment==null)return null;
        Field selected=null;
        for(Field f:comment.getClass().getDeclaredFields()){
            if(Modifier.isStatic(f.getModifiers())||!f.getType().getName().equals("com.ss.android.ugc.aweme.comment.model.CommentAudioStruct"))continue;
            if(selected!=null)return null;
            selected=f;
        }
        if(selected==null)return null;
        selected.setAccessible(true);Object audio=selected.get(comment);if(audio==null)return null;
        var getter=audio.getClass().getMethod("getVid");if(getter.getReturnType()!=String.class)return null;
        Object value=getter.invoke(audio);
        return value instanceof String id&&!id.isBlank()&&id.length()<=512&&!id.chars().anyMatch(Character::isISOControl)?id:null;
    }
    static void copy(Context c,String id){
        var clipboard=c.getSystemService(ClipboardManager.class);if(clipboard==null)return;
        clipboard.setPrimaryClip(ClipData.newPlainText("语音 ID",id));
        Toast.makeText(c,"已复制语音 ID",Toast.LENGTH_SHORT).show();
    }
}

package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;

/** Only plain text render items; preserve native styled, rich and interactive content. */
final class RainbowDanmakuHook {
    private static final int[] PALETTE={0xffff7777,0xffffc46b,0xfff5ed79,0xff81e6a1,0xff7be4ed,0xff91bbff,0xffd8a1ff};
    static void install(XposedInterface module,ClassLoader loader,SharedPreferences prefs){
        for(String renderer:new String[]{"normal","skity"}){
            try{
                Class<?> type=Class.forName("com.ss.android.ugc.aweme.feed.danmaku.ultra.render2."+renderer+".RenderItemAdapter",false,loader);
                java.lang.reflect.Constructor<?> target=null;int textIndex=-1;
                for(var ctor:type.getDeclaredConstructors()){
                    int found=-1;Class<?>[] params=ctor.getParameterTypes();
                    for(int i=0;i<params.length;i++)if(params[i]==CharSequence.class){if(found!=-1){found=-2;break;}found=i;}
                    if(found<0)continue;
                    if(target!=null)throw new NoSuchMethodException("弹幕文本入口不唯一");
                    target=ctor;textIndex=found;
                }
                if(target==null)throw new NoSuchMethodException();
                final int index=textIndex,count=target.getParameterCount();var fuse=new HookFuse(3);
                HookRegistry.install(module,target,GuardedHook.wrap("RainbowDanmakuHook-1", chain -> {
                    Object[] replacement=null;
                    try{
                        if(!fuse.open()&&SettingsRegistry.flag(prefs,"rainbowDanmaku")&&chain.getArg(index) instanceof String text&&!text.isBlank()&&text.length()<=300){
                            var colored=new SpannableString(text);
                            var iterator=android.icu.text.BreakIterator.getCharacterInstance(java.util.Locale.ROOT);
                            iterator.setText(text);int start=iterator.first(),segment=0;
                            for(int end=iterator.next();end!=android.icu.text.BreakIterator.DONE;start=end,end=iterator.next()){
                                int color=PALETTE[RainbowRanges.colorIndex(text.hashCode(),segment++,PALETTE.length)];
                                colored.setSpan(new ForegroundColorSpan(color),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                            }
                            replacement=new Object[count];for(int i=0;i<count;i++)replacement[i]=chain.getArg(i);replacement[index]=colored;
                            fuse.success();
                        }
                    }catch(RuntimeException|LinkageError e){replacement=null;if(fuse.failure())HookDiagnostics.log(module,Log.WARN,"YDouyin","弹幕颜色候选停用："+renderer,e);}
                    // Do not retry the host constructor if it throws; protective mode owns host exception handling.
                    return replacement==null?chain.proceed():chain.proceed(replacement);
                }));
                HookDiagnostics.log(module,Log.INFO,"YDouyin","纯文本弹幕颜色入口匹配："+renderer+"（渲染效果待确认）");
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.log(module,Log.WARN,"YDouyin","弹幕颜色入口未匹配："+renderer,e);}
        }
    }
}

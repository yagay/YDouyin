package com.yagay.ydouyin;

import android.app.Activity;
import android.app.AlertDialog;
import android.media.AudioManager;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Explicit touch pad, rather than intercepting native feed navigation or controls. */
final class GesturePad {
    static void show(Activity a,String aid,PlaybackSession.Position position){
        if(position==null||position.durationMs()<=0){Toast.makeText(a,"当前播放进度无法确认",Toast.LENGTH_SHORT).show();return;}
        LinearLayout body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(16*a.getResources().getDisplayMetrics().density);body.setPadding(pad,pad,pad,pad);
        TextView info=new TextView(a);info.setText("左右滑动：调节目标进度\n左半区域上下滑动：窗口亮度\n右半区域上下滑动：媒体音量\n点击应用后才跳转；不拦截原生上下刷视频。");body.addView(info);
        TextView touch=new TextView(a);touch.setGravity(android.view.Gravity.CENTER);touch.setTextSize(20);touch.setText("手势操作区\n"+position.currentMs()/1000+" / "+position.durationMs()/1000+" 秒");
        touch.setBackgroundColor(0x22888888);body.addView(touch,new LinearLayout.LayoutParams(-1,pad*14));
        var audio=a.getSystemService(AudioManager.class);float original=a.getWindow().getAttributes().screenBrightness;
        long[] seek={position.currentMs()};GestureControl[] control={null};
        touch.setOnTouchListener((v,event)->{
            if(event.getPointerCount()!=1){if(control[0]!=null)control[0].cancel();return true;}
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN -> {
                    float b=a.getWindow().getAttributes().screenBrightness;
                    control[0]=new GestureControl(event.getX(),event.getY(),Math.max(1,v.getWidth()),Math.max(1,v.getHeight()),v.getWidth()/2f,pad/2f,seek[0],position.durationMs(),b,audio==null?0:audio.getStreamVolume(AudioManager.STREAM_MUSIC));return true;
                }
                case MotionEvent.ACTION_MOVE -> {
                    if(control[0]==null)return true;
                    try{
                        var result=control[0].move(event.getX(),event.getY(),audio==null?0:audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                        if(result.mode()==GestureControl.SEEK){seek[0]=result.seek();touch.setText("目标进度："+seek[0]/1000+" 秒");}
                        else if(result.mode()==GestureControl.BRIGHTNESS){var attrs=a.getWindow().getAttributes();attrs.screenBrightness=result.brightness();a.getWindow().setAttributes(attrs);touch.setText("窗口亮度："+Math.round(result.brightness()*100)+"%");}
                        else if(result.mode()==GestureControl.VOLUME&&audio!=null){audio.setStreamVolume(AudioManager.STREAM_MUSIC,result.volume(),0);touch.setText("媒体音量："+result.volume());}
                    }catch(RuntimeException e){control[0].cancel();touch.setText("此设备不允许调节该项");}
                    return true;
                }
                case MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {if(control[0]!=null)control[0].cancel();control[0]=null;return true;}
                default -> {return true;}
            }
        });
        var b=new ManagedDialog(a).setTitle("播放手势工具").setView(body).setNegativeButton("关闭",null).setNeutralButton("恢复窗口亮度",(d,w)->{var attrs=a.getWindow().getAttributes();attrs.screenBrightness=original;a.getWindow().setAttributes(attrs);});
        if(PlaybackSession.seekReady())b.setPositiveButton("应用进度",(d,w)->{if(seek[0]!=position.currentMs())PlaybackSession.requestSeek(a,aid,seek[0],position.durationMs());});else b.setPositiveButton("未校准 seek",(d,w)->Toast.makeText(a,"先在原生进度条拖动两次校准",Toast.LENGTH_SHORT).show());
        b.show();
    }
}

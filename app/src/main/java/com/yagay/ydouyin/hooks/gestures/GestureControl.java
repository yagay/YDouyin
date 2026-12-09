package com.yagay.ydouyin;

/** Shared, axis-locked gesture math for the tool pad and native video surface. */
final class GestureControl {
    static final int PENDING=0, SEEK=1, BRIGHTNESS=2, VOLUME=3, CANCELLED=-1;
    private int mode=PENDING;
    private final float x,y,width,height,center,threshold,brightness;
    private final long start,duration;
    private final int volume;
    GestureControl(float x,float y,float width,float height,float center,float threshold,long start,long duration,float brightness,int volume){
        if(!Float.isFinite(x)||!Float.isFinite(y)||!Float.isFinite(width)||!Float.isFinite(height)||!Float.isFinite(center)||!Float.isFinite(threshold)||width<=0||height<=0||duration<=0)throw new IllegalArgumentException("gesture bounds");
        this.x=x;this.y=y;this.width=width;this.height=height;this.center=center;this.threshold=Math.max(0,threshold);this.start=start;this.duration=duration;this.brightness=Float.isFinite(brightness)&&brightness>=0?Math.min(1f,brightness):.5f;this.volume=Math.max(0,volume);
    }
    record Result(int mode,long seek,float brightness,int volume){}
    Result move(float px,float py,int maxVolume){
        if(!Float.isFinite(px)||!Float.isFinite(py))cancel();
        float dx=px-x,dy=y-py;
        if(mode==PENDING&&Math.max(Math.abs(dx),Math.abs(dy))>threshold)mode=Math.abs(dx)>Math.abs(dy)?SEEK:x<center?BRIGHTNESS:VOLUME;
        int max=Math.max(0,maxVolume);
        return new Result(mode,mode==SEEK?PlaybackPolicy.clampSeek(start,dx/width,duration):start,
                mode==BRIGHTNESS?Math.max(.02f,Math.min(1f,brightness+dy/height)):brightness,
                Math.max(0,Math.min(max,mode==VOLUME?volume+Math.round(dy/height*max):volume)));
    }
    int mode(){return mode;}
    void cancel(){mode=CANCELLED;}
}

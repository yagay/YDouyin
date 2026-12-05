package com.yagay.ydouyin;
/** Geometry only, with no Android dependency. */
final class AspectFit {
    record Size(int width,int height){}
    static Size fit(int containerWidth,int containerHeight,int videoWidth,int videoHeight){
        if(containerWidth<=0||containerHeight<=0||videoWidth<=0||videoHeight<=0)throw new IllegalArgumentException();
        double scale=Math.min((double)containerWidth/videoWidth,(double)containerHeight/videoHeight);
        return new Size(Math.max(1,Math.min(containerWidth,(int)Math.round(videoWidth*scale))),Math.max(1,Math.min(containerHeight,(int)Math.round(videoHeight*scale))));
    }
}

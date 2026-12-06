package com.yagay.ydouyin;
/** Geometry only, with no Android dependency. */
final class AspectFit {
    record Size(int width,int height){}
    static Size fit(int containerWidth,int containerHeight,int videoWidth,int videoHeight){
        var fit=com.yagay.hook.CommonRenderGeometry.fit(containerWidth,containerHeight,videoWidth,videoHeight);
        return new Size(fit.getWidth(),fit.getHeight());
    }
}

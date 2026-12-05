package com.yagay.ydouyin;

import android.graphics.*;
import android.view.View;
import android.widget.LinearLayout;

/** Resource-independent vector icons and shared dashboard cards. */
final class UiComponents {
    private final UiTheme t;
    UiComponents(UiTheme theme){t=theme;}
    View icon(String name,int color,int dp){return new Glyph(t,name,color,dp);}
    void info(LinearLayout parent,String title,String value){
        var row=t.column();
        row.setPadding(t.dp(16),t.dp(t.compact?9:12),t.dp(16),t.dp(t.compact?9:12));
        row.addView(t.label(title,15,t.text,true));row.addView(t.label(value,13,t.secondary,false));parent.addView(row);
    }
    private static final class Glyph extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String name;private final int size;
        Glyph(UiTheme theme,String name,int color,int dp){
            super(theme.context);this.name=name;size=theme.dp(dp);
            paint.setColor(color);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.75f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onMeasure(int w,int h){setMeasuredDimension(resolveSize(size,w),resolveSize(size,h));}
        private void path(Canvas c,float... xy){Path p=new Path();p.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);c.drawPath(p,paint);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float scale=Math.min(getWidth(),getHeight())/24f;c.save();c.translate((getWidth()-24*scale)/2f,(getHeight()-24*scale)/2f);c.scale(scale,scale);
            switch(name){
                case "home"->{path(c,3,10,12,3,21,10);path(c,5,9,5,21,10,21,10,15,14,15,14,21,19,21,19,9);}
                case "features"->{for(int x:new int[]{4,14})for(int y:new int[]{4,14})c.drawRoundRect(x,y,x+6,y+6,1.4f,1.4f,paint);}
                case "status"->path(c,2,12,6,12,9,5,13,19,16,12,22,12);
                case "tools"->{c.drawCircle(12,12,4,paint);for(int i=0;i<8;i++){double a=i*Math.PI/4;c.drawLine(12+(float)Math.cos(a)*7,12+(float)Math.sin(a)*7,12+(float)Math.cos(a)*10,12+(float)Math.sin(a)*10,paint);}}
                case "play"->path(c,7,4,20,12,7,20,7,4);
                case "audio"->{c.drawArc(4,4,20,20,180,180,false,paint);c.drawRoundRect(3,11,8,20,2,2,paint);c.drawRoundRect(16,11,21,20,2,2,paint);}
                case "display"->{c.drawRoundRect(3,4,21,17,2,2,paint);path(c,12,17,12,21);path(c,8,21,16,21);}
                case "filter"->path(c,3,4,21,4,14,12,14,20,10,18,10,12,3,4);
                case "download"->{path(c,12,3,12,15);path(c,7,10,12,15,17,10);path(c,4,17,4,21,20,21,20,17);}
                default->{path(c,4,6,20,6);path(c,4,12,20,12);path(c,4,18,20,18);c.drawCircle(9,6,2,paint);c.drawCircle(15,12,2,paint);c.drawCircle(8,18,2,paint);}
            }
            c.restore();
        }
    }
}

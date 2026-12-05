package com.yagay.ydouyin;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;
/** Xhongguo test inspired resource-independent palette and density. */
final class UiTheme {
    final Context context; final boolean dark,compact;
    final int page,surface,muted,outline,text,secondary,accent,onAccent;
    UiTheme(Context c,SharedPreferences local){
        context=c;
        int mode=local.getInt("ui_theme",0);
        compact=local.getInt("ui_density",0)==1;
        dark=mode==2||mode==3||mode==0&&(c.getResources().getConfiguration().uiMode&0x30)==0x20;
        page=mode==3?Color.BLACK:dark?0xff0d1014:0xfff5f6f8;
        surface=mode==3?0xff111317:dark?0xff15191f:Color.WHITE;
        muted=dark?0xff222730:0xffedf0f4;outline=dark?0xff2b323d:0xffe0e4ea;
        text=dark?0xfff4f6fa:0xff19212b;secondary=dark?0xffa9b2bf:0xff596574;
        int palette=local.getInt("ui_color",0);
        int raw=switch(palette){
            case 1->c.getColor(dark?android.R.color.system_accent1_200:android.R.color.system_accent1_700);
            case 2->dark?0xff8fd8b3:0xff23734b;
            case 3->dark?0xffd4b6ff:0xff7048a5;
            case 4->dark?0xffffc084:0xffa34f0b;
            case 5->local.getInt("ui_custom_rgb",0xff41658c);
            default->dark?0xffa8c9f0:0xff41658c;
        };
        accent=readable(raw,page,dark);
        onAccent=android.graphics.Color.luminance(accent)>0.42f?Color.BLACK:Color.WHITE;
    }
    static int readable(int raw,int bg,boolean dark){
        int c=0xff000000|(raw&0xffffff);float base=Color.luminance(bg);
        for(int i=0;i<20;i++){
            float a=Color.luminance(c);if((Math.max(base,a)+.05f)/(Math.min(base,a)+.05f)>=4.5f)return c;
            int r=Color.red(c),g=Color.green(c),b=Color.blue(c);int target=dark?255:0;
            c=Color.rgb((r*4+target)/5,(g*4+target)/5,(b*4+target)/5);
        }
        return dark?Color.WHITE:Color.BLACK;
    }
    int dp(float v){return Math.round(v*context.getResources().getDisplayMetrics().density);}
    int padding(){return compact?12:18;}
    LinearLayout column(){var v=new LinearLayout(context);v.setOrientation(LinearLayout.VERTICAL);return v;}
    LinearLayout row(){var v=new LinearLayout(context);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    TextView label(String value,int sp,int color,boolean bold){var v=new TextView(context);v.setText(value);v.setTextSize(sp);v.setTextColor(color);if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    GradientDrawable rounded(int color,int radius){var d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    RippleDrawable click(int color,int radius){return new RippleDrawable(ColorStateList.valueOf(dark?0x22ffffff:0x16000000),rounded(color,radius),rounded(Color.WHITE,radius));}
    LinearLayout card(LinearLayout parent){
        var c=column();var bg=rounded(surface,18);bg.setStroke(dp(1),outline);c.setBackground(bg);
        var lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(compact?8:12);parent.addView(c,lp);return c;
    }
    TextView action(LinearLayout parent,String title,Runnable action){
        var v=label(title,15,accent,true);v.setGravity(Gravity.CENTER_VERTICAL);v.setMinHeight(dp(48));v.setPadding(dp(16),dp(8),dp(16),dp(8));v.setBackground(click(muted,12));v.setOnClickListener(w->action.run());v.setFocusable(true);
        var lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);parent.addView(v,lp);return v;
    }
    void divider(LinearLayout parent){var line=new View(context);line.setBackgroundColor(outline);var lp=new LinearLayout.LayoutParams(-1,dp(1));lp.leftMargin=lp.rightMargin=dp(14);parent.addView(line,lp);}
    android.content.Context dialogContext(){
        return new android.view.ContextThemeWrapper(context,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);
    }
    android.app.AlertDialog.Builder dialog(){return new android.app.AlertDialog.Builder(context,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);}
    /** System bars are optional decoration, never a prerequisite for rendering settings. */
    void applySystemBars(Window window,View root){
        if(root==null||!root.isAttachedToWindow())return;
        // API 35+ enforces edge-to-edge for current targets. The padded root
        // provides the background; deprecated window colors are not needed.
        if(android.os.Build.VERSION.SDK_INT<35){
            try{window.setStatusBarColor(page);window.setNavigationBarColor(surface);}
            catch(RuntimeException|LinkageError failure){android.util.Log.w("YDouyinUi","System bar colors unavailable",failure);}
        }
        try{
            // Obtain the controller from the attached view, not PhoneWindow.
            WindowInsetsController controller=root.getWindowInsetsController();
            if(controller==null)return;
            int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            controller.setSystemBarsAppearance(dark?0:mask,mask);
        }catch(RuntimeException|LinkageError failure){
            android.util.Log.w("YDouyinUi","System bar appearance unavailable; keep settings usable",failure);
        }
    }
}

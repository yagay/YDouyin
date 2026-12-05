package com.yagay.ydouyin;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.Window;
import android.widget.*;
import com.yagay.xhongguo.ui.CommonUiComponents;
import com.yagay.xhongguo.ui.UiDialogs;

/** Java compatibility adapter. All presentation metrics, palettes and drawables come from YCommonUI. */
final class UiTheme {
    final com.yagay.xhongguo.ui.UiTheme shared;
    final CommonUiComponents components;
    final Context context;
    final boolean dark,compact;
    final int page,surface,muted,outline,text,secondary,accent,onAccent;
    UiTheme(Context c,SharedPreferences prefs){
        context=c;
        shared=new com.yagay.xhongguo.ui.UiTheme(c,prefs,null,false);
        components=new CommonUiComponents(shared);
        dark=shared.getDark();compact=shared.getCompact();page=shared.getPage();surface=shared.getSurface();
        muted=shared.getMuted();outline=shared.getOutline();text=shared.getText();secondary=shared.getSecondary();
        accent=shared.getAccent();onAccent=shared.getOnAccent();
    }
    int dp(float v){return shared.dp(Math.round(v));}
    int padding(){return shared.getPagePadding();}
    LinearLayout column(){return shared.column();}
    LinearLayout row(){return shared.row();}
    TextView label(String value,int sp,int color,boolean bold){return shared.label(value,sp,color,bold);}
    GradientDrawable rounded(int color,int radius){return shared.shape(color,radius);}
    RippleDrawable click(int color,int radius){return shared.clickBackground(color,radius);}
    LinearLayout card(LinearLayout parent){return components.card(parent);}
    TextView action(LinearLayout parent,String title,Runnable action){
        TextView v=shared.action(title,()->{action.run();return kotlin.Unit.INSTANCE;});
        var lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(shared.getCardGap());parent.addView(v,lp);return v;
    }
    void divider(LinearLayout parent){components.divider(parent,false);}
    Context dialogContext(){return shared.dialogContext();}
    AlertDialog.Builder dialog(){return new AlertDialog.Builder(dialogContext());}
    AlertDialog style(AlertDialog dialog){return UiDialogs.INSTANCE.style(dialog,shared);}
    Switch toggle(){return shared.toggle();}
    void applySystemBars(Window window,View root){if(root!=null&&root.isAttachedToWindow())shared.window(window);}
}

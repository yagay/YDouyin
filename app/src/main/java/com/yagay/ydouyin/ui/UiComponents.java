package com.yagay.ydouyin;

import android.view.View;
import android.widget.LinearLayout;
import com.yagay.xhongguo.ui.UiIcon;

/** Only application-specific binding helpers; no independent drawing or metrics. */
final class UiComponents {
    private final UiTheme t;
    UiComponents(UiTheme theme){t=theme;}
    View icon(String name,int color,int dp){return new UiIcon(t.context,name,color,dp);}
    void info(LinearLayout parent,String title,String value){
        parent.addView(t.components.actionRow(title,value,null,"",false,null),new LinearLayout.LayoutParams(-1,-2));
    }
}

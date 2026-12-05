package com.yagay.ydouyin;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.IntConsumer;

/** Stable equal-width navigation: one shared center axis and natural text height. */
final class DashboardNavigation extends LinearLayout {
    private static final String[] LABELS={"首页","功能","状态","工具"};
    private static final String[] ICONS={"home","features","status","tools"};
    private final LinearLayout[] items=new LinearLayout[LABELS.length];
    private final FrameLayout[] indicators=new FrameLayout[LABELS.length];
    private final TextView[] labels=new TextView[LABELS.length];
    private final View[] icons=new View[LABELS.length];
    private final int iconSize;
    DashboardNavigation(Context context,UiTheme theme,IntConsumer select){
        super(context);
        iconSize=theme.dp(24);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.TOP);
        setBaselineAligned(false);
        setMinimumHeight(theme.dp(64));
        setClipToPadding(false);
        for(int i=0;i<LABELS.length;i++){
            final int index=i;
            LinearLayout item=new LinearLayout(context);
            item.setOrientation(VERTICAL);
            item.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
            item.setPadding(0,theme.dp(7),0,theme.dp(7));
            item.setMinimumHeight(theme.dp(64));
            item.setFocusable(true);
            item.setClickable(true);
            item.setOnClickListener(v->select.accept(index));
            items[i]=item;
            FrameLayout indicator=new FrameLayout(context);
            indicators[i]=indicator;
            LinearLayout.LayoutParams indicatorParams=new LinearLayout.LayoutParams(theme.dp(58),theme.dp(30));
            indicatorParams.gravity=Gravity.CENTER_HORIZONTAL;
            item.addView(indicator,indicatorParams);
            TextView label=new TextView(context);
            label.setText(LABELS[i]);
            label.setTextSize(12);
            label.setTypeface(Typeface.DEFAULT,Typeface.NORMAL);
            label.setGravity(Gravity.CENTER);
            label.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            label.setIncludeFontPadding(false);
            label.setSingleLine(true);
            label.setPadding(0,0,0,0);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            labels[i]=label;
            LinearLayout.LayoutParams labelParams=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            labelParams.topMargin=theme.dp(4);
            item.addView(label,labelParams);
            addView(item,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f));
        }
        render(theme,0);
    }
    void render(UiTheme theme,int selected){
        setBackgroundColor(theme.surface);
        for(int i=0;i<LABELS.length;i++){
            boolean active=i==selected;
            int color=active?theme.accent:theme.secondary;
            LinearLayout item=items[i];
            item.setSelected(active);
            item.setContentDescription(LABELS[i]+(active?"，已选中":""));
            item.setBackground(theme.click(theme.surface,14));
            indicators[i].setBackground(theme.rounded(active?theme.muted:theme.surface,18));
            labels[i].setTextColor(color);
            // Same font metrics and baseline in all states; selection only changes color.
            if(icons[i]!=null)indicators[i].removeView(icons[i]);
            icons[i]=new UiComponents(theme).icon(ICONS[i],color,24);
            indicators[i].addView(icons[i],new FrameLayout.LayoutParams(iconSize,iconSize,Gravity.CENTER));
        }
    }
}

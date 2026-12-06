package com.yagay.ydouyin;

import android.view.View;
import android.widget.LinearLayout;
import com.yagay.xhongguo.ui.CommonGroupRenderer;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;

/** Lazy host body adapter; common renderer owns the actual accordion. */
final class SettingsExpansionRenderer {
    private final CommonGroupRenderer common=new CommonGroupRenderer();
    void clear(){common.clear();}
    void register(String id,LinearLayout slot,LinearLayout body,Function1<Boolean,View> header,Runnable populate){
        common.register(id,slot,body,false,header,open->{
            if(open)populate.run();else body.removeAllViews();
            return Unit.INSTANCE;
        });
    }
    void show(String id){common.show(id);}
}

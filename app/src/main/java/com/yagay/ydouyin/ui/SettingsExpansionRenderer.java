package com.yagay.ydouyin;

import android.view.View;
import android.widget.LinearLayout;

/** App-specific lazy body adapter for the shared expansion coordinator. */
final class SettingsExpansionRenderer {
    private final com.yagay.common.CommonExpansion common=new com.yagay.common.CommonExpansion();
    void clear(){common.clear();}
    void register(String id,LinearLayout body,Runnable populate,java.util.function.Consumer<Boolean> header){
        body.setVisibility(View.GONE);header.accept(false);
        common.register(id,false,open->{
            if(open){populate.run();body.setVisibility(View.VISIBLE);}
            else{body.setVisibility(View.GONE);body.removeAllViews();}
            header.accept(open);
        });
    }
    void show(String id){common.show(id);}
}

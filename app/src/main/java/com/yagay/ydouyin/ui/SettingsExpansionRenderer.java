package com.yagay.ydouyin;

import android.view.View;
import android.widget.LinearLayout;
import java.util.LinkedHashMap;

/** Switch only the previous and next expanded body. Other card/header identities stay intact. */
final class SettingsExpansionRenderer {
    private record Slot(LinearLayout body,Runnable populate,java.util.function.Consumer<Boolean> header){}
    private final LinkedHashMap<String,Slot> slots=new LinkedHashMap<>();
    private String opened;
    void clear(){slots.clear();opened=null;}
    void register(String id,LinearLayout body,Runnable populate,java.util.function.Consumer<Boolean> header){
        slots.put(id,new Slot(body,populate,header));body.setVisibility(View.GONE);header.accept(false);
    }
    void show(String id){
        if(java.util.Objects.equals(opened,id))return;
        Slot old=slots.get(opened);
        if(old!=null){old.body().setVisibility(View.GONE);old.body().removeAllViews();old.header().accept(false);}
        opened=slots.containsKey(id)?id:null;
        Slot next=slots.get(opened);
        if(next!=null){next.populate().run();next.body().setVisibility(View.VISIBLE);next.header().accept(true);}
    }
}

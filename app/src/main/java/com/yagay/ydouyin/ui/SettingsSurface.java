package com.yagay.ydouyin;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Shared settings renderer used by both the full dashboard and the module-owned host panel. */
final class SettingsSurface {
    private final SettingsActivity owner;
    private final LinearLayout view;
    private final com.yagay.common.SettingsPosition position=new com.yagay.common.SettingsPosition();
    private SettingsCatalog.Page page;
    private boolean searching;
    private String query="";
    private ScrollView scroll;
    private LinearLayout content;
    private UiTheme t;
    private boolean busy;
    private View connectionNotice;
    private long renderRevision;
    private final com.yagay.common.BindingRefresh bindingRefresh=new com.yagay.common.BindingRefresh();
    private final Map<View,Runnable> rowBindings=new LinkedHashMap<>();
    private final SettingsExpansionRenderer expansion=new SettingsExpansionRenderer();
    SettingsSurface(SettingsActivity owner){this.owner=owner;view=new LinearLayout(owner);view.setOrientation(LinearLayout.VERTICAL);}
    View view(){return view;}
    boolean isRoot(){return page==null&&!searching;}
    private String route(){return searching?"search":page==null?"root":page.name();}
    private void remember(){if(scroll!=null)position.setOffset(route(),scroll.getScrollY());}
    boolean back(){
        if(isRoot())return false;remember();rememberQuery();searching=false;query="";page=null;render();return true;
    }
    void refresh(){remember();render();}
    void open(SettingsCatalog.Page value,String key){
        remember();rememberQuery();searching=false;page=value;query="";
        if(key!=null){var item=SettingsCatalog.item(key);if(item!=null)position.setGroup(value.name(),item.group());}
        render();
        if(key!=null&&scroll!=null){
            var target=content.findViewWithTag(key);
            ScrollView targetScroll=scroll;LinearLayout targetContent=content;long revision=renderRevision;
            if(target!=null)targetScroll.post(()->{
                if(revision!=renderRevision||targetScroll!=scroll||targetContent!=content)return;
                int top=relativeTop(target,targetContent);
                if(top>=0)targetScroll.smoothScrollTo(0,top);
            });
        }
    }
    private int relativeTop(View v,View root){
        int y=0;
        while(v!=root){if(!(v.getParent() instanceof View parent))return -1;y+=v.getTop();v=parent;}
        return y;
    }
    void connectionChanged(){
        if(connectionNotice==null||scroll==null)return;
        connectionNotice.setVisibility(owner.prefs()==null?View.VISIBLE:View.GONE);
        updateRows();
    }
    private Set<String> favorites(){
        var f=new LinkedHashSet<String>();String stored=owner.local().getString("favorite_order","");
        for(String k:stored.split(","))if(SettingsCatalog.item(k)!=null)f.add(k);
        if(!owner.local().contains("favorite_order"))for(String k:owner.local().getStringSet("favorites",Set.of()))if(SettingsCatalog.item(k)!=null)f.add(k);
        return f;
    }
    private void favorite(String key){
        var next=com.yagay.common.SettingsCollections.toggleFavorite(favorites(),key);
        owner.local().edit().putString("favorite_order",String.join(",",next)).remove("favorites").apply();refresh();
    }
    private List<String> history(){
        try{var a=new org.json.JSONArray(owner.local().getString("search_history","[]"));var out=new ArrayList<String>();for(int n=0;n<a.length()&&n<8;n++){String q=a.optString(n,"");if(!q.isBlank())out.add(q);}return out;}
        catch(org.json.JSONException|RuntimeException e){return List.of();}
    }
    private void rememberQuery(){
        if(!searching||query.isBlank())return;String value=query.trim();if(value.length()>100)return;
        var a=new org.json.JSONArray(com.yagay.common.SettingsTools.recent(value,history(),8));owner.local().edit().putString("search_history",a.toString()).apply();
    }
    void saveState(android.os.Bundle state){
        remember();state.putString("settings_page",page==null?"":page.name());state.putBoolean("settings_search",searching);state.putString("settings_query",query);
        for(var e:position.offsets().entrySet())state.putInt("settings_scroll_"+e.getKey(),e.getValue());
        for(var e:position.groups().entrySet())state.putString("settings_group_"+e.getKey(),e.getValue());
    }
    void restore(android.os.Bundle state){
        if(state==null)return;
        try{String key=state.getString("settings_page","");page=key.isEmpty()?null:SettingsCatalog.Page.valueOf(key);}catch(IllegalArgumentException e){page=null;}
        searching=state.getBoolean("settings_search",false);query=state.getString("settings_query","");
        for(String k:state.keySet())if(k.startsWith("settings_scroll_"))position.setOffset(k.substring("settings_scroll_".length()),state.getInt(k,0));
        for(var p:SettingsCatalog.Page.values()){String group=state.getString("settings_group_"+p.name());if(group!=null)position.setGroup(p.name(),group);}
    }
    private void chooseFavorites(){
        var options=SettingsCatalog.all().stream().filter(i->!i.key().equals("moduleEnabled"))
            .map(i->new com.yagay.xhongguo.ui.CommonSettingsPage.Option(i.key(),i.title(),i.page().title,categoryIcon(i.page()))).toList();
        var eligible=options.stream().map(com.yagay.xhongguo.ui.CommonSettingsPage.Option::getKey).toList();
        com.yagay.xhongguo.ui.CommonSettingsPage.favorites(t.shared,options,favorites(),selected->{
            var next=com.yagay.common.SettingsCollections.replaceFavorites(favorites(),eligible,selected);
            owner.local().edit().putString("favorite_order",String.join(",",next)).remove("favorites").apply();refresh();
            return kotlin.Unit.INSTANCE;
        });
    }
    private void itemActions(SettingsCatalog.Item item){
        boolean pinned=favorites().contains(item.key());
        t.dialog().setTitle(item.title()).setItems(new String[]{pinned?"取消收藏":"收藏并置顶","定位到功能分类"},(d,n)->{rememberQuery();if(n==0)favorite(item.key());else open(item.page(),item.key());}).show();
    }
    void render(){
        long revision=++renderRevision;
        t=owner.theme();view.removeAllViews();view.setBackgroundColor(t.page);
        View action=null;
        if(!searching)action=t.components.iconButton("search","搜索",()->{remember();searching=true;render();return kotlin.Unit.INSTANCE;});
        if(owner.panelMode()&&isRoot()){
            var actions=t.row();
            int targetSize=t.dp(t.shared.getMetrics().getTouchTarget());
            if(action!=null)actions.addView(action,new LinearLayout.LayoutParams(targetSize,targetSize));
            actions.addView(t.components.iconButton("close","关闭",()->{owner.finish();return kotlin.Unit.INSTANCE;}),
                new LinearLayout.LayoutParams(targetSize,targetSize));
            action=actions;
        }
        kotlin.jvm.functions.Function0<kotlin.Unit> backAction=isRoot()?null:()->{back();return kotlin.Unit.INSTANCE;};
        view.addView(t.components.toolbar(searching?"搜索功能":page==null?"功能设置":page.title,backAction,action),new LinearLayout.LayoutParams(-1,-2));
        if(searching){
            var search=com.yagay.xhongguo.ui.CommonSearchField.create(t.shared,"搜索名称、分类、关键词",query);
            com.yagay.xhongguo.ui.CommonSearchField.onSubmit(search,()->{rememberQuery();return kotlin.Unit.INSTANCE;});
            var lp=new LinearLayout.LayoutParams(-1,t.dp(48));lp.setMargins(t.dp(12),0,t.dp(12),t.dp(8));view.addView(search,lp);
            com.yagay.xhongguo.ui.CommonSearchField.observe(search,value->{query=value;fill();return kotlin.Unit.INSTANCE;});
        }
        var frame=com.yagay.xhongguo.ui.CommonSettingsPage.list(t.shared,6,24,true,false);scroll=frame.getScroll();content=frame.getContent();view.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));fill();
        int offset=position.offset(route());ScrollView target=scroll;
        target.post(()->{if(revision==renderRevision&&target==scroll)target.scrollTo(0,offset);});
        owner.surfaceNavigation(isRoot());
    }
    private void fill(){
        if(content==null)return;rowBindings.clear();expansion.clear();content.removeAllViews();
        connectionNotice=t.shared.sectionTitle("未连接 LSPosed。可以浏览功能，连接后才能修改。");
        content.addView(connectionNotice);connectionNotice.setVisibility(owner.prefs()==null?View.VISIBLE:View.GONE);
        if(busy)note(content,"正在保存…");
        if(searching){
            if(query.isBlank()&&!history().isEmpty()){
                note(content,"最近搜索");
                for(String previous:history())t.action(content,previous,()->{query=previous;render();});
                t.action(content,"清除搜索历史",()->{owner.local().edit().remove("search_history").apply();fill();});
            }
            var results=SettingsCatalog.all().stream().filter(i->com.yagay.common.SettingsTools.matches(query,i.title()+" "+i.hint()+" "+i.key()+" "+i.page().title+" "+i.group())).toList();note(content,results.size()+" 项匹配 · 长按设置可收藏或定位");var c=t.card(content);for(var i:results)addItem(c,i,true);return;
        }
        if(page==null){
            var master=t.card(content);addItem(master,SettingsCatalog.item("moduleEnabled"),false);
            var pins=favorites();note(content,"常用功能");var card=t.card(content);
            for(String key:pins){var i=SettingsCatalog.item(key);if(i!=null&&!key.equals("moduleEnabled"))addItem(card,i,true);}
            card.addView(t.components.navigationRow("管理常用功能","选择固定在首页的功能","tune",null,()->{chooseFavorites();return kotlin.Unit.INSTANCE;}));
            note(content,"播放体验");category(SettingsCatalog.Page.PLAYER);category(SettingsCatalog.Page.AUDIO);
            note(content,"界面与内容");category(SettingsCatalog.Page.DISPLAY);category(SettingsCatalog.Page.CLEANUP);category(SettingsCatalog.Page.FILTER);
            note(content,"模块管理");category(SettingsCatalog.Page.MEDIA);category(SettingsCatalog.Page.MODULE);
            return;
        }
        note(content,page.summary+" · 长按设置可收藏");
        if(page==SettingsCatalog.Page.MODULE&&!owner.panelMode())owner.appearance(content,t);
        var groups=com.yagay.common.SettingsTools.groups(SettingsCatalog.page(page),SettingsCatalog.Item::group);
        for(var entry:groups.entrySet()){
            String group=entry.getKey();var c=t.card(content);
            var header=t.components.listRow(false,false,true,false);header.setMinimumHeight(t.dp(t.shared.getGroupHeight()));
            var label=t.label(group,t.shared.getMetrics().getRowText(),t.text,true);var arrow=t.label("›",24,t.secondary,false);
            header.addView(label,new LinearLayout.LayoutParams(0,-2,1));header.addView(arrow);c.addView(header);
            var body=t.components.expandedBody(c,t.shared.getMetrics().getExpandedInset(),4,0);
            expansion.register(group,body,()->{for(var item:entry.getValue())addItem(body,item,false);},open->{
                header.setBackground(t.shared.groupBackground(open));label.setTextColor(open?t.shared.getExpandedTitleColor():t.text);arrow.setText(open?"⌄":"›");header.setContentDescription(group+(open?"，已展开":"，已折叠"));
            });
            header.setFocusable(true);header.setOnClickListener(v->{remember();if(group.equals(position.group(page.name())))position.setGroup(page.name(),null);else position.setGroup(page.name(),group);expansion.show(position.group(page.name()));updateRows();});
        }
        expansion.show(position.group(page.name()));
    }
    private void note(LinearLayout parent,String s){parent.addView(t.shared.sectionTitle(s));}
    private String categoryIcon(SettingsCatalog.Page p){return switch(p){case PLAYER->"play";case AUDIO->"audio";case DISPLAY->"display";case CLEANUP->"grid";case FILTER->"scan";case MEDIA->"file";case MODULE->"tune";};}
    private void category(SettingsCatalog.Page p){
        var c=t.card(content);
        c.addView(t.components.navigationRow(p.title,p.summary,categoryIcon(p),null,()->{open(p,null);return kotlin.Unit.INSTANCE;}));
    }
    private boolean allowed(SettingsCatalog.Item i){
        if(owner.prefs()==null||busy)return false;
        if(i.parent()!=null&&!Boolean.TRUE.equals(SettingsStore.read(owner.prefs(),SettingsCatalog.item(i.parent()))))return false;
        if(i.key().equals("filterWatched")&&!Boolean.TRUE.equals(SettingsStore.read(owner.prefs(),SettingsCatalog.item("enabled"))))return false;
        return true;
    }
    private boolean withinContent(View row){
        View current=row;
        while(current!=null){if(current==content)return true;current=current.getParent() instanceof View parent?parent:null;}
        return false;
    }
    private void updateRows(){
        rowBindings.entrySet().removeIf(e->!withinContent(e.getKey()));
        bindingRefresh.run(()->{for(Runnable binding:new ArrayList<>(rowBindings.values()))binding.run();});
    }
    private void addItem(LinearLayout card,SettingsCatalog.Item item,boolean showCategory){
        if(card.getChildCount()>0)t.divider(card);
        var frame=new com.yagay.xhongguo.ui.CommonSettingsRow(t.shared,item.title()+(favorites().contains(item.key())?"  ★":""),item.key().equals("moduleEnabled"),!item.key().equals("moduleEnabled"),page!=null&&!searching);
        var row=frame.getRow();row.setTag(item.key());
        boolean flag=item.kind()==SettingsCatalog.Kind.FLAG;
        Switch sw=flag?t.toggle():null;
        if(sw!=null){
            sw.setContentDescription(item.title());
            frame.getControls().addView(sw,new LinearLayout.LayoutParams(-2,-2));
            sw.setOnCheckedChangeListener((v,checked)->{
                if(bindingRefresh.getUpdating()||busy)return;
                if(allowed(item)||(!checked&&owner.prefs()!=null))save(item,checked);
                else updateRows();
            });
            row.setOnClickListener(v->{if(sw.isEnabled())sw.setChecked(!sw.isChecked());});
        }else row.setOnClickListener(v->{if(allowed(item))edit(item,SettingsStore.read(owner.prefs(),item));});
        row.setOnLongClickListener(v->{itemActions(item);return true;});
        card.addView(row);
        Runnable bind=()->{
            String hint=showCategory?item.page().title+" · "+item.group():"";
            if(!item.hint().isEmpty())hint+=(hint.isEmpty()?"":"\n")+item.hint();
            if(item.parent()!=null&&!Boolean.TRUE.equals(SettingsStore.read(owner.prefs(),SettingsCatalog.item(item.parent()))))hint+=(hint.isEmpty()?"":"\n")+"先开启："+SettingsCatalog.item(item.parent()).title();
            Object value=SettingsStore.read(owner.prefs(),item);
            boolean can=allowed(item),active=can||(!busy&&owner.prefs()!=null&&flag&&Boolean.TRUE.equals(value));
            frame.detail(hint);frame.getLabels().setAlpha(can?1f:.85f);
            if(sw!=null){frame.value("");sw.setEnabled(active);sw.setChecked(Boolean.TRUE.equals(value));}
            else{
                String display=item.kind()==SettingsCatalog.Kind.CHOICE?SettingsRegistry.labels(item.key())[(Integer)value]:String.valueOf(value);
                if(display.isEmpty())display="未设置";
                if(display.length()>100)display=display.substring(0,100)+"…";
                frame.value(display+"  ›");frame.getStatus().setTextColor(can?t.accent:t.secondary);
            }
            row.setClickable(active);row.setStateDescription(can?null:"当前不可修改；原设置保留");
        };
        rowBindings.put(row,bind);bindingRefresh.run(bind);
    }
    private void edit(SettingsCatalog.Item i,Object value){
        if(i.kind()==SettingsCatalog.Kind.CHOICE){
            com.yagay.xhongguo.ui.CommonSettingsEditors.choices(t.shared,i.title(),SettingsRegistry.labels(i.key()),(Integer)value,n->{save(i,n);return kotlin.Unit.INSTANCE;});
            return;
        }
        var spec=SettingsCatalog.field(i.key());
        com.yagay.xhongguo.ui.CommonSettingsEditors.edit(t.shared,i.title(),String.valueOf(value),i.hint(),spec.fallback() instanceof Integer,
            spec::parse,parsed->{save(i,parsed);return kotlin.Unit.INSTANCE;});
    }
    private void save(SettingsCatalog.Item item,Object value){
        if(busy)return;rememberQuery();remember();busy=true;updateRows();
        owner.write(Map.of(item.key(),value),error->{busy=false;if(!owner.isFinishing()&&!owner.isDestroyed()){if(error!=null)owner.notifyUser(error);updateRows();}});
    }
}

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
    private final Map<String,View> groupRows=new LinkedHashMap<>();
    private long expansionRevision;
    private boolean restoring;
    SettingsSurface(SettingsActivity owner){this.owner=owner;view=new LinearLayout(owner);view.setOrientation(LinearLayout.VERTICAL);}
    View view(){return view;}
    boolean isRoot(){return page==null&&!searching;}
    private String route(){return searching?"search":page==null?"root":page.name();}
    private void remember(){
        if(scroll!=null&&!restoring){position.setOffset(route(),scroll.getScrollY());
            if(!searching)owner.local().edit().putInt("feature_offset_"+route(),scroll.getScrollY()).apply();}
    }
    private void setGroup(String group){
        if(page==null)return;
        position.setGroup(page.name(),group);
        owner.local().edit().putString("feature_group_"+page.name(),group).apply();
    }
    boolean back(){
        var action=com.yagay.common.CommonSettingsNavigation.back(searching,page!=null&&position.group(page.name())!=null,isRoot());
        if(action==com.yagay.common.CommonSettingsNavigation.Back.EXIT)return false;
        if(action==com.yagay.common.CommonSettingsNavigation.Back.GROUP){toggleGroup(position.group(page.name()));return true;}
        remember();rememberQuery();if(!searching)page=null;searching=false;query="";render();motion(com.yagay.xhongguo.ui.UiMotion.Route.BACK);return true;
    }
    void refresh(){remember();render();}
    void open(SettingsCatalog.Page value,String key){
        remember();rememberQuery();searching=false;page=value;query="";
        if(key!=null){var item=SettingsCatalog.item(key);if(item!=null)setGroup(item.group());}
        render();motion(com.yagay.xhongguo.ui.UiMotion.Route.FORWARD);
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
        position.setOffset("root",owner.local().getInt("feature_offset_root",0));
        for(var p:SettingsCatalog.Page.values()){
            position.setOffset(p.name(),owner.local().getInt("feature_offset_"+p.name(),0));
            position.setGroup(p.name(),owner.local().getString("feature_group_"+p.name(),null));
        }
        if(state==null)return;
        try{String key=state.getString("settings_page","");page=key.isEmpty()?null:SettingsCatalog.Page.valueOf(key);}catch(IllegalArgumentException e){page=null;}
        searching=state.getBoolean("settings_search",false);query=state.getString("settings_query","");
        for(String k:state.keySet())if(k.startsWith("settings_scroll_"))position.setOffset(k.substring("settings_scroll_".length()),state.getInt(k,0));
        for(var p:SettingsCatalog.Page.values()){String group=state.getString("settings_group_"+p.name());if(state.containsKey("settings_group_"+p.name()))position.setGroup(p.name(),group);}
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
        t.dialog().setTitle(item.title()).setItems(new String[]{pinned?"取消收藏":"收藏并置顶","定位到功能分类","功能说明"},(d,n)->{rememberQuery();if(n==0)favorite(item.key());else if(n==1)open(item.page(),item.key());else explain(item);}).show();
    }
    private void explain(SettingsCatalog.Item item){
        String detail=item.hint().isBlank()?SettingsCatalog.groupInfo(item.group()).summary():item.hint();
        t.dialog().setTitle(item.title()).setMessage(detail+"\n\n配置状态不代表宿主实际生效。").setPositiveButton("关闭",null).show();
    }
    private void motion(com.yagay.xhongguo.ui.UiMotion.Route route){if(content!=null)com.yagay.xhongguo.ui.UiMotion.INSTANCE.enter(content,route);}
    void render(){
        long revision=++renderRevision;restoring=true;
        t=owner.theme();view.removeAllViews();view.setBackgroundColor(t.page);
        View action=null;
        if(!searching)action=t.components.iconButton("search","搜索",()->{remember();searching=true;query="";render();motion(com.yagay.xhongguo.ui.UiMotion.Route.SEARCH);return kotlin.Unit.INSTANCE;});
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
        target.post(()->{if(revision==renderRevision&&target==scroll){target.scrollTo(0,offset);restoring=false;}});
        owner.surfaceNavigation(isRoot());
    }
    private void fill(){
        if(content==null)return;rowBindings.clear();groupRows.clear();expansion.clear();content.removeAllViews();
        connectionNotice=t.shared.sectionTitle("未连接 LSPosed。可以浏览功能，连接后才能修改。");
        content.addView(connectionNotice);connectionNotice.setVisibility(owner.prefs()==null?View.VISIBLE:View.GONE);
        if(busy)note(content,"正在保存…");
        if(searching){
            if(query.isBlank()&&!history().isEmpty()){
                note(content,"最近搜索");
                for(String previous:history())t.action(content,previous,()->{query=previous;render();});
                t.action(content,"清除搜索历史",()->{owner.local().edit().remove("search_history").apply();fill();});
            }
            var results=SettingsCatalog.all().stream().filter(i->com.yagay.common.SettingsTools.matches(query,i.title()+" "+i.hint()+" "+i.key()+" "+i.page().title+" "+i.group()+" "+SettingsCatalog.groupInfo(i.group()).summary())).toList();note(content,results.size()+" 项匹配 · 长按设置可收藏或定位");var c=t.card(content);for(var i:results)addItem(c,i,true);return;
        }
        if(page==null){
            var master=t.card(content);addItem(master,SettingsCatalog.item("moduleEnabled"),false);
            var pins=favorites();note(content,"常用功能");var card=t.card(content);
            for(String key:pins){var i=SettingsCatalog.item(key);if(i!=null&&!key.equals("moduleEnabled"))addItem(card,i,true);}
            card.addView(t.components.navigationRow("管理常用功能","选择固定在首页的功能","tune",null,()->{chooseFavorites();return kotlin.Unit.INSTANCE;}));
            categories("播放体验",SettingsCatalog.Page.PLAYER,SettingsCatalog.Page.AUDIO);
            categories("界面与内容",SettingsCatalog.Page.DISPLAY,SettingsCatalog.Page.CLEANUP,SettingsCatalog.Page.FILTER);
            categories("模块管理",SettingsCatalog.Page.MEDIA,SettingsCatalog.Page.MODULE);
            return;
        }
        note(content,page.summary+" · 长按设置可收藏");
        if(page==SettingsCatalog.Page.MODULE&&!owner.panelMode())owner.appearance(content,t);
        var groups=com.yagay.common.SettingsTools.groups(SettingsCatalog.page(page),SettingsCatalog.Item::group);
        var card=t.card(content);
        for(var entry:groups.entrySet()){
            String group=entry.getKey();var items=entry.getValue();
            t.divider(card);var slot=t.column();card.addView(slot,new LinearLayout.LayoutParams(-1,-2));
            var body=t.components.expandedBody(slot,t.shared.getMetrics().getExpandedInset(),4,0);
            var info=SettingsCatalog.groupInfo(group);
            var descriptor=new com.yagay.xhongguo.ui.CommonGroupDescriptor(group,group,info.summary(),info.icon());
            var counted=items.stream().filter(SettingsCatalog::bulk).toList();
            expansion.register(group,slot,body,open->{
                TextView count=counted.isEmpty()?null:t.shared.counter(open);
                if(count!=null){
                    Runnable bind=()->count.setText(com.yagay.common.CommonBulkSelection.count(
                        (int)counted.stream().filter(i->Boolean.TRUE.equals(SettingsStore.read(owner.prefs(),i))).count(),counted.size()));
                    rowBindings.put(count,bind);bind.run();
                }
                var header=com.yagay.xhongguo.ui.CommonGroupRenderer.header(t.shared,descriptor,open,count,()->{toggleGroup(group);return kotlin.Unit.INSTANCE;});
                groupRows.put(group,header);return header;
            },()->populateGroup(body,items));
        }
        expansion.show(position.group(page.name()));
        t.action(content,"重置当前页面",()->{
            if(owner.prefs()==null||busy)return;
            var values=new LinkedHashMap<String,Object>();
            for(var item:SettingsCatalog.page(page))if(!item.key().equals("moduleEnabled"))values.put(item.key(),SettingsStore.defaultValue(item));
            if(values.isEmpty())return;
            com.yagay.xhongguo.ui.CommonSettingsPage.confirm(t.shared,"重置当前页面","仅恢复本页功能默认设置，保留模块总开关、账号及缓存。","恢复",()->{saveValues(values);return kotlin.Unit.INSTANCE;});
        });
        updateRows();
    }
    private void toggleGroup(String group){
        if(page==null||searching||group==null)return;
        ScrollView target=scroll;LinearLayout root=content;long revision=++expansionRevision;
        Integer anchor=com.yagay.xhongguo.ui.CommonScrollAnchor.capture(target,root,groupRows.get(group));
        setGroup(group.equals(position.group(page.name()))?null:group);
        expansion.show(position.group(page.name()));updateRows();
        target.post(()->{if(target==scroll&&root==content&&revision==expansionRevision)
            com.yagay.xhongguo.ui.CommonScrollAnchor.restore(target,root,groupRows.get(group),anchor);});
    }
    private Map<String,Integer> eligible(List<SettingsCatalog.Item> items){
        var result=new LinkedHashMap<String,Integer>();
        for(var item:items)if(SettingsCatalog.bulk(item)&&dependencyReady(item)&&owner.prefs()!=null)
            result.put(item.key(),Boolean.TRUE.equals(SettingsStore.read(owner.prefs(),item))?2:0);
        return result;
    }
    private void populateGroup(LinearLayout body,List<SettingsCatalog.Item> items){
        var bulk=items.stream().filter(SettingsCatalog::bulk).toList();
        // Parent switches remain independent and never enter a bulk transaction.
        var masters=items.stream().filter(SettingsCatalog::master).toList();
        for(var item:masters)addItem(body,item,false);
        if(bulk.size()>=3){
            var actions=new com.yagay.xhongguo.ui.CommonBulkActions(t.shared,action->{
                var changes=new LinkedHashMap<String,Object>();
                com.yagay.common.CommonBulkSelection.plan(action,eligible(items),busy).forEach((k,v)->changes.put(k,v!=0));
                if(!changes.isEmpty())saveValues(changes);return kotlin.Unit.INSTANCE;
            });
            body.addView(actions.getRow(),new LinearLayout.LayoutParams(-1,-2));
            Runnable bind=()->actions.update(eligible(items),busy);
            rowBindings.put(actions.getRow(),bind);bind.run();
        }
        var sections=com.yagay.common.SettingsTools.groups(items.stream().filter(i->!masters.contains(i)).toList(),SettingsCatalog::subsection);
        for(var section:sections.entrySet()){
            LinearLayout target=section.getKey().isBlank()?body:new com.yagay.xhongguo.ui.SettingsSectionRenderer(t.shared).create(body,section.getKey(),null,true).getBody();
            for(var item:section.getValue())addItem(target,item,false);
        }
    }
    private void note(LinearLayout parent,String s){parent.addView(t.shared.sectionTitle(s));}
    private String categoryIcon(SettingsCatalog.Page p){return switch(p){case PLAYER->"play";case AUDIO->"audio";case DISPLAY->"display";case CLEANUP->"grid";case FILTER->"scan";case MEDIA->"file";case MODULE->"tune";};}
    private void categories(String title,SettingsCatalog.Page... pages){
        note(content,title);var c=t.card(content);
        for(var p:pages){t.divider(c);c.addView(t.components.navigationRow(p.title,p.summary,categoryIcon(p),null,()->{open(p,null);return kotlin.Unit.INSTANCE;}));}
    }
    private boolean dependencyReady(SettingsCatalog.Item i){
        if(i.parent()!=null&&!Boolean.TRUE.equals(SettingsStore.read(owner.prefs(),SettingsCatalog.item(i.parent()))))return false;
        return !i.key().equals("filterWatched")||Boolean.TRUE.equals(SettingsStore.read(owner.prefs(),SettingsCatalog.item("enabled")));
    }
    private boolean allowed(SettingsCatalog.Item i){
        return owner.prefs()!=null&&!busy&&dependencyReady(i);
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
        var frame=new com.yagay.xhongguo.ui.CommonSettingsRow(t.shared,item.title()+(favorites().contains(item.key())?"  ★":""),SettingsCatalog.master(item),!SettingsCatalog.master(item),page!=null&&!searching&&item.parent()!=null);
        var row=frame.getRow();row.setTag(item.key());
        boolean flag=item.kind()==SettingsCatalog.Kind.FLAG;
        CompoundButton sw=flag?(SettingsCatalog.bulk(item)?t.shared.checkBox():t.toggle()):null;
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
        if(!item.hint().isBlank()||item.title().contains("实验")||item.title().contains("候选"))frame.getControls().addView(t.components.iconButton("info","功能说明",()->{explain(item);return kotlin.Unit.INSTANCE;}),new LinearLayout.LayoutParams(t.dp(48),t.dp(48)));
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
        saveValues(Map.of(item.key(),value));
    }
    private void saveValues(Map<String,Object> values){
        if(busy||owner.prefs()==null||values.isEmpty())return;rememberQuery();remember();busy=true;updateRows();
        owner.write(values,error->{busy=false;if(!owner.isFinishing()&&!owner.isDestroyed()){if(error!=null)owner.notifyUser(error);updateRows();}});
    }
}

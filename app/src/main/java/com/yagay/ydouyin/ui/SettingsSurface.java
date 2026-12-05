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
    private final Map<String,Integer> offsets=new HashMap<>();
    private final Map<SettingsCatalog.Page,String> expanded=new EnumMap<>(SettingsCatalog.Page.class);
    private SettingsCatalog.Page page;
    private boolean searching;
    private String query="";
    private ScrollView scroll;
    private LinearLayout content;
    private UiTheme t;
    private boolean busy;
    private final SettingsExpansionRenderer expansion=new SettingsExpansionRenderer();
    SettingsSurface(SettingsActivity owner){this.owner=owner;view=new LinearLayout(owner);view.setOrientation(LinearLayout.VERTICAL);}
    View view(){return view;}
    boolean isRoot(){return page==null&&!searching;}
    private String route(){return searching?"search":page==null?"root":page.name();}
    private void remember(){if(scroll!=null)offsets.put(route(),scroll.getScrollY());}
    boolean back(){
        if(isRoot())return false;remember();searching=false;query="";page=null;render();return true;
    }
    void refresh(){remember();render();}
    void open(SettingsCatalog.Page value,String key){
        remember();rememberQuery();searching=false;page=value;query="";
        if(key!=null){var item=SettingsCatalog.item(key);if(item!=null)expanded.put(value,item.group());}
        render();
        if(key!=null&&scroll!=null){var target=content.findViewWithTag(key);if(target!=null)scroll.post(()->scroll.smoothScrollTo(0,relativeTop(target)));}
    }
    private int relativeTop(View v){int y=0;while(v!=content&&v.getParent() instanceof View parent){y+=v.getTop();v=parent;}return y;}
    private Set<String> favorites(){
        var f=new LinkedHashSet<String>();String stored=owner.local().getString("favorite_order","");
        for(String k:stored.split(","))if(SettingsCatalog.item(k)!=null)f.add(k);
        if(!owner.local().contains("favorite_order"))for(String k:owner.local().getStringSet("favorites",Set.of()))if(SettingsCatalog.item(k)!=null)f.add(k);
        return f;
    }
    private void favorite(String key){
        var f=favorites();boolean remove=f.remove(key);var next=new LinkedHashSet<String>();
        if(!remove)next.add(key);next.addAll(f);
        owner.local().edit().putString("favorite_order",String.join(",",next)).remove("favorites").apply();refresh();
    }
    private List<String> history(){
        try{var a=new org.json.JSONArray(owner.local().getString("search_history","[]"));var out=new ArrayList<String>();for(int n=0;n<a.length()&&n<8;n++){String q=a.optString(n,"");if(!q.isBlank())out.add(q);}return out;}
        catch(org.json.JSONException|RuntimeException e){return List.of();}
    }
    private void rememberQuery(){
        if(!searching||query.isBlank())return;String value=query.trim();if(value.length()>100)return;
        var values=new LinkedHashSet<String>();values.add(value);values.addAll(history());var a=new org.json.JSONArray();int count=0;
        for(String q:values){if(count++==8)break;a.put(q);}owner.local().edit().putString("search_history",a.toString()).apply();
    }
    void saveState(android.os.Bundle state){
        remember();state.putString("settings_page",page==null?"":page.name());state.putBoolean("settings_search",searching);state.putString("settings_query",query);
        for(var e:offsets.entrySet())state.putInt("settings_scroll_"+e.getKey(),e.getValue());
        for(var e:expanded.entrySet())state.putString("settings_group_"+e.getKey().name(),e.getValue());
    }
    void restore(android.os.Bundle state){
        if(state==null)return;
        try{String key=state.getString("settings_page","");page=key.isEmpty()?null:SettingsCatalog.Page.valueOf(key);}catch(IllegalArgumentException e){page=null;}
        searching=state.getBoolean("settings_search",false);query=state.getString("settings_query","");
        for(String k:state.keySet())if(k.startsWith("settings_scroll_"))offsets.put(k.substring("settings_scroll_".length()),state.getInt(k,0));
        for(var p:SettingsCatalog.Page.values()){String group=state.getString("settings_group_"+p.name());if(group!=null)expanded.put(p,group);}
    }
    private void itemActions(SettingsCatalog.Item item){
        boolean pinned=favorites().contains(item.key());
        t.dialog().setTitle(item.title()).setItems(new String[]{pinned?"取消收藏":"收藏并置顶","定位到功能分类"},(d,n)->{rememberQuery();if(n==0)favorite(item.key());else open(item.page(),item.key());}).show();
    }
    void render(){
        t=owner.theme();view.removeAllViews();view.setBackgroundColor(t.page);
        var head=t.row();head.setPadding(t.dp(12),t.dp(4),t.dp(12),t.dp(4));head.setMinimumHeight(t.dp(56));
        if(!isRoot()){var b=t.label("‹",32,t.accent,true);b.setGravity(Gravity.CENTER);head.addView(b,new LinearLayout.LayoutParams(t.dp(48),t.dp(48)));b.setContentDescription("返回");b.setOnClickListener(v->back());}
        var title=t.label(searching?"搜索功能":page==null?"功能设置":page.title,23,t.text,true);head.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(!searching){var b=t.label("搜索",15,t.accent,true);b.setPadding(t.dp(10),t.dp(12),t.dp(10),t.dp(12));b.setOnClickListener(v->{remember();searching=true;render();});head.addView(b);}
        if(owner.panelMode()&&isRoot()){var b=t.label("关闭",15,t.accent,true);b.setPadding(t.dp(10),t.dp(12),t.dp(10),t.dp(12));b.setOnClickListener(v->owner.finish());head.addView(b);}
        view.addView(head);
        if(searching){
            var search=new EditText(owner);search.setSingleLine(true);search.setHint("搜索名称、分类、关键词");search.setTextColor(t.text);search.setHintTextColor(t.secondary);search.setBackground(t.rounded(t.surface,12));search.setPadding(t.dp(14),t.dp(8),t.dp(14),t.dp(8));search.setText(query);search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);search.setOnEditorActionListener((v,action,event)->{if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)return false;rememberQuery();((android.view.inputmethod.InputMethodManager)owner.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);return true;});
            var lp=new LinearLayout.LayoutParams(-1,t.dp(48));lp.setMargins(t.dp(12),0,t.dp(12),t.dp(8));view.addView(search,lp);
            search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int st,int before,int count){query=s.toString();fill();}public void afterTextChanged(Editable e){}});
        }
        scroll=new ScrollView(owner);scroll.setFillViewport(true);scroll.setClipToPadding(false);content=t.column();
        int pad=t.dp(t.padding());content.setPadding(pad,t.dp(6),pad,t.dp(24));scroll.addView(content,new ScrollView.LayoutParams(-1,-2));view.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));fill();
        int position=offsets.getOrDefault(route(),0);ScrollView target=scroll;target.post(()->target.scrollTo(0,position));
        owner.surfaceNavigation(isRoot());
    }
    private void fill(){
        if(content==null)return;expansion.clear();content.removeAllViews();
        if(owner.prefs()==null)note(content,"未连接 LSPosed。可以浏览功能，连接后才能修改。");
        if(busy)note(content,"正在保存…");
        if(searching){
            if(query.isBlank()&&!history().isEmpty()){
                note(content,"最近搜索");
                for(String previous:history())t.action(content,previous,()->{query=previous;render();});
                t.action(content,"清除搜索历史",()->{owner.local().edit().remove("search_history").apply();fill();});
            }
            var results=SettingsCatalog.search(query);note(content,results.size()+" 项匹配 · 长按设置可收藏或定位");var c=t.card(content);for(var i:results)addItem(c,i,true);return;
        }
        if(page==null){
            var master=t.card(content);addItem(master,SettingsCatalog.item("moduleEnabled"),false);
            var pins=favorites();if(!pins.isEmpty()){
                note(content,"常用功能");var card=t.card(content);for(String key:pins){var i=SettingsCatalog.item(key);if(i!=null&&!key.equals("moduleEnabled"))addItem(card,i,true);}
            }
            note(content,"播放体验");category(SettingsCatalog.Page.PLAYER);category(SettingsCatalog.Page.AUDIO);
            note(content,"界面与内容");category(SettingsCatalog.Page.DISPLAY);category(SettingsCatalog.Page.CLEANUP);category(SettingsCatalog.Page.FILTER);
            note(content,"模块管理");category(SettingsCatalog.Page.MEDIA);category(SettingsCatalog.Page.MODULE);
            return;
        }
        note(content,page.summary+" · 长按设置可收藏");
        if(page==SettingsCatalog.Page.MODULE&&!owner.panelMode())owner.appearance(content,t);
        var groups=new LinkedHashMap<String,List<SettingsCatalog.Item>>();
        for(var i:SettingsCatalog.page(page))groups.computeIfAbsent(i.group(),k->new ArrayList<>()).add(i);
        for(var entry:groups.entrySet()){
            String group=entry.getKey();var c=t.card(content);
            var header=t.row();header.setMinimumHeight(t.dp(54));header.setPadding(t.dp(16),t.dp(8),t.dp(14),t.dp(8));
            var label=t.label(group,16,t.text,true);var arrow=t.label("›",24,t.secondary,false);
            header.addView(label,new LinearLayout.LayoutParams(0,-2,1));header.addView(arrow);c.addView(header);
            var body=t.column();c.addView(body,new LinearLayout.LayoutParams(-1,-2));
            expansion.register(group,body,()->{for(var item:entry.getValue())addItem(body,item,false);},open->{
                header.setBackground(t.click(open?t.muted:t.surface,18));label.setTextColor(open?t.accent:t.text);arrow.setText(open?"⌄":"›");header.setContentDescription(group+(open?"，已展开":"，已折叠"));
            });
            header.setFocusable(true);header.setOnClickListener(v->{remember();if(group.equals(expanded.get(page)))expanded.remove(page);else expanded.put(page,group);expansion.show(expanded.get(page));});
        }
        expansion.show(expanded.get(page));
    }
    private void note(LinearLayout parent,String s){var v=t.label(s,13,t.secondary,false);v.setPadding(t.dp(5),t.dp(8),t.dp(5),t.dp(8));parent.addView(v);}
    private void category(SettingsCatalog.Page p){
        var c=t.card(content);var r=t.row();r.setPadding(t.dp(14),t.dp(12),t.dp(12),t.dp(12));r.setBackground(t.click(t.surface,18));
        var iconBox=new FrameLayout(owner);iconBox.setBackground(t.rounded(t.muted,12));
        String iconName=switch(p){case PLAYER->"play";case AUDIO->"audio";case DISPLAY->"display";case CLEANUP->"features";case FILTER->"filter";case MEDIA->"download";case MODULE->"tools";};
        iconBox.addView(new UiComponents(t).icon(iconName,t.accent,24),new FrameLayout.LayoutParams(t.dp(24),t.dp(24),Gravity.CENTER));r.addView(iconBox,new LinearLayout.LayoutParams(t.dp(42),t.dp(42)));
        var labels=t.column();labels.setPadding(t.dp(12),0,t.dp(8),0);labels.addView(t.label(p.title,16,t.text,true));labels.addView(t.label(p.summary,12,t.secondary,false));r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));r.addView(t.label("›",24,t.secondary,false));c.addView(r);r.setFocusable(true);r.setOnClickListener(v->open(p,null));
    }
    private boolean allowed(SettingsCatalog.Item i){
        if(owner.prefs()==null||busy)return false;
        if(i.parent()!=null&&!Boolean.TRUE.equals(SettingsStore.read(owner.prefs(),SettingsCatalog.item(i.parent()))))return false;
        if(i.key().equals("filterWatched")&&!Boolean.TRUE.equals(SettingsStore.read(owner.prefs(),SettingsCatalog.item("enabled"))))return false;
        return true;
    }
    private void addItem(LinearLayout card,SettingsCatalog.Item item,boolean showCategory){
        if(card.getChildCount()>0)t.divider(card);
        var row=t.row();row.setTag(item.key());row.setPadding(t.dp(14),t.dp(t.compact?8:12),t.dp(12),t.dp(t.compact?8:12));row.setMinimumHeight(t.dp(52));
        row.setBackground(t.click(t.surface,12));row.setFocusable(true);
        var labels=t.column();var title=t.label(item.title()+(favorites().contains(item.key())?"  ★":""),15,t.text,false);labels.addView(title);
        String hint=(showCategory?item.page().title+" · "+item.group():"");
        if(!item.hint().isEmpty())hint+=(hint.isEmpty()?"":"\n")+item.hint();
        if(item.parent()!=null&&!Boolean.TRUE.equals(SettingsStore.read(owner.prefs(),SettingsCatalog.item(item.parent()))))hint+=(hint.isEmpty()?"":"\n")+"先开启："+SettingsCatalog.item(item.parent()).title();
        Object value=SettingsStore.read(owner.prefs(),item);
        boolean can=allowed(item);
        if(item.kind()==SettingsCatalog.Kind.FLAG){
            if(!hint.isEmpty())labels.addView(t.label(hint,12,t.secondary,false));
            row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            var sw=new Switch(owner);sw.setShowText(false);sw.setChecked(Boolean.TRUE.equals(value));sw.setEnabled(can);
            sw.setContentDescription(item.title());
            sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{t.accent,t.secondary}));
            sw.setOnCheckedChangeListener((v,checked)->{if(can)save(item,checked);});
            row.addView(sw);row.setOnClickListener(v->{if(can)sw.setChecked(!sw.isChecked());});
        }else{
            String display=item.kind()==SettingsCatalog.Kind.CHOICE?SettingsRegistry.labels(item.key())[(Integer)value]:String.valueOf(value);
            if(display.isEmpty())display="未设置";
            if(display.length()>100)display=display.substring(0,100)+"…";
            labels.addView(t.label(display,13,t.accent,false));
            if(!hint.isEmpty())labels.addView(t.label(hint,12,t.secondary,false));
            row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));row.addView(t.label("›",22,t.secondary,false));
            row.setOnClickListener(v->{if(can)edit(item,value);});
        }
        if(!can)row.setAlpha(.58f);
        row.setOnLongClickListener(v->{itemActions(item);return true;});
        card.addView(row);
    }
    private void edit(SettingsCatalog.Item i,Object value){
        if(i.kind()==SettingsCatalog.Kind.CHOICE){
            t.dialog().setTitle(i.title()).setSingleChoiceItems(SettingsRegistry.labels(i.key()),(Integer)value,(d,n)->{d.dismiss();save(i,n);}).setNegativeButton("取消",null).show();
            return;
        }
        var spec=SettingsCatalog.field(i.key());var edit=new EditText(t.dialogContext());edit.setText(String.valueOf(value));edit.setHint(i.hint());edit.setTextColor(t.text);
        boolean numeric=spec.fallback() instanceof Integer;
        edit.setInputType(numeric?InputType.TYPE_CLASS_NUMBER:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        if(!numeric)edit.setMinLines(2);
        var box=t.column();box.setPadding(t.dp(20),t.dp(8),t.dp(20),0);box.addView(edit);
        var dialog=t.dialog().setTitle(i.title()).setView(box).setNegativeButton("取消",null).setPositiveButton("保存",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{Object parsed=spec.parse(edit.getText().toString());dialog.dismiss();save(i,parsed);}catch(IllegalArgumentException ex){edit.setError(ex.getMessage());}
        }));dialog.show();
    }
    private void save(SettingsCatalog.Item item,Object value){
        if(busy)return;rememberQuery();remember();busy=true;fill();
        owner.write(Map.of(item.key(),value),error->{busy=false;if(!owner.isFinishing()&&!owner.isDestroyed()){if(error!=null)owner.notifyUser(error);refresh();}});
    }
}

package com.yagay.ydouyin;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;
import java.util.*;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Host-local selections, bounded in-memory discoveries; only actual observed entries are offered.
 * Never uploads or exports menu labels (share targets may contain personal names).
 */
final class DynamicCleanup {
    private static SharedPreferences store;
    private static long hostBuild=-1;
    private static final EnumMap<Scene,Set<String>> lastSaved=new EnumMap<>(Scene.class);
    private static final Set<Scene> pending=EnumSet.noneOf(Scene.class);
    static synchronized void init(Context context){
        if(store!=null)return;
        Context app=context.getApplicationContext();
        store=(app==null?context:app).getSharedPreferences("yd_dynamic_cleanup_v1",Context.MODE_PRIVATE);
        String identity="";
        try{var p=context.getPackageManager().getPackageInfo(Options.TARGET,0);hostBuild=p.getLongVersionCode();identity=hostBuild+":"+p.lastUpdateTime;}catch(Exception ignored){}
        if(identity.isEmpty()||!identity.equals(store.getString("resource_identity",""))){
            store.edit().remove(Scene.PAGE.name()).remove("found_"+Scene.PAGE.name()).putString("resource_identity",identity).apply();
        }
        // Prior activity-only rules on shared MainActivity cannot be authorized for fragments.
        if(store.getInt("page_scope_schema",1)!=2){
            var old=new HashSet<>(store.getStringSet(Scene.PAGE.name(),Set.of()));
            var keep=new HashSet<String>();var stale=new HashSet<String>();
            for(String k:old){if(DynamicCleanupRules.belongs(k,"com.ss.android.ugc.aweme.main.MainActivity")&&!k.startsWith("com.ss.android.ugc.aweme.main.MainActivity#"))stale.add(k);else keep.add(k);}
            store.edit().putStringSet("page_unscoped_previous",stale).putStringSet(Scene.PAGE.name(),keep)
                .remove("found_"+Scene.PAGE.name()).putInt("page_scope_schema",2).apply();
        }
        for(Scene s:Scene.values()){
            try{DynamicCleanupRules.select(s,store.getStringSet(s.name(),Set.of()));}
            catch(ClassCastException e){DynamicCleanupRules.select(s,Set.of());}
            if(DynamicCleanupRules.persistentDiscovery(s))try{var found=store.getStringSet("found_"+s.name(),Set.of());DynamicCleanupRules.observe(s,found);lastSaved.put(s,new HashSet<>(found));}catch(ClassCastException ignored){}
        }
        HookDiagnostics.record(4,"Dynamic cleanup store initialized");
    }
    static Set<String> selected(Scene s){return DynamicCleanupRules.selected(s);}
    static synchronized void observe(Scene s,Collection<String> values){
        if(!HostResources.active())return;
        DynamicCleanupRules.observe(s,values);
        if(store==null||!DynamicCleanupRules.persistentDiscovery(s)||pending.contains(s))return;
        var latest=new HashSet<>(DynamicCleanupRules.discovered(s));
        if(latest.equals(lastSaved.get(s)))return;
        pending.add(s);
        HostResources.post(()->persistDiscovery(s));
    }
    private static synchronized void persistDiscovery(Scene s){
        pending.remove(s);
        if(store==null||!HostResources.active())return;
        var latest=new HashSet<>(DynamicCleanupRules.discovered(s));
        if(latest.equals(lastSaved.get(s)))return;
        store.edit().putStringSet("found_"+s.name(),latest).apply();lastSaved.put(s,latest);
    }
    private static List<String> choices(Scene s){return DynamicCleanupRules.choices(s);}
    private static synchronized boolean save(Scene s,Collection<String> values){
        if(store==null||!HostResources.active())return false;
        var valid=DynamicCleanupRules.sanitize(s,values);
        store.edit().putStringSet(s.name(),new HashSet<>(valid)).apply();
        DynamicCleanupRules.select(s,valid);if(s==Scene.PAGE)ScopedViewCleanup.refresh();if(s==Scene.COMMENT_MODULE||s==Scene.IM_COMPONENT||s==Scene.LIVE_WIDGET||s==Scene.KIWI_COMPONENT||s==Scene.FEED_MODULE)NativeOwnedViewCleanup.refresh();if(s==Scene.LONG_PRESS||s==Scene.SHARE)MenuCleanup.refreshAll();return true;
    }
    static void show(Activity a){
        if(a.isFinishing()||a.isDestroyed()||!HostResources.active())return;
        var groups=new LinkedHashMap<String,List<Scene>>();
        for(Scene scene:Scene.values())groups.computeIfAbsent(scene.category(),k->new ArrayList<>()).add(scene);
        var sections=new ArrayList<>(groups.keySet());
        var names=new ArrayList<String>();
        for(String section:sections){
            var scenes=groups.get(section);
            names.add(section+" · 已选 "+scenes.stream().mapToInt(s->selected(s).size()).sum()+"/"+scenes.stream().mapToInt(s->choices(s).size()).sum());
        }
        new ManagedDialog(a).setTitle("动态清理管理").setItems(names.toArray(new String[0]),(d,i)->showCategory(a,sections.get(i),groups.get(sections.get(i))))
            .setNeutralButton("备份与恢复",(d,w)->showBackup(a))
            .setNegativeButton("关闭",null).show();
    }
    private static void showCategory(Activity a,String title,List<Scene> scenes){
        if(a.isFinishing()||a.isDestroyed()||!HostResources.active())return;
        var names=new ArrayList<String>();
        for(Scene s:scenes)names.add(s.title+" · 已选 "+selected(s).size()+"/"+choices(s).size()+" · 命中 "+DynamicCleanupRules.hits(s));
        new ManagedDialog(a).setTitle(title).setItems(names.toArray(new String[0]),(d,i)->showScene(a,scenes.get(i)))
            .setNegativeButton("返回",(d,w)->show(a)).show();
    }
    static void showPageScopes(Activity a,String owner,Set<String> liveScopes){
        if(liveScopes.isEmpty()){showScene(a,Scene.PAGE,owner);return;}
        var scopes=new ArrayList<>(liveScopes);Collections.sort(scopes);
        var names=new ArrayList<String>();names.add("本 Activity 全部历史候选");
        for(String scope:scopes){String label=scope.substring(scope.lastIndexOf('.')+1);names.add(label+" · 当前发现");}
        new ManagedDialog(a).setTitle("当前页面组件范围").setItems(names.toArray(new String[0]),(d,i)->showScene(a,Scene.PAGE,i==0?owner:scopes.get(i-1)))
            .setNegativeButton("关闭",null).show();
    }
    static void showScene(Activity a,Scene s){showScene(a,s,null);}
    static void showScene(Activity a,Scene s,String owner){
        var list=new ArrayList<>(choices(s));
        if(owner!=null&&s==Scene.PAGE)list.removeIf(k->!DynamicCleanupRules.belongs(k,owner));
        if(list.isEmpty()){new ManagedDialog(a).setTitle(s.title).setMessage("尚未发现可管理组件。请先打开对应的原生页面或菜单，再返回这里。").setPositiveButton("确定",null).show();return;}
        var staged=new LinkedHashSet<String>(selected(s));
        var layout=new android.widget.LinearLayout(a);layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad=(int)(16*a.getResources().getDisplayMetrics().density);layout.setPadding(pad,0,pad,0);
        var search=new android.widget.EditText(a);search.setSingleLine(true);search.setHint("搜索组件名称 / ID");layout.addView(search);
        var row=new android.widget.LinearLayout(a);row.setOrientation(android.widget.LinearLayout.HORIZONTAL);layout.addView(row);
        var only=new android.widget.CheckBox(a);only.setText("仅已选");row.addView(only,new android.widget.LinearLayout.LayoutParams(0,-2,1));
        var count=new android.widget.TextView(a);row.addView(count);
        var bulk=new android.widget.LinearLayout(a);layout.addView(bulk);
        var hide=new android.widget.Button(a);hide.setText("全选筛选项");bulk.addView(hide,new android.widget.LinearLayout.LayoutParams(0,-2,1));
        var show=new android.widget.Button(a);show.setText("取消筛选项");bulk.addView(show,new android.widget.LinearLayout.LayoutParams(0,-2,1));
        var items=new android.widget.ListView(a);items.setChoiceMode(android.widget.ListView.CHOICE_MODE_MULTIPLE);
        int height=Math.min((int)(a.getResources().getDisplayMetrics().heightPixels*.45),(int)(480*a.getResources().getDisplayMetrics().density));
        layout.addView(items,new android.widget.LinearLayout.LayoutParams(-1,height));
        var visible=new ArrayList<String>();
        var adapter=new android.widget.ArrayAdapter<String>(a,android.R.layout.simple_list_item_multiple_choice,new ArrayList<>());
        items.setAdapter(adapter);
        Runnable refresh=()->{
            String query=search.getText().toString().trim().toLowerCase(Locale.ROOT);
            visible.clear();adapter.clear();items.clearChoices();
            list.stream().filter(k->(!only.isChecked()||staged.contains(k))&&(query.isEmpty()||(k+" "+display(s,k)).toLowerCase(Locale.ROOT).contains(query)))
                .sorted(Comparator.comparing(k->display(s,k))).forEach(k->{visible.add(k);adapter.add(display(s,k));});
            adapter.notifyDataSetChanged();
            for(int i=0;i<visible.size();i++)items.setItemChecked(i,staged.contains(visible.get(i)));
            count.setText("已选 "+staged.size()+"/"+DynamicCleanupRules.LIMIT);
        };
        items.setOnItemClickListener((p,v,i,id)->{
            if(i<0||i>=visible.size())return;String key=visible.get(i);
            if(staged.contains(key))staged.remove(key);
            else if(staged.size()<DynamicCleanupRules.LIMIT)staged.add(key);
            else Toast.makeText(a,"已达到规则上限",Toast.LENGTH_SHORT).show();
            refresh.run();
        });
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence x,int st,int c,int after){}
            public void onTextChanged(CharSequence x,int st,int before,int c){refresh.run();}
            public void afterTextChanged(android.text.Editable x){}
        });
        only.setOnCheckedChangeListener((v,on)->refresh.run());
        hide.setOnClickListener(v->{
            for(String key:new ArrayList<>(visible)){if(staged.size()>=DynamicCleanupRules.LIMIT)break;staged.add(key);}
            refresh.run();
        });
        show.setOnClickListener(v->{staged.removeAll(visible);refresh.run();});
        refresh.run();
        new ManagedDialog(a).setTitle(s.title+(owner!=null?" · "+owner.substring(owner.lastIndexOf('.')+1):"")+"（勾选隐藏）").setView(layout)
            .setNeutralButton("恢复本范围",(d,w)->{
                var next=new LinkedHashSet<String>(selected(s));if(owner==null)next.clear();else next.removeIf(k->DynamicCleanupRules.belongs(k,owner));
                if(save(s,next))Toast.makeText(a,"已恢复动态规则；固定清理不变",Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("取消",null)
            .setPositiveButton("保存",(d,w)->{
                if(save(s,staged))Toast.makeText(a,s.navigation()?"已保存，重新加载导航后生效":s==Scene.PAGE?"已保存，按当前原生资源身份刷新":s==Scene.POPUP?"已保存，下一次已识别推广任务检查生效":s==Scene.FEED_MODULE||s==Scene.KIWI_COMPONENT||s==Scene.COMMENT_MODULE||s==Scene.IM_COMPONENT||s==Scene.LIVE_WIDGET?"已保存，已绑定组件刷新，其他组件下次原生绑定生效":"已保存，下次原生列表或菜单加载生效；固定规则不变",Toast.LENGTH_SHORT).show();
            }).show();
    }
    private static synchronized boolean restoreProfile(Map<Scene,Set<String>> incoming){
        if(store==null||!HostResources.active())return false;
        // Fully validate before touching any preference; one transaction for all supplied scenes.
        var editor=store.edit();
        for(var e:incoming.entrySet())editor.putStringSet(e.getKey().name(),new HashSet<>(e.getValue()));
        editor.apply();
        for(var e:incoming.entrySet())DynamicCleanupRules.select(e.getKey(),e.getValue());
        ScopedViewCleanup.refresh();NativeOwnedViewCleanup.refresh();MenuCleanup.refreshAll();return true;
    }
    private static void showBackup(Activity a){
        String[] names={"保存本地快照","恢复本地快照","导出规则文本（结构规则）","导入规则文本","恢复全部动态规则"};
        new ManagedDialog(a).setTitle("动态规则备份与恢复").setItems(names,(d,i)->{
            switch(i){
                case 0->{
                    if(store==null)return;
                    store.edit().putString("local_profile",DynamicCleanupCodec.encode(hostBuild,DynamicCleanupRules.snapshot(),true)).apply();
                    Toast.makeText(a,"已保存本地动态规则快照（含菜单名称）",Toast.LENGTH_SHORT).show();
                }
                case 1->{
                    String raw=store==null?"":store.getString("local_profile","");
                    if(raw.isEmpty()){Toast.makeText(a,"尚未保存快照",Toast.LENGTH_SHORT).show();return;}
                    confirmRestore(a,raw);
                }
                case 2->{
                    var input=new android.widget.EditText(a);input.setText(DynamicCleanupCodec.encode(hostBuild,DynamicCleanupRules.snapshot(),false));
                    input.setTextIsSelectable(true);input.setKeyListener(null);
                    new ManagedDialog(a).setTitle("导出结构规则文本").setMessage("不含长按及分享菜单名称；固定清理开关请使用模块设置备份。").setView(input)
                        .setPositiveButton("复制",(dialog,w)->{
                            var clipboard=a.getSystemService(android.content.ClipboardManager.class);
                            if(clipboard!=null)clipboard.setPrimaryClip(android.content.ClipData.newPlainText("YDouyin dynamic rules",input.getText().toString()));
                        }).setNegativeButton("关闭",null).show();
                }
                case 3->{
                    var input=new android.widget.EditText(a);input.setHint("粘贴导出的规则文本");input.setMinLines(4);input.setMaxLines(10);
                    input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(DynamicCleanupCodec.MAX)});
                    new ManagedDialog(a).setTitle("导入动态规则").setView(input).setNegativeButton("取消",null)
                        .setPositiveButton("检查",(dialog,w)->confirmRestore(a,input.getText().toString())).show();
                }
                case 4->new ManagedDialog(a).setTitle("恢复全部动态规则？").setMessage("仅取消所有动态隐藏，不影响固定清理开关及本地快照。")
                    .setNegativeButton("取消",null).setPositiveButton("恢复",(dialog,w)->{
                        var empty=new EnumMap<Scene,Set<String>>(Scene.class);for(Scene s:Scene.values())empty.put(s,Set.of());
                        if(restoreProfile(empty))Toast.makeText(a,"动态规则已清空",Toast.LENGTH_SHORT).show();
                    }).show();
            }
        }).setNegativeButton("关闭",null).show();
    }
    private static void confirmRestore(Activity a,String raw){
        try{
            var profile=DynamicCleanupCodec.decode(raw,hostBuild);
            int count=profile.values().values().stream().mapToInt(Set::size).sum();
            new ManagedDialog(a).setTitle("确认恢复动态规则")
                .setMessage("覆盖 "+profile.values().size()+" 个分类，共 "+count+" 条规则。未包含的分类保持不变。"+(profile.pageSkipped()?"\nAPK 构建不同，页面资源规则已跳过。":""))
                .setNegativeButton("取消",null).setPositiveButton("恢复",(d,w)->{if(restoreProfile(profile.values()))Toast.makeText(a,"已恢复规则，导航及任务下次加载生效",Toast.LENGTH_SHORT).show();}).show();
        }catch(IllegalArgumentException e){Toast.makeText(a,"规则格式无效或超出限制",Toast.LENGTH_LONG).show();}
    }
    private static String display(Scene s,String key){
        String raw=rawDisplay(s,key);
        var labels=new LinkedHashSet<String>();
        for(var option:SettingsMetadata.cleanupOptions(s.name()))if(option.matches(key)){var canonical=SettingsMetadata.cleanupOption(SettingsMetadata.canonicalFlag(option.key()));labels.add(canonical==null?option.title():canonical.title());}
        return labels.isEmpty()?raw:String.join(" / ",labels)+"\n"+raw;
    }
    private static String rawDisplay(Scene s,String key){
        if(s==Scene.PAGE){String[] p=key.split("\\|",-1);if(p.length==4)return p[1]+"\n"+p[0].substring(p[0].lastIndexOf('.')+1)+" / "+p[2]+" / "+p[3].substring(p[3].lastIndexOf('.')+1);}
        if(s==Scene.POPUP||s==Scene.NATIVE_MENU||s==Scene.COMMENT_MODULE||s==Scene.IM_COMPONENT||s==Scene.LIVE_WIDGET)return key.substring(key.lastIndexOf('.')+1);
        if(s==Scene.PROFILE_CARD){String[] p=key.split("\\|",-1);if(p.length==3)return p[1]+"\n"+p[0]+" / "+p[2];}
        if(s==Scene.SEARCH_CARD){String[] p=key.split("\\|",-1);if(p.length==4)return p[3]+"\n"+p[0]+" / "+p[1]+":"+p[2];}
        if(s==Scene.KIWI_COMPONENT){String[] p=key.split("\\|",-1);if(p.length==2)return p[1].substring(p[1].lastIndexOf('.')+1)+"\n"+p[0].substring(p[0].lastIndexOf('.')+1);}
        if(s==Scene.SIDEBAR_COMPONENT){String[] p=key.split("\\|",-1);if(p.length==2)return p[1].substring(p[1].lastIndexOf('.')+1)+"\n"+(p[0].equals("home")?"首页侧边栏":"个人侧边栏");}
        if(s==Scene.SIDEBAR){String[] p=key.split("\\|",-1);if(p.length==3)return p[1]+"\n"+(p[0].equals("home")?"首页侧边栏":"个人侧边栏")+" / "+p[2];}
        if(s==Scene.ANCHOR){String[] p=key.split("\\|",-1);if(p.length==4)return p[3].substring(p[3].lastIndexOf('.')+1)+"\n"+p[0]+" / "+p[1]+":"+p[2];}
        if(s==Scene.FEED_MODULE){String[] p=key.split("\\|",-1);if(p.length==2)return p[1].substring(p[1].lastIndexOf('.')+1)+"\n"+p[0];}
        return key;
    }
}

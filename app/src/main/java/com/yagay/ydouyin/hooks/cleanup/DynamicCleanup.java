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
    private static final EnumMap<Scene,Set<String>> lastSaved=new EnumMap<>(Scene.class);
    private static final Set<Scene> pending=EnumSet.noneOf(Scene.class);
    static synchronized void init(Context context){
        if(store!=null)return;
        store=context.getApplicationContext().getSharedPreferences("yd_dynamic_cleanup_v1",Context.MODE_PRIVATE);
        String identity="";
        try{var p=context.getPackageManager().getPackageInfo(Options.TARGET,0);identity=p.getLongVersionCode()+":"+p.lastUpdateTime;}catch(Exception ignored){}
        if(identity.isEmpty()||!identity.equals(store.getString("resource_identity",""))){
            store.edit().remove(Scene.PAGE.name()).remove("found_"+Scene.PAGE.name()).putString("resource_identity",identity).apply();
        }
        for(Scene s:Scene.values()){
            try{DynamicCleanupRules.select(s,store.getStringSet(s.name(),Set.of()));}
            catch(ClassCastException e){DynamicCleanupRules.select(s,Set.of());}
            if(DynamicCleanupRules.persistentDiscovery(s))try{var found=store.getStringSet("found_"+s.name(),Set.of());DynamicCleanupRules.observe(s,found);lastSaved.put(s,new HashSet<>(found));}catch(ClassCastException ignored){}
        }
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
        DynamicCleanupRules.select(s,valid);if(s==Scene.PAGE)ScopedViewCleanup.refresh();return true;
    }
    static void show(Activity a){
        if(a.isFinishing()||a.isDestroyed()||!HostResources.active())return;
        var scenes=Scene.values();String[] names=new String[scenes.length];
        for(int i=0;i<names.length;i++)names[i]=scenes[i].title+" · "+selected(scenes[i]).size()+"/"+choices(scenes[i]).size();
        new ManagedDialog(a).setTitle("动态清理管理").setItems(names,(d,i)->showScene(a,scenes[i]))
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
        new ManagedDialog(a).setTitle(s.title+(owner!=null?" · 当前 Activity":"")+"（勾选隐藏）").setView(layout)
            .setNeutralButton("恢复本范围",(d,w)->{
                var next=new LinkedHashSet<String>(selected(s));if(owner==null)next.clear();else next.removeIf(k->DynamicCleanupRules.belongs(k,owner));
                if(save(s,next))Toast.makeText(a,"已恢复动态规则；固定清理不变",Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("取消",null)
            .setPositiveButton("保存",(d,w)->{
                if(save(s,staged))Toast.makeText(a,s.navigation()?"已保存，重新加载导航后生效":s==Scene.PAGE?"已保存，按当前原生资源身份刷新":s==Scene.POPUP?"已保存，下一次已识别推广任务检查生效":"已保存，下次打开菜单生效；固定规则不变",Toast.LENGTH_SHORT).show();
            }).show();
    }
    private static String display(Scene s,String key){
        if(s==Scene.PAGE){String[] p=key.split("\\|",-1);if(p.length==4)return p[1]+"\n"+p[0].substring(p[0].lastIndexOf('.')+1)+" / "+p[2]+" / "+p[3].substring(p[3].lastIndexOf('.')+1);}
        if(s==Scene.POPUP)return key.substring(key.lastIndexOf('.')+1);
        return key;
    }
}

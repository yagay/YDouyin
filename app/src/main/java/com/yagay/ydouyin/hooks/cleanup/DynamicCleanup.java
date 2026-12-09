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
    private static final EnumMap<Scene,Set<String>> selected=new EnumMap<>(Scene.class);
    private static final EnumMap<Scene,LinkedHashSet<String>> found=new EnumMap<>(Scene.class);
    private static SharedPreferences store;
    static synchronized void init(Context context){
        if(store!=null)return;
        store=context.getApplicationContext().getSharedPreferences("yd_dynamic_cleanup_v1",Context.MODE_PRIVATE);
        for(Scene s:Scene.values()){
            try{selected.put(s,DynamicCleanupRules.sanitize(s,store.getStringSet(s.name(),Set.of())));}
            catch(ClassCastException e){selected.put(s,Set.of());}
        }
    }
    static synchronized Set<String> selected(Scene s){return selected.getOrDefault(s,Set.of());}
    static synchronized void observe(Scene s,Collection<String> values){
        if(!HostResources.active())return;
        var set=found.computeIfAbsent(s,k->new LinkedHashSet<>());
        for(String value:values){String key=DynamicCleanupRules.key(s,value);if(key==null)continue;
            set.remove(key);set.add(key);
            if(set.size()>DynamicCleanupRules.LIMIT)set.remove(set.iterator().next());
        }
    }
    private static synchronized List<String> choices(Scene s){
        var all=new LinkedHashSet<String>(selected(s));all.addAll(found.getOrDefault(s,new LinkedHashSet<>()));
        return new ArrayList<>(all);
    }
    private static synchronized boolean save(Scene s,Collection<String> values){
        if(store==null||!HostResources.active())return false;
        var valid=DynamicCleanupRules.sanitize(s,values);
        store.edit().putStringSet(s.name(),new HashSet<>(valid)).apply();
        selected.put(s,valid);return true;
    }
    static void show(Activity a){
        if(a.isFinishing()||a.isDestroyed()||!HostResources.active())return;
        var scenes=Scene.values();String[] names=new String[scenes.length];
        for(int i=0;i<names.length;i++)names[i]=scenes[i].title+" · "+selected(scenes[i]).size()+"/"+choices(scenes[i]).size();
        new ManagedDialog(a).setTitle("动态清理管理").setItems(names,(d,i)->showScene(a,scenes[i]))
            .setNegativeButton("关闭",null).show();
    }
    private static void showScene(Activity a,Scene s){
        var list=choices(s);
        if(list.isEmpty()){new ManagedDialog(a).setTitle(s.title).setMessage("尚未发现可管理组件。请先打开对应的原生页面或菜单，再返回这里。").setPositiveButton("确定",null).show();return;}
        String[] labels=list.toArray(new String[0]);boolean[] checked=new boolean[labels.length];
        Set<String> old=selected(s);
        for(int i=0;i<labels.length;i++)checked[i]=old.contains(labels[i]);
        new ManagedDialog(a).setTitle(s.title+"（勾选隐藏）")
            .setMultiChoiceItems(labels,checked,(d,i,v)->checked[i]=v)
            .setNeutralButton("恢复动态规则",(d,w)->{if(save(s,Set.of()))Toast.makeText(a,"已恢复动态规则；固定清理不变",Toast.LENGTH_SHORT).show();})
            .setNegativeButton("取消",null)
            .setPositiveButton("保存",(d,w)->{
                var next=new LinkedHashSet<String>();for(int i=0;i<labels.length;i++)if(checked[i])next.add(labels[i]);
                if(save(s,next))Toast.makeText(a,s.navigation()?"已保存，重新加载导航后生效":"已保存，下次打开菜单生效；固定规则不变",Toast.LENGTH_SHORT).show();
            }).show();
    }
}

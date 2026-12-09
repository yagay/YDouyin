package com.yagay.ydouyin;

import java.util.*;

/** Exact, scene-qualified rules; no old-build tables or wildcard text matches. */
final class DynamicCleanupRules {
    enum Scene {
        TOP("顶部导航"), BOTTOM("底部导航"), LONG_PRESS("视频长按菜单"), SHARE("分享菜单");
        final String title;
        Scene(String title){this.title=title;}
        boolean navigation(){return this==TOP||this==BOTTOM;}
    }
    static final int LIMIT=160;
    // JVM-only scene state; host persistence and UI are adapters, not required by settings schema.
    private static final EnumMap<Scene,Set<String>> SELECTED=new EnumMap<>(Scene.class);
    private static final EnumMap<Scene,LinkedHashSet<String>> FOUND=new EnumMap<>(Scene.class);
    static synchronized void select(Scene scene,Collection<String> values){SELECTED.put(scene,sanitize(scene,values));}
    static synchronized Set<String> selected(Scene scene){return SELECTED.getOrDefault(scene,Set.of());}
    static synchronized void observe(Scene scene,Collection<String> values){
        var set=FOUND.computeIfAbsent(scene,k->new LinkedHashSet<>());
        for(String value:values){String k=key(scene,value);if(k==null)continue;set.remove(k);set.add(k);if(set.size()>LIMIT)set.remove(set.iterator().next());}
    }
    static synchronized List<String> choices(Scene scene){
        var all=new LinkedHashSet<String>(selected(scene));all.addAll(FOUND.getOrDefault(scene,new LinkedHashSet<>()));
        return new ArrayList<>(all);
    }
    private static final Set<String> PROTECTED=Set.of("首页","推荐","设置","YDouyin 设置","动态清理管理","导出日志 ZIP","原生功能分析","功能运行状态","本进程停用","举报","取消","关闭","复制链接");
    static String key(Scene scene,String value){
        if(value==null)return null;
        String s=value.trim();
        if(s.isEmpty()||s.length()>80||s.codePoints().anyMatch(Character::isISOControl))return null;
        if(scene.navigation()){
            if(!s.matches("homepage_[A-Za-z0-9_]{1,64}"))return null;
            if(Set.of("homepage_hot","homepage_home","homepage_home_tab","homepage_recommend").contains(s))return null;
        }else if(PROTECTED.contains(s)||s.startsWith("YDouyin"))return null;
        return s;
    }
    static Set<String> sanitize(Scene scene,Collection<String> values){
        var result=new LinkedHashSet<String>();
        for(String value:values){String k=key(scene,value);if(k!=null)result.add(k);if(result.size()>=LIMIT)break;}
        return Collections.unmodifiableSet(result);
    }
    static boolean matches(Scene scene,Set<String> selected,String value,int occurrences){
        String k=key(scene,value);return occurrences==1&&k!=null&&selected.contains(k);
    }
    static List<?> filterTabs(Scene scene,List<?> tabs,Set<String> fixed,Set<String> dynamic){
        if(!scene.navigation()||tabs.stream().anyMatch(v->!(v instanceof String)))return tabs;
        var out=new ArrayList<>(tabs);
        out.removeIf(v->key(scene,(String)v)!=null&&(fixed.contains(v)||matches(scene,dynamic,(String)v,Collections.frequency(tabs,v))));
        return out.isEmpty()||out.size()==tabs.size()?tabs:out;
    }
}

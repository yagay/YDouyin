package com.yagay.ydouyin;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Stable action IDs; malformed/old preferences never remove the customization entry. */
final class ToolOrder {
    static final int COUNT=15;
    static List<Integer> parse(String stored) {
        var ids=new LinkedHashSet<Integer>();
        if(stored!=null&&stored.length()<=256)for(String token:stored.split(",")){
            try{int i=Integer.parseInt(token.trim());if(i>=0&&i<COUNT)ids.add(i);}catch(NumberFormatException ignored){}
        }
        for(int i=0;i<COUNT;i++)ids.add(i);
        return List.copyOf(ids);
    }
    static List<Integer> pin(List<Integer> order,int id){
        if(id<0||id>=COUNT)throw new IllegalArgumentException("action");
        var result=new ArrayList<>(order);result.remove(Integer.valueOf(id));result.add(0,id);return List.copyOf(result);
    }
    static String encode(List<Integer> order){return order.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));}
    static boolean visible(int mask,int id){return id>=0&&id<COUNT&&(mask&(1<<id))!=0;}
    static final int ALL=(1<<COUNT)-1;
}

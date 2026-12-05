package com.yagay.ydouyin;
import java.util.ArrayList;
import java.util.List;
/** Bounded list of normalized directory addresses only. */
final class WebDavHistory {
    static List<String> normalize(List<String> source){
        var entries=new ArrayList<String>();
        for(String item:source){
            if(item==null||item.length()>2048)continue;
            try{String target=WebDavTarget.directory(item).toASCIIString();if(!entries.contains(target))entries.add(target);}catch(IllegalArgumentException ignored){}
            if(entries.size()==10)break;
        }
        return List.copyOf(entries);
    }
    static List<String> remember(List<String> source,String current){var all=new ArrayList<String>();all.add(current);all.addAll(source);return normalize(all);}
}

package com.yagay.ydouyin;

import java.util.*;
import java.nio.charset.StandardCharsets;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** Small versioned transport; no execution, no raw content discovery, strict full validation. */
final class DynamicCleanupCodec {
    static final int MAX=1024*1024;
    private static final String MAGIC="YDOUYIN-CLEANUP-2";
    record Profile(Map<Scene,Set<String>> values,boolean pageSkipped){}
    static String encode(long build,Map<Scene,Set<String>> values,boolean includeMenu){
        var out=new StringBuilder(MAGIC).append('\t').append(build).append('\n');
        for(Scene scene:Scene.values()){
            if(!includeMenu&&(scene==Scene.LONG_PRESS||scene==Scene.SHARE))continue;
            if(!values.containsKey(scene))continue;
            out.append(scene.name()).append('\n');
            for(String key:DynamicCleanupRules.sanitize(scene,values.get(scene)))
                out.append('\t').append(Base64.getUrlEncoder().withoutPadding().encodeToString(key.getBytes(StandardCharsets.UTF_8))).append('\n');
        }
        if(out.length()>MAX)throw new IllegalArgumentException("oversize");
        return out.toString();
    }
    static Profile decode(String raw,long build){
        if(raw==null||raw.length()>MAX)throw new IllegalArgumentException("size");
        String[] lines=raw.replace("\r\n","\n").split("\n",-1);
        if(lines.length<2||lines.length>Scene.values().length*(DynamicCleanupRules.LIMIT+1)+2)throw new IllegalArgumentException("lines");
        String[] header=lines[0].split("\t",-1);
        if(header.length!=2||!MAGIC.equals(header[0]))throw new IllegalArgumentException("format");
        long source=Long.parseLong(header[1]);boolean sameBuild=source>0&&build>0&&source==build;
        var data=new EnumMap<Scene,Set<String>>(Scene.class);
        Scene current=null;
        for(int i=1;i<lines.length;i++){
            String line=lines[i];if(i==lines.length-1&&line.isEmpty())continue;
            if(line.startsWith("\t")){
                if(current==null||line.length()>4096)throw new IllegalArgumentException("entry");
                String value=new String(Base64.getUrlDecoder().decode(line.substring(1)),StandardCharsets.UTF_8);
                String key=DynamicCleanupRules.key(current,value);
                if(key==null||!key.equals(value))throw new IllegalArgumentException("rule");
                Set<String> set=data.get(current);
                if(set.size()>=DynamicCleanupRules.LIMIT||!set.add(key))throw new IllegalArgumentException("duplicate or limit");
            }else{
                current=Scene.valueOf(line);
                if(data.putIfAbsent(current,new LinkedHashSet<>())!=null)throw new IllegalArgumentException("duplicate scene");
            }
        }
        if(data.isEmpty())throw new IllegalArgumentException("empty");
        boolean skipped=!sameBuild&&data.remove(Scene.PAGE)!=null;
        if(data.containsKey(Scene.PAGE)){
            // An activity-only MainActivity rule from earlier builds is not valid fragment evidence.
            data.get(Scene.PAGE).removeIf(k->DynamicCleanupRules.belongs(k,"com.ss.android.ugc.aweme.main.MainActivity")&&!k.startsWith("com.ss.android.ugc.aweme.main.MainActivity#"));
        }
        var out=new EnumMap<Scene,Set<String>>(Scene.class);
        data.forEach((s,keys)->out.put(s,Set.copyOf(keys)));
        return new Profile(Collections.unmodifiableMap(out),skipped);
    }
}

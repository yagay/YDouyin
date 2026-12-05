package com.yagay.ydouyin;

import android.content.Context;
import android.content.SharedPreferences;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.stream.Collectors;

/** Cache only unique DEX matches for the exact installed APK identity and matcher revision. */
final class MappingCache {
    private final SharedPreferences store;
    private final String fingerprint;
    private final ClassLoader loader;
    private final Context host;
    MappingCache(Context context,ClassLoader loader,SharedPreferences remote){
        this.loader=loader;host=context.getApplicationContext();
        store=context.getSharedPreferences("ydouyin_mapping_v1",Context.MODE_PRIVATE);
        String identity=null;
        try{
            var info=context.getPackageManager().getPackageInfo(Options.TARGET,0);
            var apk=new java.io.File(context.getApplicationInfo().sourceDir);
            if(apk.isFile()&&apk.length()>0){
                var paths=new java.util.ArrayList<String>();paths.add(apk.getAbsolutePath());
                var splits=context.getApplicationInfo().splitSourceDirs;if(splits!=null)paths.addAll(java.util.Arrays.asList(splits));
                java.util.Collections.sort(paths);
                var value=new StringBuilder("matcher-1.0.0-migrated:").append(info.getLongVersionCode()).append(':').append(info.lastUpdateTime).append(':').append(remote.getString("mappingResetToken",""));
                for(String path:paths){var file=new java.io.File(path);if(!file.isFile()||file.length()==0)throw new java.io.IOException();value.append('\n').append(file.getAbsolutePath()).append(':').append(file.length()).append(':').append(file.lastModified());}
                identity=value.toString();
            }
        }catch(Exception ignored){}
        fingerprint=identity;
        if(fingerprint!=null&&!fingerprint.equals(store.getString("identity",null)))store.edit().clear().putString("identity",fingerprint).apply();
    }
    Method resolveUnique(HostDexSearch bridge,String key,org.luckypray.dexkit.query.matchers.MethodMatcher matcher,java.util.function.Predicate<Method> valid)throws ReflectiveOperationException{
        Method cached=get(key);if(cached!=null&&valid.test(cached)){HookDiagnostics.record(4,"Mapping cache hit: "+key);return cached;}
        remove(key);
        try{Method found=bridge.unique(org.luckypray.dexkit.query.FindMethod.create().matcher(matcher),loader,valid);put(key,found);HookDiagnostics.record(4,"Mapping resolved: "+key);return found;}catch(ReflectiveOperationException|RuntimeException|LinkageError error){HookDiagnostics.record(5,"Mapping failed: "+key+" ["+error.getClass().getSimpleName()+"]");throw error;}
    }
    Method rescanUnique(String key,org.luckypray.dexkit.query.matchers.MethodMatcher matcher,java.util.function.Predicate<Method> valid)throws ReflectiveOperationException {
        remove(key);
        try(var bridge=HostDexSearch.open(host)){return resolveUnique(bridge,key,matcher,valid);}
    }
    interface DynamicResolver { Method resolve(HostDexSearch bridge) throws ReflectiveOperationException; }
    Method rescan(String key,DynamicResolver resolver)throws ReflectiveOperationException{
        remove(key);
        try(var bridge=HostDexSearch.open(host)){Method found=resolver.resolve(bridge);if(found==null)throw new NoSuchMethodException();found.setAccessible(true);put(key,found);return found;}
    }
    private boolean current(){try{return fingerprint!=null&&fingerprint.equals(store.getString("identity",null));}catch(RuntimeException e){return false;}}
    static String signature(Method m){return m.getName()+"("+Arrays.stream(m.getParameterTypes()).map(Class::getName).collect(Collectors.joining(","))+")"+m.getReturnType().getName();}
    Method get(String key){
        if(!current())return null;
        try{
            String entry=store.getString(key,null);if(entry==null)return null;
            int sep=entry.indexOf('\n');if(sep<=0)throw new IllegalArgumentException();
            Class<?> owner=Class.forName(entry.substring(0,sep),false,loader);Method selected=null;
            for(Method m:owner.getDeclaredMethods())if(signature(m).equals(entry.substring(sep+1))){if(selected!=null)throw new IllegalStateException();selected=m;}
            if(selected==null)throw new NoSuchMethodException();selected.setAccessible(true);return selected;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){try{if(current())store.edit().remove(key).apply();}catch(RuntimeException ignored){}return null;}
    }
    void put(String key,Method method){try{if(current())store.edit().putString(key,method.getDeclaringClass().getName()+"\n"+signature(method)).apply();}catch(RuntimeException ignored){}}
    java.util.List<Method> getSet(String key,int max){
        if(!current())return java.util.List.of();
        try{
            int count=store.getInt(key+"-count",0);if(count<1||count>max)return java.util.List.of();
            var out=new java.util.ArrayList<Method>();for(int i=0;i<count;i++){Method m=get(key+"-"+i);if(m==null||out.contains(m)){removeSet(key,max);return java.util.List.of();}out.add(m);}return java.util.List.copyOf(out);
        }catch(RuntimeException e){removeSet(key,max);return java.util.List.of();}
    }
    void putSet(String key,java.util.List<Method> methods,int max){
        if(!current()||methods.isEmpty()||methods.size()>max)return;
        try{var e=store.edit();for(int i=0;i<max;i++)e.remove(key+"-"+i);for(int i=0;i<methods.size();i++){Method m=methods.get(i);e.putString(key+"-"+i,m.getDeclaringClass().getName()+"\n"+signature(m));}e.putInt(key+"-count",methods.size()).apply();}catch(RuntimeException ignored){}
    }
    void removeSet(String key,int max){try{if(!current())return;var e=store.edit().remove(key+"-count");for(int i=0;i<max;i++)e.remove(key+"-"+i);e.apply();}catch(RuntimeException ignored){}}
    void remove(String key){try{if(current())store.edit().remove(key).apply();}catch(RuntimeException ignored){}}
}

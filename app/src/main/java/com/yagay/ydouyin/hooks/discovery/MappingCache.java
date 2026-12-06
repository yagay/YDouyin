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
            var app=context.getApplicationInfo();
            identity=com.yagay.hook.ApkInventory.inspect(
                com.yagay.hook.ApkInventory.paths(app.sourceDir,app.splitSourceDirs),
                "ydouyin-matcher-inventory-v2",Options.TARGET,info.getLongVersionCode(),info.lastUpdateTime,
                remote.getString("mappingResetToken",""),128L*1024*1024,4L*1024*1024*1024,512).fingerprint();
        }catch(Exception ignored){}
        fingerprint=identity;
        if(fingerprint!=null&&!fingerprint.equals(store.getString("identity",null)))store.edit().clear().putString("identity",fingerprint).apply();
    }
    Method resolveUnique(HostDexSearch bridge,String key,org.luckypray.dexkit.query.matchers.MethodMatcher matcher,java.util.function.Predicate<Method> valid)throws ReflectiveOperationException{
        return resolveVerified(bridge,key,matcher,valid,false);
    }
    private Method resolveVerified(HostDexSearch bridge,String key,org.luckypray.dexkit.query.matchers.MethodMatcher matcher,
            java.util.function.Predicate<Method> valid,boolean force)throws ReflectiveOperationException{
        try{
            var result=com.yagay.hook.VerifiedResolution.resolve(force,()->get(key),()->remove(key),method->put(key,method),
                ()->bridge.unique(org.luckypray.dexkit.query.FindMethod.create().matcher(matcher),loader,valid),valid);
            HookDiagnostics.record(4,(result.source()==com.yagay.hook.VerifiedResolution.Source.CACHE?"Mapping cache hit: ":"Mapping resolved: ")+key);
            return result.value();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError error){
            HookDiagnostics.record(5,"Mapping failed: "+key+" ["+error.getClass().getSimpleName()+"]");throw error;
        }
    }
    Method rescanUnique(String key,org.luckypray.dexkit.query.matchers.MethodMatcher matcher,java.util.function.Predicate<Method> valid)throws ReflectiveOperationException {
        try(var bridge=HostDexSearch.open(host)){return resolveVerified(bridge,key,matcher,valid,true);}
    }
    interface DynamicResolver { Method resolve(HostDexSearch bridge) throws ReflectiveOperationException; }
    Method rescan(String key,DynamicResolver resolver)throws ReflectiveOperationException{
        remove(key);
        try(var bridge=HostDexSearch.open(host)){Method found=resolver.resolve(bridge);if(found==null)throw new NoSuchMethodException();found.setAccessible(true);put(key,found);return found;}
    }
    interface GroupResolver { java.util.List<Method> resolve(HostDexSearch bridge) throws ReflectiveOperationException; }
    java.util.List<Method> resolveGroup(HostDexSearch bridge,String key,int max,GroupResolver resolver,
            java.util.function.Predicate<Method> memberValid,java.util.function.Predicate<java.util.List<Method>> groupValid)
            throws ReflectiveOperationException{
        try{
            var result=com.yagay.hook.VerifiedResolution.resolve(false,()->getSet(key,max),()->removeSet(key,max),
                methods->putSet(key,methods,max),()->resolver.resolve(bridge),
                methods->com.yagay.hook.VerifiedGroup.valid(methods,max,memberValid,groupValid));
            HookDiagnostics.record(4,"Mapping group "+result.source()+": "+key+" count="+result.value().size());
            return result.value();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError error){
            removeSet(key,max);
            HookDiagnostics.record(5,"Mapping group rejected: "+key+" ["+error.getClass().getSimpleName()+"]");
            throw error;
        }
    }
    Method rescanGroupMember(String key,int max,java.util.List<Method> original,Method target,GroupResolver resolver,
            java.util.function.Predicate<Method> memberValid,java.util.function.Predicate<java.util.List<Method>> groupValid)
            throws ReflectiveOperationException{
        // Always invalidate the full contract. A repair never publishes a partial or per-member mapping.
        removeSet(key,max);
        try(var bridge=HostDexSearch.open(host)){
            var fresh=resolver.resolve(bridge);
            var selected=com.yagay.hook.VerifiedGroup.sameMember(original,fresh,target,max,memberValid,groupValid);
            HookDiagnostics.record(4,"Mapping group repair verified: "+key+" count="+fresh.size());
            return selected;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError error){
            HookDiagnostics.record(5,"Mapping group repair rejected: "+key+" ["+error.getClass().getSimpleName()+"]");
            throw error;
        }finally{removeSet(key,max);}
    }
    private boolean current(){try{return fingerprint!=null&&fingerprint.equals(store.getString("identity",null));}catch(RuntimeException e){return false;}}
    static String signature(Method m){return com.yagay.hook.MethodIdentity.signature(m);}
    Method get(String key){
        if(!current())return null;
        try{
            String entry=store.getString(key,null);if(entry==null)return null;
            int sep=entry.indexOf('\n');if(sep<=0)throw new IllegalArgumentException();
            Class<?> owner=Class.forName(entry.substring(0,sep),false,loader);
            Method selected=com.yagay.hook.MethodIdentity.findDeclared(owner,entry.substring(sep+1));
            if(selected==null)throw new NoSuchMethodException();selected.setAccessible(true);return selected;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){try{if(current())store.edit().remove(key).apply();}catch(RuntimeException ignored){}return null;}
    }
    void put(String key,Method method){try{if(current())store.edit().putString(key,method.getDeclaringClass().getName()+"\n"+signature(method)).apply();}catch(RuntimeException ignored){}}
    java.util.List<Method> getSet(String key,int max){
        if(!current())return java.util.List.of();
        try{
            int count=store.getInt(key+"-count",0);if(count<1||count>max){removeSet(key,max);return java.util.List.of();}
            var out=new java.util.ArrayList<Method>();for(int i=0;i<count;i++){Method m=get(key+"-"+i);if(m==null||out.contains(m)){removeSet(key,max);return java.util.List.of();}out.add(m);}return java.util.List.copyOf(out);
        }catch(RuntimeException e){removeSet(key,max);return java.util.List.of();}
    }
    void putSet(String key,java.util.List<Method> methods,int max){
        if(!current())return;
        if(!com.yagay.hook.VerifiedGroup.valid(methods,max,m->true,g->true)){removeSet(key,max);return;}
        try{var e=store.edit();for(int i=0;i<max;i++)e.remove(key+"-"+i);for(int i=0;i<methods.size();i++){Method m=methods.get(i);e.putString(key+"-"+i,m.getDeclaringClass().getName()+"\n"+signature(m));}e.putInt(key+"-count",methods.size()).apply();}catch(RuntimeException ignored){}
    }
    void removeSet(String key,int max){try{if(!current())return;var e=store.edit().remove(key+"-count");for(int i=0;i<max;i++)e.remove(key+"-"+i);e.apply();}catch(RuntimeException ignored){}}
    void remove(String key){try{if(current())store.edit().remove(key).apply();}catch(RuntimeException ignored){}}
}

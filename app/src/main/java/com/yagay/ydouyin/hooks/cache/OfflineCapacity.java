package com.yagay.ydouyin;

import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.query.enums.StringMatchType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** Report native has_cache_bytes without accessing, scanning or deleting private files. */
final class OfflineCapacity {
    private static final String OWNER="com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineKevaUtils";
    private static volatile Method reader;
    private static final HookFuse fuse=new HookFuse(3);
    static void install(XposedInterface module,HostDexSearch bridge,ClassLoader loader,MappingCache cache){
        final String key="native-cache-byte-stat-v1";
        try{
            Class<?> owner=Class.forName(OWNER,false,loader);
            Method target=cache==null?null:cache.get(key);
            if(!valid(target,owner)){
                var list=bridge.findMethod(FindMethod.create().matcher(MethodMatcher.create().declaredClass(OWNER).paramCount(0).returnType("long").addUsingString("has_cache_bytes",StringMatchType.Equals)));
                if(list.size()!=1)throw new NoSuchMethodException("nonunique cache byte getter");
                target=list.get(0).getMethodInstance(loader);if(!valid(target,owner))throw new NoSuchMethodException();if(cache!=null)cache.put(key,target);
            }
            target.setAccessible(true);reader=target;
            HookDiagnostics.log(module,Log.INFO,"YDouyin","原生缓存字节统计入口已匹配");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){if(cache!=null)cache.remove(key);HookDiagnostics.log(module,Log.WARN,"YDouyin","原生缓存字节统计入口未匹配",e);}
    }
    private static boolean valid(Method m,Class<?> owner){return m!=null&&m.getDeclaringClass()==owner&&m.getParameterCount()==0&&m.getReturnType()==long.class;}
    static Long bytes(){
        Method m=reader;if(m==null||fuse.open())return null;
        try{
            Object receiver=Modifier.isStatic(m.getModifiers())?null:m.getDeclaringClass().getField("INSTANCE").get(null);
            Object result=m.invoke(receiver);if(!(result instanceof Long value)||value<0)return null;fuse.success();return value;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){if(fuse.failure())HookDiagnostics.record(Log.WARN,"原生缓存字节统计连续失败，进程内停用");return null;}
    }
    static String display(Long bytes){return bytes==null?"当前无法读取":String.format(java.util.Locale.ROOT,"%.2f MiB（%,d 字节）",bytes/1048576.0,bytes);}
}

package com.yagay.ydouyin;

import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/** Stable named model contract; never cache item instances or mutable metadata. */
final class AwemeAdapter {
    private static final ConcurrentHashMap<Class<?>,Method> IDS=new ConcurrentHashMap<>();
    static Method idMethod(Class<?> type)throws NoSuchMethodException{
        var existing=IDS.get(type);if(existing!=null)return existing;
        Method method=type.getMethod("getAid");if(method.getReturnType()!=String.class||java.lang.reflect.Modifier.isStatic(method.getModifiers()))throw new NoSuchMethodException("Aweme ID contract");
        var previous=IDS.putIfAbsent(type,method);return previous==null?method:previous;
    }
    static String id(Object item)throws ReflectiveOperationException{if(item==null)return null;String value=(String)idMethod(item.getClass()).invoke(item);return PlaybackPolicy.validId(value)?value:null;}
    static void clear(){IDS.clear();}
}

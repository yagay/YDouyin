package com.yagay.ydouyin;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.function.Predicate;

/** Named platform/host contracts plus strict structural checks; never choose first ambiguous match. */
final class HostMethods {
    static final String MAIN="com.ss.android.ugc.aweme.main.MainActivity";
    static final String PANEL="com.ss.android.ugc.aweme.feed.panel.BaseListFragmentPanel";
    static Method unique(Class<?> type,Predicate<Method> valid)throws NoSuchMethodException{
        Method target=null;
        for(Method method:type.getDeclaredMethods()){
            if(method.isSynthetic()||method.isBridge()||Modifier.isStatic(method.getModifiers())||!valid.test(method))continue;
            if(target!=null)throw new NoSuchMethodException("ambiguous contract on "+type.getName());
            target=method;
        }
        if(target==null)throw new NoSuchMethodException("missing contract on "+type.getName());
        target.setAccessible(true);return target;
    }
    static Method named(Class<?> type,String name,Class<?> result,Class<?>... params)throws NoSuchMethodException{
        return unique(type,m->m.getName().equals(name)&&m.getReturnType()==result&&Arrays.equals(m.getParameterTypes(),params));
    }
    static Method touch(ClassLoader loader)throws ReflectiveOperationException{
        return named(Class.forName(MAIN,false,loader),"dispatchTouchEvent",boolean.class,android.view.MotionEvent.class);
    }
    static Method playerEvent(Class<?> panel)throws NoSuchMethodException{
        return unique(panel,m->{
            if(!m.getName().equals("onVideoPlayerEvent")||m.getReturnType()!=void.class||m.getParameterCount()!=1)return false;
            try{var payload=m.getParameterTypes()[0];return payload.getMethod("getAwemeId").getReturnType()==String.class&&payload.getMethod("getStatus").getReturnType()==int.class;}
            catch(NoSuchMethodException e){return false;}
        });
    }
}

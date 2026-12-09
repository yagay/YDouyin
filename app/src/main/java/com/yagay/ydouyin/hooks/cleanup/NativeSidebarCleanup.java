package com.yagay.ydouyin;

import android.content.SharedPreferences;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.*;
import java.util.*;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

/** 410401: the sidebar manager creates BaseSideBarCellComponent and checks its
 * abstract zero-argument boolean gate before admitting it to the panel.
 * Discover concrete implementations from live construction rather than hard-code X.* or LJI* names.
 */
final class NativeSidebarCleanup {
    private static final String BASE="com.ss.android.ugc.aweme.sidebar.component.BaseSideBarCellComponent";
    private static final int LIMIT=96;
    static void install(XposedInterface module,ClassLoader loader,SharedPreferences prefs){
        try{
            Class<?> base=Class.forName(BASE,false,loader);
            var constructors=Arrays.stream(base.getDeclaredConstructors()).filter(c->c.getParameterCount()==1).toList();
            if(constructors.size()!=1)throw new NoSuchMethodException("sidebar constructor");
            Constructor<?> ctor=constructors.get(0);Class<?> config=ctor.getParameterTypes()[0];
            Method id=config.getMethod("getBusinessId"),type=config.getMethod("getBusinessType"),home=config.getMethod("isHomeSideBar");
            if(id.getReturnType()!=String.class||type.getReturnType()!=String.class||home.getReturnType()!=boolean.class)throw new NoSuchMethodException("sidebar configuration");
            Method gate=HostMethods.unique(base,m->Modifier.isAbstract(m.getModifiers())&&m.getReturnType()==boolean.class&&m.getParameterCount()==0);
            Method getter=HostMethods.unique(base,m->m.getParameterCount()==0&&m.getReturnType()==config);
            var installed=new HashSet<Method>();
            HookRegistry.install(module,ctor,GuardedHook.wrap("NativeSidebarCleanup-discover",chain->{
                Object result=chain.proceed(),component=chain.getThisObject(),data=chain.getArg(0);
                if(component==null||!config.isInstance(data))return result;
                if(identity(data,id,type,home)==null&&componentIdentity(component,data,home)==null)return result;
                Method target=resolve(component.getClass(),gate.getName(),base);
                synchronized(installed){
                    if(installed.contains(target)||installed.size()>=LIMIT)return result;
                    HookRegistry.contract(module,target,GuardedHook.wrap("NativeSidebarCleanup-visible",call->{
                        Object original=call.proceed();
                        if(!Boolean.TRUE.equals(original)||!base.isInstance(call.getThisObject())||!NativeCleanupDecision.enabled(prefs,Scene.SIDEBAR,Scene.SIDEBAR_COMPONENT))return original;
                        Object state=getter.invoke(call.getThisObject());
                        if(!config.isInstance(state))return original;
                        String componentKey=componentIdentity(call.getThisObject(),state,home);
                        if(componentKey!=null&&NativeCleanupDecision.hide(prefs,Scene.SIDEBAR_COMPONENT,componentKey))return false;
                        String key=identity(state,id,type,home);
                        if(key==null)return original;
                        if(NativeCleanupDecision.hide(prefs,Scene.SIDEBAR,key))return false;
                        return original;
                    }),()->resolve(target.getDeclaringClass(),gate.getName(),base));
                    installed.add(target);
                }
                return result;
            }));
            HookDiagnostics.record(4,"NativeSidebarCleanup structural discovery registered");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(5,"NativeSidebarCleanup unavailable "+e.getClass().getSimpleName());}
    }
    private static String componentIdentity(Object component,Object state,Method home)throws ReflectiveOperationException{
        Object route=home.invoke(state);
        return route instanceof Boolean h?DynamicCleanupRules.key(Scene.SIDEBAR_COMPONENT,(h?"home":"profile")+"|"+component.getClass().getName()):null;
    }
    private static String identity(Object state,Method id,Method type,Method home)throws ReflectiveOperationException{
        Object a=id.invoke(state),b=type.invoke(state),c=home.invoke(state);
        if(!(a instanceof String i)||!(b instanceof String t)||!(c instanceof Boolean h))return null;
        return DynamicCleanupRules.key(Scene.SIDEBAR,(h?"home":"profile")+"|"+i+"|"+t);
    }
    private static Method resolve(Class<?> owner,String name,Class<?> base)throws NoSuchMethodException{
        for(Class<?> c=owner;c!=null&&base.isAssignableFrom(c);c=c.getSuperclass()){
            try{
                Method m=c.getDeclaredMethod(name);
                if(m.getReturnType()!=boolean.class||Modifier.isAbstract(m.getModifiers())||Modifier.isStatic(m.getModifiers()))throw new NoSuchMethodException("nonconcrete gate");
                m.setAccessible(true);return m;
            }catch(NoSuchMethodException absent){if(c==base)throw absent;}
        }
        throw new NoSuchMethodException("sidebar gate");
    }
}

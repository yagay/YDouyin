package io.github.libxposed.api;
import java.lang.reflect.Executable;
import java.util.List;
/** JVM test-only surface modeled on the public API 102 interface. Not packaged in the Android app. */
public interface XposedInterface {
    interface Hooker { Object intercept(Chain chain) throws Throwable; }
    interface Chain {
        Executable getExecutable(); Object getThisObject(); List<Object> getArgs(); Object getArg(int index);
        Object proceed() throws Throwable; Object proceed(Object[] args) throws Throwable;
        Object proceedWith(Object receiver) throws Throwable; Object proceedWith(Object receiver,Object[] args) throws Throwable;
    }
}

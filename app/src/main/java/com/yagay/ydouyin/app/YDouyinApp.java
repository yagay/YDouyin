package com.yagay.ydouyin;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

/** Ordinary app process must start even if the optional service library cannot be linked. */
public final class YDouyinApp extends Application {
    private final Handler main = new Handler(Looper.getMainLooper());
    private SettingsConnection service;
    private Runnable observer;
    private String bridgeFailure;
    private Object bridge;

    @Override public void onCreate() {
        super.onCreate();
        ProcessDiagnostics.init(this);
        DiagnosticEvents.record("APP process start");
        try {
            // Only this optional boundary resolves the framework service client.
            Class<?> type = Class.forName("com.yagay.ydouyin.ServiceBridge", true, getClassLoader());
            bridge = type.getDeclaredConstructor(YDouyinApp.class).newInstance(this);
            type.getDeclaredMethod("start").invoke(bridge);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            Throwable cause = failure instanceof java.lang.reflect.InvocationTargetException && failure.getCause()!=null
                    ? failure.getCause() : failure;
            bridgeFailure = StartupDiagnostics.describe("LSPosed bridge registration", cause);
            DiagnosticEvents.record("APP bridge failure "+cause.getClass().getSimpleName());
        }
    }

    void publish(SettingsConnection connection) {
        main.post(() -> {
            service = connection;
            DiagnosticEvents.record(connection==null?"APP service disconnected":"APP service connected");
            if (connection != null) bridgeFailure = null;
            if (observer != null) observer.run();
        });
    }
    String bridgeFailure() { return bridgeFailure; }
    SettingsConnection service() { return service; }
    void observe(Runnable callback) { observer = callback; }
    void removeObserver(Runnable callback) { if (observer == callback) observer = null; }
}

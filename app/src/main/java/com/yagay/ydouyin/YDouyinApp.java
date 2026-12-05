package com.yagay.ydouyin;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class YDouyinApp extends Application implements XposedServiceHelper.OnServiceListener {
    private final Handler main = new Handler(Looper.getMainLooper());
    private XposedService service;
    private Runnable observer;

    @Override
    public void onCreate() {
        super.onCreate();
        XposedServiceHelper.registerListener(this);
    }

    @Override
    public void onServiceBind(XposedService connection) {
        main.post(() -> {
            service = connection;
            if (observer != null) observer.run();
        });
    }

    @Override
    public void onServiceDied(XposedService connection) {
        main.post(() -> {
            if (service != connection) return;
            service = null;
            if (observer != null) observer.run();
        });
    }

    XposedService service() {
        return service;
    }

    void observe(Runnable callback) {
        observer = callback;
    }

    void removeObserver(Runnable callback) {
        if (observer == callback) observer = null;
    }
}

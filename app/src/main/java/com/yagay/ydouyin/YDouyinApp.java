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
    private String bridgeFailure;

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            XposedServiceHelper.registerListener(this);
        } catch (RuntimeException | LinkageError failure) {
            bridgeFailure = StartupDiagnostics.describe("LSPosed bridge registration", failure);
        }
    }

    @Override
    public void onServiceBind(XposedService connection) {
        main.post(() -> {
            service = connection;
            bridgeFailure = null;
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

    String bridgeFailure() { return bridgeFailure; }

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

package com.yagay.ydouyin;

import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

/** Optional LSPosed service adapter; never referenced by launcher signatures. */
final class ServiceBridge implements XposedServiceHelper.OnServiceListener {
    private final YDouyinApp app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final com.yagay.hook.IdentitySlot<XposedService> service=new com.yagay.hook.IdentitySlot<>();
    ServiceBridge(YDouyinApp app) { this.app = app; }
    void start() { XposedServiceHelper.registerListener(this); }
    @Override public void onServiceBind(XposedService connection) {
        main.post(() -> {
            service.replace(connection);
            app.publish(new SettingsConnection() {
                @Override public int apiVersion() { return connection.getApiVersion(); }
                @Override public SharedPreferences preferences(String group) { return connection.getRemotePreferences(group); }
                @Override public String frameworkName() { return connection.getFrameworkName(); }
                @Override public boolean hasScope(String name) { return connection.getScope().contains(name); }
            });
        });
    }
    @Override public void onServiceDied(XposedService connection) {
        main.post(() -> {
            if (!service.finish(connection)) return;
            app.publish(null);
        });
    }
}

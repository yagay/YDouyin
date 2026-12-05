package com.yagay.ydouyin;

import android.content.SharedPreferences;

/** The launcher sees only Android SDK and module-owned types. */
interface SettingsConnection {
    int apiVersion();
    SharedPreferences preferences(String group);
    String frameworkName();
    boolean hasScope(String packageName);
}

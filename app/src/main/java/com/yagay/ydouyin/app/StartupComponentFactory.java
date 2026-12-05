package com.yagay.ydouyin;

import android.app.Activity;
import android.app.AppComponentFactory;
import android.content.Intent;

/** Recover before Activity.onCreate when the settings class cannot be verified or instantiated. */
public final class StartupComponentFactory extends AppComponentFactory {
    @Override public Activity instantiateActivity(ClassLoader cl, String className, Intent intent)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        try {
            return super.instantiateActivity(cl, className, intent);
        } catch (LinkageError | ClassNotFoundException | InstantiationException | IllegalAccessException failure) {
            if (!"com.yagay.ydouyin.SettingsActivity".equals(className) && !"com.yagay.ydouyin.PanelSettingsActivity".equals(className)) throw failure;
            StartupRecoveryActivity recovery = new StartupRecoveryActivity();
            recovery.setReport(StartupDiagnostics.describe("SettingsActivity instantiation", failure));
            return recovery;
        }
    }
}

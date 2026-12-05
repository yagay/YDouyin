package com.yagay.ydouyin;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Looper;

/** Only module-created host dialogs are owned; original Douyin dialogs remain untouched. */
final class ManagedDialog extends AlertDialog.Builder {
    ManagedDialog(Activity owner){super(owner);}
    @Override public AlertDialog create(){
        if(Looper.myLooper()!=Looper.getMainLooper()||!HostResources.active())throw new IllegalStateException("host dialog owner inactive");
        AlertDialog dialog=super.create();HostResources.dialog(dialog);return dialog;
    }
}

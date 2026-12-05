package com.yagay.ydouyin;

import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;

/** Module-process compact surface; no exported preference writer or host resource mutation. */
public final class PanelSettingsActivity extends SettingsActivity {
    @Override boolean panelMode(){return true;}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        // Floating-window sizing is optional; platform differences must not crash settings.
        try{
            var bounds=getWindowManager().getCurrentWindowMetrics().getBounds();
            getWindow().setGravity(Gravity.BOTTOM);
            getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT,Math.max(1,com.yagay.common.PanelGeometry.height(bounds.height(),panelHeight(),1,false)));
            getWindow().setDimAmount(.22f);
        }catch(RuntimeException|LinkageError failure){
            android.util.Log.w("YDouyinUi","Compact panel geometry unavailable; use platform dialog size",failure);
        }
    }
}

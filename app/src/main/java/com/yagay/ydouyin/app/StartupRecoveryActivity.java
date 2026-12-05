package com.yagay.ydouyin;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.*;

/** No dependency on the normal settings screen or any hook/service class. */
public final class StartupRecoveryActivity extends Activity {
    private String report;
    void setReport(String value) { report = value; }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (report == null) report = "YDouyin startup recovery: no captured exception";
        var scroll = new ScrollView(this);
        var panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(20*getResources().getDisplayMetrics().density);
        panel.setPadding(pad,pad,pad,pad);
        var title = new TextView(this); title.setText("YDouyin 设置加载失败"); title.setTextSize(24); panel.addView(title);
        var detail = new TextView(this); detail.setText(report); detail.setTextIsSelectable(true); panel.addView(detail);
        var share = new Button(this); share.setText("分享启动诊断");
        share.setOnClickListener(v -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,report),"YDouyin 启动诊断")));
        panel.addView(share);
        var retry = new Button(this); retry.setText("重试"); retry.setOnClickListener(v -> recreate()); panel.addView(retry);
        scroll.addView(panel); setContentView(scroll);
    }
}

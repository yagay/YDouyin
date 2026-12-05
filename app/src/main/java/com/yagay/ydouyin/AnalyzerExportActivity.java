package com.yagay.ydouyin;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;

/** Cross-package handoff of bounded text. Intent input is untrusted, never interpreted as commands. */
public final class AnalyzerExportActivity extends Activity {
    static final String EXTRA="com.yagay.ydouyin.ANALYZER_REPORT";
    private String report;
    @Override public void onCreate(Bundle state){super.onCreate(state);
        try{report=getIntent().getStringExtra(EXTRA);}catch(RuntimeException e){finish();return;}
        if(report==null||report.isEmpty()||report.length()>AnalyzerTrace.MAX_REPORT||!report.contains("YDouyin Runtime Analyzer v1")){finish();return;}
        var panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);int pad=(int)(16*getResources().getDisplayMetrics().density);panel.setPadding(pad,pad,pad,pad);
        var title=new TextView(this);title.setText("YDouyin 原生分析报告 · 检查后保存\n报告仅保存在你选择的位置，不自动上传。请确认内容后再分享。\n");panel.addView(title);
        var save=new Button(this);save.setText("保存诊断 ZIP");save.setOnClickListener(v->{try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE,"YDouyin-runtime-analysis.zip"),41);}catch(RuntimeException e){Toast.makeText(this,"无法打开文件选择器",Toast.LENGTH_LONG).show();}});panel.addView(save);
        var scroll=new ScrollView(this);var text=new TextView(this);text.setTextIsSelectable(true);text.setText(report);scroll.addView(text);panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(panel);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=41||result!=RESULT_OK||data==null||data.getData()==null||report==null)return;
        try(var out=getContentResolver().openOutputStream(data.getData(),"w")){
            if(out==null)throw new java.io.IOException("no output");try(var zip=new ZipOutputStream(out)){zip.putNextEntry(new ZipEntry("runtime-analysis.txt"));zip.write(report.getBytes(StandardCharsets.UTF_8));zip.closeEntry();}
            Toast.makeText(this,"已保存诊断 ZIP",Toast.LENGTH_LONG).show();
        }catch(java.io.IOException|RuntimeException e){Toast.makeText(this,"保存失败，请重新选择文件",Toast.LENGTH_LONG).show();}
    }
}

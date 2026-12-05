package com.yagay.ydouyin;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.os.ParcelFileDescriptor;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.widget.TextView;
import java.net.URI;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.Executors;

/** Explicit upload of an already completed local download to a user-specified HTTPS WebDAV directory. */
final class WebDavUpload {
    private static final java.util.concurrent.ExecutorService IO=MediaTasks.transfer();
    static void prompt(Activity a,DownloadManager dm,long id,String filename) {
        var container=new LinearLayout(a);container.setOrientation(LinearLayout.VERTICAL);int pad=(int)(20*a.getResources().getDisplayMetrics().density);container.setPadding(pad,0,pad,0);
        var note=new TextView(a);note.setText("将已下载的文件上传至你指定的 HTTPS WebDAV 目录。凭据仅用于本次请求，不保存；可记住最近 10 个目录地址。不会自动覆盖同名文件。");container.addView(note);
        var address=field(a,container,"HTTPS 目录地址，例如 https://nas.example/dav/",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        var history=a.getSharedPreferences("ydouyin_webdav",Activity.MODE_PRIVATE);
        var entries=readHistory(history);
        address.setText(entries.isEmpty()?"":entries.get(0));
        if(!entries.isEmpty()){
            var select=new android.widget.Button(a);select.setText("选择历史目录");container.addView(select);
            select.setOnClickListener(v->new ManagedDialog(a).setTitle("WebDAV 历史目录").setItems(entries.toArray(new String[0]),(d,i)->address.setText(entries.get(i))).setNegativeButton("取消",null).show());
            var clear=new android.widget.Button(a);clear.setText("清除目录历史");container.addView(clear);
            clear.setOnClickListener(v->new ManagedDialog(a).setMessage("清除全部已记住的目录地址？").setNegativeButton("取消",null).setPositiveButton("清除",(d,w)->{history.edit().clear().apply();entries.clear();address.setText("");select.setEnabled(false);clear.setEnabled(false);}).show());
        }
        var remember=new android.widget.CheckBox(a);remember.setText("将本次目录加入历史（不保存凭据）");remember.setChecked(!entries.isEmpty());container.addView(remember);
        var user=field(a,container,"用户名（可选）",InputType.TYPE_CLASS_TEXT);
        var password=field(a,container,"密码（可选）",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        var dialog=new ManagedDialog(a).setTitle("上传到 WebDAV").setView(container).setNegativeButton("取消",null).setNeutralButton("测试连接",null).setPositiveButton("确认上传",null).create();
        dialog.setOnShowListener(d->{
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
                final URI directory;
                try{directory=WebDavTarget.directory(address.getText().toString().trim());}catch(IllegalArgumentException e){address.setError("请输入有效 HTTPS WebDAV 目录");return;}
                String username=user.getText().toString(),secret=password.getText().toString();
                if(!validUser(username)){user.setError("用户名不能包含冒号或换行");return;}
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
                MediaTasks.submit(a,IO,()->{String message;try{int code=test(directory,username,secret);message=code>=200&&code<300?"连接成功（OPTIONS；不代表可写入）":"连接测试 HTTP "+code;}catch(Exception e){message="连接测试失败："+e.getClass().getSimpleName();}String result=message;HostResources.post(()->{if(dialog.isShowing())dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);Toast.makeText(a.getApplicationContext(),result,Toast.LENGTH_LONG).show();});},()->dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true));
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            final URI target;
            try{target=WebDavTarget.destination(address.getText().toString().trim(),filename);}catch(IllegalArgumentException e){address.setError("请输入有效 HTTPS WebDAV 目录");return;}
            String username=user.getText().toString(),secret=password.getText().toString();
            if(!validUser(username)){user.setError("用户名不能包含冒号或换行");return;}
            if(remember.isChecked()){
                var updated=WebDavHistory.remember(readHistory(history),address.getText().toString().trim());
                history.edit().remove("directory").putString("directories",new org.json.JSONArray(updated).toString()).apply();
            }
            password.setText("");dialog.dismiss();
            Toast.makeText(a,"已提交 WebDAV 上传任务",Toast.LENGTH_SHORT).show();
            MediaTasks.submit(a,IO,()->{
                String result;
                try{int code=upload(dm,id,target,username,secret);if(code>=200&&code<300)MediaTasks.success();else MediaTasks.error();result=code>=200&&code<300?"WebDAV 上传成功":code==412?"目标文件已存在，未覆盖":"WebDAV 返回 HTTP "+code;}
                catch(Exception e){MediaTasks.error();result="WebDAV 上传失败："+e.getClass().getSimpleName();}
                String message=result;
                HookDiagnostics.record(android.util.Log.INFO,message);
                HostResources.post(()->Toast.makeText(a.getApplicationContext(),message,Toast.LENGTH_LONG).show());
            });
        });});dialog.show();
    }
    private static java.util.ArrayList<String> readHistory(android.content.SharedPreferences prefs){
        var values=new java.util.ArrayList<String>();
        try{var items=new org.json.JSONArray(prefs.getString("directories","[]"));for(int i=0;i<Math.min(items.length(),10);i++)values.add(items.optString(i,""));}catch(org.json.JSONException ignored){}
        String old=prefs.getString("directory","");if(!old.isEmpty())values.add(old);
        return new java.util.ArrayList<>(WebDavHistory.normalize(values));
    }
    private static boolean validUser(String username){return !username.contains(":")&&!username.contains("\n")&&!username.contains("\r");}
    private static int test(URI directory,String username,String password)throws Exception{
        HttpURLConnection conn=(HttpURLConnection)directory.toURL().openConnection();
        conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(10000);conn.setReadTimeout(10000);conn.setRequestMethod("OPTIONS");
        if(!username.isEmpty()||!password.isEmpty())conn.setRequestProperty("Authorization","Basic "+Base64.getEncoder().encodeToString((username+":"+password).getBytes(StandardCharsets.UTF_8)));
        try{return conn.getResponseCode();}finally{conn.disconnect();}
    }
    private static EditText field(Activity a,LinearLayout parent,String hint,int type){var input=new EditText(a);input.setSingleLine(true);input.setHint(hint);input.setInputType(type);parent.addView(input,-1,-2);return input;}
    private static int upload(DownloadManager dm,long id,URI target,String username,String password)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL(target.toASCIIString()).openConnection();
        connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(15_000);connection.setReadTimeout(60_000);connection.setRequestMethod("PUT");connection.setDoOutput(true);connection.setRequestProperty("If-None-Match","*");connection.setRequestProperty("Content-Type","application/octet-stream");
        if(!username.isEmpty()||!password.isEmpty())connection.setRequestProperty("Authorization","Basic "+Base64.getEncoder().encodeToString((username+":"+password).getBytes(StandardCharsets.UTF_8)));
        try(ParcelFileDescriptor fd=dm.openDownloadedFile(id)){
            long size=fd.getStatSize();if(size<0)throw new java.io.IOException("Unknown size");connection.setFixedLengthStreamingMode(size);
            try(var in=new ParcelFileDescriptor.AutoCloseInputStream(ParcelFileDescriptor.dup(fd.getFileDescriptor()));var out=connection.getOutputStream()){byte[] buffer=new byte[65536];long sent=0;MediaTasks.progress(0,size,"B");for(int n;(n=in.read(buffer))!=-1;){out.write(buffer,0,n);sent+=n;MediaTasks.progress(sent,size,"B");}}
            return connection.getResponseCode();
        }finally{connection.disconnect();}
    }
}

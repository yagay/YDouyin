package com.yagay.ydouyin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.EditText;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;

/** Opt-in, bounded local history. No network, account or media URL storage. */
final class WatchHistory {
    private record Entry(String id,String title,long last,long position,long duration){}
    static synchronized boolean contains(Context c,String id){return WatchHistoryStore.contains(c,id);}
    static synchronized void record(Context c,String id,String title,long ms,long duration){WatchHistoryStore.record(c,id,title,ms,duration);}
    private static synchronized ArrayList<Entry> snapshot(Context c){var result=new ArrayList<Entry>();var rows=WatchHistoryStore.snapshot(c);if(rows==null)return null;for(var row:rows)result.add(new Entry(row.id(),row.title(),row.last(),row.position(),row.duration()));return result;}
    static void show(Activity a){show(a,"");}
    private static void show(Activity a,String q){var all=snapshot(a);if(all==null){Toast.makeText(a,"历史数据库读取失败，原记录未清除",Toast.LENGTH_LONG).show();return;}String key=q.trim().toLowerCase(Locale.ROOT);var shown=new ArrayList<Entry>();for(Entry e:all)if(e.id.contains(key)||e.title.toLowerCase(Locale.ROOT).contains(key))shown.add(e);long today=java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();long count=all.stream().filter(e->e.last>=today).count();var b=new ManagedDialog(a).setTitle("观看历史 · "+shown.size()+" / "+all.size()+"\n今日记录作品 "+count).setNegativeButton("关闭",null).setNeutralButton("清空",(d,w)->new ManagedDialog(a).setMessage("删除全部本地观看历史？不会修改抖音历史。").setNegativeButton("取消",null).setPositiveButton("删除",(x,y)->{if(WatchHistoryStore.delete(a,null))show(a,"");else Toast.makeText(a,"历史清空失败",Toast.LENGTH_SHORT).show();}).show()).setPositiveButton("搜索",(d,w)->{EditText input=new EditText(a);input.setSingleLine(true);input.setText(q);new ManagedDialog(a).setTitle("搜索观看历史").setView(input).setNegativeButton("取消",null).setPositiveButton("搜索",(x,y)->show(a,input.getText().toString())).show();});if(shown.isEmpty())b.setMessage("暂无匹配记录。开启观看历史后才会记录。");else b.setItems(shown.stream().map(e->(e.title.isEmpty()?e.id:e.title)+"\n"+java.time.Instant.ofEpochMilli(e.last).atZone(java.time.ZoneId.systemDefault()).toLocalDate()+" · "+e.position/1000+" / "+e.duration/1000+" 秒").toArray(String[]::new),(d,i)->{Entry e=shown.get(i);new ManagedDialog(a).setTitle(e.title.isEmpty()?e.id:e.title).setItems(new String[]{"打开作品","删除记录"},(x,k)->{if(k==0){try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("snssdk1128://aweme/detail/"+e.id)).setPackage(Options.TARGET));}catch(RuntimeException failure){Toast.makeText(a,"无法打开作品",Toast.LENGTH_SHORT).show();}}else{if(WatchHistoryStore.delete(a,e.id))show(a,q);else Toast.makeText(a,"历史删除失败",Toast.LENGTH_SHORT).show();}}).setNegativeButton("关闭",null).show();});b.show();}
}

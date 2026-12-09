package com.yagay.ydouyin;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import org.json.JSONArray;

/** Module-owned indexed local history; migrate legacy JSON once in a single transaction. */
final class WatchHistoryStore {
    static final int MAX=1000;
    record Row(String id,String title,long last,long position,long duration){}
    private static long lastError;
    private static void error(RuntimeException e){long now=android.os.SystemClock.elapsedRealtime();if(lastError==0||now-lastError>=30000){lastError=now;HookDiagnostics.record(5,"观看历史数据库失败: "+e.getClass().getSimpleName());}}
    private static SQLiteDatabase db(Context context){
        var d=LocalDataStore.db(context);
        LocalDataStore.migrate(d,"watch-v1",x->{
            var legacy=context.getSharedPreferences("ydouyin_watch_history",Context.MODE_PRIVATE);
            var rows=new JSONArray(legacy.getString("entries","[]"));
            for(int i=0;i<Math.min(MAX,rows.length());i++){var o=rows.optJSONObject(i);if(o==null)continue;String id=o.optString("id");if(!PlaybackPolicy.validId(id))continue;
                x.replaceOrThrow("watch",null,values(new Row(id,o.optString("title"),o.optLong("last"),o.optLong("position"),o.optLong("duration"))));}
        });LocalDataStore.discardLegacy(context,"ydouyin_watch_history","entries");return d;
    }
    private static ContentValues values(Row row){var v=new ContentValues();v.put("id",row.id());v.put("title",row.title());v.put("last",row.last());v.put("position",row.position());v.put("duration",row.duration());return v;}
    static boolean contains(Context context,String id){synchronized(LocalDataStore.class){if(!HostResources.active()||!PlaybackPolicy.validId(id))return false;try(var c=db(context).rawQuery("SELECT 1 FROM watch WHERE id=?",new String[]{id})){return c.moveToFirst();}catch(RuntimeException e){error(e);return false;}}}
    static java.util.Set<String> ids(Context context){synchronized(LocalDataStore.class){
        if(!HostResources.active())return java.util.Set.of();var result=new java.util.HashSet<String>();
        try(var c=db(context).rawQuery("SELECT id FROM watch ORDER BY last DESC,id LIMIT "+MAX,null)){while(c.moveToNext())result.add(c.getString(0));return java.util.Set.copyOf(result);}catch(RuntimeException e){error(e);return java.util.Set.of();}
    }}
    static void record(Context context,String id,String title,long ms,long duration){synchronized(LocalDataStore.class){
        if(!HostResources.active()||!PlaybackPolicy.validId(id)||duration<=0||ms<Math.min(3000,duration/2)||ms>duration)return;
        try{var d=db(context);long now=System.currentTimeMillis();try(var cursor=d.rawQuery("SELECT last FROM watch WHERE id=?",new String[]{id})){if(cursor.moveToFirst()){long age=now-cursor.getLong(0);if(age>=0&&age<15000)return;}}
            String name=title==null?"":title.trim();var row=new Row(id,name.substring(0,Math.min(160,name.length())),now,ms,duration);
            d.beginTransaction();try{d.replaceOrThrow("watch",null,values(row));d.execSQL("DELETE FROM watch WHERE id IN (SELECT id FROM watch ORDER BY last DESC,id LIMIT -1 OFFSET "+MAX+")");d.setTransactionSuccessful();}finally{d.endTransaction();}
        }catch(RuntimeException e){error(e);}
    }}
    static ArrayList<Row> snapshot(Context context){synchronized(LocalDataStore.class){var rows=new ArrayList<Row>();if(!HostResources.active())return rows;try(var c=db(context).rawQuery("SELECT id,title,last,position,duration FROM watch ORDER BY last DESC,id LIMIT "+MAX,null)){while(c.moveToNext())rows.add(new Row(c.getString(0),c.getString(1),c.getLong(2),c.getLong(3),c.getLong(4)));}catch(RuntimeException e){error(e);return null;}return rows;}}
    static boolean delete(Context context,String id){synchronized(LocalDataStore.class){if(!HostResources.active())return false;try{db(context).delete("watch",id==null?null:"id=?",id==null?null:new String[]{id});return true;}catch(RuntimeException e){error(e);return false;}}}
}

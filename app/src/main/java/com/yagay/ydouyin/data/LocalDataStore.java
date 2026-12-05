package com.yagay.ydouyin;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

/** Single process-local owner for the module's structured records. Never opens a host database. */
final class LocalDataStore {
    static final int DOWNLOAD_MAX=300, BOOKMARK_MAX=100, PROGRESS_MAX=500;
    record Bookmark(String id,String title){}
    record Progress(String id,long position,long duration){}
    private static SQLiteOpenHelper helper;
    private static final java.util.HashSet<String> migrated=new java.util.HashSet<>();
    private static final String WATCH="CREATE TABLE watch(id TEXT PRIMARY KEY NOT NULL,title TEXT NOT NULL,last INTEGER NOT NULL,position INTEGER NOT NULL,duration INTEGER NOT NULL)";
    private static final String INDEX="CREATE INDEX watch_recent ON watch(last DESC,id)";
    private static void createV2(SQLiteDatabase d){
        d.execSQL("CREATE TABLE download_record(seq INTEGER PRIMARY KEY AUTOINCREMENT,id INTEGER NOT NULL UNIQUE)");
        d.execSQL("CREATE TABLE bookmark(seq INTEGER PRIMARY KEY AUTOINCREMENT,id TEXT NOT NULL UNIQUE,title TEXT NOT NULL)");
        d.execSQL("CREATE TABLE progress(id TEXT PRIMARY KEY NOT NULL,position INTEGER NOT NULL,duration INTEGER NOT NULL)");
    }
    private static final String MEDIA_JOURNAL="CREATE TABLE media_journal(id TEXT PRIMARY KEY NOT NULL,kind TEXT NOT NULL,first_id INTEGER NOT NULL,second_id INTEGER NOT NULL,state TEXT NOT NULL,updated INTEGER NOT NULL)";
    private static void createV3(SQLiteDatabase d){d.execSQL(MEDIA_JOURNAL);}
    record MediaRecord(String id,LocalMediaRequest request,String state,long updated){}
    static synchronized void addMediaRecord(Context c,String id,LocalMediaRequest request){
        var d=db(c);var v=new ContentValues();v.put("id",id);v.put("kind",request.kind());v.put("first_id",request.first());v.put("second_id",request.second());v.put("state","QUEUED");v.put("updated",System.currentTimeMillis());d.beginTransaction();try{try(var count=d.rawQuery("SELECT COUNT(*) FROM media_journal WHERE state IN ('QUEUED','RUNNING')",null)){if(!count.moveToFirst()||count.getLong(0)>=256)throw new IllegalStateException("too many unresolved tasks");}d.insertOrThrow("media_journal",null,v);trimMedia(d);d.setTransactionSuccessful();}finally{d.endTransaction();}
    }
    private static void trimMedia(SQLiteDatabase d){d.execSQL("DELETE FROM media_journal WHERE id IN (SELECT id FROM media_journal WHERE state NOT IN ('QUEUED','RUNNING') ORDER BY updated DESC,id DESC LIMIT -1 OFFSET 100)");}
    static synchronized void updateMediaRecord(Context c,String id,String state){var d=db(c);var v=new ContentValues();v.put("state",state);v.put("updated",System.currentTimeMillis());d.update("media_journal",v,"id=?",new String[]{id});trimMedia(d);}
    static synchronized ArrayList<MediaRecord> mediaRecords(Context c){var rows=new ArrayList<MediaRecord>();try(var q=db(c).rawQuery("SELECT id,kind,first_id,second_id,state,updated FROM media_journal ORDER BY updated DESC,id DESC",null)){while(q.moveToNext()){try{rows.add(new MediaRecord(q.getString(0),new LocalMediaRequest(q.getString(1),q.getLong(2),q.getLong(3)),q.getString(4),q.getLong(5)));}catch(IllegalArgumentException ignored){}}}return rows;}
    static synchronized void deleteMediaRecord(Context c,String id){db(c).delete("media_journal","id=?",new String[]{id});}
    // All consumers synchronize on this class, including the existing watch-history facade.
    static SQLiteDatabase db(Context context){
        if(!Thread.holdsLock(LocalDataStore.class))throw new IllegalStateException("database lock required");
        if(!HostResources.active())throw new IllegalStateException("module stopped");
        if(helper==null){
            helper=new SQLiteOpenHelper(context.getApplicationContext(),"ydouyin_history.db",null,3){
                public void onCreate(SQLiteDatabase d){d.execSQL(WATCH);d.execSQL(INDEX);d.execSQL("CREATE TABLE migration(name TEXT PRIMARY KEY NOT NULL)");createV2(d);createV3(d);}
                public void onUpgrade(SQLiteDatabase d,int from,int to){if(to!=3||from<1||from>=3)throw new IllegalStateException("Unsupported database version");if(from==1)createV2(d);createV3(d);}
            };
            HostResources.own("data/local-records",LocalDataStore::close);
        }
        if(helper==null||!HostResources.active())throw new IllegalStateException("module stopped during database initialization");
        return helper.getWritableDatabase();
    }
    interface Migration {void importRows(SQLiteDatabase db)throws JSONException;}
    static void migrate(SQLiteDatabase d,String key,Migration importer){
        if(migrated.contains(key))return;
        d.beginTransaction();
        try{
            boolean done;try(var c=d.rawQuery("SELECT 1 FROM migration WHERE name=?",new String[]{key})){done=c.moveToFirst();}
            if(!done){importer.importRows(d);d.execSQL("INSERT INTO migration(name) VALUES (?)",new Object[]{key});}
            d.setTransactionSuccessful();
        }catch(JSONException e){throw new IllegalStateException("legacy records unreadable: "+key,e);}finally{d.endTransaction();}
        migrated.add(key);
    }
    static void discardLegacy(Context c,String name,String key){
        try{var old=c.getSharedPreferences(name,Context.MODE_PRIVATE);if(old.contains(key)&&!old.edit().remove(key).commit())HookDiagnostics.record(5,"旧记录迁移副本清理失败: "+name);}
        catch(RuntimeException e){HookDiagnostics.record(5,"旧记录迁移副本清理失败: "+name);}
    }
    private static SQLiteDatabase downloads(Context c){var d=db(c);migrate(d,"download-v2",x->{
        var raw=new JSONArray(c.getSharedPreferences("ydouyin_download_history",Context.MODE_PRIVATE).getString("ids","[]"));
        var ids=new java.util.LinkedHashSet<Long>();for(int i=0;i<Math.min(DOWNLOAD_MAX,raw.length());i++){long id=raw.optLong(i,-1);if(id>0)ids.add(id);}
        var rows=new ArrayList<>(ids);for(int i=rows.size()-1;i>=0;i--)putDownload(x,rows.get(i));
    });discardLegacy(c,"ydouyin_download_history","ids");return d;}
    private static void putDownload(SQLiteDatabase d,long id){var v=new ContentValues();v.put("id",id);d.replaceOrThrow("download_record",null,v);}
    static synchronized ArrayList<Long> downloadIds(Context c){var rows=new ArrayList<Long>();try(var q=downloads(c).rawQuery("SELECT id FROM download_record ORDER BY seq DESC LIMIT "+DOWNLOAD_MAX,null)){while(q.moveToNext())rows.add(q.getLong(0));}return rows;}
    static synchronized void recordDownload(Context c,long id){if(id<=0)throw new IllegalArgumentException("download id");var d=downloads(c);d.beginTransaction();try{putDownload(d,id);d.execSQL("DELETE FROM download_record WHERE seq IN (SELECT seq FROM download_record ORDER BY seq DESC LIMIT -1 OFFSET "+DOWNLOAD_MAX+")");d.setTransactionSuccessful();}finally{d.endTransaction();}}
    static synchronized void forgetDownload(Context c,long id){downloads(c).delete("download_record","id=?",new String[]{Long.toString(id)});}
    private static SQLiteDatabase bookmarks(Context c){var d=db(c);migrate(d,"bookmark-v2",x->{
        var raw=new JSONArray(c.getSharedPreferences("ydouyin_playback_bookmarks",Context.MODE_PRIVATE).getString("content","[]"));
        var rows=new java.util.LinkedHashMap<String,String>();for(int i=0;i<Math.min(BOOKMARK_MAX,raw.length());i++){var o=raw.optJSONObject(i);if(o==null)continue;String id=o.optString("id");if(PlaybackPolicy.validId(id))rows.putIfAbsent(id,o.optString("title"));}
        var entries=new ArrayList<>(rows.entrySet());for(int i=entries.size()-1;i>=0;i--){var e=entries.get(i);putBookmark(x,e.getKey(),e.getValue());}
    });discardLegacy(c,"ydouyin_playback_bookmarks","content");return d;}
    private static void putBookmark(SQLiteDatabase d,String id,String title){var v=new ContentValues();v.put("id",id);v.put("title",title);d.replaceOrThrow("bookmark",null,v);}
    static synchronized ArrayList<Bookmark> bookmarksList(Context c){var rows=new ArrayList<Bookmark>();try(var q=bookmarks(c).rawQuery("SELECT id,title FROM bookmark ORDER BY seq DESC LIMIT "+BOOKMARK_MAX,null)){while(q.moveToNext())rows.add(new Bookmark(q.getString(0),q.getString(1)));}return rows;}
    static synchronized void putBookmark(Context c,String id,String title){if(!PlaybackPolicy.validId(id))throw new IllegalArgumentException("work id");var d=bookmarks(c);d.beginTransaction();try{putBookmark(d,id,title);d.execSQL("DELETE FROM bookmark WHERE seq IN (SELECT seq FROM bookmark ORDER BY seq DESC LIMIT -1 OFFSET "+BOOKMARK_MAX+")");d.setTransactionSuccessful();}finally{d.endTransaction();}}
    static synchronized void deleteBookmark(Context c,String id){bookmarks(c).delete("bookmark","id=?",new String[]{id});}
    private static SQLiteDatabase progress(Context c){var d=db(c);migrate(d,"progress-v2",x->{
        var raw=new JSONObject(c.getSharedPreferences("ydouyin_progress_bookmarks",Context.MODE_PRIVATE).getString("entries","{}"));
        var keys=raw.keys();int count=0;while(keys.hasNext()&&count<PROGRESS_MAX){String id=keys.next();var o=raw.optJSONObject(id);if(o==null)continue;long ms=o.optLong("position",-1),total=o.optLong("duration",-1);if(validProgress(id,ms,total)){putProgress(x,id,ms,total);count++;}}
    });discardLegacy(c,"ydouyin_progress_bookmarks","entries");return d;}
    private static boolean validProgress(String id,long ms,long total){return PlaybackPolicy.validId(id)&&total>0&&ms>=0&&ms<=total;}
    private static void putProgress(SQLiteDatabase d,String id,long ms,long total){var v=new ContentValues();v.put("id",id);v.put("position",ms);v.put("duration",total);d.replaceOrThrow("progress",null,v);}
    static synchronized Progress getProgress(Context c,String id){try(var q=progress(c).rawQuery("SELECT position,duration FROM progress WHERE id=?",new String[]{id})){return q.moveToFirst()?new Progress(id,q.getLong(0),q.getLong(1)):null;}}
    static synchronized ArrayList<Progress> progressList(Context c){var rows=new ArrayList<Progress>();try(var q=progress(c).rawQuery("SELECT id,position,duration FROM progress ORDER BY id LIMIT "+PROGRESS_MAX,null)){while(q.moveToNext())rows.add(new Progress(q.getString(0),q.getLong(1),q.getLong(2)));}return rows;}
    static synchronized boolean saveProgress(Context c,String id,long ms,long total){if(!validProgress(id,ms,total))throw new IllegalArgumentException("progress");var d=progress(c);d.beginTransaction();try{
        boolean exists;try(var q=d.rawQuery("SELECT 1 FROM progress WHERE id=?",new String[]{id})){exists=q.moveToFirst();}
        if(!exists){try(var q=d.rawQuery("SELECT COUNT(*) FROM progress",null)){if(!q.moveToFirst()||q.getLong(0)>=PROGRESS_MAX)return false;}}
        putProgress(d,id,ms,total);d.setTransactionSuccessful();return true;
    }finally{d.endTransaction();}}
    static synchronized void deleteProgress(Context c,String id){progress(c).delete("progress","id=?",new String[]{id});}
    private static synchronized void close(){if(helper!=null){helper.close();helper=null;}migrated.clear();}
}

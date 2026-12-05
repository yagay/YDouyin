package com.yagay.ydouyin;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.widget.Toast;
import java.util.ArrayList;

/** Local, bounded task ledger. Only queries tasks this module enqueued. */
final class DownloadHistory {
    private static volatile SharedPreferences options;
    static void bind(SharedPreferences prefs){options=prefs;}
    static DownloadManager.Request networkPolicy(DownloadManager.Request request,SharedPreferences prefs){if(prefs!=null&&SettingsRegistry.flag(prefs,"downloadWifiOnly"))request.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI);return request;}
    /** Exact current URL equality only, not a guessed equivalence between signed URLs. */
    static java.util.Set<String> existingAddresses(Context context,DownloadManager manager){var addresses=new java.util.HashSet<String>();java.util.List<Long> ids;try{ids=ids(context);}catch(RuntimeException e){HookDiagnostics.record(5,"下载记录不可读，无法去重");return addresses;}if(ids.isEmpty()||manager==null)return addresses;
        try(Cursor c=manager.query(new DownloadManager.Query().setFilterById(ids.stream().mapToLong(Long::longValue).toArray()))){if(c!=null)while(c.moveToNext()){int status=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));if(status==DownloadManager.STATUS_FAILED)continue;long id=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));if(status==DownloadManager.STATUS_SUCCESSFUL){try(var fd=manager.openDownloadedFile(id)){if(fd==null)continue;}catch(java.io.IOException|RuntimeException e){continue;}}String url=c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI));if(url!=null)addresses.add(url);}}catch(RuntimeException e){HookDiagnostics.record(5,"下载去重查询不可用");}return addresses;}
    private static final java.util.concurrent.ExecutorService RETRIES=MediaTasks.retry();
    private static ArrayList<Long> ids(Context c) {return LocalDataStore.downloadIds(c);}
    static void record(Context c,long id) {try{LocalDataStore.recordDownload(c,id);}catch(RuntimeException e){HookDiagnostics.record(5,"下载已提交但本地记录写入失败: "+e.getClass().getSimpleName());}}
    private record Task(long id,String title,int status,long bytes,long total) {
        String label(){String state=switch(status){case DownloadManager.STATUS_PENDING->"等待";case DownloadManager.STATUS_RUNNING->"下载中";case DownloadManager.STATUS_PAUSED->"暂停";case DownloadManager.STATUS_SUCCESSFUL->"已完成";case DownloadManager.STATUS_FAILED->"失败";default->"未知";};return title+"\n"+state+" · "+LocalMediaFilter.size(bytes)+(total>0?" · "+Math.min(100,Math.round(100.0*bytes/total))+"%":"");}
    }
    private static final String[] STATES={"全部状态","等待 / 下载中 / 暂停","已完成","失败"};
    private record Filter(String query,int state,int type,int sort){
        boolean accepts(Task t){return LocalMediaFilter.matches(t.title(),query,type)&&switch(state){case 1->t.status()==DownloadManager.STATUS_PENDING||t.status()==DownloadManager.STATUS_RUNNING||t.status()==DownloadManager.STATUS_PAUSED;case 2->t.status()==DownloadManager.STATUS_SUCCESSFUL;case 3->t.status()==DownloadManager.STATUS_FAILED;default->true;};}
    }
    static void show(Activity a) {show(a,new Filter("",0,0,0));}
    private static void show(Activity a,Filter filter) {
        DownloadManager dm=a.getSystemService(DownloadManager.class); if(dm==null)return;
        ArrayList<Long> list;try{list=ids(a);}catch(RuntimeException e){Toast.makeText(a,"本地下载记录暂时无法读取",Toast.LENGTH_SHORT).show();return;} ArrayList<Task> tasks=new ArrayList<>();
        if(!list.isEmpty()) try(Cursor c=dm.query(new DownloadManager.Query().setFilterById(list.stream().mapToLong(Long::longValue).toArray()))) {
            if(c!=null)while(c.moveToNext())tasks.add(new Task(c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)),c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)),c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))));
        } catch(RuntimeException e){Toast.makeText(a,"下载记录暂时无法读取",Toast.LENGTH_SHORT).show();return;}
        tasks.sort(java.util.Comparator.comparingInt(t->list.indexOf(t.id())));
        var visible=new ArrayList<Task>();for(Task t:tasks)if(filter.accepts(t))visible.add(t);
        switch(filter.sort()){case 1->java.util.Collections.reverse(visible);case 2->visible.sort(java.util.Comparator.comparing(t->t.title()==null?"":t.title(),String.CASE_INSENSITIVE_ORDER));case 3->visible.sort(java.util.Comparator.comparingLong(Task::bytes).reversed());default->{}}
        long bytes=0;for(Task t:visible)bytes=LocalMediaFilter.addBytes(bytes,t.bytes());
        var dialog=new ManagedDialog(a).setTitle("下载管理 · "+visible.size()+" / "+tasks.size()+" 项\n已下载 "+LocalMediaFilter.size(bytes)).setNegativeButton("关闭",null).setNeutralButton("刷新",(d,w)->show(a,filter));
        if(visible.isEmpty())dialog.setMessage("没有匹配的下载记录");else dialog.setItems(visible.stream().map(Task::label).toArray(String[]::new),(d,i)->actions(a,dm,visible.get(i),filter));
        dialog.setPositiveButton("筛选 / 更多",(d,w)->new ManagedDialog(a).setTitle("下载管理操作")
            .setItems(new String[]{"搜索、筛选与排序","重置筛选","重试筛选出的失败任务", "按文件内容查找重复项", "系统下载器"},(x,i)->{if(i==0)filterDialog(a,filter);else if(i==1)show(a);else if(i==2)confirmRetry(a,dm,visible.stream().filter(t->t.status()==DownloadManager.STATUS_FAILED).map(Task::id).collect(java.util.stream.Collectors.toList()),filter);else if(i==3)scanDuplicates(a,dm,visible,filter);else try{a.startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));}catch(RuntimeException e){Toast.makeText(a,"系统下载器不可用",Toast.LENGTH_SHORT).show();}}).setNegativeButton("返回",(backDialog,backWhich)->show(a,filter)).show()).show();
    }
    private static final java.util.concurrent.ExecutorService HASH_WORKER=MediaTasks.hash();
    private static final java.util.concurrent.atomic.AtomicBoolean HASH_BUSY=new java.util.concurrent.atomic.AtomicBoolean();
    private static void scanDuplicates(Activity a,DownloadManager dm,java.util.List<Task> shown,Filter filter){
        new ManagedDialog(a).setTitle("查找完全相同的下载文件").setMessage("仅检查当前筛选出的已完成任务，最多 50 个文件、累计读取 1 GiB。使用 SHA-256 比对真实文件内容，不会自动删除或上传文件。")
            .setNegativeButton("取消",null).setPositiveButton("开始",(d,w)->{
                if(!HASH_BUSY.compareAndSet(false,true)){Toast.makeText(a,"已有查重任务运行中",Toast.LENGTH_SHORT).show();return;}
                Toast.makeText(a,"开始本地文件查重",Toast.LENGTH_SHORT).show();
                var candidates=java.util.List.copyOf(shown);
                MediaTasks.submitCancellable(a,HASH_WORKER,()->{var groups=new java.util.LinkedHashMap<String,java.util.ArrayList<Task>>();int tested=0,skipped=0;long remaining=1024L*1024*1024;
                    try{for(Task t:candidates){MediaTasks.checkpoint();if(t.status()!=DownloadManager.STATUS_SUCCESSFUL)continue;if(tested>=50){skipped++;continue;}try(var fd=dm.openDownloadedFile(t.id())){
                        long size=fd.getStatSize();if(size<=0||size>remaining){skipped++;continue;}remaining-=size;tested++;
                        // AutoCloseInputStream owns a duplicate descriptor; the outer descriptor is closed separately.
                        try(var in=new android.os.ParcelFileDescriptor.AutoCloseInputStream(android.os.ParcelFileDescriptor.dup(fd.getFileDescriptor()))){long base=1024L*1024*1024-remaining-size;String hash=MediaFingerprint.sha256(in,size,size,n->{MediaTasks.checkpoint();MediaTasks.progress(base+n,-1,"B");});groups.computeIfAbsent(hash,k->new java.util.ArrayList<>()).add(t);}
                    }catch(java.util.concurrent.CancellationException e){throw e;}catch(java.io.IOException|RuntimeException e){skipped++;}}MediaTasks.beginCommit();MediaTasks.success();}catch(java.util.concurrent.CancellationException e){HostResources.post(()->Toast.makeText(a,"查重已取消",Toast.LENGTH_SHORT).show());return;}finally{HASH_BUSY.set(false);}
                    var duplicates=new java.util.ArrayList<java.util.ArrayList<Task>>();for(var group:groups.values())if(group.size()>1)duplicates.add(group);
                    int checked=tested,notChecked=skipped;HostResources.post(()->{if(a.isFinishing()||a.isDestroyed())return;
                        var result=new ManagedDialog(a).setTitle("内容查重："+duplicates.size()+" 组").setNegativeButton("返回",(x,y)->show(a,filter));
                        if(duplicates.isEmpty())result.setMessage("尝试检查 "+checked+" 个文件，跳过或读取失败 "+notChecked+" 个；未找到完全相同的文件。");
                        else result.setItems(duplicates.stream().map(g->g.size()+" 个完全相同的文件 · "+g.get(0).title()).toArray(String[]::new),(x,i)->{var group=duplicates.get(i);new ManagedDialog(a).setTitle("重复文件（保留原文件）").setItems(group.stream().map(Task::label).toArray(String[]::new),(y,j)->actions(a,dm,group.get(j),filter)).setNegativeButton("返回",(y,j)->show(a,filter)).show();});result.show();});
                },()->HASH_BUSY.set(false));
            }).show();
    }
    private static android.widget.Spinner spinner(Activity a,android.widget.LinearLayout layout,String[] labels,int index){
        var s=new android.widget.Spinner(a);var adapter=new android.widget.ArrayAdapter<String>(a,android.R.layout.simple_spinner_item,labels);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(adapter);s.setSelection(index);layout.addView(s);return s;
    }
    private static void filterDialog(Activity a,Filter previous){
        var layout=new android.widget.LinearLayout(a);layout.setOrientation(android.widget.LinearLayout.VERTICAL);int pad=(int)(16*a.getResources().getDisplayMetrics().density);layout.setPadding(pad,pad,pad,pad);
        var search=new android.widget.EditText(a);search.setSingleLine(true);search.setHint("文件名关键词");search.setText(previous.query());layout.addView(search);
        var state=spinner(a,layout,STATES,previous.state());var type=spinner(a,layout,LocalMediaFilter.TYPES,previous.type());var sort=spinner(a,layout,LocalMediaFilter.SORTS,previous.sort());
        new ManagedDialog(a).setTitle("筛选下载记录").setView(layout).setNegativeButton("取消",(d,w)->show(a,previous)).setPositiveButton("应用",(d,w)->show(a,new Filter(search.getText().toString(),state.getSelectedItemPosition(),type.getSelectedItemPosition(),sort.getSelectedItemPosition()))).show();
    }
    private static void actions(Activity a,DownloadManager dm,Task t,Filter filter) {
        var d=new ManagedDialog(a).setTitle(t.title()).setMessage(t.label()).setNegativeButton("返回",(x,w)->show(a,filter));
        if(t.status()==DownloadManager.STATUS_SUCCESSFUL)d.setPositiveButton("打开文件",(x,w)->{try{var uri=dm.getUriForDownloadedFile(t.id());if(uri==null)throw new IllegalStateException();a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,dm.getMimeTypeForDownloadedFile(t.id())).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),"打开媒体"));}catch(RuntimeException e){Toast.makeText(a,"找不到文件或打开应用",Toast.LENGTH_SHORT).show();}});
        else if(t.status()==DownloadManager.STATUS_PENDING||t.status()==DownloadManager.STATUS_RUNNING||t.status()==DownloadManager.STATUS_PAUSED)d.setPositiveButton("取消任务",(x,w)->new ManagedDialog(a).setMessage("取消此下载并清除未完成文件？").setNegativeButton("返回",null).setPositiveButton("确认取消",(y,k)->{try{if(stillPending(dm,t.id()))dm.remove(t.id());show(a,filter);}catch(RuntimeException e){Toast.makeText(a,"取消失败",Toast.LENGTH_SHORT).show();}}).show());
        if(t.status()==DownloadManager.STATUS_SUCCESSFUL)d.setNeutralButton("更多",(x,w)->new ManagedDialog(a).setTitle("下载任务操作").setItems(new String[]{"上传 WebDAV","导出 AAC 音轨（M4A）","合成动态照片（JPEG + MP4）","移除记录（保留文件）","转换为 MP3（可选编码器构建）"},(y,k)->{if(k==0)WebDavUpload.prompt(a,dm,t.id(),t.title());else if(k==1)AudioExport.start(a,dm,t.id());else if(k==2)motionPhoto(a,dm,t);else if(k==4)Mp3Export.start(a,dm,t.id());else{forget(a,t.id());show(a,filter);}}).setNegativeButton("返回",(y,k)->actions(a,dm,t,filter)).show());
        else if(t.status()==DownloadManager.STATUS_FAILED){d.setPositiveButton("重试",(x,w)->confirmRetry(a,dm,java.util.List.of(t.id()),filter));d.setNeutralButton("移除记录",(x,w)->{forget(a,t.id());show(a,filter);});}
        else d.setNeutralButton("移除记录（保留文件）",(x,w)->{forget(a,t.id());show(a,filter);});
        d.show();
    }
    private static void motionPhoto(Activity a,DownloadManager dm,Task t){
        String stem=MotionPhotoFormat.pairStem(t.title());if(stem==null){Toast.makeText(a,"请选择已完成的同名实况图/视频任务",Toast.LENGTH_SHORT).show();return;}
        long jpeg=-1,video=-1;java.util.List<Long> recorded;try{recorded=ids(a);}catch(RuntimeException e){Toast.makeText(a,"本地下载记录不可读",Toast.LENGTH_SHORT).show();return;}if(recorded.isEmpty())return;
        try(Cursor c=dm.query(new DownloadManager.Query().setFilterById(recorded.stream().mapToLong(Long::longValue).toArray()))){
            if(c!=null)while(c.moveToNext()){
                if(c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))!=DownloadManager.STATUS_SUCCESSFUL)continue;
                String title=c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));long id=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                if((stem+".jpg").equals(title)){if(jpeg!=-1)throw new IllegalStateException();jpeg=id;}
                if((stem+".mp4").equals(title)){if(video!=-1)throw new IllegalStateException();video=id;}
            }
        }catch(RuntimeException e){Toast.makeText(a,"无法唯一确认配对",Toast.LENGTH_SHORT).show();return;}
        if(jpeg<0||video<0){Toast.makeText(a,"需要同一组图片和视频都下载成功",Toast.LENGTH_SHORT).show();return;}
        final long still=jpeg,motion=video;new ManagedDialog(a).setTitle("合成动态照片").setMessage("将同名 JPEG 和 MP4 合成为新文件，保留原始下载。相册是否支持动态播放取决于设备。").setNegativeButton("取消",null).setNeutralButton("三星 SEF（实验）",(d,w)->MotionPhotoExport.start(a,dm,still,motion,true)).setPositiveButton("标准格式",(d,w)->MotionPhotoExport.start(a,dm,still,motion,false)).show();
    }
    private static void confirmRetry(Activity a,DownloadManager dm,java.util.List<Long> failed,Filter filter){
        if(failed.isEmpty()){Toast.makeText(a,"没有失败任务",Toast.LENGTH_SHORT).show();return;}
        int limit=Math.min(failed.size(),50);
        new ManagedDialog(a).setTitle("重试失败下载").setMessage("重试前 "+limit+" 项失败任务。使用系统保存的原始 HTTPS 地址；若地址已过期，需要重新打开原作品。旧失败记录不删除。")
            .setNegativeButton("取消",null).setPositiveButton("确认",(d,w)->{
                var context=a.getApplicationContext();
                Toast.makeText(a,"开始重新提交任务",Toast.LENGTH_SHORT).show();
                MediaTasks.submit(a,RETRIES,()->{int success=0;for(long id:failed.subList(0,limit)){if(!HostResources.active())break;if(retry(context,dm,id))success++;}
                    String message="已重新提交 "+success+" / "+limit+" 项";HostResources.post(()->{Toast.makeText(context,message,Toast.LENGTH_LONG).show();if(!a.isFinishing()&&!a.isDestroyed())show(a,filter);});});
            }).show();
    }
    private static boolean retry(Context a,DownloadManager dm,long id){
        try{if(!ids(a).contains(id))return false;}catch(RuntimeException e){return false;}
        try(Cursor c=dm.query(new DownloadManager.Query().setFilterById(id))){
            if(c==null||!c.moveToFirst()||c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))!=DownloadManager.STATUS_FAILED)return false;
            String raw=c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI));if(raw==null)return false;
            var uri=android.net.Uri.parse(raw);if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)return false;
            String title=c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));String ext="";
            if(title!=null&&title.matches(".*\\.[a-zA-Z0-9]{1,8}$"))ext=title.substring(title.lastIndexOf('.'));
            SharedPreferences prefs=options;
            String folder=prefs==null?MediaSaver.DEFAULT_FOLDER:MediaSaver.folder(prefs.getString("downloadFolder",MediaSaver.DEFAULT_FOLDER));if(folder==null)folder=MediaSaver.DEFAULT_FOLDER;
            if(prefs!=null&&SettingsRegistry.flag(prefs,"downloadDeduplicate")&&existingAddresses(a,dm).contains(raw))return false;
            String filename=DownloadNames.prefix(prefs==null?0:SettingsRegistry.choice(prefs,"downloadNaming"),prefs==null?DownloadNames.DEFAULT:prefs.getString("downloadPrefix",DownloadNames.DEFAULT))+"retry_"+java.util.UUID.randomUUID()+ext;
            var req=new DownloadManager.Request(uri).setTitle(filename).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED).setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS,folder+"/"+filename);
            record(a,dm.enqueue(networkPolicy(req,prefs)));return true;
        }catch(RuntimeException e){HookDiagnostics.record(android.util.Log.WARN,"下载重试未提交 "+e.getClass().getSimpleName());return false;}
    }
    private static boolean stillPending(DownloadManager dm,long id){try(Cursor c=dm.query(new DownloadManager.Query().setFilterById(id))){if(c==null||!c.moveToFirst())return false;int s=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));return s==DownloadManager.STATUS_PENDING||s==DownloadManager.STATUS_RUNNING||s==DownloadManager.STATUS_PAUSED;}}
    private static void forget(Context c,long id){try{LocalDataStore.forgetDownload(c,id);}catch(RuntimeException e){Toast.makeText(c,"本地下载记录删除失败",Toast.LENGTH_SHORT).show();}}
}

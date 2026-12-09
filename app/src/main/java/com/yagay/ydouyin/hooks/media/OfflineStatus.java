package com.yagay.ydouyin;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.Toast;

/** Read actual host cache status. Do not scan or modify private media files. */
final class OfflineStatus {
    private static final String CENTER="com.ss.android.ugc.aweme.feed.cache.offlinemode.download_center.OfflineDownloadCenterActivity";
    static void openCenter(Activity a){
        try{
            Class<?> type=Class.forName(CENTER,false,a.getClassLoader());
            if(!Activity.class.isAssignableFrom(type))throw new IllegalStateException();
            var intent=new android.content.Intent().setClassName(Options.TARGET,CENTER);
            if(intent.resolveActivity(a.getPackageManager())==null)throw new android.content.ActivityNotFoundException();
            a.startActivity(intent);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            HookDiagnostics.record(android.util.Log.WARN,"原生离线下载中心不可用 "+e.getClass().getSimpleName());
            Toast.makeText(a,"此版本无法打开原生离线下载中心",Toast.LENGTH_SHORT).show();
        }
    }
    static int readBudget(SharedPreferences p,String key){try{int value=p.getInt(key,0);return CacheBudget.valid(value)?value:0;}catch(ClassCastException e){return 0;}}
    static SharedPreferences budgetStore(android.content.Context a){return a.getSharedPreferences("ydouyin_offline_budget",Activity.MODE_PRIVATE);}
    private static void budget(Activity a,SharedPreferences prefs,boolean admission){
        var input=new android.widget.EditText(a);input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);input.setHint("0 关闭，1–102400 MiB");
        input.setText(Integer.toString(readBudget(budgetStore(a),admission?"admissionMiB":"warningMiB")));
        var dialog=new ManagedDialog(a).setTitle(admission?"自动缓存准入上限（MiB）":"缓存容量提醒（MiB）").setMessage(admission?"达到阈值后向原生自动缓存开关返回关闭；已有任务可能继续，不能保证磁盘硬上限。统计不可用时保留原生行为。":"仅比较原生已记录的缓存容量，不自动删除、不限制正在下载的任务。")
                .setView(input).setNegativeButton("取消",null).setPositiveButton("保存",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{int value=Integer.parseInt(input.getText().toString().trim());if(!CacheBudget.valid(value))throw new NumberFormatException();
                budgetStore(a).edit().putInt(admission?"admissionMiB":"warningMiB",value).apply();dialog.dismiss();show(a,prefs);
            }catch(NumberFormatException e){input.setError("请输入 0–102400");}
        }));dialog.show();
    }
    static void policy(Activity a,SharedPreferences prefs){
        new ManagedDialog(a).setTitle("原生缓存策略（自动清理可能删除离线视频）")
            .setItems(new String[]{"开启原生自动清理","关闭原生自动清理","写入原生缓存条数","缓存容量提醒","自动缓存准入上限"},(d,i)->{
                if(i>=3){budget(a,prefs,i==4);return;}
                if(i==2){var input=new android.widget.EditText(a);input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);input.setHint("1–10000");new ManagedDialog(a).setTitle("缓存目标条数").setView(input).setNegativeButton("取消",null).setPositiveButton("确认",(x,w)->{try{int count=Integer.parseInt(input.getText().toString());if(count<1||count>10000)throw new IllegalArgumentException();write(a,"setCacheCount",int.class,count);if(SettingsFields.number(prefs,"offlineCount")!=0)Toast.makeText(a,"模块条数覆盖仍开启，请在模块设置中改为跟随抖音",Toast.LENGTH_LONG).show();}catch(RuntimeException e){Toast.makeText(a,"请输入 1–10000",Toast.LENGTH_SHORT).show();}}).show();}
                else new ManagedDialog(a).setMessage(i==0?"确认开启抖音的自动清理？":"确认关闭抖音的自动清理？").setNegativeButton("取消",null).setPositiveButton("确认",(x,w)->write(a,"setIsAutoCleanCache",boolean.class,i==0)).show();
            }).setNegativeButton("取消",null).show();
    }
    private static void write(Activity a,String name,Class<?> arg,Object value){
        try{var type=Class.forName("com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineKevaUtils",false,a.getClassLoader());var m=type.getMethod(name,arg);if(m.getReturnType()!=void.class)throw new NoSuchMethodException();m.invoke(type.getField("INSTANCE").get(null),value);Toast.makeText(a,"已调用原生设置，实际行为以抖音为准",Toast.LENGTH_SHORT).show();}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(android.util.Log.WARN,"原生缓存策略不可用 "+name);Toast.makeText(a,"设置入口不可用",Toast.LENGTH_SHORT).show();}
    }
    static void show(Activity a,SharedPreferences prefs){
        try{
            var type=Class.forName("com.ss.android.ugc.aweme.feed.cache.offlinemode.OfflineKevaUtils",false,a.getClassLoader());
            Object instance=type.getField("INSTANCE").get(null);
            int count=(Integer)type.getMethod("getLocalVideoCount").invoke(instance);
            boolean enabled=(Boolean)type.getMethod("isOfflineAutoDownloadEnabled").invoke(instance);
            int configured=SettingsFields.number(prefs,"offlineCount");
            Long bytes=OfflineCapacity.bytes();
            int warning=readBudget(budgetStore(a),"warningMiB");
            String budget=CacheBudget.display(bytes,warning);
            int admission=readBudget(budgetStore(a),"admissionMiB");
            new ManagedDialog(a).setTitle("抖音离线缓存状态")
                .setMessage("宿主报告本地视频："+count+" 条\n宿主已记录的缓存容量："+OfflineCapacity.display(bytes)+"\n容量提醒："+budget+"\n自动缓存准入："+CacheBudget.display(bytes,admission)+"\n原生自动缓存："+(enabled?"开启":"关闭")+"\n模块设置条数："+(configured==0?"跟随抖音":configured)+"\n\n此处只读取抖音自己的统计，可能不含未完成或其他类型缓存；不包括 YDouyin 手动下载，不是磁盘实际占用。")
                .setPositiveButton("原生下载中心",(d,w)->openCenter(a)).setNeutralButton("缓存策略",(d,w)->policy(a,prefs)).setNegativeButton("关闭",null).show();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(android.util.Log.WARN,"离线缓存状态读取失败 "+e.getClass().getSimpleName());new ManagedDialog(a).setTitle("抖音离线缓存状态").setMessage("此版本无法读取缓存统计，仍可尝试进入原生下载中心。").setPositiveButton("原生下载中心",(d,w)->openCenter(a)).setNegativeButton("关闭",null).show();}
    }
}

package com.yagay.ydouyin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.EditText;
import android.widget.Toast;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONException;

final class PlaybackTools {
    private final Method id;
    private final Field description;
    private final Field caption;
    private final Field published, duration, city, region, ipAttribution, chapters;

    PlaybackTools(Class<?> aweme) throws ReflectiveOperationException {
        id = AwemeAdapter.idMethod(aweme);
        description = aweme.getField("desc");
        caption = aweme.getField("caption");
        published = optional(aweme, "createTime");
        duration = optional(aweme, "duration");
        city = optional(aweme, "city");
        region = optional(aweme, "region");
        ipAttribution = optional(aweme, "ipAttribution");
        chapters = optional(aweme, "chapterList");
    }

    void show(Activity activity, Object item) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        try {
            String aid = (String) id.invoke(item);
            if (aid == null || !aid.matches("[0-9]{1,30}")) return;
            String title = (String) description.get(item);
            String loadedCaption = (String) caption.get(item);
            PlaybackSession.Position snapshot=PlaybackSession.position(activity,aid);
            String[] labels=labels(activity);
            var prefs=activity.getSharedPreferences("ydouyin_playback_menu",Activity.MODE_PRIVATE);
            var visible=new ArrayList<Integer>();var shown=new ArrayList<String>();
            int mask=prefs.getInt("visible",ToolOrder.ALL);
            for(int action:ToolOrder.parse(prefs.getString("order","")))if(ToolOrder.visible(mask,action)){visible.add(action);shown.add(labels[action]);}
            shown.add("自定义工具菜单 / 常用置顶");
            new ManagedDialog(activity).setTitle("YDouyin 播放工具")
                    .setItems(shown.toArray(String[]::new), (dialog, selected) -> {
                        if(selected==visible.size()){customize(activity,item);return;}
                        int which=visible.get(selected);
                        try {
                            if (which == 0) add(activity, aid, title);
                            if (which == 1) list(activity);
                            if (which == 2) searchCaption(activity, loadedCaption);
                            if (which == 3) showInfo(activity, aid, title, item);
                            if (which == 4) saveProgress(activity,aid,snapshot);
                            if (which == 5) showProgress(activity,aid);
                            if (which == 6) showChapters(activity,aid,item,snapshot);
                            if (which == 8) allProgress(activity);
                            if (which == 9) copyId(activity,aid);
                            if (which == 10) PlaybackSession.markLoop(activity,aid,snapshot,false);
                            if (which == 11) PlaybackSession.markLoop(activity,aid,snapshot,true);
                            if (which == 12) PlaybackSession.clearLoop(activity);
                            if (which == 13) WatchHistory.show(activity);
                            if (which == 14) GesturePad.show(activity,aid,snapshot);
                            if (which == 7){boolean changed=FeedAppearance.toggleSessionClean(activity);Toast.makeText(activity,changed?(FeedAppearance.isSessionClean(activity)?"模块清屏已开启":"模块清屏已退出"):"仅支持已识别的首页控件",Toast.LENGTH_SHORT).show();}
                        } catch (JSONException | IllegalAccessException | RuntimeException failure) {
                            Toast.makeText(activity, "无法读取本地数据", Toast.LENGTH_SHORT).show();
                        }
                    }).show();
        } catch (ReflectiveOperationException | RuntimeException failure) {
            Toast.makeText(activity, "当前作品无法读取", Toast.LENGTH_SHORT).show();
        }
    }

    private static String[] labels(Activity a){return new String[]{"收藏当前作品", "作品书签", "搜索当前已加载的字幕", "查看作品信息", "保存当前播放进度", "查看当前作品进度书签", "查看原生章节信息", FeedAppearance.isSessionClean(a)?"退出模块清屏":"进入模块清屏（首页，跨作品保留）", "全部进度书签", "复制当前作品 ID", "设置区间循环 A 点", "设置区间循环 B 点", "关闭区间循环", "本地观看历史", "滑动进度 / 亮度 / 音量"};}
    private void customize(Activity a,Object item){
        var prefs=a.getSharedPreferences("ydouyin_playback_menu",Activity.MODE_PRIVATE);
        String[] labels=labels(a);var order=ToolOrder.parse(prefs.getString("order",""));
        new ManagedDialog(a).setTitle("自定义播放工具").setItems(new String[]{"选择显示项目","选择常用项目置顶","恢复默认"},(d,i)->{
            if(i==0){boolean[] checked=new boolean[ToolOrder.COUNT];int mask=prefs.getInt("visible",ToolOrder.ALL);for(int j=0;j<checked.length;j++)checked[j]=ToolOrder.visible(mask,j);
                new ManagedDialog(a).setTitle("显示项目").setMultiChoiceItems(labels,checked,(x,j,on)->checked[j]=on).setNegativeButton("取消",null).setPositiveButton("保存",(x,j)->{int next=0;for(int k=0;k<checked.length;k++)if(checked[k])next|=1<<k;prefs.edit().putInt("visible",next).apply();show(a,item);}).show();}
            else if(i==1){new ManagedDialog(a).setTitle("选择要移到第一位的工具").setItems(order.stream().map(k->labels[k]).toArray(String[]::new),(x,j)->{int id=order.get(j);prefs.edit().putString("order",ToolOrder.encode(ToolOrder.pin(order,id))).putInt("visible",prefs.getInt("visible",ToolOrder.ALL)|(1<<id)).apply();show(a,item);}).setNegativeButton("取消",null).show();}
            else {prefs.edit().remove("order").remove("visible").apply();show(a,item);}
        }).setNegativeButton("取消",null).show();
    }

    private static String clock(long ms) {
        long sec=ms/1000;return String.format(Locale.ROOT,"%02d:%02d:%02d",sec/3600,(sec/60)%60,sec%60);
    }
    private static void saveProgress(Activity a,String aid,PlaybackSession.Position snapshot) throws JSONException {
        if(snapshot==null){Toast.makeText(a,"无法确认当前播放器进度，请开始播放后再试",Toast.LENGTH_SHORT).show();return;}
        if(!LocalDataStore.saveProgress(a,aid,snapshot.currentMs(),snapshot.durationMs())){Toast.makeText(a,"进度书签已达 500 条上限，请删除旧书签",Toast.LENGTH_SHORT).show();return;}
        Toast.makeText(a,"进度书签："+clock(snapshot.currentMs()),Toast.LENGTH_SHORT).show();
    }
    private static void showProgress(Activity a,String aid) throws JSONException {
        var item=LocalDataStore.getProgress(a,aid);
        if(item==null){Toast.makeText(a,"当前作品没有进度书签",Toast.LENGTH_SHORT).show();return;}
        String time=clock(item.position());
        long ms=item.position(),total=item.duration();
        var builder=new ManagedDialog(a).setTitle("当前作品进度书签").setMessage(time+" / "+clock(total)+(PlaybackSession.seekReady()?"\n可以尝试跳转到此位置。":"\n先开启进度跳转，并在同一进程中拖动原生进度条两次（间隔大于 12%），完成单位校准。"))
                .setNeutralButton("删除书签",(d,w)->{try{LocalDataStore.deleteProgress(a,aid);}catch(RuntimeException e){Toast.makeText(a,"删除进度书签失败",Toast.LENGTH_SHORT).show();}}).setNegativeButton("关闭",null);
        if(PlaybackSession.seekReady())builder.setPositiveButton("跳转",(d,w)->PlaybackSession.requestSeek(a,aid,ms,total));
        else builder.setPositiveButton("复制时间",(d,w)->a.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("播放时间",time)));
        builder.show();
    }
    private void showChapters(Activity a,String aid,Object item,PlaybackSession.Position snapshot) throws IllegalAccessException {
        Object value=read(chapters,item);var lines=new ArrayList<String>();var times=new ArrayList<Long>();
        // Native ChapterOuterSeekBar divides ChapterInfo.timestamp by the video duration.
        // Require the loaded work duration and player duration to agree before enabling a jump.
        Object modelDuration=read(duration,item);
        boolean validated=snapshot!=null&&modelDuration instanceof Number n&&Math.abs(n.longValue()-snapshot.durationMs())<=500;
        if(value instanceof List<?> list)for(Object chapter:list){
            if(chapter==null||lines.size()>=100)continue;
            try {
                Object desc=read(optional(chapter.getClass(),"desc"),chapter);
                Object time=read(optional(chapter.getClass(),"timestamp"),chapter);
                if(desc instanceof String text&&!text.isBlank()){
                    long raw=time instanceof Number n?n.longValue():-1;
                    boolean valid=validated&&raw>=0&&raw<snapshot.durationMs()&&chapter.getClass().getName().equals("com.ss.ugc.aweme.ChapterInfo");
                    times.add(valid?raw:-1L);
                    lines.add(text.substring(0,Math.min(200,text.length()))+(valid?"  "+clock(raw):raw>=0?"（原始时间戳："+raw+"）":""));
                }
            }catch(IllegalAccessException|RuntimeException ignored){}
        }
        var dialog=new ManagedDialog(a).setTitle("原生章节信息").setNegativeButton("关闭",null);
        if(lines.isEmpty())dialog.setMessage("当前作品未提供章节");
        else if(PlaybackSession.seekReady()&&validated)dialog.setItems(lines.toArray(String[]::new),(d,index)->{long ms=times.get(index);if(ms>=0)PlaybackSession.requestSeek(a,aid,ms,snapshot.durationMs());else Toast.makeText(a,"章节时间未验证",Toast.LENGTH_SHORT).show();});
        else dialog.setMessage(String.join("\n\n",lines)+"\n\n完成原生 seek 校准后可尝试章节跳转。");
        dialog.show();
    }

    private void showInfo(Activity activity, String aid, String title, Object item) throws IllegalAccessException {
        StringBuilder message = new StringBuilder("作品 ID  ").append(aid);
        String actual=PlaybackSession.actualQuality(activity,aid);message.append("\n实际播放分辨率  ").append(actual==null?"当前无法确认":actual);
        Object time = read(published, item);
        if (time instanceof Long seconds && seconds > 0 && seconds <= 32_503_680_000L) {
            String date = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    .withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochSecond(seconds));
            message.append("\n发布时间  ").append(date);
        }
        Object length = read(duration, item);
        if (length instanceof Number millis && millis.longValue() > 0) {
            long seconds = millis.longValue() / 1000;
            message.append("\n时长  ").append(seconds / 60).append(" 分 ").append(seconds % 60).append(" 秒");
        }
        Object cityText = read(city, item);
        if (cityText instanceof String label && !label.trim().isEmpty() && !label.matches("[0-9]+")) {
            message.append("\n城市  ").append(label);
        }
        Object country = read(region, item);
        if (country instanceof String label && !label.trim().isEmpty()) message.append("\n地区  ").append(label);
        Object attribution = read(ipAttribution, item);
        if (attribution instanceof String label && !label.trim().isEmpty()) message.append("\nIP 属地  ").append(label);
        if (title != null && !title.trim().isEmpty()) message.append("\n\n").append(title);
        var dialog = new ManagedDialog(activity).setTitle("作品信息").setMessage(message)
                .setNegativeButton("关闭", null);
        if (title != null && !title.trim().isEmpty()) dialog.setPositiveButton("复制文案", (ignored, which) ->
                activity.getSystemService(android.content.ClipboardManager.class)
                        .setPrimaryClip(android.content.ClipData.newPlainText("作品文案", title)));
        dialog.show();
    }

    private static Object read(Field field, Object item) throws IllegalAccessException {
        return field == null ? null : field.get(item);
    }

    private static Field optional(Class<?> owner, String name) {
        try {
            return owner.getField(name);
        } catch (NoSuchFieldException missing) {
            return null;
        }
    }

    private void add(Activity activity, String aid, String title) throws JSONException {
        String text = title == null || title.trim().isEmpty() ? "作品 " + aid : title.trim();
        LocalDataStore.putBookmark(activity,aid,text.substring(0,Math.min(text.length(),160)));
        Toast.makeText(activity, "已加入作品书签", Toast.LENGTH_SHORT).show();
    }

    private static void copyId(Activity a,String aid){
        if(!aid.matches("[0-9]{1,30}"))return;
        var clipboard=a.getSystemService(android.content.ClipboardManager.class);
        if(clipboard!=null){clipboard.setPrimaryClip(android.content.ClipData.newPlainText("作品 ID",aid));Toast.makeText(a,"已复制作品 ID",Toast.LENGTH_SHORT).show();}
    }
    private void list(Activity a) throws JSONException {list(a,"");}
    private void list(Activity a,String query) throws JSONException {
        List<Entry> entries=read(a);String key=query.trim().toLowerCase(Locale.ROOT);
        var visible=entries.stream().filter(e->e.id.contains(key)||e.title.toLowerCase(Locale.ROOT).contains(key)).collect(java.util.stream.Collectors.toList());
        var dialog=new ManagedDialog(a).setTitle("作品书签 · "+visible.size()+" / "+entries.size()).setNegativeButton("关闭",null).setPositiveButton("搜索",(d,w)->{
            EditText input=new EditText(a);input.setSingleLine(true);input.setText(query);input.setHint("作品文案或 ID");new ManagedDialog(a).setTitle("搜索书签").setView(input).setNegativeButton("取消",null).setPositiveButton("搜索",(x,k)->{try{list(a,input.getText().toString());}catch(JSONException|RuntimeException e){Toast.makeText(a,"无法读取书签",Toast.LENGTH_SHORT).show();}}).show();});
        if(visible.isEmpty())dialog.setMessage("没有匹配书签");else dialog.setItems(visible.stream().map(Entry::title).toArray(String[]::new),(d,index)->{
            Entry entry=visible.get(index);new ManagedDialog(a).setTitle(entry.title).setItems(new String[]{"打开作品","删除书签"},(x,k)->{if(k==0)open(a,entry.id);else try{LocalDataStore.deleteBookmark(a,entry.id);list(a,query);}catch(JSONException|RuntimeException e){Toast.makeText(a,"无法保存变更",Toast.LENGTH_SHORT).show();}}).setNegativeButton("关闭",null).show();});dialog.show();
    }
    private void allProgress(Activity a) throws JSONException {
        var titles=new java.util.HashMap<String,String>();for(Entry e:read(a))titles.put(e.id,e.title);
        var ids=new ArrayList<String>();var labels=new ArrayList<String>();
        for(var entry:LocalDataStore.progressList(a)){String aid=entry.id();ids.add(aid);labels.add(titles.getOrDefault(aid,"作品 "+aid)+"\n"+clock(entry.position())+" / "+clock(entry.duration()));}
        var dialog=new ManagedDialog(a).setTitle("全部进度书签 · "+ids.size()).setNegativeButton("关闭",null);
        if(ids.isEmpty())dialog.setMessage("暂无进度书签");else dialog.setItems(labels.toArray(String[]::new),(d,i)->{String aid=ids.get(i);new ManagedDialog(a).setTitle(labels.get(i)).setItems(new String[]{"打开作品（不会自动跳转）","删除进度书签"},(x,k)->{if(k==0)open(a,aid);else try{LocalDataStore.deleteProgress(a,aid);allProgress(a);}catch(JSONException|RuntimeException e){Toast.makeText(a,"无法保存进度书签",Toast.LENGTH_SHORT).show();}}).setNegativeButton("关闭",null).show();});dialog.show();
    }

    private void open(Activity activity, String aid) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("snssdk1128://aweme/detail/" + aid))
                .setPackage(Options.TARGET);
        try {
            activity.startActivity(intent);
        } catch (android.content.ActivityNotFoundException unavailable) {
            Toast.makeText(activity, "抖音未提供作品跳转入口", Toast.LENGTH_SHORT).show();
        }
    }

    private void searchCaption(Activity activity, String text) {
        if (text == null || text.trim().isEmpty() || text.startsWith("https://") || text.startsWith("http://")) {
            Toast.makeText(activity, "当前没有已加载的字幕文本", Toast.LENGTH_SHORT).show();
            return;
        }
        EditText query = new EditText(activity);
        query.setSingleLine(true);
        query.setHint("输入字幕关键词");
        new ManagedDialog(activity).setTitle("搜索当前字幕").setView(query)
                .setPositiveButton("搜索", (dialog, button) -> {
                    String key = query.getText().toString().trim().toLowerCase(Locale.ROOT);
                    if (key.isEmpty()) return;
                    List<String> found = new ArrayList<>();
                    for (String line : text.split("\\R")) {
                        if (!line.toLowerCase(Locale.ROOT).contains(key)) continue;
                        found.add(line.substring(0, Math.min(line.length(), 500)));
                        if (found.size() == 30) break;
                    }
                    new ManagedDialog(activity).setTitle("字幕搜索结果")
                            .setMessage(found.isEmpty() ? "没有匹配内容" : String.join("\n", found))
                            .setPositiveButton("关闭", null).show();
                }).setNegativeButton("取消", null).show();
    }

    private List<Entry> read(Activity activity) throws JSONException {
        var entries=new ArrayList<Entry>();for(var row:LocalDataStore.bookmarksList(activity))entries.add(new Entry(row.id(),row.title()));return entries;
    }

    private record Entry(String id, String title) {}
}

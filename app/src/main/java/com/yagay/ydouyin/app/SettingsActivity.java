package com.yagay.ydouyin;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;

/** Standalone dashboard; the compact entry uses the very same SettingsSurface. */
public class SettingsActivity extends Activity {
    private static final int EXPORT_SETTINGS=102,IMPORT_SETTINGS=103,MAX_BACKUP_BYTES=65_536;
    private final Runnable serviceObserver=this::safeConnect;
    private SharedPreferences preferences,local;
    private SettingsConnection connected;
    private String targetSummary="",connectionSummary="";
    private LinearLayout shell;
    private com.google.android.material.bottomnavigation.BottomNavigationView navigation;
    private static final int[] NAV_IDS={101,102,103,104};
    private android.graphics.Insets safeInsets=android.graphics.Insets.NONE;
    private FrameLayout body;
    private SettingsSurface surface;
    private int tab;
    private boolean ready;
    private ScrollView dashboardScroll;
    private final int[] offsets=new int[4];
    boolean panelMode(){return false;}
    SharedPreferences prefs(){return preferences;}
    SharedPreferences local(){return local;}
    UiTheme theme(){return new UiTheme(this,local);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        try{
            local=getSharedPreferences("ydouyin_ui",MODE_PRIVATE);
            migratePalette();
            tab=panelMode()?1:state==null?0:Math.max(0,Math.min(3,state.getInt("tab",0)));
            SettingsCatalog.all();
            if(state!=null){int[] saved=state.getIntArray("dashboard_scroll");if(saved!=null&&saved.length==offsets.length)System.arraycopy(saved,0,offsets,0,offsets.length);}
            buildShell(state);ready=true;DiagnosticEvents.record("APP settings UI ready");safeConnect();
        }catch(RuntimeException|LinkageError failure){startupFailure(failure);}
    }
    @Override protected void onResume(){super.onResume();if(ready){((YDouyinApp)getApplication()).observe(serviceObserver);safeConnect();}}
    @Override protected void onPause(){((YDouyinApp)getApplication()).removeObserver(serviceObserver);super.onPause();}
    @Override protected void onDestroy(){((YDouyinApp)getApplication()).removeObserver(serviceObserver);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putInt("tab",tab);if(dashboardScroll!=null)offsets[tab]=dashboardScroll.getScrollY();state.putIntArray("dashboard_scroll",offsets.clone());if(surface!=null)surface.saveState(state);}
    @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);if(ready)showTab(tab);}
    @Override public void onBackPressed(){if(tab==1&&surface!=null&&surface.back())return;if(!panelMode()&&tab!=0){showTab(0);return;}super.onBackPressed();}
    private void buildShell(Bundle state){
        var t=theme();shell=t.column();shell.setBackgroundColor(t.page);
        body=new FrameLayout(this);shell.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        if(!panelMode()){
            navigation=com.yagay.xhongguo.ui.SharedNavigation.create(this,t.shared,NAV_IDS,
                new int[]{R.drawable.ic_nav_home,R.drawable.ic_nav_features,R.drawable.ic_nav_status,R.drawable.ic_nav_tools},
                index->{if(tab!=index)showTab(index);return kotlin.Unit.INSTANCE;});
            shell.addView(navigation,new LinearLayout.LayoutParams(-1,-2));
        }
        if(!panelMode()){
            shell.setOnApplyWindowInsetsListener((v,insets)->{
                safeInsets=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                applySafeInsets();
                return insets;
            });
            shell.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                @Override public void onViewAttachedToWindow(View v){
                    v.requestApplyInsets();
                    v.post(()->{if(v==shell)applyWindowAppearance();});
                }
                @Override public void onViewDetachedFromWindow(View v){}
            });
        }
        setContentView(shell);
        if(!panelMode()){
            try{getWindow().setDecorFitsSystemWindows(false);}
            catch(RuntimeException|LinkageError failure){android.util.Log.w("YDouyinUi","Edge-to-edge setup unavailable",failure);}
        }
        surface=new SettingsSurface(this);surface.restore(state);showTab(tab);
    }
    private void applyWindowAppearance(){
        // The floating settings Activity must not change the host's system bars.
        if(!ready||panelMode()||shell==null||!shell.isAttachedToWindow()||isFinishing()||isDestroyed())return;
        theme().applySystemBars(getWindow(),shell);
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        if(hasFocus)applyWindowAppearance();
    }
    /** Only one bottom-inset owner. The navigation background extends through the system gesture area. */
    private void applySafeInsets(){
        if(shell==null||panelMode())return;
        boolean visible=navigation!=null&&navigation.getVisibility()==View.VISIBLE;
        shell.setPadding(safeInsets.left,safeInsets.top,safeInsets.right,visible?0:safeInsets.bottom);
        if(navigation!=null)navigation.setPadding(0,0,0,visible?safeInsets.bottom:0);
    }
    void surfaceNavigation(boolean root){
        if(navigation==null||panelMode())return;
        navigation.setVisibility(tab!=1||root?View.VISIBLE:View.GONE);
        applySafeInsets();
    }
    private void showTab(int next){
        if(dashboardScroll!=null)offsets[tab]=dashboardScroll.getScrollY();dashboardScroll=null;tab=next;
        var t=theme();shell.setBackgroundColor(t.page);applyWindowAppearance();body.removeAllViews();renderNavigation(t);
        if(tab==1){var view=surface.view();if(view.getParent() instanceof ViewGroup old)old.removeView(view);body.addView(view,new FrameLayout.LayoutParams(-1,-1));surface.refresh();return;}
        surfaceNavigation(true);var scroll=new ScrollView(this);dashboardScroll=scroll;scroll.setFillViewport(true);var content=t.column();int pad=t.dp(t.padding());content.setPadding(pad,t.dp(12),pad,t.dp(24));
        var pageLayout=t.column();
        pageLayout.addView(t.components.toolbar(tab==0?"YDouyin":tab==2?"运行状态":"模块工具",null,null),new LinearLayout.LayoutParams(-1,-2));
        scroll.addView(content);pageLayout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));body.addView(pageLayout,new FrameLayout.LayoutParams(-1,-1));
        if(tab==0)home(content,t);else if(tab==2)status(content,t);else tools(content,t);
        int pos=offsets[tab];scroll.post(()->scroll.scrollTo(0,pos));
    }
    private void renderNavigation(UiTheme t){
        if(navigation==null||panelMode())return;
        com.yagay.xhongguo.ui.SharedNavigation.render(navigation,t.shared,NAV_IDS[tab]);
        surfaceNavigation(tab!=1||surface==null||surface.isRoot());
    }
    private void note(LinearLayout p,UiTheme t,String s){var v=t.label(s,13,t.secondary,false);v.setPadding(t.dp(3),t.dp(8),t.dp(3),t.dp(8));p.addView(v);}
    private void info(LinearLayout p,UiTheme t,String title,String value){
        new com.yagay.xhongguo.ui.CommonDashboardCards(t.shared,p).line(p,title,value,"info",false,null);
    }
    private String moduleVersion(){try{PackageInfo i=getPackageManager().getPackageInfo(getPackageName(),0);return i.versionName+" ("+i.getLongVersionCode()+")";}catch(Exception e){return "未知";}}
    private void home(LinearLayout p,UiTheme t){
        var dashboard=new com.yagay.xhongguo.ui.CommonDashboardCards(t.shared,p);
        dashboard.note("抖音综合增强模块 · LSPosed API 102");var card=dashboard.card();info(card,t,"模块版本",moduleVersion());t.divider(card);info(card,t,"框架与作用域",connectionSummary);t.divider(card);info(card,t,"目标客户端",targetSummary);
        t.action(p,"打开抖音",this::openDouyin);t.action(p,"重启抖音（需 Root）",this::restartDouyin);t.action(p,"功能管理",()->showTab(1));t.action(p,"导出完整诊断日志 ZIP",this::shareDiagnostics);
        note(p,t,"功能实际效果需以宿主运行证据为准。");
    }
    private void status(LinearLayout p,UiTheme t){
        note(p,t,"独立 App 状态与宿主运行证据分开显示");var c=t.card(p);info(c,t,"Android API",String.valueOf(Build.VERSION.SDK_INT));t.divider(c);info(c,t,"模块版本",moduleVersion());t.divider(c);info(c,t,"框架连接",connectionSummary);t.divider(c);info(c,t,"目标版本",targetSummary);
        if(preferences!=null){long flags=SettingsCatalog.all().stream().filter(i->i.kind()==SettingsCatalog.Kind.FLAG&&Boolean.TRUE.equals(SettingsStore.read(preferences,i))).count();t.divider(c);info(c,t,"已开启的配置",flags+" 项 · 不代表已生效");}
        var evidence=t.card(p);info(evidence,t,"动态 Hook / 原生能力","独立进程无法直接读取实时宿主证据；请在抖音长按菜单使用功能运行状态或原生分析，导出报告。");
        t.action(p,"打开抖音",this::openDouyin);t.action(p,"导出完整诊断日志 ZIP",this::shareDiagnostics);
    }
    private void tools(LinearLayout p,UiTheme t){
        note(p,t,"设置与诊断");t.action(p,"本地配置方案",this::profiles);t.action(p,"备份设置",()->pickBackup(true));t.action(p,"恢复设置",()->pickBackup(false));t.action(p,"恢复默认设置",this::resetDefaults);t.action(p,"重新扫描动态 Hook（下次启动）",this::resetMappings);
        note(p,t,"原生功能分析在抖音长按菜单内运行。需要先开启“长按菜单显示诊断、原生功能分析及 ZIP 导出”。");
        t.action(p,"前往原生分析入口",()->{showTab(1);surface.open(SettingsCatalog.Page.MODULE,"nativePanelDiagnostics");});t.action(p,"导出完整诊断日志 ZIP",this::shareDiagnostics);t.action(p,"打开抖音",this::openDouyin);t.action(p,"重启抖音（需 Root）",this::restartDouyin);
        appearance(p,t);
    }
    void appearance(LinearLayout p,UiTheme t){
        note(p,t,"模块外观（仅模块界面）");t.action(p,"主题 · "+new String[]{"跟随系统","浅色","深色","纯黑"}[Math.max(0,Math.min(3,local.getInt("ui_theme",0)))],()->appearanceChoice("主题","ui_theme",new String[]{"跟随系统","浅色","深色","纯黑"}));
        t.action(p,"密度 · "+(t.compact?"紧凑":"标准"),()->appearanceChoice("界面密度","ui_density",new String[]{"标准","紧凑"}));
        t.action(p,"主题颜色",()->appearanceChoice("主题颜色","ui_color",new String[]{"琥珀金","系统动态取色","青松绿","雾霾蓝","莫兰迪紫","珊瑚红","石墨灰","自定义颜色"}));
        t.action(p,"长按设置面板高度 · "+panelHeight()+"%",this::panelHeightDialog);
    }
    private void migratePalette(){
        if(local.getBoolean("common_palette_v1",false))return;
        int old=local.getInt("ui_color",-1);int[] map={3,1,2,4,0,7};
        local.edit().putInt("ui_color",old>=0&&old<map.length?map[old]:2).putBoolean("common_palette_v1",true).apply();
    }
    int panelHeight(){return Math.max(35,Math.min(95,local.getInt("ui_panel_height",78)));}
    private void panelHeightDialog(){
        var t=theme();var box=t.column();box.setPadding(t.dp(20),t.dp(12),t.dp(20),t.dp(12));
        var label=t.label(panelHeight()+"%",18,t.text,true);box.addView(label);
        var seek=new SeekBar(t.dialogContext());seek.setMax(60);seek.setProgress(panelHeight()-35);box.addView(seek);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int n,boolean user){label.setText((35+n)+"%");}});
        t.dialog().setTitle("模块长按设置面板高度").setView(box).setNegativeButton("取消",null).setPositiveButton("保存",(d,w)->{local.edit().putInt("ui_panel_height",35+seek.getProgress()).apply();showTab(tab);}).show();
    }
    private void appearanceChoice(String title,String key,String[] values){
        int selected=Math.max(0,Math.min(values.length-1,local.getInt(key,0)));
        theme().dialog().setTitle(title).setSingleChoiceItems(values,selected,(d,n)->{d.dismiss();if(key.equals("ui_color")&&n==7){customColor();return;}local.edit().putInt(key,n).apply();showTab(tab);}).setNegativeButton("取消",null).show();
    }
    private void customColor(){
        var edit=new EditText(theme().dialogContext());edit.setSingleLine(true);edit.setText(String.format(Locale.ROOT,"#%06X",local.getInt("ui_custom_rgb",0xff287c68)&0xffffff));
        var d=theme().dialog().setTitle("自定义 HEX 颜色").setView(edit).setNegativeButton("取消",null).setPositiveButton("应用",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{String s=edit.getText().toString().trim();if(!s.matches("#[0-9a-fA-F]{6}")){edit.setError("请输入 #RRGGBB");return;}local.edit().putInt("ui_color",7).putInt("ui_custom_rgb",android.graphics.Color.parseColor(s)).apply();d.dismiss();showTab(tab);}));d.show();
    }
    private void safeConnect(){
        if(!ready)return;
        try{
            try{var target=getPackageManager().getPackageInfo(Options.TARGET,0);targetSummary="抖音 "+target.versionName+"（"+target.getLongVersionCode()+"）"+(target.getLongVersionCode()==Options.BUILD?" · 静态分析参考":" · 动态匹配");}catch(android.content.pm.PackageManager.NameNotFoundException e){targetSummary="未找到国内版抖音";}
            SettingsConnection service=((YDouyinApp)getApplication()).service();
            if(service!=connected||preferences==null){preferences=null;connected=service;if(service!=null)try{if(service.apiVersion()>=102)preferences=service.preferences(Options.GROUP);}catch(RuntimeException|LinkageError ignored){}}
            connectionSummary="等待 LSPosed API 102，请启用模块及抖音作用域";
            String failure=((YDouyinApp)getApplication()).bridgeFailure();if(failure!=null)connectionSummary+="\n"+failure;
            if(preferences!=null)try{connectionSummary=service.frameworkName()+" · API "+service.apiVersion()+(service.hasScope(Options.TARGET)?" · 抖音作用域已启用":" · 请勾选抖音作用域");}catch(RuntimeException|LinkageError e){connectionSummary="远程设置已连接";}
            showTab(tab);
        }catch(RuntimeException|LinkageError failure){startupFailure(failure);}
    }
    private void startupFailure(Throwable failure){ready=false;preferences=null;((YDouyinApp)getApplication()).removeObserver(serviceObserver);String report=StartupDiagnostics.describe("SettingsActivity",failure);DiagnosticEvents.record("APP settings UI failure "+failure.getClass().getSimpleName());var s=new ScrollView(this);var p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);var title=new TextView(this);title.setText("YDouyin 设置启动失败\n"+report);title.setTextIsSelectable(true);p.addView(title);var b=new Button(this);b.setText("分享启动诊断");b.setOnClickListener(v->share(report));p.addView(b);var retry=new Button(this);retry.setText("重试");retry.setOnClickListener(v->recreate());p.addView(retry);s.addView(p);setContentView(s);}
    void write(Map<String,Object> changes,Consumer<String> callback){SettingsStore.write(preferences,changes,callback);}
    void notifyUser(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private boolean connected(){if(preferences!=null)return true;notifyUser("请先连接 LSPosed");return false;}
    private void openDouyin(){Intent intent=getPackageManager().getLaunchIntentForPackage(Options.TARGET);if(intent!=null)startActivity(intent);else notifyUser("未找到国内版抖音");}
    private void restartDouyin(){
        theme().dialog().setTitle("重启抖音").setMessage("通过 Root 强制停止抖音后重新打开；不会清除账号或缓存。需要 Root 授权。").setNegativeButton("取消",null).setPositiveButton("确认",(d,w)->{
            new Thread(()->{boolean ok=false;java.lang.Process process=null;try{process=new ProcessBuilder("su","-c","am force-stop "+Options.TARGET).redirectErrorStream(true).start();ok=process.waitFor(12,java.util.concurrent.TimeUnit.SECONDS)&&process.exitValue()==0;}catch(Exception ignored){}finally{if(process!=null&&process.isAlive())process.destroyForcibly();}final boolean success=ok;runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){if(success)openDouyin();else notifyUser("无法重启，请手动强制停止抖音后重新打开");}});},"YDouyin-Restart").start();
        }).show();
    }
    private void share(String report){startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,report),"分享 YDouyin 诊断"));}
    private void shareDiagnostics(){DiagnosticExportActivity.open(this); }
    private void resetMappings(){if(!connected())return;theme().dialog().setTitle("重新扫描动态 Hook").setMessage("下次完全退出并重启抖音时重新扫描；保留其他设置。").setNegativeButton("取消",null).setPositiveButton("确认",(d,w)->write(Map.of("mappingResetToken",UUID.randomUUID().toString()),e->notifyUser(e==null?"已请求重新扫描":e))).show();}
    private void resetDefaults(){if(!connected())return;theme().dialog().setTitle("恢复默认设置").setMessage("重置全部模块功能配置，不删除账号、观看或下载记录。模块外观保留。").setNegativeButton("取消",null).setPositiveButton("恢复",(d,w)->apply(SettingsStore.defaults())).show();}
    private void apply(Map<String,Object> values){write(values,e->{if(!isFinishing()&&!isDestroyed()){notifyUser(e==null?"设置已保存":e);showTab(tab);}});}
    private void pickBackup(boolean export){if(!connected())return;Intent i=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE);if(export)i.putExtra(Intent.EXTRA_TITLE,"YDouyin-settings.json");try{startActivityForResult(i,export?EXPORT_SETTINGS:IMPORT_SETTINGS);}catch(RuntimeException e){notifyUser("系统文件选择器不可用");}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null||!connected())return;try{
        Uri uri=data.getData();
        if(request==EXPORT_SETTINGS){try(var output=getContentResolver().openOutputStream(uri,"wt")){if(output==null)throw new IOException();output.write(SettingsStore.snapshot(preferences).toString(2).getBytes(StandardCharsets.UTF_8));}notifyUser("设置已备份");}
        if(request==IMPORT_SETTINGS){try(var input=getContentResolver().openInputStream(uri)){if(input==null)throw new IOException();var out=new ByteArrayOutputStream();byte[] buf=new byte[4096];for(int n;(n=input.read(buf))!=-1;){if(out.size()+n>MAX_BACKUP_BYTES)throw new IOException();out.write(buf,0,n);}preview(SettingsStore.importValues(new JSONObject(out.toString(StandardCharsets.UTF_8.name()))));}}
    }catch(IOException|JSONException|RuntimeException e){notifyUser("设置文件无法处理，请检查格式");}}
    private void preview(Map<String,Object> values){
        if(!connected())return;int changed=0;var names=new ArrayList<String>();for(var e:values.entrySet()){var item=SettingsCatalog.item(e.getKey());if(item!=null&&!Objects.equals(e.getValue(),SettingsStore.read(preferences,item))){changed++;if(names.size()<12)names.add(item.title());}}
        theme().dialog().setTitle("恢复设置预览").setMessage("将修改 "+changed+" 项\n"+String.join("\n",names)+(changed>12?"\n…":"")+"\n未包含的设置保持不变。").setNegativeButton("取消",null).setPositiveButton("应用",(d,w)->apply(values)).show();
    }
    private void profiles(){
        if(!connected())return;var profiles=getSharedPreferences("ydouyin_profiles",MODE_PRIVATE);String[] labels=new String[5];for(int n=0;n<5;n++)labels[n]="方案 "+(n+1)+(profiles.contains("slot_"+n)?" · 已保存":" · 空");
        theme().dialog().setTitle("本地配置方案").setItems(labels,(d,n)->{String key="slot_"+n;theme().dialog().setTitle(labels[n]).setItems(new String[]{"保存当前设置","应用方案","删除方案"},(x,k)->{
            if(k==0)theme().dialog().setMessage("覆盖此配置方案？").setNegativeButton("取消",null).setPositiveButton("保存",(a,b)->{try{profiles.edit().putString(key,SettingsStore.snapshot(preferences).toString()).apply();notifyUser("方案已保存");}catch(Exception e){notifyUser("保存失败");}}).show();
            else if(k==1){String value=profiles.getString(key,null);if(value==null){notifyUser("方案为空");return;}try{preview(SettingsStore.importValues(new JSONObject(value)));}catch(Exception e){notifyUser("方案无法读取");}}
            else theme().dialog().setMessage("删除此方案？不改变当前设置。").setNegativeButton("取消",null).setPositiveButton("删除",(a,b)->profiles.edit().remove(key).apply()).show();
        }).show();}).setNegativeButton("关闭",null).show();
    }
}

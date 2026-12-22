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
import com.yagay.xhongguo.ui.CommonCatalogHost;
import com.yagay.xhongguo.ui.CommonDashboardCards;
import com.yagay.xhongguo.ui.CommonDashboardPages;
import com.yagay.xhongguo.ui.CommonDetailDialogs;

/** Standalone dashboard; the compact entry uses the very same SettingsSurface. */
public class SettingsActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.yagay.common.sdk.plugin.YPluginRuntime.wrap(base));
    }

    private static final int EXPORT_SETTINGS=102,IMPORT_SETTINGS=103,MAX_BACKUP_BYTES=65_536;
    private final Runnable serviceObserver=this::safeConnect;
    private SharedPreferences preferences,local;
    private SettingsConnection connected;
    private static final String REFERENCE="通用 Hook / 动态 Hook · 不限制版本号";
    private String targetSummary="未安装或无法读取",connectionSummary="等待 LSPosed 连接",compatibility="待检测";
    private boolean targetInstalled,masterSaving,rootOperationRunning;
    private String rootStatus="尚未检测",stopStatus="";
    private LinearLayout shell;
    private CommonCatalogHost dashboard;
    private CommonDashboardPages.StatusSlots statusSlots;
    private final CommonDashboardCards.EvidenceExpansion evidenceExpansion=new CommonDashboardCards.EvidenceExpansion();
    private final android.os.Handler dashboardHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable dashboardRefresh=this::refreshDashboardAfterChange;
    private CompoundButton master;
    private String savedFeaturePage;
    private final Map<String,Object> confirmedSettings=new LinkedHashMap<>();
    private boolean pendingAppearance;
    private long targetBuild;
    private com.yagay.hook.CommonRuntimeSnapshot.Snapshot runtimeEvidence;
    private boolean evidenceReading;
    private com.yagay.xhongguo.ui.CommonModuleUpdater moduleUpdater;
    private com.yagay.xhongguo.ui.CommonModuleEntry moduleEntry;
    private SharedPreferences listenedPrefs;
    private final SharedPreferences.OnSharedPreferenceChangeListener dashboardPrefs=(p,k)->runOnUiThread(this::onDashboardPreferenceChanged);
    private SettingsSurface surface;
    private int tab;
    private boolean ready;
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
            if(state!=null){savedFeaturePage=state.getString("common_feature_page");evidenceExpansion.setExpanded(state.getString("evidence_group"));int[] saved=state.getIntArray("dashboard_scroll");if(saved!=null&&saved.length==offsets.length)System.arraycopy(saved,0,offsets,0,offsets.length);}
            buildShell(state);ready=true;DiagnosticEvents.record("APP settings UI ready");safeConnect();
            if(!panelMode()&&state==null)entry().handle(getIntent());
        }catch(RuntimeException|LinkageError failure){startupFailure(failure);}
    }
    @Override protected void onResume(){super.onResume();if(ready){((YDouyinApp)getApplication()).observe(serviceObserver);safeConnect();applyWindowAppearance();if(!panelMode()){readTarget();loadTransferredEvidence();refreshDashboard();autoReadRuntimeEvidence();entry().refresh(false);}}}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(ready&&!panelMode()){safeConnect();entry().handle(intent);}}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){super.onRequestPermissionsResult(code,permissions,results);if(!panelMode())entry().permissionResult(code,results);}
    @Override protected void onPause(){dashboardHandler.removeCallbacks(dashboardRefresh);if(dashboard!=null)dashboard.flushDraft();listenPrefs(null);((YDouyinApp)getApplication()).removeObserver(serviceObserver);super.onPause();}
    @Override protected void onDestroy(){dashboardHandler.removeCallbacks(dashboardRefresh);listenPrefs(null);((YDouyinApp)getApplication()).removeObserver(serviceObserver);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putInt("tab",tab);state.putString("evidence_group",evidenceExpansion.getExpanded());if(dashboard!=null)state.putString("common_feature_page",dashboard.currentPage());rememberOffsets();state.putIntArray("dashboard_scroll",offsets.clone());if(surface!=null)surface.saveState(state);}
    @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);if(ready)rebuildAppearance();}
    @Override public void onBackPressed(){if(dashboard!=null&&dashboard.back())return;if(panelMode()&&surface!=null&&surface.back())return;super.onBackPressed();}
    private void buildShell(Bundle state){
        if(panelMode()){
            surface=new SettingsSurface(this);surface.restore(state);
            shell=theme().column();shell.addView(surface.view(),new LinearLayout.LayoutParams(-1,-1));
            setContentView(shell);surface.refresh();return;
        }
        readTarget();buildDashboard();
    }
    private void rememberOffsets(){if(dashboard!=null)for(int n:new int[]{0,2,3})offsets[n]=dashboard.dashboardOffset(n);}
    private void rebuildAppearance(){
        if(panelMode()){surface.refresh();return;}
        rememberOffsets();
        if(dashboard!=null){dashboard.flushDraft();if(masterSaving||dashboard.isSaving()){pendingAppearance=true;return;}savedFeaturePage=dashboard.currentPage();}
        buildDashboard();
    }
    private void buildDashboard(){
        var t=theme();
        var host=new CommonCatalogHost(this,t.shared,local,
            new int[]{R.drawable.yd_nav_home,R.drawable.yd_nav_features,R.drawable.yd_nav_status,R.drawable.yd_nav_tools},
            "moduleEnabled",com.yagay.common.ModuleCapabilities.only(SettingsCatalog.all().stream().map(SettingsCatalog.Item::key).collect(java.util.stream.Collectors.toSet())),new String[]{"首页","功能","状态","工具"});
        host.useDashboardLayout("YDouyin");host.compactDashboard(true);
        host.rememberPosition(true);
        var cleanup=SettingsCatalog.all().stream().filter(SettingsCatalog::bulk).map(SettingsCatalog.Item::key).toList();
        host.cleanupKeys(cleanup);host.checkboxKeys(cleanup);
        host.parentMasterKeys(SettingsCatalog.all().stream().filter(SettingsCatalog::master).map(SettingsCatalog.Item::key).toList());
        if(local.contains("favorite_order")||local.contains("favorites")){
            var old=new LinkedHashSet<String>(Arrays.asList(local.getString("favorite_order","").split(",")));
            old.addAll(local.getStringSet("favorites",Set.of()));old.removeIf(k->SettingsCatalog.item(k)==null);
            host.migrateFavorites(old);
        }
        host.defaultFavorites(List.of("nativePanelCleanup","diagnostics"));
        host.onCategoryReset(id->resetFeatureCategory(id));
        int icon=getApplicationInfo().icon!=0?getApplicationInfo().icon:android.R.drawable.ic_menu_manage;
        host.detailedDashboardHome("Y抖音","模块 "+moduleVersion(),icon,preferences==null?"等待 LSPosed 连接":"尚未收到宿主证据",preferences!=null,
            new CommonCatalogHost.DashboardClient("抖音",Options.TARGET,targetInstalled,targetSummary,compatibility),REFERENCE,
            this::openDouyin,this::restartDouyin,this::shareDiagnostics,this::safeConnect,this::openReleases,updater().statusText());
        master=host.toggle(host.content(0),"moduleEnabled","模块总开关","首次启用需要重启宿主",
            Boolean.TRUE.equals(currentSettings().get("moduleEnabled")),"");
        buildFeatureCatalog(host);
        host.setEditingEnabled(preferences!=null,"LSPosed 未连接 · 只读");
        host.setOnDraftChanged(this::saveMaster);
        host.setStatusRefresh(()->requestRuntimeEvidence(false));
        dashboard=host;
        statusSlots=CommonDashboardPages.status(t.shared,host.content(2),rootStatus,this::checkRoot,
            moduleVersion(),REFERENCE,"不限制版本号；Hook 注册不等于实际生效，未确认能力保留原生行为。",
            List.of(action("功能检测详情","查看逐项配置及证据边界","status",false,this::showFeatureStatus),
                action("读取宿主运行证据","优先读取已同步证据 · Root 备用","file",false,()->requestRuntimeEvidence(false)),
                action("动态清理与原生分析","在抖音长按菜单查看宿主运行证据","scan",false,this::openDiagnosticSettings)),
            List.of(action("导出诊断日志","用于核对运行与失效原因","export",false,this::shareDiagnostics)));
        var evidenceGroups=new ArrayList<CommonDashboardCards.EvidenceGroup>();
        for(String group:List.of("模块与配置","播放与原生接口","系统媒体与后台播放","界面与原生菜单","广告与内容过滤","动态清理与业务发现"))
            evidenceGroups.add(new CommonDashboardCards.EvidenceGroup(group,List.of(new CommonDetailDialogs.Detail("待检测","尚未收到当前版本宿主证据","请在抖音长按菜单打开 YDouyin 设置以同步证据"))));
        statusSlots.getCards().evidenceGroups(statusSlots.getEvidence(),evidenceGroups,evidenceExpansion);
        renderTools();
        shell=host.getView();
        shell.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            @Override public void onViewAttachedToWindow(View v){v.requestApplyInsets();v.post(()->{if(v==shell)applyWindowAppearance();});}
            @Override public void onViewDetachedFromWindow(View v){}
        });
        setContentView(shell);shell.requestApplyInsets();
        host.onRouteChanged(route->{
            if(dashboard!=host)return;tab=route;
            refreshDashboard();
        });
        int wanted=tab;host.finishCatalog();
        if(savedFeaturePage!=null){host.restoreCategory(savedFeaturePage);savedFeaturePage=null;}
        host.select(wanted);for(int n:new int[]{0,2,3})host.restoreDashboardOffset(n,offsets[n]);
        refreshDashboard();applyWindowAppearance();
    }
    private void applyWindowAppearance(){
        if(!ready||panelMode()||shell==null||!shell.isAttachedToWindow()||isFinishing()||isDestroyed())return;
        if(dashboard!=null)dashboard.refreshSystemBars();
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);if(hasFocus)applyWindowAppearance();}
    void surfaceNavigation(boolean root){if(dashboard!=null)dashboard.externalFeatureRoot(root);}
    private void showTab(int next){
        tab=Math.max(0,Math.min(3,next));
        if(panelMode()){surface.refresh();return;}
        if(dashboard!=null){dashboard.select(tab);refreshDashboard();}
    }
    private void readTarget(){
        targetInstalled=false;targetBuild=0;targetSummary="未安装或无法读取";compatibility="未安装或无法读取";
        try{
            var pi=getPackageManager().getPackageInfo(Options.TARGET,0);
            targetInstalled=true;targetBuild=pi.getLongVersionCode();
            targetSummary=pi.versionName+" ("+pi.getLongVersionCode()+")";
            compatibility="通用动态适配 · 按实际 Hook 证据判断";
        }catch(Exception ignored){}
    }
    private String moduleVersion(){try{PackageInfo i=getPackageManager().getPackageInfo(getPackageName(),0);return i.versionName+" ("+i.getLongVersionCode()+")";}catch(Exception e){return "未知";}}
    private void onDashboardPreferenceChanged(){
        if(!ready||isFinishing()||isDestroyed())return;
        dashboardHandler.removeCallbacks(dashboardRefresh);dashboardHandler.postDelayed(dashboardRefresh,120);
    }
    private void refreshDashboardAfterChange(){
        if(!ready||isFinishing()||isDestroyed())return;
        if(surface!=null)surface.connectionChanged();
        refreshDashboard();
    }
    private void listenPrefs(SharedPreferences next){
        if(listenedPrefs==next)return;
        if(listenedPrefs!=null)try{listenedPrefs.unregisterOnSharedPreferenceChangeListener(dashboardPrefs);}catch(RuntimeException|LinkageError ignored){}
        listenedPrefs=next;
        if(next!=null)try{next.registerOnSharedPreferenceChangeListener(dashboardPrefs);}catch(RuntimeException|LinkageError ignored){}
    }
    private Map<String,Object> currentSettings(){
        if(preferences!=null){
            var values=new LinkedHashMap<String,Object>();
            for(var item:SettingsCatalog.all())values.put(item.key(),SettingsStore.read(preferences,item));
            confirmedSettings.clear();confirmedSettings.putAll(values);
        }
        return confirmedSettings.isEmpty()?SettingsStore.defaults():new LinkedHashMap<>(confirmedSettings);
    }
    private void buildFeatureCatalog(CommonCatalogHost host){
        var initial=currentSettings();
        for(var page:SettingsCatalog.Page.values()){
            String id=page.name();
            com.yagay.xhongguo.ui.CommonCategories.register(host,id,SettingsCatalog.commonId(page),page.summary);
            var registeredChildren=new LinkedHashSet<String>();
            for(var entry:com.yagay.common.SettingsTools.groups(SettingsCatalog.page(page),SettingsCatalog.Item::group).entrySet()){
                String group=entry.getKey();var info=SettingsCatalog.groupInfo(group);
                String route=id;
                if(page==SettingsCatalog.Page.CLEANUP){var child=SettingsCatalog.cleanupRoute(group);route=child.id();if(registeredChildren.add(route))host.subcategory(id,route,child.title(),child.summary(),child.icon());}
                var body=host.pageGroup(route,group,info.summary(),info.icon());
                var items=entry.getValue();var masters=items.stream().filter(SettingsCatalog::master).toList();
                for(var item:masters)if(!item.key().equals("moduleEnabled"))addCatalogItem(host,body,item,initial.get(item.key()));
                int leading=body.getChildCount();
                for(var sub:com.yagay.common.SettingsTools.groups(items.stream().filter(i->!masters.contains(i)).toList(),SettingsCatalog::subsection).entrySet()){
                    var target=sub.getKey().isBlank()?body:host.subsection(body,sub.getKey(),SettingsCatalog.subsectionIcon(sub.getKey()));
                    for(var item:sub.getValue())addCatalogItem(host,target,item,initial.get(item.key()));
                }
                host.bulkActions(body,items.stream().filter(SettingsCatalog::bulk).map(SettingsCatalog.Item::key).toList(),leading);
            }
        }
        addModuleActions(host);
        var routes=new LinkedHashMap<String,List<String>>();
        for(var page:SettingsCatalog.Page.values())for(var item:SettingsCatalog.page(page))if(!item.key().equals("moduleEnabled")){
            String route=page==SettingsCatalog.Page.CLEANUP?SettingsCatalog.cleanupRoute(item.group()).id():page.name();
            routes.computeIfAbsent(route,k->new ArrayList<>()).add(item.key());
        }
        com.yagay.xhongguo.ui.CommonCategories.validate(routes,SettingsCatalog.all().stream().filter(i->!i.key().equals("moduleEnabled")).map(SettingsCatalog.Item::key).toList());
        for(var item:SettingsCatalog.all()){
            var parents=new ArrayList<String>();if(item.parent()!=null)parents.add(item.parent());
            if(item.key().equals("filterWatched")&&!parents.contains("enabled"))parents.add("enabled");
            if(!parents.isEmpty())host.setDependencies(item.key(),parents);
        }
    }
    private void addModuleActions(CommonCatalogHost host){
        String module=SettingsCatalog.Page.MODULE.name();
        host.subcategory(module,"module_appearance","模块外观与交互","主题、密度、配色","palette");
        var appearanceGroup=host.pageDirectGroup("module_appearance");
        for(var row:com.yagay.xhongguo.ui.CommonAppearance.rows(theme().shared,local,this::rebuildAppearance,()->notifyUser("保存外观失败")))
            host.searchableAction(appearanceGroup,row.getKey(),row.getTitle(),"",row.getIcon(),row.getValue(),row.getRun());
        host.subcategory(module,"module_local_panel","模块设置面板","仅调整 YDouyin 自身长按设置面板","panel-bottom");
        var panel=host.pageDirectGroup("module_local_panel");
        host.searchableAction(panel,"action_panel_height","模块设置面板高度","与抖音原生长按菜单高度上限不同","panel-bottom",panelHeight()+"%",this::panelHeightDialog);
        host.subcategory(module,"module_system_entry","系统快捷入口","通知栏及桌面图标","bell");
        var entries=host.pageDirectGroup("module_system_entry");
        host.searchableAction(entries,"action_notification","通知栏模块快捷入口","按需启用","bell","",()->entry().configure());
        host.searchableAction(entries,"action_launcher","隐藏／恢复桌面图标","保留 LSPosed 设置入口","eye-off","",()->entry().launcherVisibility(new ComponentName(this,getPackageName()+".LauncherAlias")));
    }
    private void addCatalogItem(CommonCatalogHost host,LinearLayout parent,SettingsCatalog.Item item,Object initial){
        String key=item.key(),hint=item.hint();
        if(item.kind()==SettingsCatalog.Kind.FLAG){
            host.toggle(parent,key,item.title(),hint,Boolean.TRUE.equals(initial),hint);
        }else{
            host.managedValue(parent,key,item.title(),hint,initial,value->{
                if(item.kind()==SettingsCatalog.Kind.CHOICE)return SettingsRegistry.controlChoice(key)?controlLabel((Integer)value):SettingsRegistry.labels(key)[(Integer)value];
                String text=String.valueOf(value);return text.isBlank()?"未设置":text.length()>100?text.substring(0,100)+"…":text;
            },(value,apply)->{
                if(item.kind()==SettingsCatalog.Kind.CHOICE){
                    if(SettingsRegistry.controlChoice(key)){editControlChoice(theme().shared,item.title(),key,(Integer)value,apply);return;}
                    com.yagay.xhongguo.ui.CommonSettingsEditors.choices(theme().shared,item.title(),SettingsRegistry.labels(key),(Integer)value,n->{apply.accept(n);return kotlin.Unit.INSTANCE;});
                }else{
                    var spec=SettingsCatalog.field(key);
                    com.yagay.xhongguo.ui.CommonSettingsEditors.edit(theme().shared,item.title(),String.valueOf(value),hint,spec.fallback() instanceof Integer,spec::parse,parsed->{apply.accept(parsed);return kotlin.Unit.INSTANCE;});
                }
            });
        }
        host.featureMeta(key,item.group(),"");
    }
    static String controlLabel(int value){
        return switch(value){case 5->"隐藏";case 2->"显示 · 75%";case 3->"显示 · 50%";case 4->"显示 · 25%";case 0->"跟随统一设置";default->"显示";};
    }
    static void editControlChoice(com.yagay.xhongguo.ui.UiTheme theme,String title,String key,int value,java.util.function.Consumer<Object> apply){
        com.yagay.xhongguo.ui.CommonSettingsEditors.choices(theme,title,new String[]{"显示","隐藏","高级透明度…"},value==5?1:value==1?0:2,n->{
            if(n==2)com.yagay.xhongguo.ui.CommonSettingsEditors.choices(theme,title+" · 高级透明度",SettingsRegistry.labels(key),value,m->{apply.accept(m);return kotlin.Unit.INSTANCE;});
            else apply.accept(n==1?5:1);
            return kotlin.Unit.INSTANCE;
        });
    }
    private void resetFeatureCategory(String id){
        if(!connected()||masterSaving)return;
        var changes=new LinkedHashMap<String,Object>();for(String key:dashboard.categoryKeys(id))if(!key.equals("moduleEnabled"))changes.put(key,SettingsStore.defaultValue(SettingsCatalog.item(key)));
        if(changes.isEmpty())return;
        com.yagay.xhongguo.ui.CommonSettingsPage.confirm(theme().shared,"重置当前页面","仅恢复本页功能配置，保留模块总开关。","恢复",()->{apply(changes);return kotlin.Unit.INSTANCE;});
    }
    private void saveMaster(){
        var host=dashboard;var bound=preferences;
        if(host==null||masterSaving)return;
        var delta=host.draftChanges();if(delta.isEmpty())return;
        if(bound==null){host.validatedSaveFinished(false,currentSettings());return;}
        masterSaving=true;host.validatedSaveStarted();host.setEditingEnabled(false,"正在保存设置");
        // Keep the original native validation, including dependent duration ranges.
        SettingsStore.write(bound,delta,error->{
            masterSaving=false;
            if(isDestroyed()||isFinishing())return;
            boolean success=error==null&&preferences==bound;
            if(!success)notifyUser(error==null?"连接已变化，请重新检查配置":error);
            if(dashboard==host)host.validatedSaveFinished(success,currentSettings());
            refreshDashboard();
            if(pendingAppearance){pendingAppearance=false;rebuildAppearance();}
        });
    }
    private void refreshDashboard(){
        if(dashboard==null||statusSlots==null)return;
        dashboard.setEditingEnabled(preferences!=null&&!masterSaving,masterSaving?"正在保存设置":"LSPosed 未连接 · 只读");
        if(!masterSaving&&preferences!=null)dashboard.syncExternal(currentSettings(),Map.of());
        boolean observed=runtimeEvidence!=null&&runtimeEvidence.build()==targetBuild;
        if(!observed)runtimeEvidence=null;
        String runtimeStatus=observed?"有历史运行快照 · "+new java.text.SimpleDateFormat("MM-dd HH:mm:ss",Locale.getDefault()).format(new Date(runtimeEvidence.time())):preferences==null?"等待 LSPosed 连接":"尚未读取宿主运行证据";
        dashboard.updateDashboardClient(new CommonCatalogHost.DashboardClient("抖音",Options.TARGET,targetInstalled,targetSummary,compatibility),runtimeStatus,preferences!=null,observed);
        var cards=statusSlots.getCards();var client=statusSlots.getClient();client.removeAllViews();
        cards.clientSummary(client,"抖音",Options.TARGET,targetInstalled,targetSummary,compatibility,observed?runtimeStatus:connectionSummary,preferences!=null,observed);
        var counts=statusSlots.getCounts();counts.removeAllViews();
        var configured=new LinkedHashMap<String,Integer>();
        if(observed){
            for(var row:runtimeEvidence.rows())configured.merge(com.yagay.hook.CommonRuntimeSnapshot.title(row.state()),1,Integer::sum);
        }else if(preferences!=null){
            int on=0,off=0;
            for(var item:SettingsCatalog.all())if(item.kind()==SettingsCatalog.Kind.FLAG){
                if(Boolean.TRUE.equals(SettingsStore.read(preferences,item)))on++;else off++;
            }
            configured.put("已开启配置",on);configured.put("未开启配置",off);
        }
        cards.statusCounts(counts,configured,observed?runtimeStatus+" · 共享入口证据，不代表逐项生效":preferences==null?"未连接 LSPosed，无法读取已保存配置。":"配置统计不代表 Hook 已注册或实际生效。");
        var groups=new LinkedHashMap<String,List<CommonDetailDialogs.Detail>>();
        for(var page:SettingsCatalog.Page.values())groups.put(page.title,new ArrayList<>());
        if(observed)for(var row:runtimeEvidence.rows()){
            var item=SettingsCatalog.item(row.key());if(item==null)continue;
            String state=com.yagay.hook.CommonRuntimeSnapshot.title(row.state());
            groups.get(item.page().title).add(new CommonDetailDialogs.Detail(state,item.title(),com.yagay.hook.CommonRuntimeSnapshot.describe(row)));
            dashboard.featureEvidence(item.key(),"最近宿主证据："+state);
        }
        else for(var item:SettingsCatalog.all())dashboard.featureEvidence(item.key(),"");
        var sections=new ArrayList<CommonDashboardCards.EvidenceGroup>();
        groups.forEach((title,entries)->sections.add(new CommonDashboardCards.EvidenceGroup(title,entries)));
        cards.evidenceGroups(statusSlots.getEvidence(),sections,evidenceExpansion);
        dashboard.refreshEvidence();
        statusSlots.getRoot().value(rootStatus);
        if(!panelMode())entry().refresh(false);
    }
    private void showFeatureStatus(){
        if(runtimeEvidence!=null&&runtimeEvidence.build()==targetBuild){
            var details=new ArrayList<CommonDetailDialogs.Detail>();
            for(var row:runtimeEvidence.rows()){
                var item=SettingsCatalog.item(row.key());if(item!=null)details.add(new CommonDetailDialogs.Detail(com.yagay.hook.CommonRuntimeSnapshot.title(row.state()),item.title(),com.yagay.hook.CommonRuntimeSnapshot.describe(row)));
            }
            CommonDetailDialogs.details(theme().shared,"抖音功能检测","历史宿主快照；共享入口注册与回调不代表单项功能已生效。",details,true);return;
        }
        var rows=new ArrayList<CommonDetailDialogs.Detail>();
        for(var item:SettingsCatalog.all()){
            String value="配置不可读";
            if(preferences!=null){
                Object raw=SettingsStore.read(preferences,item);
                value=switch(item.kind()){
                    case FLAG->Boolean.TRUE.equals(raw)?"已开启配置":"未开启配置";
                    case CHOICE->SettingsRegistry.labels(item.key())[(Integer)raw];
                    case FIELD->"已读取配置（内容不展示）";
                };
            }
            rows.add(new CommonDetailDialogs.Detail(item.page().title,item.title(),value+" · 宿主运行证据未取得"));
        }
        CommonDetailDialogs.details(theme().shared,"抖音功能检测","此页仅展示独立模块可读取的配置。未取得宿主快照，不能标记已注册、已观察或生效。",rows,true);
    }
    private void loadTransferredEvidence(){var saved=RuntimeEvidenceProvider.read(this);if(saved!=null&&(runtimeEvidence==null||saved.time()>=runtimeEvidence.time()))runtimeEvidence=saved;}
    private void autoReadRuntimeEvidence(){
        if(!targetInstalled||evidenceReading||!getSharedPreferences("diagnostic_export",MODE_PRIVATE).getBoolean("auto_root",false))return;
        readRuntimeEvidence(false,false);
    }
    private void readRuntimeEvidence(boolean open,boolean notify){
        if(evidenceReading||!targetInstalled)return;evidenceReading=true;long build=targetBuild;
        new Thread(()->{var result=RootRuntimeEvidence.read(this);runOnUiThread(()->{evidenceReading=false;if(isDestroyed()||isFinishing())return;readTarget();if(build!=targetBuild)return;var value=result.snapshot();if(value!=null&&(runtimeEvidence==null||value.time()>=runtimeEvidence.time()))runtimeEvidence=value;refreshDashboard();if(value==null&&notify)notifyUser("未读取到宿主快照，请在抖音长按菜单打开 YDouyin 设置");else if(value!=null&&open)showFeatureStatus();});},"YDouyin-evidence-read").start();
    }
    private void requestRuntimeEvidence(boolean open){
        loadTransferredEvidence();refreshDashboard();
        if(runtimeEvidence!=null&&runtimeEvidence.build()==targetBuild){if(open)showFeatureStatus();else notifyUser("已读取最近一次宿主证据");return;}
        if(evidenceReading||!targetInstalled)return;
        theme().dialog().setTitle("读取宿主运行证据").setMessage("需要 Root 授权，只读取当前用户抖音的结构化诊断快照。先打开抖音并返回本模块以生成记录。不会读取内容或账号数据。")
            .setNegativeButton("取消",null).setPositiveButton("读取",(d,w)->{
                readRuntimeEvidence(open,true);
            }).show();
    }
    private static CommonDashboardPages.Action action(String title,String summary,String icon,boolean danger,Runnable callback){
        return new CommonDashboardPages.Action(title,summary,icon,danger,callback);
    }
    private static CommonDashboardPages.Section section(String title,CommonDashboardPages.Action... actions){
        return new CommonDashboardPages.Section(title,List.of(actions));
    }
    private void renderTools(){
        if(dashboard==null)return;var t=theme();
        CommonDashboardPages.standardTools(t.shared,dashboard.content(3),"抖音版本",List.of(action("当前安装版本",targetSummary+" · "+compatibility,"info",false,null),
                action("下载正式版","仅打开官方渠道，不保证提供指定历史版本","download",false,this::showHostDownload),
                action("抖音应用信息","系统应用管理","info",false,this::openHostInfo)),
            List.of(action("本地配置方案","保存和应用配置快照","folder",false,this::profiles),
                action("备份设置","","archive",false,()->pickBackup(true)),
                action("恢复设置","导入前预览差异","restore",false,()->pickBackup(false)),
                action("恢复默认设置","重置模块功能配置","reset",true,this::resetDefaults)),
            List.of(action("导出诊断日志","ZIP · Hook 与运行日志","export",false,this::shareDiagnostics),
                action("诊断设置","长按菜单诊断及原生分析入口","scan",false,this::openDiagnosticSettings),
                action("重新扫描动态 Hook","下次完全重启宿主生效","scan",false,this::resetMappings)),
            List.of(action("YDouyin 项目","查看源码、问题反馈及发布信息","code",false,()->openExternal("https://github.com/yagay/YDouyin")),
                action("检查模块更新","校验正式发布清单及安装签名","update",false,this::openReleases)),
            List.of(action("重新启动抖音","需要 Root，不清除账号或缓存","refresh",true,this::restartDouyin),
                action("强制停止抖音",stopStatus.isBlank()?"停止进程，不清除账号或缓存":stopStatus,"power",true,()->stopHost(false))),
            List.of()
        );
        var entryCards=new CommonDashboardCards(t.shared,dashboard.content(3));var group=entryCards.section("模块设置");
        entryCards.action(group,"模块外观与交互","主题、密度与配色","palette",false,()->dashboard.openCategory("module_appearance"));
        entryCards.action(group,"模块设置面板","调整模块设置面板高度","panel-bottom",false,()->dashboard.openCategory("module_local_panel"));
        entryCards.action(group,"系统快捷入口","通知栏及桌面图标","bell",false,()->dashboard.openCategory("module_system_entry"));
    }
    private void openDiagnosticSettings(){if(dashboard!=null)dashboard.locateSetting("nativePanelDiagnostics");else if(surface!=null)surface.open(SettingsCatalog.Page.MODULE,"nativePanelDiagnostics");}
    private void openExternal(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(RuntimeException e){notifyUser("无法打开链接");}}
    private com.yagay.xhongguo.ui.CommonModuleUpdater updater(){
        if(moduleUpdater==null)moduleUpdater=new com.yagay.xhongguo.ui.CommonModuleUpdater(this,"yagay/YDouyin","YDouyin-release.apk","latest.json",()->theme().shared,
            ()->{if(dashboard!=null)dashboard.updateDashboardUpdate(moduleUpdater.statusText());});
        return moduleUpdater;
    }
    private void openReleases(){updater().checkInteractive();}
    private com.yagay.xhongguo.ui.CommonModuleEntry entry(){
        if(moduleEntry==null)moduleEntry=new com.yagay.xhongguo.ui.CommonModuleEntry(this,local,"YDouyin",9102,9103,()->theme().shared,
            ()->new Intent(this,SettingsActivity.class),()->preferences!=null&&!masterSaving,
            ()->Boolean.TRUE.equals(SettingsStore.read(preferences,SettingsCatalog.item("moduleEnabled"))),
            ()->{if(master!=null&&master.isEnabled())master.setChecked(!master.isChecked());},this::restartDouyin);
        return moduleEntry;
    }
    private void showHostDownload(){theme().dialog().setTitle("下载抖音正式版").setMessage("使用抖音官方正式版，无指定版本要求。实际功能以动态匹配结果为准。").setNegativeButton("关闭",null).setPositiveButton("抖音官网",(d,w)->openExternal("https://www.douyin.com/")).show();}
    private void openHostInfo(){if(!com.yagay.common.CommonModuleActions.appInfo(this,Options.TARGET))notifyUser("无法打开应用信息");}
    private void checkRoot(){
        if(rootOperationRunning)return;rootOperationRunning=true;rootStatus="正在检测…";refreshDashboard();
        new Thread(()->{
            boolean ok=com.yagay.hook.CommonRootCommand.authorized();
            runOnUiThread(()->{rootOperationRunning=false;rootStatus=ok?"已授权":"未授权或不可用";if(!isFinishing()&&!isDestroyed())refreshDashboard();});
        },"YDouyin-root-check").start();
    }
    void appearance(LinearLayout p,UiTheme t){
        var cards=new CommonDashboardCards(t.shared,p);var group=cards.section("模块外观");
        for(var row:com.yagay.xhongguo.ui.CommonAppearance.rows(t.shared,local,this::rebuildAppearance,()->notifyUser("保存外观失败")))
            cards.action(group,row.getTitle(),row.getValue(),row.getIcon(),false,row.getRun());
        cards.action(group,"长按设置面板高度",panelHeight()+"%","panel-bottom",false,this::panelHeightDialog);
    }
    private void migratePalette(){
        if(local.getBoolean("common_palette_v1",false))return;
        int old=local.getInt("ui_color",-1);int[] map={3,1,2,4,0,7};
        local.edit().putInt("ui_color",old>=0&&old<map.length?map[old]:2).putBoolean("common_palette_v1",true).apply();
    }
    int panelHeight(){return Math.max(35,Math.min(95,local.getInt("ui_panel_height",78)));}
    private void panelHeightDialog(){
        com.yagay.xhongguo.ui.CommonSettingsEditors.percent(theme().shared,"模块长按设置面板高度",35,95,panelHeight(),null,n->{
            local.edit().putInt("ui_panel_height",n).apply();rebuildAppearance();return kotlin.Unit.INSTANCE;
        });
    }
    private void appearanceChoice(String title,String key,String[] values){
        int selected=Math.max(0,Math.min(values.length-1,local.getInt(key,0)));
        com.yagay.xhongguo.ui.CommonSettingsEditors.choices(theme().shared,title,values,selected,n->{
            if(key.equals("ui_color")&&n==7){customColor();return kotlin.Unit.INSTANCE;}
            local.edit().putInt(key,n).apply();rebuildAppearance();return kotlin.Unit.INSTANCE;
        });
    }
    private void choosePalette(){
        var current=theme().shared;
        com.yagay.xhongguo.ui.CommonPaletteEditor.choose(current,"主题颜色",current.getPaletteId(),id->{
            if(id==com.yagay.xhongguo.ui.UiPalette.CUSTOM)customColor();
            else{local.edit().putInt("ui_color",id).apply();rebuildAppearance();}
            return kotlin.Unit.INSTANCE;
        });
    }
    private void customColor(){
        var current=theme().shared;
        com.yagay.xhongguo.ui.CommonPaletteEditor.custom(current,current.getCustomRgb(),(rgb,done)->{
            local.edit().putInt("ui_color",com.yagay.xhongguo.ui.UiPalette.CUSTOM).putInt("ui_custom_rgb",rgb).apply();
            done.run();rebuildAppearance();return kotlin.Unit.INSTANCE;
        });
    }
    private void safeConnect(){
        if(!ready)return;
        try{
            String previousTarget=targetSummary;boolean previousInstalled=targetInstalled;readTarget();
            SettingsConnection service=((YDouyinApp)getApplication()).service();
            if(service!=connected||preferences==null){preferences=null;connected=service;if(service!=null)try{if(service.apiVersion()>=102)preferences=service.preferences(Options.GROUP);}catch(RuntimeException|LinkageError ignored){}}
            connectionSummary="等待 LSPosed API 102，请启用模块及抖音作用域";
            String failure=((YDouyinApp)getApplication()).bridgeFailure();if(failure!=null)connectionSummary+="\n"+failure;
            if(preferences!=null)try{connectionSummary=service.frameworkName()+" · API "+service.apiVersion()+(service.hasScope(Options.TARGET)?" · 抖音作用域已启用":" · 请勾选抖音作用域");}catch(RuntimeException|LinkageError e){connectionSummary="远程设置已连接";}
            // The feature surface already exists. Update bindings instead of replacing
            // its toolbar, search field and scroll tree on every service notification.
            listenPrefs(preferences);
            if(surface!=null)surface.connectionChanged();
            if(!panelMode()&&dashboard!=null&&(previousInstalled!=targetInstalled||!previousTarget.equals(targetSummary))&&!masterSaving)rebuildAppearance();
            else refreshDashboard();
        }catch(RuntimeException|LinkageError failure){startupFailure(failure);}
    }
    private void startupFailure(Throwable failure){ready=false;preferences=null;((YDouyinApp)getApplication()).removeObserver(serviceObserver);String report=StartupDiagnostics.describe("SettingsActivity",failure);DiagnosticEvents.record("APP settings UI failure "+failure.getClass().getSimpleName());var s=new ScrollView(this);var p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);var title=new TextView(this);title.setText("YDouyin 设置启动失败\n"+report);title.setTextIsSelectable(true);p.addView(title);var b=new Button(this);b.setText("分享启动诊断");b.setOnClickListener(v->share(report));p.addView(b);var retry=new Button(this);retry.setText("重试");retry.setOnClickListener(v->recreate());p.addView(retry);s.addView(p);setContentView(s);}
    void write(Map<String,Object> changes,Consumer<String> callback){SettingsStore.write(preferences,changes,callback);}
    void notifyUser(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private boolean connected(){if(preferences!=null)return true;notifyUser("请先连接 LSPosed");return false;}
    private void openDouyin(){if(!com.yagay.common.CommonModuleActions.launch(this,Options.TARGET))notifyUser("未找到国内版抖音");}
    private void restartDouyin(){stopHost(true);}
    private void stopHost(boolean relaunch){
        if(rootOperationRunning)return;
        if(!targetInstalled){notifyUser("未找到国内版抖音");return;}
        theme().dialog().setTitle(relaunch?"重新启动抖音":"强制停止抖音")
            .setMessage("需要 Root。只操作当前 Android 用户的抖音，不清除账号或缓存，会中断当前播放。")
            .setNegativeButton("取消",null).setPositiveButton("确认",(d,w)->{
                if(rootOperationRunning)return;rootOperationRunning=true;
                new Thread(()->{
                    var result=com.yagay.hook.CommonRootCommand.stopPackage(Options.TARGET,Set.of(Options.TARGET),true);
                    runOnUiThread(()->{
                        rootOperationRunning=false;stopStatus=result.ok()?"已停止":"操作失败："+result.status();
                        if(isFinishing()||isDestroyed())return;
                        if(tab==3&&dashboard!=null){int offset=dashboard.dashboardOffset(3);renderTools();dashboard.restoreDashboardOffset(3,offset);}
                        if(result.ok()&&relaunch)openDouyin();else notifyUser(stopStatus);
                    });
                },"YDouyin-root-stop").start();
            }).show();
    }
    private void share(String report){startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,report),"分享 YDouyin 诊断"));}
    private void shareDiagnostics(){DiagnosticExportActivity.open(this); }
    private void resetMappings(){if(!connected())return;theme().dialog().setTitle("重新扫描动态 Hook").setMessage("下次完全退出并重启抖音时重新扫描；保留其他设置。").setNegativeButton("取消",null).setPositiveButton("确认",(d,w)->write(Map.of("mappingResetToken",UUID.randomUUID().toString()),e->notifyUser(e==null?"已请求重新扫描":e))).show();}
    private void resetDefaults(){if(!connected())return;com.yagay.xhongguo.ui.CommonSettingsPage.confirm(theme().shared,"恢复默认设置","重置全部模块功能配置，不删除账号、观看或下载记录。模块外观保留。","恢复",()->{apply(SettingsStore.defaults());return kotlin.Unit.INSTANCE;});}
    private void apply(Map<String,Object> values){if(masterSaving)return;if(dashboard!=null){dashboard.flushDraft();if(masterSaving)return;}write(values,e->{if(!isFinishing()&&!isDestroyed()){notifyUser(e==null?"设置已保存":e);if(surface!=null)surface.connectionChanged();refreshDashboard();}});}
    private void pickBackup(boolean export){if(!connected())return;Intent i=com.yagay.common.BackupTransport.intent(!export,"YDouyin-settings.json");try{startActivityForResult(i,export?EXPORT_SETTINGS:IMPORT_SETTINGS);}catch(RuntimeException e){notifyUser("系统文件选择器不可用");}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null||!connected())return;try{
        Uri uri=data.getData();
        if(request==EXPORT_SETTINGS){com.yagay.common.BackupTransport.write(this,uri,SettingsStore.snapshot(preferences).toString(2),MAX_BACKUP_BYTES);notifyUser("设置已备份");}
        if(request==IMPORT_SETTINGS){preview(SettingsStore.importValues(new JSONObject(com.yagay.common.BackupTransport.read(this,uri,MAX_BACKUP_BYTES))));}
    }catch(Exception e){notifyUser("设置文件无法处理，请检查格式");}}
    private void preview(Map<String,Object> values){
        if(!connected())return;
        var bound=preferences;var before=new LinkedHashMap<String,Object>();var details=new ArrayList<CommonDetailDialogs.Detail>();
        for(var entry:values.entrySet()){
            var item=SettingsCatalog.item(entry.getKey());if(item==null)continue;
            Object old=SettingsStore.read(bound,item),next=entry.getValue();before.put(item.key(),old);
            if(!Objects.equals(old,next))details.add(new CommonDetailDialogs.Detail(item.page().title,item.title(),formatPreview(item,old)+" → "+formatPreview(item,next)));
        }
        if(details.isEmpty()){notifyUser("没有配置差异");return;}
        CommonDetailDialogs.confirm(theme().shared,"恢复配置 · "+details.size()+" 项变化","保留账号、缓存及外观。未包含的设置保持不变。",details,()->{
            if(preferences!=bound){notifyUser("连接已变化，请重新预览");return;}
            for(var entry:before.entrySet())if(!Objects.equals(entry.getValue(),SettingsStore.read(bound,SettingsCatalog.item(entry.getKey())))){
                notifyUser("配置已变化，请重新预览");return;
            }
            apply(values);
        });
    }
    private static String formatPreview(SettingsCatalog.Item item,Object value){
        return switch(item.kind()){
            case FLAG->Boolean.TRUE.equals(value)?"开启":"关闭";
            case CHOICE->SettingsRegistry.labels(item.key())[(Integer)value];
            case FIELD->value instanceof String s?(s.isEmpty()?"未设置":"已设置（内容不展示）"):String.valueOf(value);
        };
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

package com.yagay.ydouyin;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.net.Uri;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.json.JSONException;
import org.json.JSONObject;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.LinkedHashMap;
import java.util.Map;

import io.github.libxposed.service.XposedService;

public final class SettingsActivity extends Activity {
    private static final int EXPORT_SETTINGS = 102;
    private static final int IMPORT_SETTINGS = 103;
    private static final int MAX_BACKUP_BYTES = 65_536;
    private final Map<String, Switch> toggles = new LinkedHashMap<>();
    private final Runnable serviceObserver = this::safeConnect;
    private boolean uiReady;
    private TextView status;
    private EditText minimumLikes;
    private EditText keywords;
    private EditText captionRegex;
    private EditText authorRules, topicRules, minDuration, maxDuration;
    private EditText offlineCount;
    private EditText downloadFolder, downloadPrefix;
    private EditText controlAlpha;
    private EditText nativePanelHeight;
    private final Map<String, Spinner> choices = new LinkedHashMap<>();
    private Button save;
    private ScrollView settingsScroll;
    private LinearLayout settingsPanel;
    private SharedPreferences preferences;
    private XposedService connected;
    private String targetSummary;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            buildSettings();
            uiReady = true;
            ((YDouyinApp) getApplication()).observe(serviceObserver);
            safeConnect();
        } catch (RuntimeException | LinkageError failure) {
            startupFailure(failure);
        }
    }

    private void buildSettings() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        settingsScroll=scroll;settingsPanel=panel;
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(16), dp(20), dp(24));
        scroll.addView(panel);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            var safe = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                    | android.view.WindowInsets.Type.displayCutout() | android.view.WindowInsets.Type.ime());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        setContentView(scroll);

        label(panel, "YDouyin", 30);
        status = label(panel, "", 14);
        button(panel,"搜索设置 / 快速定位",v->searchSettings());
        button(panel,"本地配置方案",v->profiles());
        label(panel, "推荐流过滤", 22).setPadding(0, dp(18), 0, dp(8));
        toggle(panel, "enabled", "启用内容过滤");
        toggle(panel, "live", "直播");
        toggle(panel, "ads", "平台广告");
        toggle(panel, "shopping", "带货与购物卡片");
        toggle(panel, "images", "图文");
        for (int i = 0; i < FeedRules.EXTRA_KEYS.size(); i++) {
            toggle(panel, FeedRules.EXTRA_KEYS.get(i), FeedRules.EXTRA_NAMES.get(i));
        }
        toggle(panel, "noCaption", "空文案");
        toggle(panel,"filterDuplicates","过滤同一推荐页重复作品");
        toggle(panel,"filterAcrossPages","跨页重复作品过滤（仅连续推荐请求；实验）");
        toggle(panel,"filterWatched","过滤本地观看历史中的作品（需开启观看历史）");
        toggle(panel, "allowEmpty", "允许过滤整页命中内容");
        label(panel, "关闭时保留整页，避免抖音因空数据停止继续加载。", 13);

        label(panel, "最低点赞数", 16);
        minimumLikes = input(panel, "0 表示关闭", InputType.TYPE_CLASS_NUMBER);
        label(panel, "屏蔽文案关键词", 16);
        keywords = input(panel, "每行一个关键词", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        keywords.setMinLines(3);
        label(panel, "文案正则", 16);
        captionRegex = input(panel, "每行一条 RE2 正则，留空停用",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        captionRegex.setMinLines(2);
        label(panel, "作者与话题", 16);
        authorRules = input(panel, "每行一个作者昵称关键词或 UID", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        topicRules = input(panel, "每行一个话题名称", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        minDuration = input(panel, "保留的最短时长（秒），0 不限制", InputType.TYPE_CLASS_NUMBER);
        maxDuration = input(panel, "保留的最长时长（秒），0 不限制", InputType.TYPE_CLASS_NUMBER);
        toggle(panel, "metadataAll", "作者、话题、时长条件全部命中才过滤");
        label(panel, "播放操作", 22).setPadding(0, dp(18), 0, dp(8));
        toggle(panel,"fullScreenGestures","双指全屏手势（横向进度、左亮度、右音量；实验）");
        toggle(panel,"watchHistory","记录本地观看历史（仅视频，最多 1000 条）");
        label(panel,"默认播放倍速（候选）",16);choice(panel, "defaultSpeed");
        label(panel,"自动跳过片头（需 seek 校准）",16);choice(panel, "skipIntro");
        toggle(panel, "inheritSpeed", "切换视频时保留播放倍速");
        label(panel, "播放画质候选（实验）", 16);
        choice(panel, "playbackQuality");
        toggle(panel, "engineQuality", "同时筛选播放引擎码率（实验，不保证锁定画质）");
        label(panel, "首页连续观看定时退出", 16);
        choice(panel, "watchTimer");
        toggle(panel,"watchCumulative","累计首页观看时间（同一进程，切后台不清零）");
        toggle(panel,"watchWarn","退出前 1 分钟提醒");
        label(panel, "无触摸操作自动退出（首页）", 15);
        choice(panel, "idleTimer");
        toggle(panel, "pauseOnComplete", "播放结束后自动暂停");
        toggle(panel, "autoNext", "推荐流播完自动切换下一条");
        label(panel, "双击视频", 16);
        choice(panel, "doubleTap");
        toggle(panel, "zonedGestures", "按屏幕四个区域设置双击");
        label(panel, "左上角", 15);
        choice(panel, "doubleTopLeft");
        label(panel, "右上角", 15);
        choice(panel, "doubleTopRight");
        label(panel, "左下角", 15);
        choice(panel, "doubleBottomLeft");
        label(panel, "右下角", 15);
        choice(panel, "doubleBottomRight");

        label(panel, "视频长按菜单", 22).setPadding(0, dp(18), 0, dp(8));
        toggle(panel, "nativePanelSettings", "显示 YDouyin 设置入口");
        toggle(panel, "nativePanelSave", "显示保存媒体");
        toggle(panel, "nativePanelTools", "显示播放工具");
        label(panel, "长按菜单高度上限（屏幕百分比）", 16);
        nativePanelHeight = input(panel, "0 跟随抖音，或输入 30–95", InputType.TYPE_CLASS_NUMBER);
        toggle(panel, "zonedLongPress", "按屏幕四个区域设置长按");
        String[] zoneLabels = {"左上角长按", "右上角长按", "左下角长按", "右下角长按"};
        for (int index = 0; index < SettingsMetadata.ZONES.length; index++) {
            label(panel, zoneLabels[index], 15);
            choice(panel, "long" + SettingsMetadata.ZONES[index]);
        }
        label(panel, "播放界面", 22).setPadding(0, dp(18), 0, dp(8));
        toggle(panel, "cleanModeDanmaku", "清屏时保留已开启的弹幕");
        toggle(panel, "rainbowDanmaku", "纯文字弹幕逐字彩虹色（候选，重新加载弹幕生效）");
        toggle(panel, "pauseWhenBackground", "离开抖音到后台时暂停当前视频（候选）");
        toggle(panel,"resumeWhenForeground","回到前台仅恢复模块暂停的同一作品（候选，需开启后台暂停）");
        toggle(panel, "originalAspect", "原比例显示视频（实验，仅匹配的播放容器）");
        toggle(panel, "restoreControlsWhenPaused", "当前播放未运行时恢复右侧控件（候选）");
        toggle(panel, "highRefreshRate", "优先使用屏幕最高刷新率（系统可能限制）");
        toggle(panel, "calibrateSeek", "进度跳转（候选：先在原生进度条拖动两次校准）");
        toggle(panel, "nativeSeekTimes", "在原生进度区域显示播放时间");
        toggle(panel, "hideStatusBar", "在抖音首页隐藏系统状态栏");
        toggle(panel, "hideNavigationBar", "在抖音首页隐藏系统导航栏");
        label(panel, "右侧播放图标可见度", 16);
        controlAlpha = input(panel, "0–100，100 为抖音默认", InputType.TYPE_CLASS_NUMBER);
        for (int i = 0; i < SettingsMetadata.CONTROL_KEYS.length; i++) {
            label(panel, SettingsMetadata.CONTROL_LABELS[i], 15);
            choice(panel, SettingsMetadata.CONTROL_KEYS[i]);
        }

        for(int i=0;i<SettingsMetadata.BAR_KEYS.length;i++){label(panel,SettingsMetadata.BAR_LABELS[i],15);choice(panel, SettingsMetadata.BAR_KEYS[i]);}
        label(panel, "媒体保存", 22).setPadding(0, dp(18), 0, dp(8));
        toggle(panel, "saveCommentMedia", "评论长按菜单显示媒体保存按钮");
        toggle(panel, "copyVoiceId", "语音评论长按菜单显示复制语音 ID");
        toggle(panel, "saveLoadedVoice", "保存已加载的原生语音评论（候选，先播放语音）");
        toggle(panel, "hideNoticeBadges", "隐藏消息通知数字角标（指定原生控件）");
        toggle(panel,"downloadWifiOnly","新下载及重试仅使用 Wi-Fi");
        toggle(panel,"downloadDeduplicate","跳过已有的相同下载地址");
        toggle(panel,"nativePanelHistory","长按菜单显示本地观看历史");
        choice(panel, "downloadNaming");
        label(panel,"自定义下载文件名前缀（仅自定义模式生效）",16);
        downloadPrefix=input(panel,"YDouyin",InputType.TYPE_CLASS_TEXT);
        toggle(panel, "nativePanelDownloads", "长按菜单显示下载管理");
        toggle(panel, "nativePanelMusic", "长按菜单显示保存背景音乐");
        toggle(panel, "sharePanelSave", "分享面板显示保存媒体按钮");
        toggle(panel, "cleanShareLink", "复制分享链接时仅保留链接");
        choice(panel, "downloadQuality");
        label(panel, "Download 内的保存文件夹", 16);
        downloadFolder = input(panel, "YDouyin", InputType.TYPE_CLASS_TEXT);
        label(panel, "离线缓存条数", 16);
        offlineCount = input(panel, "0 跟随抖音，最大 10000", InputType.TYPE_CLASS_NUMBER);
        toggle(panel,"forceOfflineEnabled","同时覆盖原生缓存开关（需设置非零缓存条数）");
        label(panel, "长按与分享菜单净化（候选）", 22).setPadding(0, dp(18), 0, dp(8));
        for(int i=0;i<SettingsMetadata.MENU_KEYS.length;i++) toggle(panel, SettingsMetadata.MENU_KEYS[i], "隐藏"+SettingsMetadata.MENU_LABELS[i]);
        toggle(panel, "hideSplashAds", "跳过开屏及返回前台广告任务（候选）");
        for(int i=0;i<SettingsMetadata.PROMOTION_KEYS.length;i++) toggle(panel, SettingsMetadata.PROMOTION_KEYS[i], "隐藏"+SettingsMetadata.PROMOTION_LABELS[i]+"弹窗（候选）");
        toggle(panel,"hideDuxBadges","隐藏 Dux 通用数字及圆点角标（候选，影响多个页面）");
        toggle(panel,"nativePanelPrivacy","长按菜单显示原生消息与隐私设置");
        toggle(panel, "nativePanelOfflineStatus", "长按菜单显示离线缓存状态");
        label(panel, "首页入口", 22).setPadding(0, dp(18), 0, dp(8));
        for (var option : HomeTabRules.TOP) toggle(panel, option.key(), option.label());
        for (var option : HomeTabRules.BOTTOM) toggle(panel, option.key(), option.label());
        label(panel, "首页标签设置需重新打开抖音。", 13);
        toggle(panel, "nativePanelDiagnostics", "长按菜单显示诊断、原生功能分析及 ZIP 导出");
        toggle(panel, "diagnostics", "记录过滤统计到 LSPosed 日志");
        SettingsRegistry.assertBindings(toggles.keySet(),choices.keySet());
        save = button(panel, "保存设置", view -> save());
        button(panel, "打开抖音", view -> openDouyin());
        button(panel, "导出设置", view -> pickBackup(true));
        button(panel, "导入设置", view -> pickBackup(false));
        button(panel, "分享环境诊断", view -> shareDiagnostics());
        button(panel, "重新扫描动态 Hook（下次启动）", view -> resetMappings());
        updateTargetSummary();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (uiReady) safeConnect();
    }

    @Override
    protected void onDestroy() {
        ((YDouyinApp) getApplication()).removeObserver(serviceObserver);
        super.onDestroy();
    }

    private void updateTargetSummary() {
        try {
            PackageInfo target = getPackageManager().getPackageInfo(Options.TARGET, 0);
            long build = target.getLongVersionCode();
            targetSummary = "抖音 " + target.versionName + "（" + build + "）"
                    + (build == Options.BUILD ? " · 附件构建" : " · 动态匹配");
        } catch (PackageManager.NameNotFoundException missing) {
            targetSummary = "未找到国内版抖音";
        }
    }

    private void safeConnect() {
        if (!uiReady) return;
        try {
            updateTargetSummary();
            connect();
        } catch (RuntimeException | LinkageError failure) {
            startupFailure(failure);
        }
    }

    private void startupFailure(Throwable failure) {
        uiReady = false;
        preferences = null;
        ((YDouyinApp) getApplication()).removeObserver(serviceObserver);
        String report = StartupDiagnostics.describe("SettingsActivity", failure);
        ScrollView scroll = new ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(24), dp(20), dp(24));
        scroll.addView(panel);
        label(panel, "YDouyin 设置启动失败", 24);
        label(panel, "没有修改你的配置。请分享下方错误诊断，或重试启动设置。", 16);
        TextView details = label(panel, report, 13);
        details.setTextIsSelectable(true);
        button(panel, "分享启动诊断", v -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report),
                "YDouyin 启动诊断")));
        button(panel, "重试", v -> recreate());
        setContentView(scroll);
    }

    private void connect() {
        XposedService service = ((YDouyinApp) getApplication()).service();
        if (service != connected || preferences == null) {
            preferences = null;
            connected = service;
            if (service != null) {
                try {
                    if (service.getApiVersion() >= 102) {
                        preferences = service.getRemotePreferences(Options.GROUP);
                        readSettings(preferences);
                    }
                } catch (RuntimeException failed) {
                    preferences = null;
                }
            }
        }
        String connection = "等待 LSPosed API 102。请启用模块并勾选抖音作用域。";
        String bridgeFailure = ((YDouyinApp) getApplication()).bridgeFailure();
        if (bridgeFailure != null) connection += "\n" + bridgeFailure;
        if (preferences != null) {
            connection = "已连接 LSPosed API 102";
            try {
                connection = service.getFrameworkName() + " · API " + service.getApiVersion()
                        + (service.getScope().contains(Options.TARGET) ? " · 抖音作用域已启用" : " · 请勾选抖音作用域");
            } catch (RuntimeException ignored) {
                // Still allow settings changes while the remote preferences bridge is accessible.
            }
        }
        status.setText(connection + "\n" + targetSummary);
        for (Switch toggle : toggles.values()) toggle.setEnabled(preferences != null);
        minimumLikes.setEnabled(preferences != null);
        keywords.setEnabled(preferences != null);
        captionRegex.setEnabled(preferences != null);
        authorRules.setEnabled(preferences != null);
        topicRules.setEnabled(preferences != null);
        minDuration.setEnabled(preferences != null);
        maxDuration.setEnabled(preferences != null);
        choices.values().forEach(view -> view.setEnabled(preferences != null));
        controlAlpha.setEnabled(preferences != null);
        nativePanelHeight.setEnabled(preferences != null);
        downloadFolder.setEnabled(preferences != null);
        downloadPrefix.setEnabled(preferences != null);
        offlineCount.setEnabled(preferences != null);
        save.setEnabled(preferences != null);
    }

    private EditText fieldView(String key){return switch(key){
        case "minLikes" -> minimumLikes;case "offlineCount" -> offlineCount;case "controlAlpha" -> controlAlpha;
        case "nativePanelHeight" -> nativePanelHeight;case "downloadFolder" -> downloadFolder;case "downloadPrefix" -> downloadPrefix;
        case "keywords" -> keywords;case "captionRegex" -> captionRegex;case "authorRules" -> authorRules;case "topicRules" -> topicRules;
        case "durationMin" -> minDuration;case "durationMax" -> maxDuration;default -> throw new IllegalArgumentException(key);
    };}
    private void readSettings(SharedPreferences prefs) {
        toggles.forEach((key,toggle)->toggle.setChecked(settingFlag(prefs,key)));
        choices.forEach((key,view)->view.setSelection(SettingsRegistry.choice(prefs,key)));
        for(var spec:SettingsFields.ALL)fieldView(spec.key()).setText(spec.read(prefs));
    }
    private void save(){
        SharedPreferences prefs=preferences;if(prefs==null)return;
        var values=new LinkedHashMap<String,Object>();
        for(var spec:SettingsFields.ALL){EditText view=fieldView(spec.key());try{values.put(spec.key(),spec.parse(view.getText().toString()));}catch(IllegalArgumentException e){view.setError(e.getMessage());return;}}
        try{MetadataFilter.validateDuration((Integer)values.get("durationMin"),(Integer)values.get("durationMax"));}catch(IllegalArgumentException e){maxDuration.setError("请输入 0 至 604800 秒，最长时长需大于或等于最短时长");return;}
        try{var editor=prefs.edit();toggles.forEach((key,view)->editor.putBoolean(key,view.isChecked()));choices.forEach((key,view)->editor.putInt(key,view.getSelectedItemPosition()));
            for(var spec:SettingsFields.ALL)spec.write(editor,values.get(spec.key()));
            notifyUser(editor.commit()?"设置已保存，刷新推荐流查看效果":"保存失败，请检查模块连接");
        }catch(RuntimeException failed){notifyUser("保存失败，请检查 LSPosed 连接");connect();}
    }

    private void openDouyin() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(Options.TARGET);
        if (launch != null) startActivity(launch);
        else notifyUser("未找到国内版抖音");
    }

    private void resetMappings() {
        SharedPreferences prefs=preferences;
        if(prefs==null){notifyUser("请先连接 LSPosed");return;}
        new android.app.AlertDialog.Builder(this).setTitle("重新扫描动态 Hook")
                .setMessage("保留功能设置及下载记录；下次完全退出并重新启动抖音时，清除旧映射并重新扫描。不在运行中的播放器上替换代码。")
                .setNegativeButton("取消",null).setPositiveButton("确认",(d,w)->{
                    try{boolean ok=prefs.edit().putString("mappingResetToken",java.util.UUID.randomUUID().toString()).commit();notifyUser(ok?"已请求重新扫描，请完全退出抖音再打开":"提交失败");}
                    catch(RuntimeException e){notifyUser("提交失败，请检查 LSPosed 连接");}
                }).show();
    }

    private void shareDiagnostics() {
        StringBuilder report = new StringBuilder("YDouyin 1.0.0-analyzer\n").append(status.getText())
                .append("\nAndroid API ").append(android.os.Build.VERSION.SDK_INT);
        SharedPreferences prefs = preferences;
        if (prefs != null) {
            try {
                toggles.forEach((key, toggle) -> report.append('\n').append(key)
                        .append('=').append(Options.flag(prefs, key)));
                choices.forEach((key, view) -> report.append('\n').append(key).append('=').append(SettingsRegistry.choice(prefs,key)));
                report.append("\nofflineCount=").append(SettingsFields.number(prefs,"offlineCount"));
                report.append("\nminLikes=").append(SettingsFields.number(prefs,"minLikes"));
                report.append("\nkeywordCount=").append(Options.keywords(prefs.getString("keywords", "")).size());
            } catch (RuntimeException failure) {
                report.append("\n设置读取失败");
            }
        }
        report.append("\nHook 运行记录可在 LSPosed 日志搜索 YDouyin");
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, report.toString()), "分享 YDouyin 诊断"));
    }

    private void pickBackup(boolean export) {
        if (preferences == null) {
            notifyUser("请先连接 LSPosed");
            return;
        }
        Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .setType("application/json").addCategory(Intent.CATEGORY_OPENABLE);
        if (export) intent.putExtra(Intent.EXTRA_TITLE, "YDouyin-settings.json");
        try {
            startActivityForResult(intent, export ? EXPORT_SETTINGS : IMPORT_SETTINGS);
        } catch (android.content.ActivityNotFoundException unavailable) {
            notifyUser("系统文件选择器不可用");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        SharedPreferences prefs = preferences;
        if (prefs == null) {
            notifyUser("请重新连接 LSPosed");
            return;
        }
        try {
            if (requestCode == EXPORT_SETTINGS) exportBackup(data.getData(), prefs);
            if (requestCode == IMPORT_SETTINGS) importBackup(data.getData(), prefs);
        } catch (IOException | JSONException | RuntimeException failure) {
            notifyUser("设置文件无法处理，请检查文件格式和框架连接");
        }
    }

    private JSONObject snapshot(SharedPreferences prefs) throws JSONException {
        JSONObject data = new JSONObject().put("schema", 1);
        for (String key : SettingsRegistry.flagKeys()) data.put(key, SettingsRegistry.flag(prefs,key));
        for(var spec:SettingsFields.ALL){String value=spec.read(prefs);data.put(spec.key(),spec.fallback() instanceof Integer?Integer.valueOf(value):value);}
        for (String key : SettingsRegistry.choiceKeys()) data.put(key, SettingsRegistry.choice(prefs,key));
        return data;
    }

    private void exportBackup(Uri destination, SharedPreferences prefs) throws IOException, JSONException {
        JSONObject data=snapshot(prefs);
        try (var output = getContentResolver().openOutputStream(destination, "wt")) {
            if (output == null) throw new IOException("Cannot open output");
            output.write(data.toString(2).getBytes(StandardCharsets.UTF_8));
        }
        notifyUser("已导出保存的设置");
    }

    private void importBackup(Uri source, SharedPreferences prefs) throws IOException, JSONException {
        JSONObject data;
        try (var input = getContentResolver().openInputStream(source)) {
            if (input == null) throw new IOException("Cannot open input");
            var output = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            for (int count; (count = input.read(chunk)) != -1;) {
                if (output.size() + count > MAX_BACKUP_BYTES) throw new IOException("File is too large");
                output.write(chunk, 0, count);
            }
            data = new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
        }
        applySnapshot(data,prefs);
    }

    private void applySnapshot(JSONObject data,SharedPreferences prefs) throws JSONException {
        if (data.getInt("schema") != 1) throw new JSONException("Unknown format version");
        SharedPreferences.Editor changes = prefs.edit();
        for (String key : SettingsRegistry.flagKeys()) {
            if (data.has(key)) changes.putBoolean(key, data.getBoolean(key));
        }
        for(String key:SettingsRegistry.choiceKeys()){
            if(!data.has(key))continue;int value=data.getInt(key);
            if(!SettingsRegistry.validChoice(key,value))throw new JSONException("Invalid choice");changes.putInt(key,value);
        }
        int min=SettingsFields.number(prefs,"durationMin"),max=SettingsFields.number(prefs,"durationMax");
        for(var spec:SettingsFields.ALL){if(!data.has(spec.key()))continue;
            String input=spec.fallback() instanceof Integer?Integer.toString(data.getInt(spec.key())):data.getString(spec.key());
            Object value=spec.parse(input);spec.write(changes,value);
            if(spec.key().equals("durationMin"))min=(Integer)value;if(spec.key().equals("durationMax"))max=(Integer)value;
        }
        MetadataFilter.validateDuration(min,max);
        new android.app.AlertDialog.Builder(this).setTitle("导入设置")
                .setMessage("应用文件中的过滤、手势和缓存设置？")
                .setNegativeButton("取消", null).setPositiveButton("导入", (dialog, which) -> {
                    try {
                        if (changes.commit()) {
                            if (preferences == prefs) readSettings(prefs);
                            notifyUser("已导入设置");
                        } else notifyUser("保存失败，请检查 LSPosed 连接");
                    } catch (RuntimeException failure) {
                        notifyUser("保存失败，请检查 LSPosed 连接");
                    }
                }).show();
    }

    private void searchSettings(){
        EditText input=new EditText(this);input.setSingleLine(true);input.setHint("输入设置名称，例如画质、下载、缓存");
        new android.app.AlertDialog.Builder(this).setTitle("搜索设置").setView(input).setNegativeButton("取消",null).setPositiveButton("搜索",(d,w)->{
            String q=input.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);if(q.isEmpty())return;
            var labels=new java.util.ArrayList<String>();var targets=new java.util.ArrayList<View>();
            for(int i=0;i<settingsPanel.getChildCount();i++){View child=settingsPanel.getChildAt(i);if(child instanceof TextView t){CharSequence label=t instanceof EditText?t.getHint():t.getText();if(label!=null&&label.toString().toLowerCase(java.util.Locale.ROOT).contains(q)){labels.add(label.toString());targets.add(child);}}}
            var dialog=new android.app.AlertDialog.Builder(this).setTitle("设置搜索 · "+labels.size()+" 项").setNegativeButton("关闭",null);
            if(labels.isEmpty())dialog.setMessage("没有匹配的设置");else dialog.setItems(labels.toArray(String[]::new),(x,k)->{View view=targets.get(k);settingsScroll.post(()->{settingsScroll.smoothScrollTo(0,Math.max(0,view.getTop()-dp(12)));view.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED);});});dialog.show();
        }).show();
    }
    private void profiles(){
        SharedPreferences prefs=preferences;if(prefs==null){notifyUser("请先连接 LSPosed");return;}
        var local=getSharedPreferences("ydouyin_profiles",MODE_PRIVATE);
        String[] names={"方案 1","方案 2","方案 3","方案 4","方案 5"};
        String[] labels=names.clone();for(int i=0;i<names.length;i++)labels[i]+=local.contains("slot_"+i)?" · 已保存":" · 空";
        new android.app.AlertDialog.Builder(this).setTitle("本地配置方案（已保存的设置）").setItems(labels,(d,i)->{
            String key="slot_"+i;new android.app.AlertDialog.Builder(this).setTitle(names[i]).setItems(new String[]{"保存当前已应用设置到此方案","应用此方案","删除此方案"},(x,k)->{
                if(k==0)new android.app.AlertDialog.Builder(this).setMessage("覆盖该方案？仅保存当前已应用的设置，不包括尚未保存的界面修改。").setNegativeButton("取消",null).setPositiveButton("保存",(a,b)->{try{local.edit().putString(key,snapshot(prefs).toString()).apply();notifyUser("方案已保存");}catch(JSONException|RuntimeException e){notifyUser("保存方案失败");}}).show();
                else if(k==1){String data=local.getString(key,null);if(data==null){notifyUser("此方案为空");return;}try{if(preferences!=prefs){notifyUser("连接已变化，请重新打开配置方案");return;}applySnapshot(new JSONObject(data),prefs);}catch(JSONException|RuntimeException e){notifyUser("配置方案无法应用");}}
                else new android.app.AlertDialog.Builder(this).setMessage("删除此配置方案？不会修改当前设置。").setNegativeButton("取消",null).setPositiveButton("删除",(a,b)->{local.edit().remove(key).apply();notifyUser("方案已删除");}).show();
            }).setNegativeButton("返回",(x,k)->profiles()).show();
        }).setNegativeButton("关闭",null).show();
    }
    private static boolean settingFlag(SharedPreferences prefs,String key){return SettingsRegistry.flag(prefs,key);}

    private void choice(LinearLayout panel, String key) {
        String[] labels=SettingsRegistry.labels(key);
        Spinner view = new Spinner(this);
        view.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
        panel.addView(view, -1, dp(48));
        if(choices.put(key, view)!=null)throw new IllegalStateException("Duplicate choice: "+key);
    }

    private void toggle(LinearLayout panel, String key, String title) {
        Switch view = new Switch(this);
        view.setText(title);
        view.setMinHeight(dp(48));
        panel.addView(view);
        SettingsRegistry.flagDefault(key);
        if(toggles.put(key, view)!=null)throw new IllegalStateException("Duplicate flag: "+key);
    }

    private EditText input(LinearLayout panel, String hint, int mode) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setInputType(mode);
        panel.addView(input, -1, -2);
        return input;
    }

    private TextView label(LinearLayout panel, String text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        panel.addView(view);
        return view;
    }

    private Button button(LinearLayout panel, String title, View.OnClickListener click) {
        Button button = new Button(this);
        button.setText(title);
        button.setOnClickListener(click);
        panel.addView(button, -1, -2);
        return button;
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }

    private void notifyUser(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}

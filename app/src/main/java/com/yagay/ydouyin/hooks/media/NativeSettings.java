package com.yagay.ydouyin;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.widget.Toast;
/** Native host screens preserve host authentication, privacy and consent flows. */
final class NativeSettings {
    private static final String[] LABELS={"隐私设置","消息通知设置","通知免打扰","折叠通知设置","私信管理","消息列表","原生离线下载中心"};
    private static final String[] SCREENS={"com.ss.android.ugc.aweme.setting.ui.PrivacyActivity","com.ss.android.ugc.aweme.socialnotice.view.activity.SettingsActivity","com.ss.android.ugc.aweme.notification.disturb.NoticeSettingActivity","com.ss.android.ugc.aweme.notification.foldsetting.FoldNoticeSettingActivity","com.ss.android.ugc.aweme.im.sdk.privatemessagemanagement.PrivateMessageManagementActivity","com.ss.android.ugc.aweme.im.sdk.messagepageactivity.MessagePageActivity"};
    static void show(Activity owner){new ManagedDialog(owner).setTitle("抖音原生消息与隐私设置").setItems(LABELS,(d,i)->{if(i==SCREENS.length)OfflineStatus.openCenter(owner);else open(owner,SCREENS[i]);}).setNegativeButton("关闭",null).show();}
    private static void open(Activity owner,String name){
        try{
            Class<?> type=Class.forName(name,false,owner.getClassLoader());if(!Activity.class.isAssignableFrom(type))throw new IllegalStateException();
            Intent intent=new Intent().setClassName(Options.TARGET,name);if(intent.resolveActivity(owner.getPackageManager())==null)throw new android.content.ActivityNotFoundException();owner.startActivity(intent);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){HookDiagnostics.record(android.util.Log.WARN,"原生设置入口不可用："+name);Toast.makeText(owner,"此版本无法直接打开该设置，请从抖音设置进入",Toast.LENGTH_SHORT).show();}
    }
}

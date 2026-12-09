package com.yagay.ydouyin;

import android.content.Context;
import com.yagay.hook.CommonRuntimeSnapshot;
import com.yagay.hook.CommonRootCommand;
import com.yagay.hook.CommonProcessLog;
import java.io.File;
import java.util.*;

/** Read only the named evidence file for this user. Never inspect host account data. */
final class RootRuntimeEvidence {
    record Result(CommonRuntimeSnapshot.Snapshot snapshot,String report){}
    static Result read(Context c){
        var notes=new StringBuilder();CommonRuntimeSnapshot.Snapshot newest=null;
        try{
            var host=c.getPackageManager().getPackageInfo(Options.TARGET,0);
            var module=c.getPackageManager().getPackageInfo(c.getPackageName(),0);
            long floor=Math.max(host.lastUpdateTime,module.lastUpdateTime);
            var paths=new LinkedHashSet<String>();
            String dir=c.getPackageManager().getApplicationInfo(Options.TARGET,0).dataDir;
            if(dir!=null&&dir.matches("/data/(?:data|user/[0-9]+|user_de/[0-9]+)/"+java.util.regex.Pattern.quote(Options.TARGET)))paths.add(dir+"/files/ycommon-runtime-v1.txt");
            File[] media=c.getExternalMediaDirs();
            if(media.length>0&&media[0]!=null&&media[0].getParentFile()!=null){
                String path=new File(new File(media[0].getParentFile(),Options.TARGET),"YDouyin/ycommon-runtime-v1.txt").getPath();
                if(path.matches("/storage/emulated/[0-9]+/Android/media/"+java.util.regex.Pattern.quote(Options.TARGET)+"/YDouyin/ycommon-runtime-v1\\.txt"))paths.add(path);
            }
            var keys=SettingsCatalog.all().stream().map(SettingsCatalog.Item::key).toList();
            for(String path:paths){
                var r=CommonRootCommand.run("cat '"+path+"'",8,CommonRuntimeSnapshot.LIMIT,false);
                var s=r.ok()&&!r.truncated()?CommonRuntimeSnapshot.parse(r.output(),Options.TARGET,host.getLongVersionCode(),keys):null;
                boolean fresh=s!=null&&s.time()>=floor;
                notes.append(path).append(" read=").append(r.status()).append(" exit=").append(r.exitCode()).append(" parse=").append(s!=null).append(" installIdentityTimeValid=").append(fresh).append('\n');
                if(!r.ok())notes.append(CommonProcessLog.redact(r.output().substring(0,Math.min(400,r.output().length())))).append('\n');
                if(fresh&&(newest==null||s.time()>newest.time()))newest=s;
            }
        }catch(Exception|LinkageError e){notes.append("Read unavailable: ").append(e.getClass().getSimpleName());}
        return new Result(newest,notes.toString());
    }
}

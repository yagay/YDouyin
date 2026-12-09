package com.yagay.ydouyin;

import android.content.Context;
import com.yagay.hook.CommonRootCommand;
import com.yagay.hook.CommonProcessLog;
import com.yagay.hook.CommonRuntimeSnapshot;
import java.util.*;

/** Explicit export only, current Android user and allowlisted module/host records. */
final class HostDiagnosticCollector {
    private static CommonRootCommand.Result run(String command,int cap){return CommonRootCommand.run(command,8,cap,true);}
    static Map<String,String> collect(Context c){
        var out=new LinkedHashMap<String,String>();
        try{
            var info=c.getPackageManager().getApplicationInfo(Options.TARGET,0);
            var pi=c.getPackageManager().getPackageInfo(Options.TARGET,0);
            String directory=info.dataDir;
            long build=pi.getLongVersionCode();
            if(directory!=null&&directory.matches("/data/(?:data|user/[0-9]+|user_de/[0-9]+)/"+java.util.regex.Pattern.quote(Options.TARGET))){
                var evidence=CommonRootCommand.run("cat "+directory+"/files/ycommon-runtime-v1.txt",12,CommonRuntimeSnapshot.LIMIT,false);
                var snapshot=evidence.ok()&&!evidence.truncated()?CommonRuntimeSnapshot.parse(evidence.output(),Options.TARGET,build,SettingsCatalog.all().stream().map(SettingsCatalog.Item::key).toList()):null;
                out.put("status/host-snapshot-read.txt","read="+evidence.status()+" exit="+evidence.exitCode()+" length="+evidence.output().length()+" truncated="+evidence.truncated()+" parse="+(snapshot!=null));
                if(snapshot!=null)out.put("features/host-root.txt",CommonRuntimeSnapshot.encode(snapshot.pkg(),snapshot.build(),snapshot.time(),snapshot.rows()));
                else out.put("status/host-snapshot.txt","No readable current-build snapshot in host files. Root snapshots are historical, not current runtime.");
            }
            var pids=run("pidof "+Options.TARGET,4096);
            var valid=new ArrayList<String>();
            for(String pid:pids.output().trim().split("\\s+")){
                if(!pid.matches("[1-9][0-9]{0,7}")||valid.size()>=3)continue;
                var stat=run("cat /proc/"+pid+"/status",8192);
                var match=java.util.regex.Pattern.compile("(?m)^Uid:\\s+([0-9]+)").matcher(stat.output());
                if(stat.ok()&&match.find()&&Integer.toString(info.uid).equals(match.group(1)))valid.add(pid);
            }
            out.put("status/host-process.txt","Host build="+build+"\nCurrent-user main PID="+(valid.isEmpty()?"not found":String.join(",",valid)));
            for(String pid:valid){
                var crash=run("logcat -b crash -d -v threadtime -t 500 --pid="+pid+" -s AndroidRuntime:E '*:S'",60000);
                var safe=new StringBuilder();
                for(String line:crash.output().split("\\R")){
                    // Keep class/stack evidence, omit exception messages and arbitrary host data.
                    if(line.contains("FATAL EXCEPTION")||line.contains("Process: "+Options.TARGET)||line.matches(".*AndroidRuntime: +at [A-Za-z0-9_.$/<>]+\\([^)]{0,180}\\).*"))safe.append(line).append('\n');
                    else if(line.matches(".*AndroidRuntime: +(Caused by: )?[A-Za-z0-9_.$]+(?:Exception|Error)(?::.*)?"))safe.append(line.replaceFirst("((?:Exception|Error))(?::.*)$","$1")).append('\n');
                }
                out.put("logcat/host-crash-"+pid+".txt",safe.length()==0?"No matching current PID exception frames; older process crashes may be absent.":CommonProcessLog.redact(safe.toString()));
            }
            var framework=run("logcat -b all -d -v threadtime -t 2000 -s LSPosed:I LSPosed-Bridge:I LSPosedFramework:I '*:S'",120000);
            var matching=new StringBuilder();
            for(String line:framework.output().split("\\R"))if(line.contains("YDouyin")||line.contains("com.yagay.ydouyin")||line.contains(Options.TARGET))matching.append(line).append('\n');
            out.put("logcat/framework.txt",matching.length()==0?"No matching framework records in available buffer. This does not prove module load failure.":CommonProcessLog.redact(matching.toString()));
        }catch(Exception|LinkageError e){out.put("status/host-collection.txt","Unavailable: "+e.getClass().getSimpleName());}
        return out;
    }
}

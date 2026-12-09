package com.yagay.ydouyin;
import android.content.Context;
import java.io.File;
import java.util.*;
import com.yagay.hook.CommonProcessLog;
import com.yagay.hook.CommonRootCommand;

/** Project adapter. Shared writer owns batching, retention, rotation and redaction. */
final class ProcessDiagnostics {
    private static volatile CommonProcessLog log;
    private static final ArrayDeque<String> early=new ArrayDeque<>();
    static synchronized void initEarly(String process){
        if(log!=null||!Options.TARGET.equals(process))return;
        try{start(new File(new File(new File(android.os.Environment.getExternalStorageDirectory(),"Android/media"),process),"YDouyin"),process);}
        catch(RuntimeException|LinkageError ignored){}
    }
    private static void start(File dir,String process){
        log=new CommonProcessLog(dir,process,android.os.Process.myPid());
        for(String line:early)log.record(4,line,null);early.clear();
        log.record(4,"Process log initialized",null);
    }
    static synchronized void init(Context c){
        if(log!=null)return;
        try{
            start(directory(c),android.app.Application.getProcessName());
        }catch(RuntimeException|LinkageError ignored){}
    }
    static synchronized void record(int level,String message,Throwable error){
        try{if(log!=null)log.record(level,message,error);else{if(early.size()>=128)early.removeFirst();early.addLast(CommonProcessLog.redact(message));}}catch(RuntimeException|LinkageError ignored){}
    }
    static synchronized void close(){if(log!=null){log.close();log=null;}early.clear();}
    private static File directory(Context c){File[] dirs=c.getExternalMediaDirs();return new File(dirs.length>0&&dirs[0]!=null?dirs[0]:c.getFilesDir(),"YDouyin");}
    static Map<String,String> collect(Context c){try{return CommonProcessLog.collect(directory(c),"hook/module");}catch(RuntimeException e){return Map.of("status/local-logs.txt","Unavailable");}}
    static Map<String,String> collectHostRoot(Context c){
        var out=new LinkedHashMap<String,String>();
        try{
            if(!CommonRootCommand.authorized()){out.put("root/status.txt","ROOT NOT GRANTED");return out;}
            out.put("root/status.txt","ROOT GRANTED");
            File[] dirs=c.getExternalMediaDirs();if(dirs.length==0||dirs[0]==null)return out;
            File media=dirs[0].getParentFile();if(media==null)return out;
            String path=new File(new File(media,Options.TARGET),"YDouyin").getPath();
            if(!path.matches("/storage/emulated/[0-9]+/Android/media/com\\.ss\\.android\\.ugc\\.aweme/YDouyin"))return out;
            var list=CommonRootCommand.run("ls -1t '"+path+"'",7,16000,false);
            int count=0;for(String line:list.output().split("\\R")){
                String name=line.trim();if(!name.matches("[A-Za-z0-9._-]{1,100}\\.log")||count>=5)continue;
                var result=CommonRootCommand.run("tail -c 260000 '"+path+"/"+name+"'",7,260000,true);
                if(result.ok()){out.put("hook/host/"+name,CommonProcessLog.redact(result.output()));count++;}
            }
            if(count==0)out.put("status/host-logs.txt","No readable host log files. Check scope and package initialization.");
        }catch(RuntimeException|LinkageError e){out.put("status/host-logs.txt","Collection unavailable: "+e.getClass().getSimpleName());}
        return out;
    }
}

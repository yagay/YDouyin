package com.yagay.ydouyin;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import com.yagay.hook.CommonRuntimeSnapshot;
import java.util.Arrays;

/** Explicit host-to-module evidence transfer; no preference or account writes exposed. */
public final class RuntimeEvidenceProvider extends ContentProvider {
    private static final String STORE="runtime_evidence_v1";
    private static final Uri URI=Uri.parse("content://com.yagay.ydouyin.runtime_evidence");
    private static String identity(Context c){
        try{
            var host=c.getPackageManager().getPackageInfo(Options.TARGET,0);
            var module=c.getPackageManager().getPackageInfo("com.yagay.ydouyin",0);
            return host.getLongVersionCode()+":"+host.lastUpdateTime+":"+module.getLongVersionCode()+":"+module.lastUpdateTime;
        }catch(Exception e){return null;}
    }
    private static long build(Context c){try{return c.getPackageManager().getPackageInfo(Options.TARGET,0).getLongVersionCode();}catch(Exception e){return -1;}}
    private static CommonRuntimeSnapshot.Snapshot parse(Context c,String raw){
        return CommonRuntimeSnapshot.parse(raw,Options.TARGET,build(c),SettingsCatalog.all().stream().map(SettingsCatalog.Item::key).toList());
    }
    static boolean publish(Context c,String raw){
        if(!Options.TARGET.equals(c.getPackageName()))return false;
        String id=identity(c);if(id==null){HookDiagnostics.record(5,"Runtime evidence transfer missing install identity");return false;}
        try{Bundle b=new Bundle();b.putString("identity",id);b.putString("snapshot",raw);
            Bundle result=c.getContentResolver().call(URI,"publish",null,b);
            boolean ok=result!=null&&result.getBoolean("ok");if(!ok)HookDiagnostics.record(5,"Runtime evidence provider rejected snapshot");return ok;
        }catch(RuntimeException|LinkageError e){ProcessDiagnostics.record(5,"Runtime evidence transfer unavailable",e);return false;}
    }
    static String raw(Context c){
        var p=c.getSharedPreferences(STORE,Context.MODE_PRIVATE);String id=identity(c);
        try{if(id==null||!id.equals(p.getString("identity",null)))return null;
            String raw=p.getString("snapshot",null);return parse(c,raw)==null?null:raw;
        }catch(RuntimeException e){return null;}
    }
    static CommonRuntimeSnapshot.Snapshot read(Context c){return parse(c,raw(c));}
    @Override public boolean onCreate(){return true;}
    @Override public synchronized Bundle call(String method,String arg,Bundle extras){
        Bundle result=new Bundle();result.putBoolean("ok",false);
        Context c=getContext();if(c==null||!"publish".equals(method)||extras==null)return result;
        String[] callers=c.getPackageManager().getPackagesForUid(Binder.getCallingUid());
        if(callers==null||!Arrays.asList(callers).contains(Options.TARGET))return result;
        try{
            String id=identity(c),raw=extras.getString("snapshot");
            if(id==null||!id.equals(extras.getString("identity")))return result;
            var parsed=parse(c,raw);if(parsed==null)return result;
            var old=read(c);if(old!=null&&old.time()>parsed.time()){result.putBoolean("ok",true);return result;}
            result.putBoolean("ok",c.getSharedPreferences(STORE,Context.MODE_PRIVATE).edit().putString("identity",id).putString("snapshot",raw).commit());
        }catch(RuntimeException|LinkageError ignored){}
        return result;
    }
    @Override public Cursor query(Uri u,String[] p,String s,String[] a,String o){throw new UnsupportedOperationException();}
    @Override public String getType(Uri u){return null;}
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}

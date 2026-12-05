package com.yagay.ydouyin;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import org.json.*;

/** One validated serial writer for all settings surfaces, imports and reset operations. */
final class SettingsStore {
    private static final ExecutorService WRITER=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"YDouyin-Settings");t.setDaemon(true);return t;});
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    static Object read(SharedPreferences prefs,SettingsCatalog.Item item){
        if(prefs==null)return defaultValue(item);
        return switch(item.kind()){
            case FLAG->SettingsRegistry.flag(prefs,item.key());
            case CHOICE->SettingsRegistry.choice(prefs,item.key());
            case FIELD->{var spec=SettingsCatalog.field(item.key());try{yield spec.parse(spec.read(prefs));}catch(IllegalArgumentException invalid){yield spec.fallback();}}
        };
    }
    static Object defaultValue(SettingsCatalog.Item item){return switch(item.kind()){
        case FLAG->SettingsRegistry.flagDefault(item.key());case CHOICE->0;case FIELD->SettingsCatalog.field(item.key()).fallback();
    };}
    static Map<String,Object> defaults(){var result=new LinkedHashMap<String,Object>();for(var item:SettingsCatalog.all())result.put(item.key(),defaultValue(item));return result;}
    static void write(SharedPreferences prefs,Map<String,Object> changes,Consumer<String> callback){
        if(prefs==null){DiagnosticEvents.record("APP settings write rejected: no service");callback.accept("请先连接 LSPosed");return;}
        var transaction=new LinkedHashMap<>(changes);
        WRITER.execute(()->{
            String error=null;
            try{
                var validated=new LinkedHashMap<String,Object>();
                for(var e:transaction.entrySet())validated.put(e.getKey(),validate(e.getKey(),e.getValue()));
                int min=(Integer)validated.getOrDefault("durationMin",read(prefs,SettingsCatalog.item("durationMin")));
                int max=(Integer)validated.getOrDefault("durationMax",read(prefs,SettingsCatalog.item("durationMax")));
                MetadataFilter.validateDuration(min,max);
                var editor=prefs.edit();
                for(var e:validated.entrySet()){
                    if(e.getValue() instanceof Boolean b)editor.putBoolean(e.getKey(),b);
                    else if(e.getValue() instanceof Integer n)editor.putInt(e.getKey(),n);
                    else editor.putString(e.getKey(),(String)e.getValue());
                }
                if(!editor.commit())error="设置保存失败，请检查框架连接";
            }catch(IllegalArgumentException e){error="设置值无效，请检查数值与时长范围";}
             catch(RuntimeException|LinkageError e){error="设置保存失败："+e.getClass().getSimpleName();}
            var keys=new java.util.ArrayList<String>();for(String key:transaction.keySet())if(SettingsCatalog.item(key)!=null||"mappingResetToken".equals(key))keys.add(key);
            DiagnosticEvents.record("APP settings write "+(error==null?"success":"failed")+" keys="+String.join(",",keys));
            final String result=error;MAIN.post(()->callback.accept(result));
        });
    }
    private static Object validate(String key,Object value){
        if("mappingResetToken".equals(key)&&value instanceof String s&&s.length()<=64)return s;
        var item=SettingsCatalog.item(key);if(item==null)throw new IllegalArgumentException(key);
        return switch(item.kind()){
            case FLAG->{if(!(value instanceof Boolean))throw new IllegalArgumentException(key);yield value;}
            case CHOICE->{if(!(value instanceof Integer n)||!SettingsRegistry.validChoice(key,n))throw new IllegalArgumentException(key);yield value;}
            case FIELD->SettingsCatalog.field(key).parse(String.valueOf(value));
        };
    }
    static JSONObject snapshot(SharedPreferences prefs)throws JSONException{
        if(prefs==null)throw new IllegalStateException("no connection");
        JSONObject data=new JSONObject().put("schema",1);
        for(var item:SettingsCatalog.all())data.put(item.key(),read(prefs,item));
        return data;
    }
    static Map<String,Object> importValues(JSONObject json)throws JSONException{
        if(json.getInt("schema")!=1)throw new JSONException("Unknown schema");
        var result=new LinkedHashMap<String,Object>();
        for(var item:SettingsCatalog.all())if(json.has(item.key())){
            Object raw=switch(item.kind()){
                case FLAG->json.getBoolean(item.key());case CHOICE->json.getInt(item.key());case FIELD->json.getString(item.key());
            };
            result.put(item.key(),validate(item.key(),raw));
        }
        return result;
    }
}

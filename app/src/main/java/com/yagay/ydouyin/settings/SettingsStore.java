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
    static Map<String,Object> defaults(){return com.yagay.common.SettingsTools.snapshot(SettingsCatalog.all().stream().map(SettingsCatalog.Item::key).toList(),key->defaultValue(SettingsCatalog.item(key)));}
    static void write(SharedPreferences prefs,Map<String,Object> changes,Consumer<String> callback){
        if(prefs==null){DiagnosticEvents.record("APP settings write rejected: no service");callback.accept("请先连接 LSPosed");return;}
        var transaction=new LinkedHashMap<>(changes);
        com.yagay.common.SettingsWriter.submit(()->{
            String error=null;
            try{
                var validated=com.yagay.common.SettingsTools.validateBatch(transaction,SettingsStore::validate);
                int min=(Integer)validated.getOrDefault("durationMin",read(prefs,SettingsCatalog.item("durationMin")));
                int max=(Integer)validated.getOrDefault("durationMax",read(prefs,SettingsCatalog.item("durationMax")));
                MetadataFilter.validateDuration(min,max);
                var editor=prefs.edit();
                // A single atomic write resolves conflicting background policies. A legacy/import
                // conflict uses pause as the conservative policy.
                if(Boolean.TRUE.equals(validated.get("pauseWhenBackground")))editor.putBoolean("nativeKeepBackground",false);
                else if(Boolean.TRUE.equals(validated.get("nativeKeepBackground")))editor.putBoolean("pauseWhenBackground",false);
                if(validated.containsKey("hideLiveBanners")||validated.containsKey("hideLiveTaskBanner")){
                    if(!validated.containsKey("hideLiveTaskBanner"))editor.putBoolean("hideLiveTaskBanner",SettingsRegistry.flag(prefs,"hideLiveTaskBanner"));
                    editor.putBoolean("cleanupPolicyV2",true);
                }
                for(var e:validated.entrySet()){
                    if(e.getKey().equals("nativeKeepBackground")&&Boolean.TRUE.equals(validated.get("pauseWhenBackground"))){editor.putBoolean(e.getKey(),false);continue;}
                    if(e.getValue() instanceof Boolean b)editor.putBoolean(e.getKey(),b);
                    else if(e.getValue() instanceof Integer n)editor.putInt(e.getKey(),n);
                    else editor.putString(e.getKey(),(String)e.getValue());
                }
                for(String key:validated.keySet()){
                    String legacy=SettingsRegistry.legacyCountKey(key);if(legacy!=null)editor.remove(legacy);
                    legacy=SettingsMetadata.legacyFlag(key);if(legacy!=null)editor.remove(legacy);
                    if(key.equals("defaultSpeed"))editor.remove("inheritSpeed");
                    if(key.equals("completionMode")){editor.remove("pauseOnComplete");editor.remove("autoNext");}
                    if(key.equals("duplicateScope")){editor.remove("filterDuplicates");editor.remove("filterAcrossPages");}
                }
                if(!editor.commit())error="设置保存失败，请检查框架连接";
            }catch(IllegalArgumentException e){error="设置值无效，请检查数值与时长范围";}
             catch(RuntimeException|LinkageError e){error="设置保存失败："+e.getClass().getSimpleName();}
            var keys=new java.util.ArrayList<String>();for(String key:transaction.keySet())if(SettingsCatalog.item(key)!=null||"mappingResetToken".equals(key))keys.add(key);
            DiagnosticEvents.record("APP settings write "+(error==null?"success":"failed")+" keys="+String.join(",",keys));
            return error;
        },"设置保存失败，请检查框架连接",callback);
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
        JSONObject data=new JSONObject().put("schema",2);
        for(var item:SettingsCatalog.all())data.put(item.key(),read(prefs,item));
        return data;
    }
    static Map<String,Object> importValues(JSONObject json)throws JSONException{
        int schema=json.getInt("schema");if(schema!=1&&schema!=2)throw new JSONException("Unknown schema");
        var result=new LinkedHashMap<String,Object>();
        for(var item:SettingsCatalog.all())if(json.has(item.key())){
            Object raw=switch(item.kind()){
                case FLAG->json.getBoolean(item.key());case CHOICE->json.getInt(item.key());case FIELD->json.getString(item.key());
            };
            if(item.kind()==SettingsCatalog.Kind.CHOICE&&Arrays.asList(SettingsMetadata.CONTROL_KEYS).contains(item.key())){
                int n=(Integer)raw;if(n==6)raw=5;
            }
            result.put(item.key(),validate(item.key(),raw));
        }
        if(schema==1){
            for(String key:List.of("hideCommentSearch","hideShareExternal")){
                String legacy=SettingsMetadata.legacyFlag(key);
                if(json.has(legacy))result.put(key,Boolean.TRUE.equals(result.get(key))||json.getBoolean(legacy));
            }
            if(json.has("pauseOnComplete")||json.has("autoNext"))result.put("completionMode",SettingsRegistry.legacyCompletion(json.optBoolean("pauseOnComplete"),json.optBoolean("autoNext")));
            if(json.has("inheritSpeed"))result.put("defaultSpeed",SettingsRegistry.legacySpeed((Integer)result.getOrDefault("defaultSpeed",0),json.getBoolean("inheritSpeed")));
            if(json.optBoolean("hideLiveBanners"))result.put("hideLiveTaskBanner",true);
        }
        if(!json.has("duplicateScope")&&(json.has("filterDuplicates")||json.has("filterAcrossPages")))
            result.put("duplicateScope",SettingsRegistry.legacyDuplicates(json.optBoolean("filterDuplicates",false),json.optBoolean("filterAcrossPages",false)));
        // Schema 1 backups may contain count-only flags, including partial imports.
        for(String key:SettingsMetadata.CONTROL_KEYS){
            String legacy=SettingsRegistry.legacyCountKey(key);
            if(legacy!=null&&json.has(legacy)&&json.getBoolean(legacy))result.put(key,5);
        }
        return result;
    }
}

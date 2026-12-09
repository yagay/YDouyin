package com.yagay.ydouyin;

import android.content.SharedPreferences;
import java.util.List;
import java.util.function.UnaryOperator;

/** One descriptor for defaults, input, validation, backup and profile restore. */
final class SettingsFields {
    record Spec(String key,Object fallback,UnaryOperator<String> normalize){
        String read(SharedPreferences p){try{return fallback instanceof Integer?Integer.toString(p.getInt(key,(Integer)fallback)):p.getString(key,(String)fallback);}catch(ClassCastException invalid){return fallback.toString();}}
        Object parse(String input){String text=normalize.apply(input);return fallback instanceof Integer?Integer.valueOf(text):text;}
        void write(SharedPreferences.Editor e,Object value){if(value instanceof Integer n)e.putInt(key,n);else e.putString(key,(String)value);}
    }
    private static Spec number(String key,int fallback,int max,boolean panel){return new Spec(key,fallback,s->{
        int value;try{value=s.trim().isEmpty()?fallback:Integer.parseInt(s.trim());}catch(NumberFormatException e){throw new IllegalArgumentException("请输入有效整数");}
        if(value<0||value>max||(panel&&value!=0&&value<30))throw new IllegalArgumentException(panel?"请输入 0 或 30 至 95":"请输入 0 至 "+max);return Integer.toString(value);
    });}
    private static Spec words(String key){return new Spec(key,"",s->{Options.keywords(s);return s;});}
    static int number(SharedPreferences p,String key){for(var spec:ALL)if(spec.key().equals(key)&&spec.fallback() instanceof Integer fallback){try{return (Integer)spec.parse(spec.read(p));}catch(IllegalArgumentException e){return fallback;}}throw new IllegalArgumentException("Unknown numeric field: "+key);}
    static final List<Spec> ALL=List.of(
        number("minLikes",0,Integer.MAX_VALUE,false),number("offlineCount",0,10000,false),number("controlAlpha",100,100,false),number("nativePanelHeight",0,95,true),
        new Spec("downloadFolder",SettingsMetadata.DEFAULT_FOLDER,s->{String value=SettingsMetadata.folder(s);if(value==null)throw new IllegalArgumentException("请输入一个 40 字符以内的文件夹名称");return value;}),
        new Spec("downloadPrefix",DownloadNames.DEFAULT,s->{String value=DownloadNames.validate(s);if(value==null)throw new IllegalArgumentException("请输入 1–32 个字母、数字、下划线或连字符");return value;}),
        words("keywords"),new Spec("captionRegex","",s->{Options.regex(s);return s;}),words("authorRules"),words("topicRules"),
        number("durationMin",0,604800,false),number("durationMax",0,604800,false),number("customIntroSeconds",10,300,false));
}

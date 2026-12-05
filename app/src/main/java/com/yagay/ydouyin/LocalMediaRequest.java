package com.yagay.ydouyin;

/** Durable, non-secret descriptor for explicit local conversion tasks only. */
record LocalMediaRequest(String kind,long first,long second) {
    LocalMediaRequest {
        if(first<=0)throw new IllegalArgumentException("download id");
        switch(kind){
            case "aac","mp3" -> {if(second!=0)throw new IllegalArgumentException("extra input");}
            case "motion","samsung" -> {if(second<=0||second==first)throw new IllegalArgumentException("pair");}
            default -> throw new IllegalArgumentException("unsupported local task");
        }
    }
    String label(){return switch(kind){case "aac"->"AAC 音轨";case "mp3"->"MP3 转换";case "motion"->"标准动态照片";default->"三星动态照片";};}
}

package com.yagay.ydouyin;

/** Process-wide candidate evidence, deliberately not attributed to a specific video. */
final class QualityAudit {
    private static final class Counts {
        final java.util.concurrent.atomic.LongAdder selected=new java.util.concurrent.atomic.LongAdder(),kept=new java.util.concurrent.atomic.LongAdder();
        volatile String last="none";
    }
    private static final Counts MODEL=new Counts(),ENGINE=new Counts(),PRELOAD=new Counts();
    private static Counts counts(String layer){return "model".equals(layer)?MODEL:"preload".equals(layer)?PRELOAD:ENGINE;}
    static void kept(String layer){counts(layer).kept.increment();}
    static void record(String layer,java.util.List<QualitySelection.Rate> rates,int index,int option){
        if(index<0){kept(layer);return;}
        var c=counts(layer);var r=rates.get(index);c.selected.increment();
        c.last="request="+option+" candidate="+r.width()+"x"+r.height()+" bitrate="+r.bitrate()+" count="+rates.size();
    }
    private static String row(String layer,Counts c){return layer+": selected="+c.selected.sum()+" kept="+c.kept.sum()+" last "+c.last+"\n";}
    static String summary(){return "\nQuality candidate observations (not actual playback; process-wide):\n"+row("model",MODEL)+row("engine",ENGINE)+row("preload",PRELOAD);}
}

package com.yagay.ydouyin;

/** A filename prefix, never a path. The time/random/pair suffix remains machine-readable. */
final class DownloadNames {
    static final String DEFAULT="YDouyin";
    static String validate(String raw){String value=raw==null?"":raw.trim();return value.matches("[\\p{L}\\p{N}_-]{1,32}")?value:null;}
    static String prefix(int mode,String raw){if(mode==1)return "";String custom=mode==2?validate(raw):DEFAULT;return (custom==null?DEFAULT:custom)+"_";}
    static String pairStem(String name){return name!=null&&name.matches("(?:[\\p{L}\\p{N}_-]{1,32}_)?[0-9]+_[0-9a-fA-F]{8}_live[1-9][0-9]*\\.(jpg|mp4)")?name.substring(0,name.lastIndexOf('.')):null;}
}

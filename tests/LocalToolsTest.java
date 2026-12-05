package com.yagay.ydouyin;
public class LocalToolsTest {
    static int checks;
    static void check(boolean condition){checks++;if(!condition)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        check(LocalMediaFilter.typeOf("VIDEO.MP4")==1);
        check(LocalMediaFilter.typeOf("a.jpeg")==2);
        check(LocalMediaFilter.typeOf("a.HEIC")==2);
        check(LocalMediaFilter.typeOf("a.M4A")==3);
        check(LocalMediaFilter.typeOf("a.flac")==3);
        check(LocalMediaFilter.typeOf("a.txt")==4);
        check(LocalMediaFilter.typeOf(null)==4);
        check(LocalMediaFilter.typeOf("noextension")==4);
        check(LocalMediaFilter.matches("Test.MP4"," TEST ",1));
        check(!LocalMediaFilter.matches("Test.MP4","test",2));
        check(!LocalMediaFilter.matches("Test.MP4","x",0));
        check(LocalMediaFilter.matches("Test.MP4","",0));
        check(LocalMediaFilter.matches(null,null,4));
        check(LocalMediaFilter.addBytes(10,20)==30);
        check(LocalMediaFilter.addBytes(-1,20)==20);
        check(LocalMediaFilter.addBytes(20,-1)==20);
        check(LocalMediaFilter.addBytes(Long.MAX_VALUE-10,20)==Long.MAX_VALUE);
        check(LocalMediaFilter.size(-1).equals("未知"));
        check(LocalMediaFilter.size(0).equals("0 B"));
        check(LocalMediaFilter.size(1024).equals("1.0 KiB"));
        check(LocalMediaFilter.size(1048576).equals("1.0 MiB"));
        check(LocalMediaFilter.size(1073741824).equals("1.00 GiB"));
        var b=new WatchBudget();check(b.elapsed(0)==0);check(b.remaining(0,0)==Long.MAX_VALUE);
        b.resume(1000,true);check(b.elapsed(61000)==60000);check(b.remaining(61000,2)==60000);
        b.pause(61000);check(b.elapsed(100000)==60000);b.pause(100000);check(b.elapsed(100000)==60000);
        b.resume(100000,true);check(b.elapsed(110000)==70000);b.resume(110000,true);check(b.elapsed(120000)==80000);
        b.reset(120000);check(b.elapsed(130000)==10000);b.pause(130000);check(b.elapsed(160000)==10000);
        b.resume(160000,false);check(b.elapsed(160000)==0);check(b.remaining(220000,1)==0);check(b.remaining(221000,1)==-1000);
        b.pause(221000);b.reset(240000);check(b.elapsed(250000)==0);
        b.resume(250000,true);check(b.elapsed(249999)==0);b.pause(249999);check(b.elapsed(270000)==0);
        System.out.println(checks+" local download and watch budget checks passed");
    }
}

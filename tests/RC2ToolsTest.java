package com.yagay.ydouyin;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
class RC2ToolsTest {
    static int n;
    static void ok(boolean v){if(!v)throw new AssertionError("check "+(n+1));n++;}
    public static void main(String[] args){
        var defaults=ToolOrder.parse("");ok(defaults.size()==15);ok(defaults.get(0)==0);ok(defaults.get(14)==14);
        var order=ToolOrder.parse("7,7,invalid,-1,15,2");ok(order.get(0)==7);ok(order.get(1)==2);ok(order.size()==15);ok(order.stream().distinct().count()==15);
        var pinned=ToolOrder.pin(order,14);ok(pinned.get(0)==14);ok(pinned.size()==15);ok(ToolOrder.parse(ToolOrder.encode(pinned)).equals(pinned));ok(ToolOrder.visible(ToolOrder.ALL,14));ok(!ToolOrder.visible(0,14));ok(!ToolOrder.visible(-1,15));ok(ToolOrder.parse("x".repeat(300)).equals(defaults));
        ok(DownloadNames.prefix(0,"abc").equals("YDouyin_"));ok(DownloadNames.prefix(1,"abc").isEmpty());ok(DownloadNames.prefix(2,"我的视频").equals("我的视频_"));ok(DownloadNames.prefix(2,"../bad").equals("YDouyin_"));ok(DownloadNames.validate("foo/bar")==null);ok(DownloadNames.validate("x".repeat(33))==null);ok(DownloadNames.validate("a b")==null);ok(DownloadNames.validate("_abc-123").equals("_abc-123"));ok(DownloadNames.pairStem("我的视频_123_123456ab_live1.jpg").equals("我的视频_123_123456ab_live1"));ok(DownloadNames.pairStem("../123_123456ab_live1.jpg")==null);
        byte[] header=SamsungMotionFormat.header(200),footer=SamsungMotionFormat.footer(200);ByteBuffer h=ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN),f=ByteBuffer.wrap(footer).order(ByteOrder.LITTLE_ENDIAN);
        ok(h.getShort()==0);ok(h.getShort()==0x0a30);ok(h.getInt()==16);ok(new String(header,8,16,StandardCharsets.US_ASCII).equals("MotionPhoto_Data"));ok(footer.length==32);ok(new String(footer,0,4,StandardCharsets.US_ASCII).equals("SEFH"));ok(f.getInt(8)==1);ok(f.getShort(14)==0x0a30);ok(f.getInt(16)==header.length+200);ok(f.getInt(20)==header.length+200);ok(f.getInt(24)==24);ok(new String(footer,28,4,StandardCharsets.US_ASCII).equals("SEFT"));
        try{SamsungMotionFormat.header(0);throw new AssertionError();}catch(IllegalArgumentException expected){n++;}
        System.out.println(n+" menu, custom filenames and Samsung layout checks passed");
    }
}

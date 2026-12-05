package com.yagay.ydouyin;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
class MediaFingerprintTest {
    static int checks;
    static void ok(boolean valid){if(!valid)throw new AssertionError();checks++;}
    static ByteArrayInputStream in(String s){return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));}
    static void reject(String text,long expected,long limit)throws Exception{try{MediaFingerprint.sha256(in(text),expected,limit);throw new AssertionError();}catch(IOException e){checks++;}}
    public static void main(String[] args)throws Exception{String a=MediaFingerprint.sha256(in("abc"),3,3);ok(a.equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));ok(a.equals(MediaFingerprint.sha256(in("abc"),3,10)));ok(!a.equals(MediaFingerprint.sha256(in("abd"),3,3)));reject("abc",3,2);reject("abc",2,3);reject("abc",4,4);reject("",0,1);System.out.println(checks+" content fingerprint checks passed");}
}

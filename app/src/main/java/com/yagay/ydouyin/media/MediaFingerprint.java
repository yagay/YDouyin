package com.yagay.ydouyin;
import java.io.InputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
/** Bounded exact-byte fingerprint; no reliance on filename or signed URL. */
final class MediaFingerprint {
    static String sha256(InputStream in,long expected,long limit)throws IOException{
        return sha256(in,expected,limit,n->{});
    }
    static String sha256(InputStream in,long expected,long limit,java.util.function.LongConsumer observer)throws IOException{
        if(expected<=0||limit<expected)throw new IOException("size limit");
        try{var digest=MessageDigest.getInstance("SHA-256");byte[] buffer=new byte[65536];long read=0;
            for(int n;(n=in.read(buffer))!=-1;){if(n==0)continue;read+=n;if(read>expected||read>limit)throw new IOException("size changed");digest.update(buffer,0,n);observer.accept(read);}
            if(read!=expected)throw new IOException("size changed");var result=new StringBuilder(64);for(byte b:digest.digest()){int v=b&255;result.append(Character.forDigit(v>>>4,16)).append(Character.forDigit(v&15,16));}return result.toString();
        }catch(NoSuchAlgorithmException impossible){throw new IOException(impossible);}
    }
}

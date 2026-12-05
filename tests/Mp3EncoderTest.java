package com.yagay.ydouyin;
/** Desktop-only smoke test of the actual JNI bridge with installed system LAME. */
public final class Mp3EncoderTest {
    public static void main(String[] args)throws Exception{
        if(!Mp3Encoder.available())throw new AssertionError("JNI library missing");
        for(int channels:new int[]{1,2}){
            try(var encoder=new Mp3Encoder(44100,channels,channels==1?96:192);var out=java.nio.file.Files.newOutputStream(java.nio.file.Path.of(args[0],"test-"+channels+".mp3"))){
                short[] pcm=new short[1024*channels];int frame=0;
                while(frame<44100){int n=Math.min(1024,44100-frame);for(int i=0;i<n;i++)for(int ch=0;ch<channels;ch++)pcm[i*channels+ch]=(short)(12000*Math.sin(2*Math.PI*440*(frame+i)/44100.0));out.write(encoder.encode(pcm,n*channels));frame+=n;}
                out.write(encoder.finish());
            }
        }
        System.out.println("2 actual JNI MP3 encode files generated");
    }
}

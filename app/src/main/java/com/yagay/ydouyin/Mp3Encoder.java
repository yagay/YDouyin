package com.yagay.ydouyin;

/** Optional LAME JNI encoder. The default build has no native MP3 dependency. */
final class Mp3Encoder implements AutoCloseable {
    private static final boolean AVAILABLE;
    static {boolean available=false;try{System.loadLibrary("ydmp3");available=true;}catch(LinkageError|SecurityException ignored){}AVAILABLE=available;}
    private long handle;
    private final int channels;
    private boolean finished;
    static boolean available(){return AVAILABLE;}
    Mp3Encoder(int rate,int channels,int bitrate){if(!AVAILABLE)throw new UnsupportedOperationException("MP3 backend unavailable");if(rate<8000||rate>48000||(channels!=1&&channels!=2)||bitrate<32||bitrate>320)throw new IllegalArgumentException("Unsupported PCM format");this.channels=channels;handle=nOpen(rate,channels,bitrate);if(handle==0)throw new IllegalStateException("LAME initialization failed");}
    synchronized byte[] encode(short[] pcm,int count){if(handle==0||finished||count<0||count>pcm.length||count>65536||count%channels!=0)throw new IllegalArgumentException("Invalid PCM block");return count==0?new byte[0]:nEncode(handle,pcm,count/channels,channels);}
    synchronized byte[] finish(){if(handle==0||finished)throw new IllegalStateException();finished=true;return nFinish(handle);}
    @Override public synchronized void close(){if(handle!=0){nClose(handle);handle=0;}}
    private static native long nOpen(int rate,int channels,int bitrate);
    private static native byte[] nEncode(long handle,short[] pcm,int frames,int channels);
    private static native byte[] nFinish(long handle);
    private static native void nClose(long handle);
}

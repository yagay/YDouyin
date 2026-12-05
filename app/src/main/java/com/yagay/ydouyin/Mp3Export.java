package com.yagay.ydouyin;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ContentValues;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Environment;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.widget.Toast;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteOrder;
import java.util.concurrent.Executors;

/** Decode user-selected completed download to PCM16 and encode it into actual MP3 frames. */
final class Mp3Export {
    private static final java.util.concurrent.ExecutorService IO=MediaTasks.codec();
    static boolean start(Activity a,DownloadManager dm,long id){
        if(!Mp3Encoder.available()){Toast.makeText(a,"当前构建未包含 MP3 编码器，仍可导出原始 AAC 音轨",Toast.LENGTH_LONG).show();return false;}
        var context=a.getApplicationContext();Toast.makeText(a,"正在转换 MP3",Toast.LENGTH_SHORT).show();
        return MediaTasks.submitLocal(a,IO,new LocalMediaRequest("mp3",id,0),()->{Uri output=null;boolean complete=false;String message;var resolver=context.getContentResolver();
            try(var source=dm.openDownloadedFile(id)){
                var values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,"YDouyin_audio_"+java.util.UUID.randomUUID()+".mp3");values.put(MediaStore.MediaColumns.MIME_TYPE,"audio/mpeg");values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_MUSIC+"/YDouyin");values.put(MediaStore.MediaColumns.IS_PENDING,1);
                output=resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),values);if(output==null)throw new IOException();
                try(var stream=resolver.openOutputStream(output,"w")){if(stream==null)throw new IOException();decode(source.getFileDescriptor(),stream);}
                MediaTasks.beginCommit();values.clear();values.put(MediaStore.MediaColumns.IS_PENDING,0);if(resolver.update(output,values,null,null)!=1)throw new IOException();complete=true;MediaTasks.success();message="MP3 已保存到 Music/YDouyin";
            }catch(java.util.concurrent.CancellationException e){message="MP3 转换已取消";}catch(Exception|LinkageError e){MediaTasks.error();message="MP3 转换失败："+e.getClass().getSimpleName();}
            finally{if(output!=null&&!complete)try{resolver.delete(output,null,null);}catch(RuntimeException ignored){}}
            String result=message;HookDiagnostics.record(4,result);HostResources.post(()->Toast.makeText(context,result,Toast.LENGTH_LONG).show());
        });
    }
    private static void decode(java.io.FileDescriptor fd,OutputStream output)throws IOException{
        MediaExtractor extractor=new MediaExtractor();MediaCodec decoder=null;Mp3Encoder encoder=null;
        try{
            extractor.setDataSource(fd);MediaFormat input=null;int index=-1;
            for(int i=0;i<extractor.getTrackCount();i++){MediaFormat f=extractor.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){input=f;index=i;break;}}
            if(input==null)throw new UnsupportedOperationException("No audio");
            if(input.containsKey(MediaFormat.KEY_DURATION)&&input.getLong(MediaFormat.KEY_DURATION)>1_800_000_000L)throw new UnsupportedOperationException("Audio exceeds 30 minutes");
            extractor.selectTrack(index);String mime=input.getString(MediaFormat.KEY_MIME);input.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);decoder=MediaCodec.createDecoderByType(mime);decoder.configure(input,null,null,0);decoder.start();
            boolean inDone=false,outDone=false;int channels=0,rate=0;long frames=0,bytes=0;var info=new MediaCodec.BufferInfo();long last=SystemClock.elapsedRealtime(),started=last;
            while(!outDone){MediaTasks.checkpoint();
                long now=SystemClock.elapsedRealtime();if(now-last>15000||now-started>900000)throw new IOException("Decode timeout");
                if(!inDone){int in=decoder.dequeueInputBuffer(10000);if(in>=0){var buffer=decoder.getInputBuffer(in);if(buffer==null)throw new IOException();buffer.clear();long size=extractor.getSampleSize();if(size>buffer.capacity())throw new IOException("Oversized packet");int n=size<0?-1:extractor.readSampleData(buffer,0);if(n<0){decoder.queueInputBuffer(in,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inDone=true;}else{if((extractor.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_ENCRYPTED)!=0)throw new UnsupportedOperationException("Encrypted audio");long pts=extractor.getSampleTime();if(pts<0)throw new IOException();decoder.queueInputBuffer(in,0,n,pts,0);extractor.advance();}last=now;}}
                int out=decoder.dequeueOutputBuffer(info,10000);
                if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){var f=decoder.getOutputFormat();int nextChannels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT),nextRate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE),encoding=f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;if(encoding!=AudioFormat.ENCODING_PCM_16BIT||(nextChannels!=1&&nextChannels!=2)||nextRate<8000||nextRate>48000)throw new UnsupportedOperationException("PCM format");if(encoder!=null&&(nextChannels!=channels||nextRate!=rate))throw new UnsupportedOperationException("Changing audio format");channels=nextChannels;rate=nextRate;if(encoder==null)encoder=new Mp3Encoder(rate,channels,channels==1?96:192);last=now;}
                else if(out>=0){try{if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){if(encoder==null||channels==0||info.size%(2*channels)!=0)throw new IOException("Invalid PCM");var buffer=decoder.getOutputBuffer(out);if(buffer==null)throw new IOException();buffer.position(info.offset);buffer.limit(info.offset+info.size);var pcm=buffer.slice().order(ByteOrder.nativeOrder()).asShortBuffer();short[] block=new short[8192];while(pcm.hasRemaining()){int n=Math.min(block.length,pcm.remaining());pcm.get(block,0,n);frames+=n/channels;MediaTasks.progress(frames*1000000L/rate,input.containsKey(MediaFormat.KEY_DURATION)?input.getLong(MediaFormat.KEY_DURATION):-1,"µs");if(frames>1800L*rate)throw new IOException("Audio limit");byte[] encoded=encoder.encode(block,n);output.write(encoded);bytes+=encoded.length;}}outDone=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;last=now;}finally{decoder.releaseOutputBuffer(out,false);}}
            }
            if(encoder==null||frames==0)throw new IOException("Empty audio");byte[] tail=encoder.finish();output.write(tail);bytes+=tail.length;if(bytes==0)throw new IOException("Empty MP3");output.flush();
        }finally{if(encoder!=null)encoder.close();if(decoder!=null){try{decoder.stop();}catch(RuntimeException ignored){}decoder.release();}extractor.release();}
    }
}

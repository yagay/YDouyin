package com.yagay.ydouyin;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ContentValues;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.widget.Toast;
import java.nio.ByteBuffer;
import java.util.concurrent.Executors;

/** Lossless AAC demux into a real M4A container; no transcoding or misleading suffix. */
final class AudioExport {
    private static final java.util.concurrent.ExecutorService IO=MediaTasks.codec();
    static boolean start(Activity a,DownloadManager dm,long id){
        var context=a.getApplicationContext();Toast.makeText(a,"正在导出 AAC 音轨",Toast.LENGTH_SHORT).show();
        return MediaTasks.submitLocal(a,IO,new LocalMediaRequest("aac",id,0),()->{String result;Uri output=null;boolean complete=false;
            var resolver=context.getContentResolver();var extractor=new MediaExtractor();
            try(var source=dm.openDownloadedFile(id)){
                extractor.setDataSource(source.getFileDescriptor());
                int track=-1;MediaFormat format=null;
                for(int i=0;i<extractor.getTrackCount();i++){var f=extractor.getTrackFormat(i);if("audio/mp4a-latm".equals(f.getString(MediaFormat.KEY_MIME))){track=i;format=f;break;}}
                if(track<0)throw new UnsupportedOperationException();
                var values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,"YDouyin_audio_"+java.util.UUID.randomUUID()+".m4a");values.put(MediaStore.MediaColumns.MIME_TYPE,"audio/mp4");values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_MUSIC+"/YDouyin");values.put(MediaStore.MediaColumns.IS_PENDING,1);
                output=resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),values);if(output==null)throw new java.io.IOException();
                try(var fd=resolver.openFileDescriptor(output,"rw")){
                    if(fd==null)throw new java.io.IOException();
                    var muxer=new MediaMuxer(fd.getFileDescriptor(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
                    try{
                        int dest=muxer.addTrack(format);muxer.start();extractor.selectTrack(track);
                        var buffer=ByteBuffer.allocate(2*1024*1024);var info=new android.media.MediaCodec.BufferInfo();long first=-1;int samples=0;
                        for(;;){MediaTasks.checkpoint();long size=extractor.getSampleSize();if(size<0)break;if(size>buffer.capacity())throw new java.io.IOException();buffer.clear();int n=extractor.readSampleData(buffer,0);if(n<0)break;long timestamp=extractor.getSampleTime();if(timestamp<0)throw new java.io.IOException();if(first<0)first=timestamp;
                            if((extractor.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_ENCRYPTED)!=0)throw new UnsupportedOperationException();
                            info.set(0,n,timestamp-first,0);buffer.position(0);buffer.limit(n);muxer.writeSampleData(dest,buffer,info);samples++;MediaTasks.progress(timestamp-first,format.containsKey(MediaFormat.KEY_DURATION)?format.getLong(MediaFormat.KEY_DURATION):-1,"µs");if(!extractor.advance())break;}
                        if(samples==0)throw new java.io.IOException();muxer.stop();
                    }finally{muxer.release();}
                }
                MediaTasks.beginCommit();values.clear();values.put(MediaStore.MediaColumns.IS_PENDING,0);if(resolver.update(output,values,null,null)!=1)throw new java.io.IOException();complete=true;MediaTasks.success();result="音轨已保存到 Music/YDouyin（M4A）";
            }catch(java.util.concurrent.CancellationException e){result="音轨导出已取消";}catch(UnsupportedOperationException e){MediaTasks.error();result="没有支持的未加密 AAC 音轨，未生成文件";}catch(Exception e){MediaTasks.error();result="音轨导出失败："+e.getClass().getSimpleName();}
            finally{extractor.release();if(output!=null&&!complete)try{resolver.delete(output,null,null);}catch(RuntimeException ignored){}}
            String message=result;HookDiagnostics.record(android.util.Log.INFO,message);HostResources.post(()->Toast.makeText(context,message,Toast.LENGTH_LONG).show());
        });
    }
}

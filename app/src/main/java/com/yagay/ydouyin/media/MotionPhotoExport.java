package com.yagay.ydouyin;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.ContentValues;
import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Explicitly export a matched completed pair to a new file; original downloads are unchanged. */
final class MotionPhotoExport {
    private static final java.util.concurrent.ExecutorService IO=MediaTasks.codec();
    static boolean start(Activity a,DownloadManager dm,long jpegId,long videoId,boolean samsung){
        Context c=a.getApplicationContext();Toast.makeText(a,"正在合成动态照片",Toast.LENGTH_SHORT).show();
        return MediaTasks.submitLocal(a,IO,new LocalMediaRequest(samsung?"samsung":"motion",jpegId,videoId),()->{
            Uri output=null;boolean complete=false;String result;var resolver=c.getContentResolver();
            try{
                MediaTasks.checkpoint();byte[] jpeg;try(var in=new ParcelFileDescriptor.AutoCloseInputStream(dm.openDownloadedFile(jpegId))){jpeg=readLimited(in,24*1024*1024);}
                MotionPhotoFormat.insertionPoint(jpeg);
                var bitmap=new android.graphics.BitmapFactory.Options();bitmap.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,bitmap);if(bitmap.outWidth<=0||bitmap.outHeight<=0||!"image/jpeg".equals(bitmap.outMimeType))throw new IOException();
                long size;try(var fd=dm.openDownloadedFile(videoId)){
                    size=fd.getStatSize();if(size<12||size>MotionPhotoFormat.MAX_VIDEO)throw new IOException();
                    var extractor=new MediaExtractor();try{extractor.setDataSource(fd.getFileDescriptor());boolean valid=false;for(int i=0;i<extractor.getTrackCount();i++){String mime=extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME);if("video/avc".equals(mime)||"video/hevc".equals(mime)||"video/av01".equals(mime))valid=true;if("application/motionphoto-image-meta".equals(mime))throw new IOException();}if(!valid)throw new IOException();}finally{extractor.release();}
                }
                var values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,(samsung?"YDouyin_":"MVIMG_")+java.util.UUID.randomUUID()+"_MP.jpg");values.put(MediaStore.MediaColumns.MIME_TYPE,"image/jpeg");values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/YDouyin");values.put(MediaStore.MediaColumns.IS_PENDING,1);
                output=resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),values);if(output==null)throw new IOException();
                try(var in=new ParcelFileDescriptor.AutoCloseInputStream(dm.openDownloadedFile(videoId));var out=resolver.openOutputStream(output,"w")){
                    if(out==null)throw new IOException();byte[] header=new byte[12];int offset=0;while(offset<header.length){int n=in.read(header,offset,header.length-offset);if(n<0)throw new IOException();offset+=n;}
                    if(!MotionPhotoFormat.mp4Header(header))throw new IOException();if(samsung)SamsungMotionFormat.writeStart(out,jpeg,size);else MotionPhotoFormat.writeImage(out,jpeg,size);out.write(header);
                    byte[] buf=new byte[65536];long total=header.length;for(int n;(n=in.read(buf))!=-1;){MediaTasks.checkpoint();total+=n;if(total>size)throw new IOException();out.write(buf,0,n);MediaTasks.progress(total,size,"B");}if(total!=size)throw new IOException();if(samsung)out.write(SamsungMotionFormat.footer(size));
                }
                MediaTasks.beginCommit();values.clear();values.put(MediaStore.MediaColumns.IS_PENDING,0);if(resolver.update(output,values,null,null)!=1)throw new IOException();complete=true;MediaTasks.success();result="动态照片已保存到 Pictures/YDouyin（相册兼容性待验证）";
            }catch(java.util.concurrent.CancellationException e){result="动态照片合成已取消";}catch(Exception e){MediaTasks.error();result="合成失败：格式不支持或文件不完整，原文件未修改";}
            finally{if(output!=null&&!complete)try{resolver.delete(output,null,null);}catch(RuntimeException ignored){}}
            String message=result;HookDiagnostics.record(android.util.Log.INFO,message);HostResources.post(()->Toast.makeText(c,message,Toast.LENGTH_LONG).show());
        });
    }
    private static byte[] readLimited(InputStream in,int max)throws IOException{var out=new ByteArrayOutputStream();byte[] buf=new byte[65536];for(int n;(n=in.read(buf))!=-1;){MediaTasks.checkpoint();if(out.size()+n>max)throw new IOException();out.write(buf,0,n);}return out.toByteArray();}
}

package com.yagay.ydouyin;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Android Motion Photo 1.0, plain JPEG + MP4. Do not overwrite existing XMP or multi-picture files. */
final class MotionPhotoFormat {
    static final long MAX_VIDEO=128L*1024*1024;
    static String pairStem(String name){return DownloadNames.pairStem(name);}
    private static int b(byte[] a,int i){return a[i]&255;}
    private static boolean starts(byte[] a,int start,int end,String text){byte[] match=text.getBytes(StandardCharsets.US_ASCII);if(end-start<match.length)return false;for(int i=0;i<match.length;i++)if(a[start+i]!=match[i])return false;return true;}
    static int insertionPoint(byte[] jpeg) throws IOException {
        int size=jpeg.length;
        if(size<12||b(jpeg,0)!=255||b(jpeg,1)!=216||b(jpeg,size-2)!=255||b(jpeg,size-1)!=217)throw new IOException("JPEG markers");
        int pos=2,insert=2;
        while(pos<size-2){
            if(b(jpeg,pos++)!=255)throw new IOException("JPEG segment");
            while(pos<size&&b(jpeg,pos)==255)pos++;
            if(pos>=size-2)break;
            int marker=b(jpeg,pos++);
            if(marker==0xda)return insert;
            if(marker==0xd9||marker==0xd8||marker==0||pos+2>size)throw new IOException("JPEG segment");
            int length=(b(jpeg,pos)<<8)|b(jpeg,pos+1);
            if(length<2||pos+length>size-2)throw new IOException("JPEG length");
            int start=pos+2,end=pos+length;
            if(marker==0xe1&&(starts(jpeg,start,end,"http://ns.adobe.com/xap/1.0/")||starts(jpeg,start,end,"http://ns.adobe.com/xmp/extension/")))throw new IOException("Existing XMP");
            if(marker==0xe2&&starts(jpeg,start,end,"MPF\0"))throw new IOException("Multipicture JPEG");
            if(marker==0xe0&&insert==2)insert=end;
            pos=end;
        }
        throw new IOException("JPEG scan not found");
    }
    static byte[] xmp(long videoLength){
        if(videoLength<12||videoLength>MAX_VIDEO)throw new IllegalArgumentException("video length");
        String xml="http://ns.adobe.com/xap/1.0/\0"+"<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"><rdf:Description rdf:about=\"\" xmlns:Camera=\"http://ns.google.com/photos/1.0/camera/\" xmlns:Container=\"http://ns.google.com/photos/1.0/container/\" xmlns:Item=\"http://ns.google.com/photos/1.0/container/item/\" Camera:MotionPhoto=\"1\" Camera:MotionPhotoVersion=\"1\"><Container:Directory><rdf:Seq><rdf:li rdf:parseType=\"Resource\"><Container:Item Item:Mime=\"image/jpeg\" Item:Semantic=\"Primary\" Item:Length=\"0\" Item:Padding=\"0\"/></rdf:li><rdf:li rdf:parseType=\"Resource\"><Container:Item Item:Mime=\"video/mp4\" Item:Semantic=\"MotionPhoto\" Item:Length=\""+videoLength+"\"/></rdf:li></rdf:Seq></Container:Directory></rdf:Description></rdf:RDF></x:xmpmeta>";
        return xml.getBytes(StandardCharsets.UTF_8);
    }
    static void writeImage(OutputStream out,byte[] jpeg,long videoLength) throws IOException {
        int position=insertionPoint(jpeg);byte[] xmp=xmp(videoLength);int len=xmp.length+2;
        out.write(jpeg,0,position);out.write(255);out.write(225);out.write(len>>>8);out.write(len&255);out.write(xmp);out.write(jpeg,position,jpeg.length-position);
    }
    static boolean mp4Header(byte[] header){return header.length>=12&&starts(header,4,header.length,"ftyp")&&((b(header,0)<<24)|(b(header,1)<<16)|(b(header,2)<<8)|b(header,3))>=12;}
}

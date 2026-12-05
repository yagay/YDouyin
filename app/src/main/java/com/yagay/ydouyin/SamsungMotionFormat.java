package com.yagay.ydouyin;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Independently written Samsung JPEG SEF MotionPhoto_Data layout; gallery recognition not verified.
 * Format reference: https://github.com/doodspav/motionphoto#samsung (Apache-2.0 documentation).
 */
final class SamsungMotionFormat {
    private static final byte[] NAME="MotionPhoto_Data".getBytes(StandardCharsets.US_ASCII);
    private static final int MARKER=0x0A30;
    private static int fieldLength(long videoLength){
        if(videoLength<12||videoLength>MotionPhotoFormat.MAX_VIDEO)throw new IllegalArgumentException("video length");
        return Math.toIntExact(8L+NAME.length+videoLength);
    }
    static byte[] header(long videoLength){
        fieldLength(videoLength);
        return ByteBuffer.allocate(8+NAME.length).order(ByteOrder.LITTLE_ENDIAN)
                .putShort((short)0).putShort((short)MARKER).putInt(NAME.length).put(NAME).array();
    }
    static byte[] footer(long videoLength){
        int size=fieldLength(videoLength);
        return ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN)
                .put("SEFH".getBytes(StandardCharsets.US_ASCII)).putInt(106).putInt(1)
                .putShort((short)0).putShort((short)MARKER).putInt(size).putInt(size)
                .putInt(24).put("SEFT".getBytes(StandardCharsets.US_ASCII)).array();
    }
    static void writeStart(OutputStream out,byte[] jpeg,long videoLength)throws IOException{
        MotionPhotoFormat.insertionPoint(jpeg);byte[] marker=header(videoLength);out.write(jpeg);out.write(marker);
    }
}

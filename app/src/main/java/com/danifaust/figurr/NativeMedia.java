package com.danifaust.figurr;
import android.graphics.Bitmap;
import java.io.IOException;
final class NativeMedia {
    static { System.loadLibrary("sticker_media"); }
    static native long begin(int quality) throws IOException;
    static native long beginConfigured(int quality,boolean compact) throws IOException;
    static native void frame(long animation, Bitmap bitmap, int timestamp) throws IOException;
    static native void frameAtQuality(long animation,Bitmap bitmap,int timestamp,int quality)throws IOException;
    static native byte[] finish(long animation, int duration) throws IOException;
    static native void abandon(long animation);
    static native int[] webpInfo(byte[] data);
    static native byte[] webpFrame(byte[] data, int time) throws IOException;
    static native void opus(short[] pcm, int bitrate, String destination) throws IOException;
    static native void yuv(Bitmap target,java.nio.ByteBuffer y,int yRow,int yPixel,java.nio.ByteBuffer u,int uRow,int uPixel,java.nio.ByteBuffer v,int vRow,int vPixel,int left,int top,int width,int height,boolean bt709,boolean fullRange)throws IOException;
}

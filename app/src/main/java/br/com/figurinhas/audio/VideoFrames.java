package br.com.figurinhas.audio;

import android.graphics.*;
import android.media.*;
import android.os.SystemClock;
import java.io.*;

/** One seek per cut, then decode forward. Never holds the whole clip in memory. */
final class VideoFrames implements AutoCloseable {
    private final MediaExtractor extractor=new MediaExtractor();
    private MediaCodec codec;
    private final MediaCodec.BufferInfo buffer=new MediaCodec.BufferInfo();
    private final MediaEngine.Progress progress;
    private boolean inputEnded,ended;
    private long currentUs=-1;
    private final long endUs;
    private int rotation,standard,range;
    private Bitmap current;
    VideoFrames(File file,int startMs,int durationMs,MediaEngine.Progress progress)throws Exception{
        this.progress=progress;endUs=(startMs+(long)durationMs+1000)*1000;
        try{
            extractor.setDataSource(file.getPath());MediaFormat format=null;int track=-1;
            for(int i=0;i<extractor.getTrackCount();i++){MediaFormat f=extractor.getTrackFormat(i);if(f.getString(MediaFormat.KEY_MIME).startsWith("video/")){track=i;format=f;break;}}
            if(track<0)throw new IOException(UiText.t("Faixa de vídeo ausente."));
            rotation=value(format,MediaFormat.KEY_ROTATION,0);standard=value(format,MediaFormat.KEY_COLOR_STANDARD,MediaFormat.COLOR_STANDARD_BT601_NTSC);range=value(format,MediaFormat.KEY_COLOR_RANGE,MediaFormat.COLOR_RANGE_LIMITED);
            // Flexible 8-bit planes only. HDR/10-bit is handled by the retriever fallback.
            if(standard==MediaFormat.COLOR_STANDARD_BT2020)throw new IOException(UiText.t("Use a extração compatível para HDR."));
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);format.setInteger(MediaFormat.KEY_ROTATION,0);
            extractor.selectTrack(track);extractor.seekTo(startMs*1000L,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            codec=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));codec.configure(format,null,null,0);codec.start();
        }catch(Exception e){close();throw e;}
    }
    private static int value(MediaFormat f,String key,int fallback){return f.containsKey(key)?f.getInteger(key):fallback;}
    Bitmap at(int ms)throws Exception{
        long wanted=ms*1000L,deadline=SystemClock.elapsedRealtime()+15000;
        while(!ended&&(current==null||currentUs<wanted)){
            progress.checkCancelled();if(SystemClock.elapsedRealtime()>deadline)throw new IOException(UiText.t("O decodificador de vídeo não respondeu."));
            if(!inputEnded){int i=codec.dequeueInputBuffer(0);if(i>=0){java.nio.ByteBuffer input=codec.getInputBuffer(i);int n=extractor.readSampleData(input,0);long pts=extractor.getSampleTime();if(n<0||pts>endUs){codec.queueInputBuffer(i,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnded=true;}else{codec.queueInputBuffer(i,0,n,pts,0);extractor.advance();}}}
            int i=codec.dequeueOutputBuffer(buffer,10000);
            if(i==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat f=codec.getOutputFormat();standard=value(f,MediaFormat.KEY_COLOR_STANDARD,standard);range=value(f,MediaFormat.KEY_COLOR_RANGE,range);}
            else if(i>=0){
                try{
                    ended=(buffer.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
                    if(buffer.size>0&&(buffer.presentationTimeUs>=wanted||ended)){
                        try(Image image=codec.getOutputImage(i)){
                            if(image==null||image.getFormat()!=ImageFormat.YUV_420_888)throw new IOException(UiText.t("O codec não fornece quadros YUV flexíveis."));
                            Rect crop=image.getCropRect();double scale=Math.min(1,1536.0/Math.max(crop.width(),crop.height()));Bitmap bitmap=Bitmap.createBitmap(Math.max(2,(int)(crop.width()*scale)),Math.max(2,(int)(crop.height()*scale)),Bitmap.Config.ARGB_8888);
                            Image.Plane[] p=image.getPlanes();
                            try{NativeMedia.yuv(bitmap,p[0].getBuffer().slice(),p[0].getRowStride(),p[0].getPixelStride(),p[1].getBuffer().slice(),p[1].getRowStride(),p[1].getPixelStride(),p[2].getBuffer().slice(),p[2].getRowStride(),p[2].getPixelStride(),crop.left,crop.top,crop.width(),crop.height(),standard==MediaFormat.COLOR_STANDARD_BT709,range==MediaFormat.COLOR_RANGE_FULL);
                                if(rotation!=0){Matrix m=new Matrix();m.postRotate(rotation);Bitmap rotated=Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),m,true);if(rotated!=bitmap){bitmap.recycle();bitmap=rotated;}}
                                if(current!=null)current.recycle();current=bitmap;currentUs=buffer.presentationTimeUs;
                            }catch(Exception e){bitmap.recycle();throw e;}
                        }
                    }
                }finally{codec.releaseOutputBuffer(i,false);}
            }
        }
        if(current==null)throw new IOException(UiText.t("Não foi possível decodificar o trecho do vídeo."));
        return current.copy(Bitmap.Config.ARGB_8888,false);
    }
    @Override public void close(){if(current!=null){current.recycle();current=null;}if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();codec=null;}extractor.release();}
}

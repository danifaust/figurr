package br.com.figurinhas.audio;

import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.test.InstrumentationTestCase;
import java.io.*;
import java.nio.ByteBuffer;

public class VideoFramesInstrumentationTest extends InstrumentationTestCase {
    public void testForwardDecoderMatchesReferenceFrames()throws Exception{
        File file=new File(getInstrumentation().getTargetContext().getCacheDir(),"decoder-test.mp4");
        try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(file)){Rules.copy(in,out,2000000);}
        MediaMetadataRetriever reference=new MediaMetadataRetriever();reference.setDataSource(file.getPath());
        try(VideoFrames frames=new VideoFrames(file,200,1200,t->{})){
            for(int time:new int[]{200,600,1000,1350}){
                Bitmap actual=frames.at(time),expected=reference.getFrameAtTime(time*1000L,MediaMetadataRetriever.OPTION_CLOSEST);
                assertEquals(expected.getWidth(),actual.getWidth());assertEquals(expected.getHeight(),actual.getHeight());
                long error=0;int count=0;
                // Compare flat-color interior: text/edges may move by one source frame.
                for(int y=10;y<actual.getHeight()-10;y+=9)for(int x=10;x<actual.getWidth()-10;x+=9){int a=actual.getPixel(x,y),b=expected.getPixel(x,y);error+=Math.abs(Color.red(a)-Color.red(b))+Math.abs(Color.green(a)-Color.green(b))+Math.abs(Color.blue(a)-Color.blue(b));count+=3;}
                assertTrue("Decoder color/timestamp mismatch: "+error/(double)count,error/(double)count<18);actual.recycle();expected.recycle();
            }
        }finally{reference.release();file.delete();}
    }
    public void testYuvStridesCropAndBounds()throws Exception{
        ByteBuffer y=ByteBuffer.allocateDirect(48),u=ByteBuffer.allocateDirect(16),v=ByteBuffer.allocateDirect(24);
        for(int i=0;i<48;i++)y.put(i,(byte)81);for(int i=0;i<16;i++)u.put(i,(byte)90);for(int i=0;i<24;i++)v.put(i,(byte)240);
        Bitmap bitmap=Bitmap.createBitmap(2,2,Bitmap.Config.ARGB_8888);
        try{
            NativeMedia.yuv(bitmap,y,8,1,u,8,2,v,12,3,2,2,2,2,false,false);
            int color=bitmap.getPixel(0,0);assertTrue(Color.red(color)>245);assertTrue(Color.green(color)<5);assertTrue(Color.blue(color)<5);assertEquals(255,Color.alpha(color));
            for(int i=0;i<48;i++)y.put(i,(byte)16);for(int i=0;i<16;i++)u.put(i,(byte)128);for(int i=0;i<24;i++)v.put(i,(byte)128);
            NativeMedia.yuv(bitmap,y,8,1,u,8,2,v,12,3,2,2,2,2,true,true);assertEquals(16,Color.red(bitmap.getPixel(0,0)));
            NativeMedia.yuv(bitmap,y,8,1,u,8,2,v,12,3,2,2,2,2,true,false);assertEquals(0,Color.red(bitmap.getPixel(0,0)));
            try{NativeMedia.yuv(bitmap,y,8,1,u,8,2,v,12,3,2,200,2,2,false,false);fail("Out of bounds YUV accepted");}catch(IOException expected){}
        }finally{bitmap.recycle();}
    }
}

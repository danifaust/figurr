package br.com.figurinhas.audio;
import org.junit.Test;import static org.junit.Assert.*;import java.io.*;
public class SizeProbeTest {
    @Test public void windowsCoverBeginningMiddleAndEnd(){assertArrayEquals(new int[]{0,29,57,86,114},SizeProbe.starts(120,6,5));}
    @Test public void predictionSeparatesFirstFrameAndMarginalFrameCosts(){SizeProbe.Window a=new SizeProbe.Window(100,42,162,3),b=new SizeProbe.Window(200,42,282,3),c=new SizeProbe.Window(300,42,402,3);assertEquals(2522,SizeProbe.predict(new SizeProbe.Window[]{a,b,c},120));}
    @Test public void marginRespondsToVariationRatherThanAnArbitraryWideFactor(){SizeProbe.Window a=new SizeProbe.Window(100,42,342,3),b=new SizeProbe.Window(100,42,742,3);assertEquals(.1,SizeProbe.margin(new SizeProbe.Window[]{a,a,a}),.0001);assertTrue(SizeProbe.margin(new SizeProbe.Window[]{a,a,b})>.1);}
    @Test public void malformedChunkCannotReadPastBuffer()throws Exception{byte[] b=new byte[20];b[0]='R';b[8]='W';b[16]=(byte)255;b[17]=(byte)255;b[18]=(byte)255;b[19]=(byte)255;try{SizeProbe.inspect(b,5);fail();}catch(IOException expected){}}
}

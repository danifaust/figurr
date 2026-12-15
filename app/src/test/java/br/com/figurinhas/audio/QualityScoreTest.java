package br.com.figurinhas.audio;
import org.junit.Test;import static org.junit.Assert.*;import java.util.Arrays;
public class QualityScoreTest {
 @Test public void exactOpaqueImageWinsOverLuminanceLoss(){int[] ref=new int[512*512];Arrays.fill(ref,0xff808080);byte[] same=new byte[512*512*4],different=new byte[same.length];for(int i=0;i<ref.length;i++){same[i*4]=same[i*4+1]=same[i*4+2]=(byte)128;same[i*4+3]=(byte)255;different[i*4]=different[i*4+1]=different[i*4+2]=32;different[i*4+3]=(byte)255;}assertEquals(1,QualityScore.compare(ref,same),.000001);assertTrue(QualityScore.compare(ref,different)<.8);}
 @Test public void invisibleColorsDoNotPenalizeTransparency(){int[] ref=new int[512*512];Arrays.fill(ref,0x00ffffff);assertEquals(1,QualityScore.compare(ref,new byte[512*512*4]),.000001);}
}

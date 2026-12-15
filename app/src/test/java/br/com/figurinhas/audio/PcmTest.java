package br.com.figurinhas.audio;
import org.junit.Test;
import static org.junit.Assert.*;

public class PcmTest {
    @Test public void fullLengthAudioDoesNotOverflowIndexAtCommonSampleRates(){
        for(int rate:new int[]{44100,48000,96000,192000}){
            float[] samples=new float[(int)(rate*9.99)];
            for(int i=0;i<samples.length;i++)samples[i]=(float)(.4*Math.sin(2*Math.PI*440*i/rate));
            short[] output=Pcm.resample(samples,samples.length,rate,false);assertEquals(479520,output.length);
            // A full final second must remain audible and preserve the tone.
            double squared=0;int crossings=0;
            for(int i=output.length-48000;i<output.length;i++){squared+=(double)output[i]*output[i];if(output[i-1]<0&&output[i]>=0)crossings++;}
            assertTrue(Math.sqrt(squared/48000)>8000);assertTrue(crossings>=439&&crossings<=441);
        }
    }
    @Test public void normalizationLimitsPeakAndGain(){
        assertArrayEquals(new short[]{0,31129,-31129},Pcm.resample(new float[]{0,1,-1},3,48000,true));
        assertArrayEquals(new short[]{6553,-6553},Pcm.resample(new float[]{.1f,-.1f},2,48000,true));
    }
}

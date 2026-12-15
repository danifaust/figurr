package br.com.figurinhas.audio;

/** Converts decoded mono PCM to the 48 kHz input expected by the Opus encoder. */
final class Pcm {
    static short[] resample(float[] samples,int count,int rate,boolean normalize){
        if(count<1||count>samples.length||rate<8000||rate>192000)throw new IllegalArgumentException(UiText.t("PCM inválido."));
        int length=Math.min(479520,(int)Math.round(count*48000.0/rate));short[] result=new short[length];float peak=0;
        for(int i=0;i<count;i++)peak=Math.max(peak,Math.abs(samples[i]));
        double gain=normalize&&peak>0?Math.min(2,.95/peak):1;
        for(int i=0;i<length;i++){
            // Cast before multiplication: 48,000 * 48,000 already overflows int.
            double position=(double)i*rate/48000.0;
            int a=Math.min(count-1,(int)position),b=Math.min(count-1,a+1);
            double value=(samples[a]+(samples[b]-samples[a])*(position-a))*gain;
            result[i]=(short)Math.round(Math.max(-1,Math.min(1,value))*32767);
        }
        return result;
    }
}

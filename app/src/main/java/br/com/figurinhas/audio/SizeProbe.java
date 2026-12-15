package br.com.figurinhas.audio;

import java.io.IOException;

/** Sampling math shared by the device and the independent host comparison. */
final class SizeProbe {
    static final class Window {
        final long first,overhead,total;final double delta;
        Window(long first,long overhead,long total,int inputs){this.first=first;this.overhead=overhead;this.total=total;delta=Math.max(0,total-overhead-first)/(double)Math.max(1,inputs-1);}
    }
    static Window inspect(byte[] webp,int inputs)throws IOException{
        if(webp.length<12||webp[0]!='R'||webp[8]!='W')throw new IOException(UiText.t("Amostra WebP inválida."));
        int offset=12;long sum=0,first=0;
        while(offset+8<=webp.length){long length=u32(webp,offset+4),next=offset+8L+length+(length&1);if(next>webp.length)throw new IOException(UiText.t("Amostra WebP incompleta."));
            if(webp[offset]=='A'&&webp[offset+1]=='N'&&webp[offset+2]=='M'&&webp[offset+3]=='F'){long frame=next-offset;sum+=frame;if(first==0)first=frame;}offset=(int)next;
        }
        return sum==0?new Window(webp.length,0,webp.length,inputs):new Window(first,webp.length-sum,webp.length,inputs);
    }
    private static long u32(byte[] b,int i){return (b[i]&255L)|((b[i+1]&255L)<<8)|((b[i+2]&255L)<<16)|((b[i+3]&255L)<<24);}
    static long predict(Window[] windows,int totalFrames){
        double rate=0,weight=0;for(int i=0;i<windows.length;i++){double w=windows.length>2&&(i==0||i==windows.length-1)?.5:1;rate+=windows[i].delta*w;weight+=w;}
        return Math.round(windows[0].overhead+windows[0].first+(totalFrames-1)*rate/weight);
    }
    static double margin(Window[] windows){
        double mean=0,variance=0;for(Window w:windows)mean+=w.delta;mean/=windows.length;
        for(Window w:windows)variance+=(w.delta-mean)*(w.delta-mean);variance/=Math.max(1,windows.length-1);
        return Math.max(.1,Math.min(.35,mean<1?.35:1.5*Math.sqrt(variance/windows.length)/mean));
    }
    static int[] starts(int total,int length,int count){int[] starts=new int[count];for(int i=0;i<count;i++)starts[i]=(int)Math.round(i*(total-length)/(double)Math.max(1,count-1));return starts;}
}

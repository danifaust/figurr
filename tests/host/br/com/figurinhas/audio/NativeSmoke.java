package br.com.figurinhas.audio;
import android.graphics.Bitmap;import java.nio.file.*;import java.util.*;
public class NativeSmoke {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args)throws Exception{
  Path out=Path.of(args[0]);Files.createDirectories(out);Bitmap b=new Bitmap();long h=NativeMedia.begin(50);
  for(int n=0;n<10;n++){Arrays.fill(b.pixels,(byte)0);for(int y=50;y<350;y++)for(int x=20+n*12;x<200+n*12;x++){int p=(y*512+x)*4;b.pixels[p]=30;b.pixels[p+1]=100;b.pixels[p+2]=40;b.pixels[p+3]=(byte)128;}NativeMedia.frame(h,b,n*100);}
  byte[] webp=NativeMedia.finish(h,1000);int[] info=NativeMedia.webpInfo(webp);check(info[0]==512&&info[1]==512&&info[2]>1&&info[3]==1000,"WebP metadata");Files.write(out.resolve("native-animation.webp"),webp);
  byte[] decoded=NativeMedia.webpFrame(webp,50);int p=(150*512+100)*4;check((decoded[p+3]&255)==128,"alpha");check(Math.abs((decoded[p+1]&255)-100)<8,"premultiplied green");check(decoded.length==512*512*4,"decoded pixels");check(NativeMedia.webpInfo(new byte[]{0,1,2})[0]==0,"invalid data");
  for(int bitrate:new int[]{16,32,64}){short[] pcm=new short[479520];for(int i=0;i<pcm.length;i++)pcm[i]=(short)(Math.sin(2*Math.PI*440*i/48000)*12000);Path f=out.resolve("native-"+bitrate+".opus");NativeMedia.opus(pcm,bitrate,f.toString());check(Files.size(f)<1000000,"sound size");}
  boolean rejected=false;try{NativeMedia.opus(new short[480001],32,out.resolve("invalid.opus").toString());}catch(java.io.IOException e){rejected=true;}check(rejected,"audio limit");
  System.out.println("Native JNI smoke passed: animation, alpha, decode, 3 Opus bitrates, size bound");
 }
}

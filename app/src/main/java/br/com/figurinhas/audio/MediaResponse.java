package br.com.figurinhas.audio;

import android.webkit.WebResourceResponse;
import java.io.*;
import java.util.*;

/** WebView applies Range to the supplied stream itself: supply bytes from zero.
 * Pre-positioning at start would make Chromium skip the offset twice.
 * See Chromium components/embedder_support/android/util/input_stream_reader.cc.
 */
final class MediaResponse {
    static WebResourceResponse open(File file,String mime,Map<String,String> request)throws IOException{
        long size=file.length(),start=0,end=size-1;String range=null;int code=200;
        for(Map.Entry<String,String> h:request.entrySet())if("range".equalsIgnoreCase(h.getKey())){range=h.getValue();break;}
        Map<String,String> headers=new HashMap<>();headers.put("Cache-Control","no-store");headers.put("Accept-Ranges","bytes");
        if(range!=null){
            try{
                if(!range.matches("bytes=\\d*-\\d*"))throw new IllegalArgumentException();
                String[] parts=range.substring(6).split("-",-1);
                if(parts[0].isEmpty()){long suffix=Long.parseLong(parts[1]);if(suffix<=0)throw new IllegalArgumentException();start=Math.max(0,size-suffix);}
                else{start=Long.parseLong(parts[0]);if(!parts[1].isEmpty())end=Math.min(end,Long.parseLong(parts[1]));}
                if(size==0||start>=size||start>end)throw new IllegalArgumentException();
                code=206;headers.put("Content-Range","bytes "+start+"-"+end+"/"+size);
            }catch(IllegalArgumentException invalid){headers.put("Content-Range","bytes */"+size);headers.put("Content-Length","0");return new WebResourceResponse(mime,null,416,"Range Not Satisfiable",headers,new ByteArrayInputStream(new byte[0]));}
        }
        long length=Math.max(0,end-start+1);headers.put("Content-Length",Long.toString(length));FileInputStream input=new FileInputStream(file);
        try{return new WebResourceResponse(mime,null,code,code==206?"Partial Content":"OK",headers,new Slice(input,Math.max(0,end+1)));}
        catch(Exception e){input.close();throw e;}
    }
    private static final class Slice extends InputStream {
        final InputStream input;long left;
        Slice(InputStream input,long length){this.input=input;left=length;}
        @Override public int read()throws IOException{if(left==0)return -1;int n=input.read();if(n>=0)left--;return n;}
        @Override public int read(byte[] b,int offset,int count)throws IOException{if(count==0)return 0;if(left==0)return -1;int n=input.read(b,offset,(int)Math.min(left,count));if(n>0)left-=n;return n;}
        @Override public long skip(long n)throws IOException{long skipped=input.skip(Math.max(0,Math.min(left,n)));left-=skipped;return skipped;}
        @Override public int available()throws IOException{return (int)Math.min(left,input.available());}
        @Override public void close()throws IOException{input.close();}
    }
}

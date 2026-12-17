package com.danifaust.figurr;

import android.graphics.*;
import android.media.*;
import android.os.SystemClock;
import org.json.*;
import java.io.*;
import java.nio.*;
import java.nio.file.Files;
import java.util.*;

final class MediaEngine {
    interface Progress {void update(String text);default void planned(boolean image,boolean audio){}default void checkCancelled()throws IOException{}}
    static final class TooLargeException extends IOException {
        final long bytes;final int limit,fps,quality;
        TooLargeException(long bytes,int limit,int fps,int quality){super(UiText.t("A figurinha ficou acima de 512 KB. Ajuste o FPS, o corte ou a qualidade e converta novamente."));this.bytes=bytes;this.limit=limit;this.fps=fps;this.quality=quality;}
    }
    private final PackStore store;private final FitCache fitCache;
    MediaEngine(PackStore store){this(store,null);}
    MediaEngine(PackStore store,FitCache cache){this.store=store;fitCache=cache;}
    JSONObject inspect(File source,String originalName)throws Exception{
        JSONObject info=new JSONObject().put("name",originalName).put("bytes",source.length());String ext=Rules.extension(originalName);
        if(ext.equals("webp")){
            if(source.length()>20L*1024*1024)throw new IOException(UiText.t("Use um WebP de até 20 MB."));
            int[] a=NativeMedia.webpInfo(Files.readAllBytes(source.toPath()));
            if(a[0]<1||a[1]<1||a[0]>4096||a[1]>4096||a[2]>600||(a[2]>1&&(a[0]>2048||a[1]>2048)))throw new IOException(UiText.t("WebP inválido ou grande demais. Animações devem ter até 2048 pixels e 600 quadros."));
            return info.put("kind",a[2]>1?"animation":"image").put("width",a[0]).put("height",a[1]).put("durationMs",a[2]>1?a[3]:0).put("frameCount",a[2]);
        }
        if(ext.equals("gif")){
            Movie movie=Movie.decodeFile(source.getPath());if(movie==null||movie.width()>2048||movie.height()>2048)throw new IOException(UiText.t("GIF inválido ou maior que 2048 pixels."));
            return info.put("kind","animation").put("width",movie.width()).put("height",movie.height()).put("durationMs",Math.max(100,movie.duration()));
        }
        if(Rules.image(originalName)){
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(source.getPath(),o);
            if(o.outWidth<1||o.outHeight<1||o.outWidth>20000||o.outHeight>20000)throw new IOException(UiText.t("Imagem inválida ou grande demais."));
            return info.put("kind","image").put("width",o.outWidth).put("height",o.outHeight).put("durationMs",0);
        }
        MediaMetadataRetriever m=new MediaMetadataRetriever();try{
            m.setDataSource(source.getPath());long duration=parse(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            boolean video="yes".equals(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO));
            if(duration<=0)throw new IOException(UiText.t("Não foi possível ler a duração desta mídia."));
            return info.put("kind",video?"video":"audio").put("width",parse(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH))).put("height",parse(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))).put("durationMs",duration).put("hasAudio","yes".equals(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)));
        }finally{m.release();}
    }
    private static long parse(String value){try{return Long.parseLong(value);}catch(Exception e){return 0;}}
    static int sourceFps(JSONObject info){
        int frames=info.optInt("frameCount"),duration=info.optInt("durationMs");
        return frames>1&&duration>0?Math.max(1,Math.min(30,(int)Math.round(frames*1000.0/duration))):12;
    }
    static JSONObject defaults(JSONObject info)throws Exception{return new JSONObject().put("start",0).put("duration",Math.min(10,Math.max(.5,info.optDouble("durationMs",0)/1000))).put("zoom",1).put("panX",0).put("panY",0).put("fps",sourceFps(info)).put("autoFps",false).put("imageQuality",50).put("detailSize",512).put("audioBitrate",32).put("normalize",true).put("soundStart",0).put("soundDuration",10);}
    static void checkSettings(JSONObject o)throws Exception{
        double start=o.optDouble("start",0),duration=o.optDouble("duration",5),zoom=o.optDouble("zoom",1),x=o.optDouble("panX",0),y=o.optDouble("panY",0);int fps=o.optInt("fps",12),bitrate=o.optInt("audioBitrate",32),quality=o.optInt("imageQuality",50);
        if(!Double.isFinite(start)||start<0||start>2147483||!Double.isFinite(duration)||duration<.5||duration>10||!Double.isFinite(zoom)||zoom<.5||zoom>3||!Double.isFinite(x)||Math.abs(x)>100||!Double.isFinite(y)||Math.abs(y)>100||fps<1||fps>30||bitrate<16||bitrate>64||quality<20||quality>90)throw new IOException(UiText.t("Confira o corte (0,5 a 10 s), zoom, FPS e taxa do áudio."));
        if(!java.util.Arrays.asList(512,448,384,320,256,192,128).contains(o.optInt("detailSize",512)))throw new IOException(UiText.t("Confira o nível de detalhe da imagem."));
        double soundStart=o.optDouble("soundStart",0),soundDuration=o.optDouble("soundDuration",10);
        if(!Double.isFinite(soundStart)||soundStart<0||soundStart>2147483||!Double.isFinite(soundDuration)||soundDuration<.1||soundDuration>10)throw new IOException(UiText.t("Confira o corte do áudio (até 10 segundos)."));
        Composition.validate(o);
        SceneQuality.validate(o);
    }
    Bitmap decodeImage(File source)throws Exception{return decodeImage(source,2048);}
    Bitmap decodeImage(File source,int maxSize)throws Exception{
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(source),(decoder,info,s)->{decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);decoder.setTargetSampleSize(Math.max(1,(int)Math.ceil(Math.max(info.getSize().getWidth(),info.getSize().getHeight())/(double)maxSize)));});
    }
    static Bitmap frame(Bitmap image,JSONObject settings)throws Exception{return frame(image,settings,null,0);}
    static Bitmap frame(Bitmap image,JSONObject settings,Composition composition,int elapsedMs)throws Exception{
        Bitmap output=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(output);double zoom=settings.optDouble("zoom",1),scale=Math.min(512.0/image.getWidth(),512.0/image.getHeight())*zoom;
        float w=(float)(image.getWidth()*scale),h=(float)(image.getHeight()*scale),x=(512-w)/2+(float)settings.optDouble("panX",0)*2.56f,y=(512-h)/2+(float)settings.optDouble("panY",0)*2.56f;
        RectF framing=new RectF(x,y,x+w,y+h);
        try{
            c.drawBitmap(image,null,framing,new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG));
            if(composition!=null)composition.apply(output,framing,elapsedMs);
            Bitmap detailed=detailFrame(output,settings.optInt("detailSize",512));
            if(detailed!=output)output.recycle();return detailed;
        }catch(Exception failure){output.recycle();throw failure;}
    }
    Composition composition(File src,String name,JSONObject info,JSONObject settings,boolean baseOnly)throws Exception{
        JSONObject data=Composition.data(settings),cutout=data==null?null:data.optJSONObject("cutout");
        Bitmap reference=null;
        try{
            if(SubjectCutout.ready(cutout)){
                int max=Math.max(0,info.optInt("durationMs")-1);
                reference=originalFrame(src,name,info,Math.min(max,cutout.getInt("referenceMs")));
            }
            return new Composition(store,settings,reference,baseOnly);
        }finally{if(reference!=null)reference.recycle();}
    }
    private Bitmap originalFrame(File src,String name,JSONObject info,int time)throws Exception{
        if(info.getString("kind").equals("image"))return decodeImage(src);
        try(FrameSource frames=new FrameSource(src,name,info)){return frames.at(time);}
    }
    byte[] artPreview(JSONObject item,JSONObject settings,int time)throws Exception{return artPreview(item,settings,time,false);}
    byte[] artPreview(JSONObject item,JSONObject settings,int time,boolean renderLayers)throws Exception{
        checkSettings(settings);
        File src=store.source(item.getString("source"));String name=item.getString("originalName");
        JSONObject info=item.getJSONObject("info");
        int bounded=Math.max(0,Math.min(time,info.optInt("durationMs")-1));
        Bitmap raw=originalFrame(src,name,info,bounded);
        try(Composition composition=composition(src,name,info,settings,!renderLayers)){
            Bitmap frame=frame(raw,settings,composition,bounded-MediaPlan.startMs(settings));
            try(ByteArrayOutputStream out=new ByteArrayOutputStream()){
                if(!frame.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException(UiText.t("Não foi possível gerar a prévia."));
                return out.toByteArray();
            }finally{frame.recycle();}
        }finally{raw.recycle();}
    }
    static Bitmap renderFrame(FrameSource frames,JSONObject settings,Composition composition,int start,int timestamp)throws Exception{
        Bitmap raw=frames.at(start+timestamp);
        try{return frame(raw,settings,composition,timestamp);}finally{raw.recycle();}
    }
    static Bitmap detailFrame(Bitmap original,int size){if(size==512)return original;Bitmap small=Bitmap.createScaledBitmap(original,size,size,true);try{return Bitmap.createScaledBitmap(small,512,512,true);}finally{small.recycle();}}
    JSONObject automaticSettings(JSONObject item,JSONObject options,Progress progress)throws Exception{
        progress.planned(true,false);
        progress.checkCancelled();
        byte[] first=encodeForFit(item,options,progress);
        String source=item.getString("source");
        int limit=Rules.ANIMATED_IMAGE_LIMIT_BYTES;
        if(first.length<=limit&&NativeMedia.webpInfo(first)[2]>=2){
            fitCache.put(source,options,first);
            return options;
        }
        return new AutoFit(store,fitCache).fit(item,options,progress,first.length).getJSONObject("settings");
    }
    // Ready WebP files retain their original encoded frames and timing until a visual edit is requested.
    private byte[] originalWebp(File source,String name,JSONObject info,JSONObject options)throws Exception{
        if(!Rules.extension(name).equals("webp")||info.optInt("width")!=512||info.optInt("height")!=512)return null;
        boolean animated=info.optString("kind").equals("animation");
        int duration=info.optInt("durationMs");
        if(source.length()>Rules.imageLimitBytes(animated)||source.length()==0||animated&&(duration<500||duration>9990))return null;
        if(!MediaPlan.encodingKey(options).equals(MediaPlan.encodingKey(defaults(info))))return null;
        byte[] data=Files.readAllBytes(source.toPath());
        int[] header=NativeMedia.webpInfo(data);
        return header[0]==512&&header[1]==512&&(animated?header[2]>1&&header[3]==duration:header[2]==1)?data:null;
    }
    byte[] encodeForFit(JSONObject item,JSONObject options,Progress progress)throws Exception{
        checkSettings(options);File src=store.source(item.getString("source"));JSONObject info=item.getJSONObject("info");int start=(int)Math.round(options.optDouble("start",0)*1000),duration=(int)Math.min(9990,Math.round(options.optDouble("duration",5)*1000));duration=Math.min(duration,info.getInt("durationMs")-start);
        if(duration<500)throw new IOException(UiText.t("O trecho deve ter pelo menos 0,5 s."));
        byte[] unchanged=originalWebp(src,item.getString("originalName"),info,options);
        return unchanged!=null?unchanged:encodeAnimation(src,item.getString("originalName"),info,options,start,duration,progress);
    }
    private byte[] encodeAnimation(File src,String original,JSONObject info,JSONObject options,int start,int duration,Progress progress)throws Exception{
        int fps=options.optInt("fps",12),quality=options.optInt("imageQuality",50);
        SceneQuality.Encoder sceneQuality=new SceneQuality.Encoder(options);
        try(Composition composition=composition(src,original,info,options,false);FrameSource source=new FrameSource(src,original,info,start,duration,progress)){
            progress.update(UiText.t("Convertendo uma vez · ")+fps+UiText.t(" FPS · qualidade ")+quality+"…");long handle=NativeMedia.beginConfigured(quality,options.optBoolean("compact"));
            try{int count=Math.max(2,(int)Math.ceil(duration*fps/1000.0));for(int i=0;i<count;i++){progress.checkCancelled();int timestamp=(int)Math.round(i*duration/(double)count);if(i%Math.max(1,fps)==0)progress.update(UiText.t("Quadro ")+(i+1)+UiText.t(" de ")+count+"…");Bitmap bitmap=renderFrame(source,options,composition,start,timestamp);try{sceneQuality.frame(handle,bitmap,timestamp,timestamp);}finally{bitmap.recycle();}}
                progress.checkCancelled();long done=handle;handle=0;return NativeMedia.finish(done,duration);
            }finally{if(handle!=0)NativeMedia.abandon(handle);}
        }
    }
    JSONObject prepareVideo(String packId,JSONObject item,Progress progress)throws Exception{
        JSONObject info=item.getJSONObject("info");File source=store.source(item.getString("source"));
        progress.update(UiText.t("Carregando vídeo, sem converter…"));
        Bitmap first;try(FrameSource frames=new FrameSource(source,item.getString("originalName"),info)){first=frames.at(0);}
        Bitmap preview=frame(first,new JSONObject());first.recycle();String filename=item.getString("id")+"-preview.png";
        try(OutputStream out=new FileOutputStream(new File(store.directory(packId),filename))){preview.compress(Bitmap.CompressFormat.PNG,100,out);}finally{preview.recycle();}
        JSONObject draft=new JSONObject(item.toString()).put("animated",true).put("draft",true).put("image",filename).put("durationMs",Math.min(9990,info.optInt("durationMs"))).put("imageBytes",0);
        if(!draft.has("emojis"))draft.put("emojis",new JSONArray().put("😀"));return draft;
    }
    JSONObject probeSize(JSONObject item,JSONObject options,Progress progress)throws Exception{
        long began=SystemClock.elapsedRealtime();checkSettings(options);progress.checkCancelled();
        File src=store.source(item.getString("source"));String name=item.getString("originalName");JSONObject info=item.getJSONObject("info");
        int start=(int)Math.round(options.optDouble("start")*1000),duration=(int)Math.min(9990,Math.round(options.optDouble("duration")*1000));duration=Math.min(duration,info.getInt("durationMs")-start);
        if(duration<500||info.getString("kind").equals("image"))throw new IOException(UiText.t("Escolha uma animação e um trecho de pelo menos 0,5 s."));
        int fps=options.optInt("fps",12),quality=options.optInt("imageQuality",50),total=Math.max(2,(int)Math.ceil(duration*fps/1000.0));
        byte[] unchanged=originalWebp(src,name,info,options);
        if(unchanged!=null){int frames=NativeMedia.webpInfo(unchanged)[2];return new JSONObject().put("model",2).put("settings",new JSONObject(options.toString())).put("expected",unchanged.length).put("min",unchanged.length).put("max",unchanged.length).put("margin",0).put("exact",true).put("sampledFrames",frames).put("totalFrames",frames).put("elapsedMs",SystemClock.elapsedRealtime()-began);}
        boolean exact=total<=32;int length=exact?total:Math.min(8,Math.max(4,(int)Math.round(fps*.5))),count=exact?1:5;
        int[] starts=SizeProbe.starts(total,length,count);SizeProbe.Window[] windows=new SizeProbe.Window[count];
        try(Composition composition=composition(src,name,info,options,false)){
            try(FrameSource frames=new FrameSource(src,name,info,start,duration,progress)){
                for(int w=0;w<count;w++)windows[w]=probeWindow(frames,options,composition,start,duration,total,starts[w],length,quality,progress,UiText.t("Amostra ")+(w+1)+UiText.t(" de ")+count);
            }
            // Very little motion in the samples is insufficient evidence for extrapolation.
            // A complete image-only measurement is cheap for these mostly static clips.
            boolean still=true;for(SizeProbe.Window w:windows)if(w.delta>32)still=false;
            if(still&&!exact){
                progress.update(UiText.t("Conferindo movimento no trecho completo…"));
                try(FrameSource frames=new FrameSource(src,name,info,start,duration,progress)){
                    windows=new SizeProbe.Window[]{probeWindow(frames,options,composition,start,duration,total,0,total,quality,progress,UiText.t("Conferindo quadros"))};
                }
                exact=true;
            }
        }
        long expected=exact?windows[0].total:SizeProbe.predict(windows,total);double margin=exact?0:SizeProbe.margin(windows);
        return new JSONObject().put("model",2).put("settings",new JSONObject(options.toString())).put("expected",expected).put("min",Math.round(expected*(1-margin))).put("max",Math.round(expected*(1+margin))).put("margin",margin).put("exact",exact).put("sampledFrames",exact?total:count*length).put("totalFrames",total).put("elapsedMs",SystemClock.elapsedRealtime()-began);
    }
    private static SizeProbe.Window probeWindow(FrameSource source,JSONObject options,Composition composition,int start,int duration,int total,int first,int length,int quality,Progress progress,String label)throws Exception{
        SceneQuality.Encoder sceneQuality=new SceneQuality.Encoder(options);
        long handle=NativeMedia.beginConfigured(quality,options.optBoolean("compact"));int base=(int)Math.round(first*duration/(double)total);
        try{for(int i=0;i<length;i++){
            progress.checkCancelled();if(i%4==0)progress.update(label+UiText.t(" · quadro ")+(i+1)+"/"+length);
            int timestamp=(int)Math.round((first+i)*duration/(double)total);Bitmap bitmap=renderFrame(source,options,composition,start,timestamp);
            try{sceneQuality.frame(handle,bitmap,timestamp-base,timestamp);}finally{bitmap.recycle();}
        }progress.checkCancelled();long completed=handle;handle=0;return SizeProbe.inspect(NativeMedia.finish(completed,(int)Math.round((first+length)*duration/(double)total)-base),length);
        }finally{if(handle!=0)NativeMedia.abandon(handle);}
    }
    JSONObject probeAudio(JSONObject item,JSONObject options,File pendingSound,Progress progress)throws Exception{
        if(options.optBoolean("mute"))return null;
        File sound=pendingSound;double start=options.optDouble("soundStart",0),duration=options.optDouble("soundDuration",10);
        if(sound==null&&item.has("soundSource"))sound=store.source(item.getString("soundSource"));
        if(sound==null&&item.getJSONObject("info").optBoolean("hasAudio")){
            sound=store.source(item.getString("source"));long startMs=Math.round(options.optDouble("start",0)*1000),durationMs=Math.min(9990,Math.round(options.optDouble("duration",5)*1000));durationMs=Math.min(durationMs,item.getJSONObject("info").getLong("durationMs")-startMs);start=startMs/1000.0;duration=durationMs/1000.0;
        }
        if(sound==null)return null;progress.checkCancelled();progress.update(UiText.t("Medindo o áudio do trecho…"));
        File output=File.createTempFile("size-probe-",".opus",store.root);
        try{short[] pcm=decodeAudio(sound,start,Math.min(9.99,duration),options.optBoolean("normalize",true),progress);NativeMedia.opus(pcm,options.optInt("audioBitrate",32),output.getPath());progress.checkCancelled();return new JSONObject().put("bytes",output.length()).put("durationMs",Math.round(pcm.length/48.0));}
        finally{output.delete();}
    }
    private File reusableAsset(String packId,JSONObject previous,String field,long limit){
        try{File file=store.asset(packId,previous.getString(field));return file.length()>0&&file.length()<=limit&&file.length()==previous.optLong(field+"Bytes")?file:null;}catch(Exception missing){return null;}
    }
    JSONObject convert(String packId,JSONObject item,JSONObject options,Progress progress)throws Exception{return convert(packId,item,options,item,progress);}
    JSONObject convert(String packId,JSONObject item,JSONObject options,JSONObject previous,Progress progress)throws Exception{
        progress.checkCancelled();checkSettings(options);String id=item.optString("id",UUID.randomUUID().toString());File src=store.source(item.getString("source"));String original=item.getString("originalName");JSONObject info=item.optJSONObject("info");if(info==null){info=inspect(src,original);item=new JSONObject(item.toString()).put("info",info);}
        boolean animated=!info.getString("kind").equals("image");if(info.getString("kind").equals("audio"))throw new IOException(UiText.t("Escolha uma imagem ou animação para associar este som."));
        int start=MediaPlan.startMs(options),duration=animated?MediaPlan.durationMs(item,options):0;if(animated&&duration<500)throw new IOException(UiText.t("O trecho selecionado deve ter pelo menos meio segundo."));
        int imageLimit = Rules.imageLimitBytes(animated);
        File reusedImage=MediaPlan.sameImage(previous,item,options)?reusableAsset(packId,previous,"image",imageLimit):null;byte[] encoded=reusedImage==null?null:Files.readAllBytes(reusedImage.toPath());
        if(encoded!=null){int[] header=NativeMedia.webpInfo(encoded);if(header[0]!=512||header[1]!=512||(animated&&header[2]<2)){reusedImage=null;encoded=null;}}
        if(encoded==null&&animated&&fitCache!=null)encoded=fitCache.get(item.getString("source"),options);
        if(encoded==null){
            encoded=originalWebp(src,original,info,options);
            if(encoded!=null)NativeMedia.webpFrame(encoded,animated?duration-1:0);
        }
        boolean renderImage=encoded==null;String audioKey=MediaPlan.audioKey(item,options);boolean hasAudio=!audioKey.equals("silent");File reusedSound=hasAudio&&MediaPlan.sameAudio(previous,item,options)?reusableAsset(packId,previous,"sound",1000000):null;boolean encodeAudio=hasAudio&&reusedSound==null;
        progress.planned(renderImage,encodeAudio);progress.checkCancelled();
        int usedFps=reusedImage!=null?previous.optInt("fps"):animated?options.optInt("fps",12):0,usedQuality=reusedImage!=null?previous.optInt("quality"):options.optInt("imageQuality",50);
        String imageName=reusedImage!=null?previous.getString("image"):id+"-"+UUID.randomUUID()+".webp";File output=new File(store.directory(packId),imageName);
        if(!renderImage){progress.update(reusedImage!=null?UiText.t("Reutilizando a imagem já salva…"):UiText.t("Reutilizando o ajuste já verificado…"));}
        else if(!animated){
            progress.update(UiText.t("Ajustando imagem em 512 pixels…"));Bitmap bitmap;
            try(Composition composition=composition(src,original,info,options,false)){
                Bitmap source=decodeImage(src);
                try{bitmap=frame(source,options,composition,0);}finally{source.recycle();}
            }
            try{for(int quality:new int[]{90,80,65,50,35,20}){ByteArrayOutputStream bytes=new ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.WEBP,quality,bytes);if(bytes.size()<=imageLimit){encoded=bytes.toByteArray();usedQuality=quality;break;}}}finally{bitmap.recycle();}
        }else encoded=encodeAnimation(src,original,info,options,start,duration,progress);
        if(animated&&encoded!=null&&encoded.length>imageLimit&&fitCache!=null&&MediaPlan.onlyFramingChanged(previous,item,options)){
            JSONObject fit=new AutoFit(store,fitCache).fit(item,options,progress,encoded.length);
            options=fit.getJSONObject("settings");
            encoded=fitCache.get(item.getString("source"),options);
            usedFps=options.getInt("fps");usedQuality=options.getInt("imageQuality");
        }
        progress.checkCancelled();if(encoded==null)throw new IOException(UiText.t("A imagem não coube no limite. Escolha outra imagem ou ajuste o enquadramento."));if(encoded.length>imageLimit)throw new TooLargeException(encoded.length,imageLimit,usedFps,usedQuality);
        int[] webp=NativeMedia.webpInfo(encoded);if(webp[0]!=512||webp[1]!=512)throw new IOException(UiText.t("O WebP não ficou em 512×512."));if(animated&&webp[2]<2)throw new IOException(UiText.t("Este trecho não tem movimento. Use uma imagem em um pacote estático ou escolha outro trecho."));
        progress.checkCancelled();if(reusedImage==null)Files.write(output.toPath(),encoded);
        JSONObject result=new JSONObject(item.toString()).put("id",id).put("info",info).put("draft",false).put("image",imageName).put("imageBytes",encoded.length).put("animated",animated).put("durationMs",duration).put("fps",usedFps).put("quality",usedQuality).put("settings",new JSONObject(options.toString()).put("autoFps",false));
        if(!result.has("emojis"))result.put("emojis",new JSONArray().put("😀"));result.remove("sound");result.remove("soundBytes");result.remove("soundDurationMs");
        if(reusedSound!=null){progress.update(UiText.t("Reutilizando o áudio já salvo…"));result.put("sound",previous.getString("sound")).put("soundBytes",reusedSound.length()).put("soundDurationMs",previous.getLong("soundDurationMs"));}
        else if(encodeAudio){
            File sound;double soundStart,soundDuration;
            if(item.has("soundSource")){sound=store.source(item.getString("soundSource"));soundStart=options.optDouble("soundStart",0);soundDuration=Math.min(9.99,options.optDouble("soundDuration",10));}
            else{sound=src;soundStart=start/1000.0;soundDuration=duration/1000.0;}
            progress.update(UiText.t("Comprimindo áudio Opus…"));short[] pcm=decodeAudio(sound,soundStart,soundDuration,options.optBoolean("normalize",true),progress);String soundName=id+"-"+UUID.randomUUID()+".opus";File dest=new File(store.directory(packId),soundName);NativeMedia.opus(pcm,options.optInt("audioBitrate",32),dest.getPath());
            if(dest.length()>1000000)throw new IOException(UiText.t("O áudio ultrapassa 1 MB."));progress.checkCancelled();result.put("sound",soundName).put("soundBytes",dest.length()).put("soundDurationMs",Math.round(pcm.length/48.0));
        }
        return result;
    }
    void cover(String packId,JSONObject sticker)throws Exception{
        JSONObject pack=store.pack(packId);
        prepareCover(pack,sticker);
        store.save(pack);
    }
    void prepareCover(JSONObject pack,JSONObject sticker)throws Exception{
        File directory=store.directory(pack.getString("id"));
        File image=Rules.inside(directory,sticker.getString("image"));
        Bitmap bitmap;
        if(sticker.optBoolean("draft"))bitmap=decodeImage(image);
        else{
            byte[] bytes=Files.readAllBytes(image.toPath());
            int[] info=NativeMedia.webpInfo(bytes);
            bitmap=Bitmap.createBitmap(info[0],info[1],Bitmap.Config.ARGB_8888);
            bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(NativeMedia.webpFrame(bytes,0)));
        }
        String cover="cover-"+UUID.randomUUID()+".png";
        Bitmap small=Bitmap.createScaledBitmap(bitmap,96,96,true);
        try(OutputStream out=new FileOutputStream(new File(directory,cover))){
            if(!small.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException(UiText.t("Não foi possível salvar a capa."));
        }finally{
            small.recycle();
            if(bitmap!=small)bitmap.recycle();
        }
        pack.put("cover",cover).put("coverSticker",sticker.getString("id"));
    }
    static final class FrameSource implements AutoCloseable {
        final File file;final String ext;final JSONObject info;MediaMetadataRetriever video;VideoFrames sequential;Movie gif;byte[] webp;Progress progress;
        FrameSource(File file,String name,JSONObject info)throws Exception{this.file=file;this.ext=Rules.extension(name);this.info=info;if(ext.equals("gif"))gif=Movie.decodeFile(file.getPath());else if(ext.equals("webp"))webp=Files.readAllBytes(file.toPath());else{video=new MediaMetadataRetriever();video.setDataSource(file.getPath());}}
        FrameSource(File file,String name,JSONObject info,int start,int duration,Progress progress)throws Exception{
            this(file,name,info);this.progress=progress;
            if(video!=null){try{sequential=new VideoFrames(file,start,duration,progress);}catch(Exception unsupported){progress.checkCancelled();progress.update(UiText.t("Usando extração de vídeo compatível…"));}}
        }
        Bitmap at(int ms)throws Exception{
            if(sequential!=null){try{return sequential.at(ms);}catch(Exception unsupported){sequential.close();sequential=null;progress.checkCancelled();progress.update(UiText.t("Usando extração de vídeo compatível…"));}}
            if(video!=null){int w=info.getInt("width"),h=info.getInt("height");double scale=Math.min(1,1536.0/Math.max(w,h));Bitmap b=video.getScaledFrameAtTime(ms*1000L,MediaMetadataRetriever.OPTION_CLOSEST,Math.max(2,(int)(w*scale)),Math.max(2,(int)(h*scale)));if(b==null)throw new IOException(UiText.t("Não foi possível ler um quadro do vídeo."));return b;}
            if(gif!=null){Bitmap b=Bitmap.createBitmap(gif.width(),gif.height(),Bitmap.Config.ARGB_8888);gif.setTime(ms);gif.draw(new Canvas(b),0,0);return b;}
            Bitmap b=Bitmap.createBitmap(info.getInt("width"),info.getInt("height"),Bitmap.Config.ARGB_8888);b.copyPixelsFromBuffer(ByteBuffer.wrap(NativeMedia.webpFrame(webp,ms)));return b;
        }
        public void close()throws Exception{if(sequential!=null)sequential.close();if(video!=null)video.release();}
    }
    private static short[] decodeAudio(File file,double start,double duration,boolean normalize,Progress progress)throws Exception{
        MediaExtractor extractor=new MediaExtractor();MediaCodec codec=null;
        try{
            extractor.setDataSource(file.getPath());int track=-1;MediaFormat format=null;
            for(int i=0;i<extractor.getTrackCount();i++){MediaFormat f=extractor.getTrackFormat(i);if(f.getString(MediaFormat.KEY_MIME).startsWith("audio/")){track=i;format=f;break;}}
            if(track<0)throw new IOException(UiText.t("Este arquivo não tem uma faixa de áudio compatível."));
            extractor.selectTrack(track);extractor.seekTo((long)(start*1000000),MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            int rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);if(rate<8000||rate>192000||channels<1||channels>8)throw new IOException(UiText.t("Formato de áudio não suportado."));
            FloatPcm pcm=new FloatPcm();long startUs=(long)(start*1000000),endUs=(long)((start+duration)*1000000);
            if("audio/raw".equals(format.getString(MediaFormat.KEY_MIME))){
                ByteBuffer buffer=ByteBuffer.allocate(1024*1024);while(true){progress.checkCancelled();buffer.clear();int n=extractor.readSampleData(buffer,0);if(n<0)break;buffer.limit(n);buffer.position(0);appendPcm(buffer,extractor.getSampleTime(),rate,channels,AudioFormat.ENCODING_PCM_16BIT,startUs,endUs,pcm);if(extractor.getSampleTime()>=endUs||!extractor.advance())break;}
            }else{
                codec=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));codec.configure(format,null,null,0);codec.start();boolean inputEnded=false,outputEnded=false;int encoding=AudioFormat.ENCODING_PCM_16BIT;MediaCodec.BufferInfo bi=new MediaCodec.BufferInfo();long deadline=SystemClock.elapsedRealtime()+45000;
                while(!outputEnded){progress.checkCancelled();
                    if(SystemClock.elapsedRealtime()>deadline)throw new IOException(UiText.t("A decodificação do áudio demorou demais."));
                    if(!inputEnded){int index=codec.dequeueInputBuffer(10000);if(index>=0){ByteBuffer input=codec.getInputBuffer(index);int n=extractor.readSampleData(input,0);long time=extractor.getSampleTime();if(n<0||time>endUs+1000000){codec.queueInputBuffer(index,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnded=true;}else{codec.queueInputBuffer(index,0,n,time,0);extractor.advance();}}}
                    int index=codec.dequeueOutputBuffer(bi,10000);
                    if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat f=codec.getOutputFormat();rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);encoding=f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;}
                    else if(index>=0){ByteBuffer output=codec.getOutputBuffer(index);if(bi.size>0){output.position(bi.offset);output.limit(bi.offset+bi.size);appendPcm(output.slice(),bi.presentationTimeUs,rate,channels,encoding,startUs,endUs,pcm);}outputEnded=(bi.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0||bi.presentationTimeUs>endUs;codec.releaseOutputBuffer(index,false);}
                }
            }
            if(pcm.count==0)throw new IOException(UiText.t("Não há áudio no trecho selecionado."));
            return Pcm.resample(pcm.samples,pcm.count,rate,normalize);
        }finally{if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();}extractor.release();}
    }
    private static void appendPcm(ByteBuffer buffer,long pts,int rate,int channels,int encoding,long start,long end,FloatPcm output)throws IOException{
        buffer.order(ByteOrder.LITTLE_ENDIAN);int bytes=encoding==AudioFormat.ENCODING_PCM_FLOAT?4:2;if(encoding!=AudioFormat.ENCODING_PCM_FLOAT&&encoding!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException(UiText.t("Formato PCM não suportado."));
        int frames=buffer.remaining()/(bytes*channels);for(int i=0;i<frames;i++){float mono=0;for(int c=0;c<channels;c++)mono+=bytes==4?buffer.getFloat():buffer.getShort()/32768f;long time=pts+i*1000000L/rate;if(time>=start&&time<end)output.add(mono/channels);}
    }
    private static final class FloatPcm{float[] samples=new float[480000];int count;void add(float n)throws IOException{if(count>=1920000)throw new IOException(UiText.t("Áudio grande demais."));if(count==samples.length)samples=Arrays.copyOf(samples,samples.length*2);samples[count++]=n;}}
}

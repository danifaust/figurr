package com.danifaust.figurr;

import android.graphics.Bitmap;
import org.json.*;
import java.io.*;
import java.util.*;

/** Bounded sample search, then mandatory complete image verification. No catalog writes. */
final class AutoFit {
    private static final int SAMPLE_TARGET_BYTES = Rules.ANIMATED_IMAGE_LIMIT_BYTES * 94 / 100;

    private final PackStore store;private final FitCache cache;
    AutoFit(PackStore store,FitCache cache){this.store=store;this.cache=cache;}
    private static final class Candidate {JSONObject options;long predicted;double score;Candidate(JSONObject o,long n,double s){options=o;predicted=n;score=s;}}
    JSONObject fit(JSONObject item,JSONObject settings,MediaEngine.Progress progress)throws Exception{
        MediaEngine.checkSettings(settings);if(item.getJSONObject("info").optString("kind").equals("image"))throw new IOException(UiText.t("O ajuste automático é para animações."));
        long began=android.os.SystemClock.elapsedRealtime();int start=(int)Math.round(settings.optDouble("start")*1000),duration=Math.min((int)Math.min(9990,Math.round(settings.optDouble("duration")*1000)),item.getJSONObject("info").getInt("durationMs")-start);
        if(duration<500)throw new IOException(UiText.t("Escolha pelo menos meio segundo."));
        int fps=settings.optInt("fps",12),total=Math.max(2,(int)Math.ceil(duration*fps/1000.0)),length=Math.min(4,total);int[] starts=SizeProbe.starts(total,length,total<=4?1:3);List<Bitmap> refs=new ArrayList<>();List<Candidate> candidates=new ArrayList<>();JSONArray trials=new JSONArray();
        try{
            JSONObject original=new JSONObject(settings.toString()).put("detailSize",512);
            try(MediaEngine.FrameSource source=new MediaEngine.FrameSource(store.source(item.getString("source")),item.getString("originalName"),item.getJSONObject("info"),start,duration,progress)){
                for(int at:starts)for(int i=0;i<length;i++){progress.checkCancelled();Bitmap raw=source.at(start+(int)Math.round((at+i)*duration/(double)total));try{refs.add(MediaEngine.frame(raw,original));}finally{raw.recycle();}}
            }
            for(int size:new int[]{512,384,256,128}){
                int quality=50;Set<Integer> tried=new HashSet<>();
                for(int attempt=0;attempt<3;attempt++){
                    if(!tried.add(quality))break;progress.checkCancelled();progress.update(UiText.t("Comparando detalhe ")+size+UiText.t(" px · qualidade ")+quality+"…");JSONObject o=new JSONObject(settings.toString()).put("detailSize",size).put("imageQuality",quality);
                    SizeProbe.Window[] windows=new SizeProbe.Window[starts.length];double score=0;
                    for(int w=0;w<starts.length;w++){
                        long handle=NativeMedia.begin(quality);int base=(int)Math.round(starts[w]*duration/(double)total);byte[] bytes;
                        try{for(int i=0;i<length;i++){progress.checkCancelled();Bitmap ref=refs.get(w*length+i),b=MediaEngine.detailFrame(ref,size);try{NativeMedia.frame(handle,b,(int)Math.round((starts[w]+i)*duration/(double)total)-base);}finally{if(b!=ref)b.recycle();}}
                            long done=handle;handle=0;bytes=NativeMedia.finish(done,(int)Math.round((starts[w]+length)*duration/(double)total)-base);
                        }finally{if(handle!=0)NativeMedia.abandon(handle);}
                        windows[w]=SizeProbe.inspect(bytes,length);int[] pixels=new int[512*512];refs.get(w*length).getPixels(pixels,0,512,0,0,512,512);score+=QualityScore.compare(pixels,NativeMedia.webpFrame(bytes,0))/starts.length;
                    }
                    long predicted=SizeProbe.predict(windows,total);candidates.add(new Candidate(o,predicted,score));trials.put(new JSONObject().put("detailSize",size).put("quality",quality).put("predicted",predicted).put("score",score));
                    int next=(int)Math.round((quality+10)*Math.pow(SAMPLE_TARGET_BYTES/(double)Math.max(1,predicted),1/.65)-10);quality=Math.max(20,Math.min(90,next));
                }
                // Stop searching heavily blurred tiers once several viable choices exist.
                if(size==256&&candidates.stream().filter(c->c.predicted<=SAMPLE_TARGET_BYTES).count()>=3)break;
            }
        }finally{for(Bitmap b:refs)b.recycle();}
        MediaEngine engine=new MediaEngine(store);Candidate chosen=null;byte[] bytes=null;int encodes=0;
        int[] rates={fps,Math.max(1,(int)Math.floor(fps*.75)),Math.max(1,fps/2),Math.max(1,fps/3),1};Set<Integer> checkedRates=new HashSet<>();
        for(int rate:rates){
            if(!checkedRates.add(rate))continue;long target=SAMPLE_TARGET_BYTES;final double ratio=Math.pow(rate/(double)fps,.8);
            for(int attempt=0;attempt<3&&encodes<7;attempt++){
                final long limit=target;Candidate base=candidates.stream().filter(c->c.predicted*ratio*1.1<=limit).max(Comparator.comparingDouble(c->c.score)).orElse(null);
                if(base==null)break;chosen=new Candidate(new JSONObject(base.options.toString()).put("fps",rate),Math.round(base.predicted*ratio*1.1),base.score);
                progress.checkCancelled();progress.update(UiText.t("Verificando os 512 KB no trecho completo…"));bytes=engine.encodeForFit(item,chosen.options,progress);encodes++;
                trials.put(new JSONObject().put("verifiedBytes",bytes.length).put("settings",chosen.options));
                if(bytes.length<=Rules.ANIMATED_IMAGE_LIMIT_BYTES)break;target=Math.min(target-1,Math.round(chosen.predicted*(double)SAMPLE_TARGET_BYTES/bytes.length));bytes=null;
            }
            if(bytes!=null)break;
        }
        if(bytes==null)throw new IOException(UiText.t("Não foi possível caber em 512 KB. Encurte o trecho e tente novamente."));progress.checkCancelled();int[] info=NativeMedia.webpInfo(bytes);if(info[0]!=512||info[1]!=512||info[2]<2)throw new IOException(UiText.t("Este trecho não gerou uma animação válida. Escolha um trecho com movimento."));
        String key=cache.put(item.getString("source"),chosen.options,bytes);
        return new JSONObject().put("settings",chosen.options).put("bytes",bytes.length).put("preview",key).put("elapsedMs",android.os.SystemClock.elapsedRealtime()-began).put("trials",trials);
    }
}

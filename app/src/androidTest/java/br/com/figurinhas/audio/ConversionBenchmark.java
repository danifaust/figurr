package br.com.figurinhas.audio;

import android.app.*;
import android.os.*;
import android.media.MediaMetadataRetriever;
import android.graphics.Bitmap;
import org.json.*;
import java.io.*;
import java.util.*;

/** Explicit opt-in local benchmark. Input lives in target private cache, never in an APK. */
public class ConversionBenchmark extends Instrumentation {
    private Bundle options;
    @Override public void onCreate(Bundle args){options=args;start();}
    @Override public void onStart(){
        Bundle result=new Bundle(); Activity activity=startActivitySync(new android.content.Intent(getTargetContext(),MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));runOnMainSync(()->{activity.setShowWhenLocked(true);activity.setTurnScreenOn(true);activity.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);});long began=SystemClock.elapsedRealtime();
        try{
            File input=new File(getTargetContext().getCacheDir(),"benchmark-input.mp4");
            if(!input.isFile())throw new IOException("Benchmark input missing");
            int fps=Integer.parseInt(options.getString("fps","12"));double start=Double.parseDouble(options.getString("start","0")),duration=Double.parseDouble(options.getString("duration","9.99"));
            if("frames".equals(options.getString("mode"))){
                MediaMetadataRetriever retriever=new MediaMetadataRetriever();int count=(int)Math.ceil(duration*fps);
                try{retriever.setDataSource(input.getPath());for(int i=0;i<count;i++){Bitmap b=retriever.getScaledFrameAtTime((long)((start+i*duration/count)*1000000),MediaMetadataRetriever.OPTION_CLOSEST,480,854);if(b==null)throw new IOException("Frame missing");b.recycle();}}finally{retriever.release();}
                result.putInt("frames",count);
            }else{
                File folder=new File(getTargetContext().getCacheDir(),"benchmark-"+UUID.randomUUID());folder.mkdirs();PackStore store=new PackStore(folder);MediaEngine engine=new MediaEngine(store);JSONObject info=engine.inspect(input,"benchmark.mp4");String id=store.create("Benchmark",true).getString("id");
                JSONObject item=new JSONObject().put("id",UUID.randomUUID().toString()).put("source",store.keepSource(input,"benchmark.mp4")).put("originalName","benchmark.mp4").put("info",info);
                JSONObject settings=MediaEngine.defaults(info).put("start",start).put("duration",duration).put("fps",fps).put("imageQuality",Integer.parseInt(options.getString("quality","50")));
                try{JSONObject converted=engine.convert(id,item,settings,t->{if(t.equals(UiText.t("Usando extração de vídeo compatível…")))result.putBoolean("fallback",true);});result.putString("result","fits");result.putLong("image_bytes",converted.getLong("imageBytes"));result.putString("image_path",new File(store.directory(id),converted.getString("image")).getPath());if(converted.has("sound")){result.putString("sound_path",new File(store.directory(id),converted.getString("sound")).getPath());result.putInt("sound_duration_ms",converted.getInt("soundDurationMs"));}}
                catch(MediaEngine.TooLargeException large){result.putString("result","oversize");result.putLong("image_bytes",large.bytes);}
            }
            result.putLong("elapsed_ms",SystemClock.elapsedRealtime()-began);runOnMainSync(activity::finish);finish(Activity.RESULT_OK,result);
        }catch(Exception e){result.putString("error",e.toString());result.putLong("elapsed_ms",SystemClock.elapsedRealtime()-began);runOnMainSync(activity::finish);finish(Activity.RESULT_CANCELED,result);}
    }
}

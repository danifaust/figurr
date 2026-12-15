package br.com.figurinhas.audio;

import android.graphics.*;
import android.test.InstrumentationTestCase;
import org.json.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

/** Isolated image/Opus measurements. No exports, catalog changes or WhatsApp operations. */
public class PrecisionInstrumentationTest extends InstrumentationTestCase {
    private File sandbox;private PackStore store;private MediaEngine engine;
    @Override public void setUp()throws Exception{super.setUp();sandbox=new File(getInstrumentation().getTargetContext().getCacheDir(),"precision-"+UUID.randomUUID());sandbox.mkdirs();store=new PackStore(sandbox);engine=new MediaEngine(store);}
    private JSONObject item(File source)throws Exception{return new JSONObject().put("id",UUID.randomUUID().toString()).put("source",store.keepSource(source,"test.mp4")).put("originalName","test.mp4").put("info",engine.inspect(source,"test.mp4"));}
    private File synthetic()throws Exception{File f=new File(sandbox,"test.mp4");try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(f)){Rules.copy(in,out,2000000);}return f;}
    public void testShortProbeIsExactAndDoesNotWriteSticker()throws Exception{
        JSONObject item=item(synthetic()),settings=MediaEngine.defaults(item.getJSONObject("info")).put("start",.2004).put("duration",1.2).put("fps",8).put("imageQuality",35);
        String id=store.create("Test",true).getString("id");JSONObject probe=engine.probeSize(item,settings,t->{});assertTrue(probe.getBoolean("exact"));assertEquals(0,store.directory(id).listFiles().length);
        JSONObject audio=engine.probeAudio(item,settings,null,t->{}),full=engine.convert(id,item,settings,t->{});
        assertEquals(full.getLong("imageBytes"),probe.getLong("expected"));assertEquals(full.getLong("soundBytes"),audio.getLong("bytes"));
        for(File f:store.root.listFiles())assertFalse(f.getName().startsWith("size-probe-"));
    }
    public void testProbeCancellationLeavesNoEncodedOutput()throws Exception{
        JSONObject item=item(synthetic()),settings=MediaEngine.defaults(item.getJSONObject("info")).put("duration",1.5).put("fps",12);int[] checks={0};
        try{engine.probeSize(item,settings,new MediaEngine.Progress(){public void update(String text){}public void checkCancelled()throws IOException{if(++checks[0]>=5)throw new InterruptedIOException("cancel");}});fail("Cancellation ignored");}catch(InterruptedIOException expected){}
        assertEquals(0,store.packs.listFiles().length);
    }
    /** Explicit local comparison against complete encodes of the authorized private input. */
    public void exercisePrivateAccuracy()throws Exception{
        File source=new File(getInstrumentation().getTargetContext().getCacheDir(),"benchmark-input.mp4");assertTrue(source.isFile());JSONObject item=item(source);String id=store.create("Accuracy",true).getString("id");
        double[][] cases={{0,12,50,1},{0,6,35,1},{27.4,12,50,2},{15,8,35,1}};JSONArray results=new JSONArray();
        for(double[] c:cases){JSONObject settings=MediaEngine.defaults(item.getJSONObject("info")).put("start",c[0]).put("duration",9.99).put("fps",(int)c[1]).put("imageQuality",(int)c[2]).put("zoom",c[3]);
            long began=android.os.SystemClock.elapsedRealtime();JSONObject probe=engine.probeSize(item,settings,t->{});JSONObject audio=engine.probeAudio(item,settings,null,t->{});long analysisMs=android.os.SystemClock.elapsedRealtime()-began;long actual;
            try{actual=engine.convert(id,item,settings,t->{}).getLong("imageBytes");}catch(MediaEngine.TooLargeException large){actual=large.bytes;}
            double error=Math.abs(probe.getLong("expected")/(double)actual-1);JSONObject result=new JSONObject().put("start",c[0]).put("fps",c[1]).put("quality",c[2]).put("zoom",c[3]).put("predicted",probe.getLong("expected")).put("actual",actual).put("relativeError",error).put("margin",probe.getDouble("margin")).put("sampledFrames",probe.getInt("sampledFrames")).put("totalFrames",probe.getInt("totalFrames")).put("analysisMs",analysisMs).put("audioBytes",audio==null?0:audio.getLong("bytes"));results.put(result);
            android.os.Bundle status=new android.os.Bundle();status.putString("accuracy_case",result.toString());getInstrumentation().sendStatus(0,status);
            assertTrue("Sample estimate missed reference: "+result,error<=probe.getDouble("margin"));
        }
        Files.write(new File(getInstrumentation().getTargetContext().getCacheDir(),"precision-validation.json").toPath(),results.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private static void remove(File f){File[] children=f.listFiles();if(children!=null)for(File c:children)remove(c);f.delete();}
    @Override public void tearDown()throws Exception{remove(sandbox);super.tearDown();}
}

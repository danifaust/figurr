package br.com.figurinhas.audio;
import android.graphics.*;import android.test.InstrumentationTestCase;import org.json.*;import java.io.*;import java.nio.file.Files;import java.util.*;
public class AutoFitInstrumentationTest extends InstrumentationTestCase {
 private File sandbox;private PackStore store;private FitCache cache;private android.app.Activity activity;
 @Override public void setUp()throws Exception{super.setUp();sandbox=new File(getInstrumentation().getTargetContext().getCacheDir(),"autofit-"+UUID.randomUUID());sandbox.mkdirs();store=new PackStore(sandbox);cache=new FitCache(sandbox);}
 private JSONObject input(File f)throws Exception{MediaEngine e=new MediaEngine(store);return new JSONObject().put("id",UUID.randomUUID().toString()).put("source",store.keepSource(f,"test.mp4")).put("originalName","test.mp4").put("info",e.inspect(f,"test.mp4"));}
 public void testDetailKeepsCanvasAndCacheSeparatesSettings()throws Exception{
  Bitmap b=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);b.eraseColor(Color.RED);Bitmap small=MediaEngine.detailFrame(b,256);assertEquals(512,small.getWidth());assertEquals(512,small.getHeight());assertEquals(Color.RED,small.getPixel(250,250));small.recycle();b.recycle();
  JSONObject o=MediaEngine.defaults(new JSONObject().put("durationMs",9990));String key=cache.put("source",o,new byte[]{1,2});assertEquals(2,cache.get("source",o).length);assertNull(cache.get("source",new JSONObject(o.toString()).put("detailSize",256)));assertNull(cache.get("other",o));
  cache.put("other",o,new byte[]{3});cache.put("third",o,new byte[]{4});assertEquals(2,new File(sandbox,"fitted-images").listFiles().length);try{cache.file("../secret");fail();}catch(IOException expected){}
 }
 public void testFitVerifiedAndSavingReusesImage()throws Exception{
  File f=new File(sandbox,"test.mp4");try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(f)){Rules.copy(in,out,2000000);}exercise(f,0,8,1,.6,false);
 }
 public void testCancelledSearchCannotWriteImageOrCatalog()throws Exception{
  File f=new File(sandbox,"test.mp4");try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(f)){Rules.copy(in,out,2000000);}JSONObject item=input(f);int[] n={0};try{new AutoFit(store,cache).fit(item,MediaEngine.defaults(item.getJSONObject("info")),new MediaEngine.Progress(){public void update(String t){}public void checkCancelled()throws IOException{if(++n[0]>=3)throw new InterruptedIOException();}});fail();}catch(InterruptedIOException expected){}assertEquals(0,store.packs.listFiles().length);assertEquals(0,new File(sandbox,"fitted-images").listFiles().length);
 }
 private void exercise(File f,double start,int fps,double zoom,double duration,boolean trace)throws Exception{
  JSONObject item=input(f),settings=MediaEngine.defaults(item.getJSONObject("info")).put("start",start).put("duration",duration).put("fps",fps).put("imageQuality",80).put("zoom",zoom);
  JSONObject fit=new AutoFit(store,cache).fit(item,settings,t->{});assertTrue(fit.getLong("bytes")<=500000);JSONObject selected=fit.getJSONObject("settings");assertEquals(start,selected.getDouble("start"),.0001);assertEquals(duration,selected.getDouble("duration"),.0001);assertEquals(zoom,selected.getDouble("zoom"),.0001);assertFalse(selected.optBoolean("mute"));assertEquals(0,store.packs.listFiles().length);
  if(trace){android.os.Bundle state=new android.os.Bundle();state.putString("fit_completed",fit.toString());getInstrumentation().sendStatus(0,state);}
  byte[] image=cache.get(item.getString("source"),selected);int[] info=NativeMedia.webpInfo(image);assertEquals(512,info[0]);assertEquals(512,info[1]);assertTrue(info[2]>=2);
  String pack=store.create("Isolated",true).getString("id");boolean[] reused={false};long began=android.os.SystemClock.elapsedRealtime();JSONObject converted=new MediaEngine(store,cache).convert(pack,item,selected,t->{if(t.equals(UiText.t("Reutilizando o ajuste já verificado…")))reused[0]=true;});assertTrue(reused[0]);assertEquals(fit.getLong("bytes"),converted.getLong("imageBytes"));assertTrue(Arrays.equals(image,Files.readAllBytes(new File(store.directory(pack),converted.getString("image")).toPath())));
  if(trace){fit.put("saveMs",android.os.SystemClock.elapsedRealtime()-began).put("soundBytes",converted.optLong("soundBytes"));Files.write(new File(getInstrumentation().getTargetContext().getCacheDir(),"autofit-validation.json").toPath(),fit.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));android.os.Bundle result=new android.os.Bundle();result.putString("autofit",fit.toString());getInstrumentation().sendStatus(0,result);}
 }
 public void exercisePrivateFit()throws Exception{activity=getInstrumentation().startActivitySync(new android.content.Intent(getInstrumentation().getTargetContext(),MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));getInstrumentation().runOnMainSync(()->{activity.setShowWhenLocked(true);activity.setTurnScreenOn(true);activity.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);});File f=new File(getInstrumentation().getTargetContext().getCacheDir(),"benchmark-input.mp4");assertTrue(f.isFile());exercise(f,31.14,26,1.9,10,true);}
 private static void remove(File f){File[] children=f.listFiles();if(children!=null)for(File c:children)remove(c);f.delete();}
 @Override public void tearDown()throws Exception{if(activity!=null)getInstrumentation().runOnMainSync(()->activity.finish());remove(sandbox);super.tearDown();}
}

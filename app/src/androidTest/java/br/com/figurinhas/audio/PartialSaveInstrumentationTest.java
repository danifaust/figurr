package br.com.figurinhas.audio;

import android.test.InstrumentationTestCase;import android.graphics.*;import org.json.*;import java.io.*;import java.nio.file.Files;import java.util.*;
/** Real isolated encoder outputs: verify which assets change, not just a key comparison. */
public class PartialSaveInstrumentationTest extends InstrumentationTestCase {
 private File sandbox;private PackStore store;private MediaEngine engine;private String pack;
 private static class Work implements MediaEngine.Progress{boolean image,audio,planned;final List<String> messages=new ArrayList<>();public void planned(boolean i,boolean a){planned=true;image=i;audio=a;}public void update(String text){messages.add(text);}}
 @Override public void setUp()throws Exception{super.setUp();sandbox=new File(getInstrumentation().getTargetContext().getCacheDir(),"partial-save-"+UUID.randomUUID());sandbox.mkdirs();store=new PackStore(sandbox);engine=new MediaEngine(store);pack=store.create("Partial",true).getString("id");}
 private JSONObject video()throws Exception{
  File input=new File(sandbox,"test.mp4");try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(input)){Rules.copy(in,out,2000000);}
  JSONObject item=new JSONObject().put("id",UUID.randomUUID().toString()).put("source",store.keepSource(input,"test.mp4")).put("originalName","test.mp4").put("info",engine.inspect(input,"test.mp4"));JSONObject options=MediaEngine.defaults(item.getJSONObject("info")).put("start",.1).put("duration",1.2).put("fps",8).put("imageQuality",35);JSONObject saved=engine.convert(pack,item,options,t->{});store.add(pack,saved);return saved;
 }
 private JSONObject options(JSONObject item)throws Exception{return new JSONObject(item.getJSONObject("settings").toString());}
 private byte[] asset(JSONObject item,String name)throws Exception{return Files.readAllBytes(store.asset(pack,item.getString(name)).toPath());}
 public void testMetadataOnlyPreservesBothAssetsWithoutOriginalVideo()throws Exception{
  JSONObject saved=video(),changed=new JSONObject(saved.toString()).put("label","Nome novo").put("emojis",new JSONArray().put("🎵"));byte[] image=asset(saved,"image"),audio=asset(saved,"sound");int files=store.directory(pack).listFiles().length;assertTrue(store.source(saved.getString("source")).delete());Work work=new Work();long began=android.os.SystemClock.elapsedRealtime();JSONObject result=engine.convert(pack,changed,options(saved),saved,work);long ms=android.os.SystemClock.elapsedRealtime()-began;
  assertTrue(work.planned);assertFalse(work.image);assertFalse(work.audio);assertEquals(saved.getString("image"),result.getString("image"));assertEquals(saved.getString("sound"),result.getString("sound"));assertTrue(Arrays.equals(image,asset(result,"image")));assertTrue(Arrays.equals(audio,asset(result,"sound")));assertEquals(files,store.directory(pack).listFiles().length);assertEquals("Nome novo",result.getString("label"));assertEquals("🎵",result.getJSONArray("emojis").getString(0));store.replace(pack,result);assertEquals("Nome novo",new PackStore(sandbox).sticker(pack,result.getString("id")).getString("label"));android.os.Bundle status=new android.os.Bundle();status.putLong("metadata_save_ms",ms);getInstrumentation().sendStatus(0,status);
 }
 public void testAudioOnlyAndMuteDoNotEncodeImage()throws Exception{
  JSONObject saved=video(),changed=options(saved).put("audioBitrate",16);byte[] image=asset(saved,"image");Work work=new Work();JSONObject result=engine.convert(pack,saved,changed,saved,work);assertFalse(work.image);assertTrue(work.audio);assertEquals(saved.getString("image"),result.getString("image"));assertTrue(Arrays.equals(image,asset(result,"image")));assertFalse(saved.getString("sound").equals(result.getString("sound")));store.replace(pack,result);
  work=new Work();JSONObject muted=engine.convert(pack,result,options(result).put("mute",true),result,work);assertFalse(work.image);assertFalse(work.audio);assertFalse(muted.has("sound"));assertEquals(result.getString("image"),muted.getString("image"));
 }
 public void testVisualSettingsReuseAudioButOriginalCutUpdatesBoth()throws Exception{
  JSONObject saved=video();byte[] audio=asset(saved,"sound");Work work=new Work();JSONObject result=engine.convert(pack,saved,options(saved).put("fps",7).put("panX",2),saved,work);assertTrue(work.image);assertFalse(work.audio);assertFalse(saved.getString("image").equals(result.getString("image")));assertEquals(saved.getString("sound"),result.getString("sound"));assertTrue(Arrays.equals(audio,asset(result,"sound")));store.replace(pack,result);
  work=new Work();JSONObject cut=engine.convert(pack,result,options(result).put("start",.3).put("duration",.8),result,work);assertTrue(work.image);assertTrue(work.audio);assertFalse(cut.getString("image").equals(result.getString("image")));assertFalse(cut.getString("sound").equals(result.getString("sound")));
 }
 public void testReplacementVoiceHasIndependentSignatureAndCut()throws Exception{
  JSONObject saved=video();File voice=new File(sandbox,"voice.opus");short[] pcm=new short[48000];for(int i=0;i<pcm.length;i++)pcm[i]=(short)(Math.sin(i*.05)*1000);NativeMedia.opus(pcm,24,voice.getPath());JSONObject replaced=new JSONObject(saved.toString()).put("soundSource",store.keepSource(voice,"voice.opus")).put("soundName","Voice");JSONObject settings=options(saved).put("soundStart",.1).put("soundDuration",.5);Work work=new Work();JSONObject result=engine.convert(pack,replaced,settings,saved,work);assertFalse(work.image);assertTrue(work.audio);assertEquals(saved.getString("image"),result.getString("image"));assertFalse(saved.getString("sound").equals(result.getString("sound")));store.replace(pack,result);
  work=new Work();JSONObject recut=engine.convert(pack,result,options(result).put("start",.3).put("duration",.7),result,work);assertTrue(work.image);assertFalse(work.audio);assertEquals(result.getString("sound"),recut.getString("sound"));
 }
 public void testMissingSavedImageIsRebuiltAndTinyVisualChangeInvalidatesFitCache()throws Exception{
  JSONObject saved=video();assertTrue(store.asset(pack,saved.getString("image")).delete());Work work=new Work();JSONObject result=engine.convert(pack,saved,options(saved),saved,work);assertTrue(work.image);assertFalse(work.audio);assertFalse(saved.getString("image").equals(result.getString("image")));
  FitCache cache=new FitCache(sandbox);cache.put(saved.getString("source"),options(saved),new byte[]{1});assertNull(cache.get(saved.getString("source"),options(saved).put("zoom",1.000001)));
 }
 public void testStaticImageIgnoresUnusedVideoAndSoundOptions()throws Exception{
  pack=store.create("Static",false).getString("id");Bitmap b=Bitmap.createBitmap(200,200,Bitmap.Config.ARGB_8888);b.eraseColor(Color.RED);File file=new File(sandbox,"red.png");try(OutputStream out=new FileOutputStream(file)){b.compress(Bitmap.CompressFormat.PNG,100,out);}b.recycle();JSONObject item=new JSONObject().put("id",UUID.randomUUID().toString()).put("source",store.keepSource(file,"red.png")).put("originalName","red.png").put("info",engine.inspect(file,"red.png"));JSONObject saved=engine.convert(pack,item,MediaEngine.defaults(item.getJSONObject("info")),t->{});store.add(pack,saved);store.source(saved.getString("source")).delete();Work work=new Work();JSONObject result=engine.convert(pack,saved,options(saved).put("fps",30).put("start",3).put("duration",8).put("imageQuality",90).put("audioBitrate",64),saved,work);assertFalse(work.image);assertFalse(work.audio);assertEquals(saved.getString("image"),result.getString("image"));
 }
 private static void remove(File f){File[] children=f.listFiles();if(children!=null)for(File child:children)remove(child);f.delete();}
 @Override public void tearDown()throws Exception{remove(sandbox);super.tearDown();}
}

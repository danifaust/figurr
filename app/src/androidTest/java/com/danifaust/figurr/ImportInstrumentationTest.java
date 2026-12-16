package com.danifaust.figurr;

import android.content.Context;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.test.InstrumentationTestCase;
import org.json.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

/** Uses synthetic assets only; never installs/signs in to WhatsApp. */
public class ImportInstrumentationTest extends InstrumentationTestCase {
    private File sandbox;
    private PackStore store;
    private PackImporter importer;
    public void testInstalledIdentityAndRegisteredStickerProvider()throws Exception{
        Context context=getInstrumentation().getTargetContext();
        assertEquals("com.danifaust.figurr",context.getPackageName());
        assertEquals("com.danifaust.figurr.stickers",StickerProvider.AUTHORITY);
        android.content.pm.ProviderInfo provider=context.getPackageManager().resolveContentProvider(StickerProvider.AUTHORITY,0);
        assertNotNull(provider);
        assertEquals(context.getPackageName(),provider.packageName);
        assertEquals(StickerProvider.class.getName(),provider.name);
        assertEquals("com.whatsapp.sticker.READ",provider.readPermission);
        assertTrue(provider.exported);
    }
    @Override public void setUp()throws Exception{super.setUp();sandbox=new File(getInstrumentation().getTargetContext().getCacheDir(),"test-"+UUID.randomUUID());sandbox.mkdirs();store=new PackStore(sandbox);importer=new PackImporter(store,text->{});}
    private File image(String name,int color)throws Exception{Bitmap b=Bitmap.createBitmap(600,400,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(b);Paint paint=new Paint();paint.setColor(color);canvas.drawRoundRect(new RectF(40,40,560,360),50,50,paint);File file=new File(sandbox,name);try(OutputStream out=new FileOutputStream(file)){b.compress(Bitmap.CompressFormat.PNG,100,out);}b.recycle();return file;}
    private File zip(String name,Map<String,byte[]> entries)throws Exception{File file=new File(sandbox,name);try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(file))){for(Map.Entry<String,byte[]> item:entries.entrySet()){z.putNextEntry(new ZipEntry(item.getKey()));z.write(item.getValue());z.closeEntry();}}return file;}
    private Map<String,byte[]> pictures()throws Exception{Map<String,byte[]> map=new LinkedHashMap<>();for(int i=0;i<3;i++)map.put("assets/s"+i+".png",Files.readAllBytes(image("s"+i+".png",new int[]{Color.RED,Color.GREEN,Color.BLUE}[i]).toPath()));return map;}
    private File sound()throws Exception{short[] pcm=new short[48000];for(int i=0;i<pcm.length;i++)pcm[i]=(short)(Math.sin(2*Math.PI*440*i/48000)*12000);File f=new File(sandbox,"tone.opus");NativeMedia.opus(pcm,24,f.getPath());return f;}
    private File video()throws Exception{File f=new File(sandbox,"synthetic.mp4");try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(f)){Rules.copy(in,out,20*1024*1024);}return f;}
    public void testMixedSelectionRequiresDestinationsBeforeSaving()throws Exception{
        String existing=store.create("Fotos",false).getString("id");
        PackImporter.Selection selection=importer.inspectSelection(List.of(
                new PackImporter.Source(image("photo.png",Color.RED),"photo.png"),
                new PackImporter.Source(video(),"clip.mp4")));
        assertEquals(1,selection.count(false));
        assertEquals(1,selection.count(true));
        String checkpoint=store.checkpoint().toString();
        JSONObject wrong=new JSONObject().put("static",new JSONObject().put("packId",existing))
                .put("animated",new JSONObject().put("packId",existing));
        try{importer.addSelection(selection,wrong);fail("Incompatible destination accepted");}catch(IOException expected){}
        assertEquals(checkpoint,store.checkpoint().toString());
        JSONObject plan=new JSONObject().put("static",new JSONObject().put("packId",existing))
                .put("animated",new JSONObject().put("name","Vídeos"));
        Map<Boolean,String> results=importer.addSelection(selection,plan);
        assertEquals(existing,results.get(false));
        assertEquals(1,store.pack(existing).getJSONArray("stickers").length());
        assertEquals("Vídeos",store.pack(results.get(true)).getString("name"));
        assertTrue(store.pack(results.get(true)).getJSONArray("stickers").getJSONObject(0).getBoolean("draft"));
        assertEquals(2,store.snapshot().getJSONArray("packs").length());
    }

    public void testTransferKeepsBytesMetadataAndBothPackCovers()throws Exception{
        File audio=sound();
        String source=importer.loose(List.of(new PackImporter.Source(image("first.png",Color.RED),"first.png"),
                new PackImporter.Source(image("second.png",Color.BLUE),"second.png"),
                new PackImporter.Source(audio,"first.opus")),null,"Source").get(0);
        String target=store.create("Target",false).getString("id");
        JSONObject before=store.pack(source).getJSONArray("stickers").getJSONObject(0);
        String id=before.getString("id");
        byte[] imageBytes=Files.readAllBytes(store.asset(source,before.getString("image")).toPath());
        byte[] soundBytes=Files.readAllBytes(store.asset(source,before.getString("sound")).toPath());
        store.transferSticker(source,id,target);
        store.prune();
        JSONObject after=new PackStore(sandbox).sticker(target,id);
        assertTrue(Arrays.equals(imageBytes,Files.readAllBytes(store.asset(target,after.getString("image")).toPath())));
        assertTrue(Arrays.equals(soundBytes,Files.readAllBytes(store.asset(target,after.getString("sound")).toPath())));
        for(String key:List.of("image","sound")){before.remove(key);after.remove(key);}
        assertEquals(before.toString(),after.toString());
        JSONArray remaining=store.pack(source).getJSONArray("stickers");
        assertEquals(1,remaining.length());
        assertEquals(remaining.getJSONObject(0).getString("id"),store.pack(source).getString("coverSticker"));
        assertEquals(id,store.pack(target).getString("coverSticker"));
    }
    public void testRenameChangesOnlyLabelWithoutConvertingMedia()throws Exception{
        ArrayList<PackImporter.Source> files=new ArrayList<>();files.add(new PackImporter.Source(image("rename.png",Color.RED),"rename.png"));String id=importer.loose(files,null,"Rename").get(0);JSONObject before=store.pack(id).getJSONArray("stickers").getJSONObject(0);byte[] bytes=Files.readAllBytes(store.asset(id,before.getString("image")).toPath());
        String label=store.renameSticker(id,before.getString("id"),"  Meu nome novo 🎵  ");assertEquals("Meu nome novo 🎵",label);JSONObject after=new PackStore(sandbox).sticker(id,before.getString("id"));assertEquals(label,after.getString("label"));before.remove("label");after.remove("label");assertEquals(before.toString(),after.toString());assertTrue(Arrays.equals(bytes,Files.readAllBytes(store.asset(id,after.getString("image")).toPath())));
        String checkpoint=store.checkpoint().toString();try{store.renameSticker(id,"missing","Other");fail();}catch(IOException expected){}try{store.renameSticker(id,before.getString("id"),"  ");fail();}catch(IOException expected){}assertEquals(checkpoint,store.checkpoint().toString());
    }
    public void testStickerRemovalPreservesSharedSourceAndRefreshesCover()throws Exception{
        ArrayList<PackImporter.Source> files=new ArrayList<>();for(int i=0;i<3;i++)files.add(new PackImporter.Source(image("remove"+i+".png",new int[]{Color.RED,Color.GREEN,Color.BLUE}[i]),"remove"+i+".png"));
        String id=importer.loose(files,null,"Removal").get(0);JSONObject pack=store.pack(id);JSONArray items=pack.getJSONArray("stickers");JSONObject first=items.getJSONObject(0),second=items.getJSONObject(1),third=items.getJSONObject(2);String shared=first.getString("source"),oldImage=first.getString("image"),oldCover=pack.getString("cover");
        second.put("source",shared);store.save(pack);assertTrue(store.removeSticker(id,first.getString("id")));new MediaEngine(store).cover(id,second);store.prune();
        assertEquals(2,new PackStore(sandbox).pack(id).getJSONArray("stickers").length());assertTrue(store.source(shared).exists());assertFalse(new File(store.directory(id),oldImage).exists());assertFalse(new File(store.directory(id),oldCover).exists());assertEquals(second.getString("id"),store.pack(id).getString("coverSticker"));assertTrue(store.issues(store.pack(id)).length()>0);
        String before=store.checkpoint().toString();try{store.removeSticker(id,"missing");fail();}catch(IOException expected){}assertEquals(before,store.checkpoint().toString());
        assertTrue(store.removeSticker(id,second.getString("id")));new MediaEngine(store).cover(id,third);store.prune();assertFalse(store.source(shared).exists());
        assertFalse(store.removeSticker(id,third.getString("id")));store.prune();pack=new PackStore(sandbox).pack(id);assertEquals(0,pack.getJSONArray("stickers").length());assertFalse(pack.has("cover"));assertFalse(pack.has("coverSticker"));
    }
    public void testDraftManifestRejectsInvalidEditorSettings()throws Exception{
        JSONObject manifest=new JSONObject().put("name","Invalid settings").put("stickers",new JSONArray().put(new JSONObject().put("image","clip.mp4").put("settings",new JSONObject().put("zoom","1\" autofocus"))));
        Map<String,byte[]> entries=new LinkedHashMap<>();entries.put("manifest.json",manifest.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));entries.put("clip.mp4",Files.readAllBytes(video().toPath()));File staging=new File(sandbox,"bad-settings");staging.mkdir();
        try{importer.archive(zip("bad-settings.zip",entries),staging);fail("Invalid setting accepted in draft");}catch(org.json.JSONException expected){assertTrue(expected.getMessage().contains("zoom"));}
    }
    public void testVideoImportsAsPersistentDraftWithoutEncoding()throws Exception{
        ArrayList<String> messages=new ArrayList<>();PackImporter fast=new PackImporter(store,messages::add);File clip=video();ArrayList<PackImporter.Source> files=new ArrayList<>();for(int i=0;i<3;i++)files.add(new PackImporter.Source(clip,"clip"+i+".mp4"));
        String id=fast.loose(files,null,"Vídeos").get(0);JSONObject p=store.pack(id);assertEquals(3,p.getJSONArray("stickers").length());
        for(int i=0;i<3;i++){JSONObject item=p.getJSONArray("stickers").getJSONObject(i);assertTrue(item.getBoolean("draft"));assertTrue(item.getString("image").endsWith("-preview.png"));assertFalse(item.has("sound"));assertFalse(item.getJSONObject("settings").getBoolean("autoFps"));}
        for(String m:messages){assertFalse(m.startsWith(UiText.t("Convertendo uma vez · ")));assertFalse(m.equals(UiText.t("Comprimindo áudio Opus…")));}
        for(File f:store.directory(id).listFiles()){assertFalse(f.getName().endsWith(".webp"));assertFalse(f.getName().endsWith(".opus"));}
        assertTrue(new PackStore(sandbox).pack(id).getJSONArray("stickers").getJSONObject(0).getBoolean("draft"));assertTrue(store.issues(p).length()>0);
        try{store.readyPack(id);fail("Drafts became a WhatsApp pack");}catch(IOException expected){}
        ByteArrayOutputStream zip=new ByteArrayOutputStream();try{fast.exportPack(id,zip);fail("Draft was exported as a sticker");}catch(IOException expected){assertEquals(0,zip.size());}
    }
    public void testOversizedAnimationHasOneAttemptAndWritesNoPartialSticker()throws Exception{
        Bitmap b=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);int[] pixels=new int[512*512];Random random=new Random(20261213);long handle=NativeMedia.begin(70);
        for(int n=0;n<4;n++){for(int i=0;i<pixels.length;i++)pixels[i]=0xff000000|random.nextInt(0x1000000);b.setPixels(pixels,0,512,0,0,512,512);NativeMedia.frame(handle,b,n*250);}byte[] bytes=NativeMedia.finish(handle,1000);b.recycle();
        File noise=new File(sandbox,"noise.webp");Files.write(noise.toPath(),bytes);MediaEngine engine=new MediaEngine(store);JSONObject info=engine.inspect(noise,"noise.webp");String id=store.create("Grande",true).getString("id");
        JSONObject item=new JSONObject().put("id",UUID.randomUUID().toString()).put("source",store.keepSource(noise,"noise.webp")).put("originalName","noise.webp").put("info",info);int[] attempts={0};
        try{engine.convert(id,item,MediaEngine.defaults(info).put("duration",1).put("fps",4).put("autoFps",true).put("imageQuality",90),text->{if(text.startsWith(UiText.t("Convertendo uma vez · ")))attempts[0]++;});fail("Expected an oversize warning");}
        catch(MediaEngine.TooLargeException expected){assertTrue(expected.bytes>Rules.ANIMATED_IMAGE_LIMIT_BYTES);assertEquals(Rules.ANIMATED_IMAGE_LIMIT_BYTES,expected.limit);assertEquals(4,expected.fps);assertEquals(90,expected.quality);}
        assertEquals(1,attempts[0]);assertEquals(0,store.directory(id).listFiles().length);
    }
    public void testConversionCanBeCancelledBetweenFrames()throws Exception{
        File clip=video();MediaEngine engine=new MediaEngine(store);JSONObject info=engine.inspect(clip,"synthetic.mp4");String id=store.create("Cancelar",true).getString("id");
        JSONObject item=new JSONObject().put("id",UUID.randomUUID().toString()).put("source",store.keepSource(clip,"synthetic.mp4")).put("originalName","synthetic.mp4").put("info",info);
        int[] checks={0};try{engine.convert(id,item,MediaEngine.defaults(info),new MediaEngine.Progress(){public void update(String text){}public void checkCancelled()throws IOException{if(++checks[0]>=3)throw new InterruptedIOException("Cancelled by test");}});fail("Cancellation ignored");}catch(InterruptedIOException expected){}
        assertEquals(0,store.directory(id).listFiles().length);
    }
    public void testLooseAndPersistentLibrary()throws Exception{
        ArrayList<PackImporter.Source> files=new ArrayList<>();for(int i=0;i<3;i++)files.add(new PackImporter.Source(image("loose"+i+".png",Color.CYAN),"loose"+i+".png"));
        files.add(new PackImporter.Source(sound(),"LOOSE0.opus"));
        String id=importer.loose(files,null,"Avulsos").get(0);JSONObject p=store.pack(id);assertEquals(3,p.getJSONArray("stickers").length());assertEquals(0,store.issues(p).length());
        JSONObject first=p.getJSONArray("stickers").getJSONObject(0);assertTrue(first.getLong("soundBytes")>1000);/* Android Opus decoders can retain up to one 20 ms packet of end padding. */assertTrue("Decoded sound duration: "+first.getInt("soundDurationMs"),first.getInt("soundDurationMs")>=990&&first.getInt("soundDurationMs")<=1020);assertFalse(p.getJSONArray("stickers").getJSONObject(1).has("sound"));
        assertEquals(3,new PackStore(sandbox).pack(id).getJSONArray("stickers").length());assertTrue(store.asset(id,p.getJSONArray("stickers").getJSONObject(0).getString("image")).length()<100000);
    }
    public void testOwnManifestAndExportRoundTrip()throws Exception{
        Map<String,byte[]> entries=pictures();entries.put("assets/tone.opus",Files.readAllBytes(sound().toPath()));JSONArray stickers=new JSONArray();for(int i=0;i<3;i++)stickers.put(new JSONObject().put("image","assets/s"+i+".png").put("sound","assets/tone.opus").put("emojis",new JSONArray().put("😀")));
        entries.put("manifest.json",new JSONObject().put("format","figurinhas-audio").put("name","IA sintética").put("author","Teste").put("stickers",stickers).toString().getBytes());
        File staging=new File(sandbox,"unpack");staging.mkdir();String id=importer.archive(zip("own.zip",entries),staging).get(0);assertEquals("IA sintética",store.pack(id).getString("name"));assertEquals(0,store.issues(store.pack(id)).length());
        File exported=new File(sandbox,"exported.zip");importer.exportPack(id,new FileOutputStream(exported));File again=new File(sandbox,"again");again.mkdir();String copy=importer.archive(exported,again).get(0);assertFalse(copy.equals(id));assertEquals(3,store.pack(copy).getJSONArray("stickers").length());assertTrue(store.pack(copy).getJSONArray("stickers").getJSONObject(0).getLong("soundBytes")>1000);
    }
    public void testOfficialContentsJson()throws Exception{
        Map<String,byte[]> entries=new LinkedHashMap<>();JSONArray stickers=new JSONArray();for(int i=0;i<3;i++){String name="s"+i+".png";entries.put("1/"+name,Files.readAllBytes(image(name,Color.MAGENTA).toPath()));stickers.put(new JSONObject().put("image_file",name).put("emojis",new JSONArray().put("🎵")));}
        entries.put("1/tone.opus",Files.readAllBytes(sound().toPath()));stickers.getJSONObject(0).put("sound_file","tone.opus");
        entries.put("contents.json",new JSONObject().put("sticker_packs",new JSONArray().put(new JSONObject().put("identifier","1").put("name","Oficial").put("publisher","Teste").put("stickers",stickers))).toString().getBytes());
        File staging=new File(sandbox,"official");staging.mkdir();String id=importer.archive(zip("official.zip",entries),staging).get(0);assertEquals("Teste",store.pack(id).getString("author"));assertEquals(3,store.pack(id).getJSONArray("stickers").length());assertTrue(store.pack(id).getJSONArray("stickers").getJSONObject(0).has("sound"));
    }
    public void testZipWithoutManifest()throws Exception{File staging=new File(sandbox,"raw");staging.mkdir();String id=importer.archive(zip("raw.zip",pictures()),staging).get(0);assertEquals(3,store.pack(id).getJSONArray("stickers").length());}
    public void testGridOriginalPixelSelection()throws Exception{
        Bitmap b=Bitmap.createBitmap(1024,1024,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint();p.setColor(Color.RED);c.drawRect(0,0,512,512,p);p.setColor(Color.GREEN);c.drawRect(512,0,1024,512,p);p.setColor(Color.BLUE);c.drawRect(0,512,512,1024,p);p.setColor(Color.YELLOW);c.drawRect(512,512,1024,1024,p);
        File file=new File(sandbox,"grid.png");try(OutputStream out=new FileOutputStream(file)){b.compress(Bitmap.CompressFormat.PNG,100,out);}b.recycle();
        JSONObject spec=new JSONObject().put("rows",2).put("columns",2).put("margin",0).put("gap",0).put("selected",new JSONArray().put(0).put(2).put(3));String id=importer.grid(new PackImporter.Source(file,"grid.png"),null,spec);JSONArray s=store.pack(id).getJSONArray("stickers");assertEquals(3,s.length());
        Bitmap actual=BitmapFactory.decodeFile(store.asset(id,s.getJSONObject(1).getString("image")).getPath());int pixel=actual.getPixel(256,256);assertTrue(Color.blue(pixel)>200);assertTrue(Color.red(pixel)<30);actual.recycle();
    }
    public void testNativeAnimationAndOpus()throws Exception{
        long h=NativeMedia.begin(50);Bitmap b=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(b);Paint paint=new Paint();paint.setColor(Color.GREEN);canvas.drawCircle(100,100,60,paint);NativeMedia.frame(h,b,0);b.eraseColor(Color.TRANSPARENT);canvas.drawCircle(300,300,60,paint);NativeMedia.frame(h,b,500);byte[] animation=NativeMedia.finish(h,1000);b.recycle();int[] info=NativeMedia.webpInfo(animation);assertEquals(512,info[0]);assertEquals(512,info[1]);assertTrue(info[2]>=2);assertEquals(1000,info[3]);
        short[] pcm=new short[48000];for(int i=0;i<pcm.length;i++)pcm[i]=(short)(Math.sin(2*Math.PI*440*i/48000)*12000);
        File output=new File(getInstrumentation().getTargetContext().getExternalFilesDir(null),"instrumentation.opus");NativeMedia.opus(pcm,32,output.getPath());byte[] data=Files.readAllBytes(output.toPath());assertEquals("OggS",new String(data,0,4));assertTrue(output.length()>1000&&output.length()<15000);
    }
    public void testVideoCutZoomAudioConversion()throws Exception{
        File source=new File(sandbox,"synthetic.mp4");try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(source)){Rules.copy(in,out,20*1024*1024);}
        MediaEngine engine=new MediaEngine(store);JSONObject info=engine.inspect(source,"synthetic.mp4");assertEquals("video",info.getString("kind"));assertTrue(info.getBoolean("hasAudio"));String id=store.create("Vídeo",true).getString("id");
        JSONObject settings=MediaEngine.defaults(info).put("start",.2).put("duration",1).put("zoom",1.4).put("panX",-20).put("fps",4).put("autoFps",true).put("audioBitrate",24);
        JSONObject item=new JSONObject().put("id",UUID.randomUUID().toString()).put("source",store.keepSource(source,"synthetic.mp4")).put("originalName","synthetic.mp4").put("info",info);
        int[] attempts={0};JSONObject result=engine.convert(id,item,settings,text->{if(text.startsWith(UiText.t("Convertendo uma vez · ")))attempts[0]++;});assertEquals(1,attempts[0]);assertFalse(result.getJSONObject("settings").getBoolean("autoFps"));assertTrue(result.getBoolean("animated"));assertTrue(result.getLong("imageBytes")<=Rules.ANIMATED_IMAGE_LIMIT_BYTES);assertTrue(result.getLong("soundBytes")<100000);assertTrue(result.getInt("soundDurationMs")<=1000);assertEquals(4,result.getInt("fps"));
    }
    public void testProviderSoundColumnAndRestrictedFiles()throws Exception{
        Context context=getInstrumentation().getTargetContext();PackStore actual=PackStore.get(context);String id=actual.create("Teste provider",true).getString("id");
        try{
            File clip=video();List<PackImporter.Source> sources=new ArrayList<>();for(int i=0;i<3;i++)sources.add(new PackImporter.Source(clip,"p"+i+".mp4"));new PackImporter(actual,t->{}).loose(sources,id,"Teste");
            MediaEngine engine=new MediaEngine(actual);JSONArray all=actual.pack(id).getJSONArray("stickers");for(int i=0;i<3;i++){JSONObject item=all.getJSONObject(i);JSONObject settings=item.getJSONObject("settings").put("fps",2).put("duration",1);actual.replace(id,engine.convert(id,item,settings,t->{}));}
            Uri uri=Uri.parse("content://"+StickerProvider.AUTHORITY+"/stickers/"+id);try(Cursor cursor=context.getContentResolver().query(uri,null,null,null,null)){assertEquals(3,cursor.getCount());assertTrue(cursor.getColumnIndex("sticker_sound_file_name")>=0);}
            Uri metadata=Uri.parse("content://"+StickerProvider.AUTHORITY+"/metadata/"+id);try(Cursor cursor=context.getContentResolver().query(metadata,null,null,null,null)){assertEquals(1,cursor.getCount());for(String column:new String[]{"ios_app_download_link","sticker_pack_publisher_email","sticker_pack_publisher_website","sticker_pack_privacy_policy_website","sticker_pack_license_agreement_website","whatsapp_will_not_cache_stickers"})assertTrue(column,cursor.getColumnIndex(column)>=0);}
            new PackImporter(actual,t->{}).loose(Collections.singletonList(new PackImporter.Source(clip,"new-video.mp4")),id,"Teste");JSONObject draft=actual.pack(id).getJSONArray("stickers").getJSONObject(3);assertTrue(draft.getBoolean("draft"));
            try(Cursor cursor=context.getContentResolver().query(uri,null,null,null,null)){assertEquals(3,cursor.getCount());}
            try{context.getContentResolver().openInputStream(Uri.parse("content://"+StickerProvider.AUTHORITY+"/stickers_asset/"+id+"/"+draft.getString("image")));fail("Draft thumbnail exposed to WhatsApp");}catch(FileNotFoundException expected){}
            try{context.getContentResolver().openInputStream(Uri.parse("content://"+StickerProvider.AUTHORITY+"/stickers_asset/"+id+"/library.json"));fail();}catch(FileNotFoundException expected){}
        }finally{actual.remove(id);}
    }
}

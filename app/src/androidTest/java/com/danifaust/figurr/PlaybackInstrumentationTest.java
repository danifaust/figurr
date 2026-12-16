package com.danifaust.figurr;

import android.app.Activity;
import android.content.Intent;
import android.test.InstrumentationTestCase;
import android.view.*;
import android.webkit.WebView;
import org.json.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Playback tests use a temporary source and an in-memory UI fixture, never the user's catalog. */
public class PlaybackInstrumentationTest extends InstrumentationTestCase {
    private Activity activity;private WebView web;private File temporarySource;
    private static WebView find(View view){if(view instanceof WebView)return (WebView)view;if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++){WebView w=find(((ViewGroup)view).getChildAt(i));if(w!=null)return w;}return null;}
    private String js(String code)throws Exception{
        CountDownLatch done=new CountDownLatch(1);AtomicReference<String> result=new AtomicReference<>();
        getInstrumentation().runOnMainSync(()->web.evaluateJavascript(code,value->{result.set(value);done.countDown();}));
        assertTrue("WebView callback timeout",done.await(3,TimeUnit.SECONDS));return result.get();
    }
    private void until(String condition,long milliseconds)throws Exception{
        long end=android.os.SystemClock.elapsedRealtime()+milliseconds;
        while(android.os.SystemClock.elapsedRealtime()<end){if("true".equals(js(condition)))return;Thread.sleep(40);}
        fail("Playback condition failed: "+condition+"; "+js("JSON.stringify((()=>{const v=document.getElementById('edit-media');return {time:v?.currentTime,seeking:v?.seeking,paused:v?.paused,ready:v?.readyState,error:v?.error?.message,trace:window.playbackTrace};})())"));
    }
    private static byte[] bytes(InputStream in)throws Exception{ByteArrayOutputStream out=new ByteArrayOutputStream();Rules.copy(in,out,2000000);return out.toByteArray();}
    private void launch()throws Exception{
        activity=getInstrumentation().startActivitySync(new Intent(getInstrumentation().getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
        getInstrumentation().runOnMainSync(()->{web=find(activity.getWindow().getDecorView());activity.setShowWhenLocked(true);activity.setTurnScreenOn(true);activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);});
        until("Boolean(document.getElementById('main').childElementCount && window.ClipPlayback && document.readyState==='complete' && state.operation!==undefined)",10000);
    }
    private void fixture(File input)throws Exception{
        launch();getInstrumentation().runOnMainSync(()->web.getSettings().setMediaPlaybackRequiresUserGesture(false)); // test clicks; production stays true
        PackStore store=PackStore.get(getInstrumentation().getTargetContext());String key=store.keepSource(input,"playback-test.mp4");temporarySource=store.source(key);
        JSONObject info=new MediaEngine(store).inspect(input,"playback-test.mp4"),item=new JSONObject().put("id","playback-item").put("source",key).put("originalName","Test.mp4").put("info",info).put("animated",true).put("draft",true).put("image","unused.png").put("settings",MediaEngine.defaults(info)).put("emojis",new JSONArray().put("🎬"));
        JSONObject pack=new JSONObject().put("id","playback-fixture").put("name","Playback test").put("author","Test").put("version","1").put("animated",true).put("issues",new JSONArray().put("Draft")).put("stickers",new JSONArray().put(item));
        // This pack exists only in JavaScript. Native size analysis would finish by
        // replacing it with the real (empty) catalog, racing slower CI WebViews.
        js("window.post=()=>{};NativeReceive("+new JSONObject().put("type","state").put("packs",new JSONArray().put(pack)).put("busy",false).toString()+");NativeReceive({type:'openEditor',packId:'playback-fixture',stickerId:'playback-item'});document.getElementById('edit-media').volume=0;");
        until("document.getElementById('edit-media').readyState>=2 && !document.getElementById('edit-media').seeking",10000);
    }
    private void moveAndPlay(double start,double duration)throws Exception{
        // Require a real playing event and browser-recorded playback of the cut.
        // Media time can advance before seeked/timeupdate callbacks run on a busy
        // VM; played ranges retain that evidence after the end-of-cut pause.
        js("window.playbackObserved=false;window.playbackStarted=false;window.playbackTrace=[];window.playbackEvents=['seeked','playing','timeupdate','pause','error'];window.observePlayback=e=>{const v=document.getElementById('edit-media');if(playbackTrace.length<32)playbackTrace.push({event:e.type,time:v.currentTime,paused:v.paused,seeking:v.seeking});if(e.type==='playing')window.playbackStarted=true;let covered=false;for(let i=0;i<v.played.length;i++)if(v.played.start(i)<="+(start+.05)+"&&v.played.end(i)>="+(start+.12)+")covered=true;if(covered&&playbackStarted&&!v.error&&!v.seeking&&v.currentTime>"+(start+.12)+"&&v.currentTime<"+(start+duration+.15)+")window.playbackObserved=true;};playbackEvents.forEach(e=>document.getElementById('edit-media').addEventListener(e,observePlayback,true));document.getElementById('edit-duration').value="+duration+";document.getElementById('edit-duration').dispatchEvent(new Event('change'));document.getElementById('trim-start-slider').value="+start+";document.getElementById('trim-start-slider').dispatchEvent(new Event('input'));document.getElementById('clip-play').click();");
        try{until("window.playbackObserved===true",10000);}
        finally{js("playbackEvents.forEach(e=>document.getElementById('edit-media').removeEventListener(e,observePlayback,true));document.getElementById('edit-media').pause()");}
    }
    public void testSystemBackReachesTheWebViewWithoutClosingActivity()throws Exception{
        launch();
        js("window.savedBackHandler=window.AppBack;window.nativeBackEvents=0;window.AppBack=()=>{window.nativeBackEvents++;};true");
        try{
            getInstrumentation().waitForIdleSync();
            try(InputStream command=new android.os.ParcelFileDescriptor.AutoCloseInputStream(getInstrumentation().getUiAutomation().executeShellCommand("input keyevent KEYCODE_BACK"))){while(command.read()!=-1){}}
            until("window.nativeBackEvents===1",5000);
            assertFalse(activity.isFinishing());
        }finally{if(!activity.isFinishing())js("window.AppBack=window.savedBackHandler;delete window.savedBackHandler;true");}
    }
    public void testTwoSeparateSelectionsCanUseTheSamePack()throws Exception{
        launch();
        android.content.Context context=getInstrumentation().getTargetContext();
        android.content.ContentResolver resolver=context.getContentResolver();
        PackStore store=PackStore.get(context);
        String packName="Import regression "+UUID.randomUUID();
        int initial=store.snapshot().getJSONArray("packs").length();
        ArrayList<android.net.Uri> samples=new ArrayList<>();
        try{
            js("document.getElementById('nav-import').click();document.getElementById('nav-import').click()");
            assertEquals(initial,store.snapshot().getJSONArray("packs").length());
            for(int i=0;i<2;i++){
                android.content.ContentValues values=new android.content.ContentValues();
                values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,"figurr-test-"+UUID.randomUUID()+".png");
                values.put(android.provider.MediaStore.Images.Media.MIME_TYPE,"image/png");
                android.net.Uri uri=resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
                assertNotNull(uri);
                samples.add(uri);
                android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(48,48,android.graphics.Bitmap.Config.ARGB_8888);
                try(OutputStream stream=resolver.openOutputStream(uri)){
                    assertNotNull(stream);
                    bitmap.eraseColor(i==0?android.graphics.Color.BLUE:android.graphics.Color.RED);
                    assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream));
                }finally{bitmap.recycle();}
                Intent shared=new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri);
                getInstrumentation().runOnMainSync(()->((MainActivity)activity).onNewIntent(shared));
                until("Boolean(!state.busy&&document.getElementById('destination-static'))",15000);
                assertEquals(initial+i,store.snapshot().getJSONArray("packs").length());
                if(i==0){
                    js("document.getElementById('destination-static').value='new';document.getElementById('destination-static').dispatchEvent(new Event('change'));document.getElementById('destination-name-static').value="+JSONObject.quote(packName)+";document.getElementById('destination-name-static').dispatchEvent(new Event('input'));document.getElementById('confirm-import').click()");
                }else{
                    assertEquals("true",js("current().name==="+JSONObject.quote(packName)+" && document.getElementById('destination-static').value===current().id&&!document.getElementById('confirm-import').disabled"));
                    js("document.getElementById('confirm-import').click()");
                }
                until("Boolean(!state.busy&&!importReview&&current()?.name==="+JSONObject.quote(packName)+"&&current().stickers.length==="+(i+1)+")",15000);
            }
            assertEquals(initial+1,store.snapshot().getJSONArray("packs").length());
            assertEquals("true",js("Boolean(document.querySelector('.status-action[data-action=pack-import]'))"));
        }finally{
            for(android.net.Uri uri:samples)resolver.delete(uri,null,null);
            JSONArray packs=store.snapshot().getJSONArray("packs");
            for(int i=0;i<packs.length();i++){
                JSONObject pack=packs.getJSONObject(i);
                if(packName.equals(pack.getString("name")))store.remove(pack.getString("id"));
            }
            store.prune();
        }
    }
    public void testPlaybackAfterMovingStartAndRapidSeeks()throws Exception{
        File input=new File(getInstrumentation().getTargetContext().getCacheDir(),"playback-synthetic.mp4");
        try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(input)){Rules.copy(in,out,2000000);}
        try{fixture(input);js("window.playbackReadbacks=0;window.detailBeforePlayback=StickerSize.detail;StickerSize.detail=media=>{if(media.tagName==='VIDEO'&&!media.paused)playbackReadbacks++;return detailBeforePlayback(media);}");moveAndPlay(.7,.6);moveAndPlay(.1,.6);moveAndPlay(.9,.6);
            js("document.getElementById('edit-duration').value=.5;document.getElementById('edit-duration').dispatchEvent(new Event('change'));document.getElementById('clip-play').click();");
            until("(()=>{const v=document.getElementById('edit-media');return !v.error&&v.paused&&v.currentTime>=1.39&&v.currentTime<1.65;})()",4000);
            assertEquals("No size-estimation readbacks during playback","0",js("window.playbackReadbacks"));
        }finally{input.delete();}
    }
    /** Explicit opt-in regression with the user's already authorized private cache input. */
    public void exercisePrivateVideo()throws Exception{
        File input=new File(getInstrumentation().getTargetContext().getCacheDir(),"benchmark-input.mp4");assertTrue(input.isFile());fixture(input);
        moveAndPlay(27.4,10);moveAndPlay(3,10);moveAndPlay(30,10);
        js("document.getElementById('edit-duration').value=.5;document.getElementById('edit-duration').dispatchEvent(new Event('change'));document.getElementById('clip-play').click();");
        until("(()=>{const v=document.getElementById('edit-media');return !v.error&&v.paused&&v.currentTime>=30.49&&v.currentTime<30.8;})()",5000);
    }
    /** Explicit opt-in: analyze the current authorized editor without saving its media. */
    public void exerciseCurrentAutomation()throws Exception{
        launch();until("Boolean(editor && document.getElementById('edit-start'))",10000);
        assertEquals("true",js("!document.querySelector('[data-action=refine-size]')&&Boolean(document.querySelector('[data-action=auto-fit]'))"));
        js("document.getElementById('edit-quality').value=81;document.getElementById('edit-quality').dispatchEvent(new Event('input'))");
        until("editor.analysis?.phase==='running'||editor.analysis?.phase==='done'",5000);assertEquals("true",js("!state.busy&&!document.getElementById('edit-fps').disabled"));
        until("editor.analysis?.phase==='done'",30000);assertEquals("true",js("Boolean(editor.probe?.expected>0)"));
        js("document.getElementById('edit-duration').value=.6;editor.updateTrim();document.querySelector('[data-action=auto-fit]').click()");
        until("editor.analysis?.kind==='fit'&&editor.analysis?.phase==='running'",4000);assertEquals("true",js("!state.busy&&!document.getElementById('edit-fps').disabled"));
        until("Boolean(editor.fit&&editor.analysis.phase==='done')",60000);
        assertEquals("true",js("StickerSize.ANIMATED_IMAGE_LIMIT_BYTES==="+Rules.ANIMATED_IMAGE_LIMIT_BYTES+"&&editor.fit.bytes<=StickerSize.ANIMATED_IMAGE_LIMIT_BYTES&&readEditor().start===31.14&&readEditor().duration===.6&&Boolean(document.querySelector('[data-action=preview-fit]'))"));
        js("document.querySelector('[data-action=preview-fit]').click()");until("Boolean(document.querySelector('#preview-canvas')?.width===512&&document.querySelector('#preview-play')&&!document.querySelector('#preview-play').disabled)",5000);
        js("document.querySelector('[data-action=back-fit]').click()");assertEquals("true",js("readEditor().duration===.6&&!editor.fitPreview&&document.querySelector('.editor-content').scrollWidth<=document.querySelector('.editor-content').clientWidth"));
    }
    /** Opt-in bridge test with a temporary real pack; never touches an existing sticker. */
    public void exerciseMetadataSaveWithoutRendering()throws Exception{
        PackStore store=PackStore.get(getInstrumentation().getTargetContext());String packId=null;File input=new File(getInstrumentation().getTargetContext().getCacheDir(),"metadata-bridge.mp4");
        try{try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(input)){Rules.copy(in,out,2000000);}MediaEngine engine=new MediaEngine(store);JSONObject info=engine.inspect(input,"bridge.mp4"),item=new JSONObject().put("id",UUID.randomUUID().toString()).put("source",store.keepSource(input,"bridge.mp4")).put("originalName","bridge.mp4").put("info",info);packId=store.create("Metadata bridge test",true).getString("id");JSONObject saved=engine.convert(packId,item,MediaEngine.defaults(info).put("duration",1.2).put("fps",8).put("imageQuality",35),t->{});store.add(packId,saved);engine.cover(packId,saved);String cover=store.pack(packId).getString("cover");
            launch();until("state.packs.some(p=>p.id==="+JSONObject.quote(packId)+")",10000);
            js("closeModal();selected="+JSONObject.quote(packId)+";page='home';render();openEditor("+JSONObject.quote(saved.getString("id"))+");window.savedMetadataEvent=null;window.savedMetadataOperations=[];window.receiveBeforeMetadata=window.NativeReceive;window.NativeReceive=value=>{const e=typeof value==='string'?JSON.parse(value):value;if(e.type==='conversionDone')window.savedMetadataEvent=e;if(e.type==='state'&&e.busy&&e.operation)window.savedMetadataOperations.push(e.operation);receiveBeforeMetadata(value);};document.getElementById('edit-label').value='Metadata only';document.getElementById('edit-emojis').value='🎵';document.getElementById('save-edit-button').click()");
            until("savedMetadataEvent!==null&&!state.busy",10000);assertEquals("true",js("savedMetadataEvent.imageRendered===false&&savedMetadataEvent.audioEncoded===false&&savedMetadataOperations.length>0&&savedMetadataOperations.every(v=>v==='metadata')&&editor===null"));JSONObject updated=store.sticker(packId,saved.getString("id"));assertEquals("Metadata only",updated.getString("label"));assertEquals(saved.getString("image"),updated.getString("image"));assertEquals(saved.getString("sound"),updated.getString("sound"));assertEquals(cover,store.pack(packId).getString("cover"));
        }finally{input.delete();if(packId!=null){store.remove(packId);store.prune();}}
    }
    public void testSavedPreviewOpensPausedAndUsesAudioClock()throws Exception{
        File image=new File(getInstrumentation().getTargetContext().getCacheDir(),"preview-colors.webp"),sound=new File(getInstrumentation().getTargetContext().getCacheDir(),"preview-tone.opus");PackStore store=PackStore.get(getInstrumentation().getTargetContext());File keptImage=null,keptSound=null;
        try{android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(512,512,android.graphics.Bitmap.Config.ARGB_8888);long handle=NativeMedia.begin(80);try{int[] colors={android.graphics.Color.RED,android.graphics.Color.BLUE,android.graphics.Color.GREEN};for(int i=0;i<3;i++){bitmap.eraseColor(colors[i]);NativeMedia.frame(handle,bitmap,i*1000);}long completed=handle;handle=0;Files.write(image.toPath(),NativeMedia.finish(completed,3000));}finally{bitmap.recycle();if(handle!=0)NativeMedia.abandon(handle);}
            short[] tone=new short[144000];for(int i=0;i<tone.length;i++)tone[i]=(short)(Math.sin(2*Math.PI*440*i/48000)*1000);NativeMedia.opus(tone,24,sound.getPath());String imageKey=store.keepSource(image,"preview.webp"),soundKey=store.keepSource(sound,"preview.opus");keptImage=store.source(imageKey);keptSound=store.source(soundKey);
            launch();getInstrumentation().runOnMainSync(()->web.getSettings().setMediaPlaybackRequiresUserGesture(false));
            js("closeModal();modal('<canvas id=preview-canvas></canvas><audio id=preview-audio preload=metadata src=/source/"+soundKey+"></audio><button id=preview-play data-action=play-sticker-preview></button><output id=preview-status></output>');document.getElementById('preview-audio').volume=0;bindStickerPreview('/source/"+imageKey+"',3)");
            until("document.getElementById('preview-canvas').getContext('2d').getImageData(256,256,1,1).data[0]>180",10000);
            Thread.sleep(250);assertEquals("true",js("document.getElementById('preview-audio').paused&&document.getElementById('preview-audio').currentTime===0&&document.getElementById('preview-canvas').getContext('2d').getImageData(256,256,1,1).data[0]>180"));
            boolean decoderAvailable="true".equals(js("typeof ImageDecoder==='function'"));android.os.Bundle previewResult=new android.os.Bundle();previewResult.putString("preview_mode",decoderAvailable?"ImageDecoder/audio clock":"safe first-frame fallback");getInstrumentation().sendStatus(0,previewResult);
            if(decoderAvailable){
                until("!document.getElementById('preview-play').disabled",3000);
                // Sample the rendered frame when it is drawn, so host polling cannot
                // miss it. Half speed distinguishes audio time from wall-clock time.
                js("(()=>{const audio=document.getElementById('preview-audio'),context=document.getElementById('preview-canvas').getContext('2d'),draw=context.drawImage;audio.playbackRate=.5;window.blueDrawTimes=[];context.drawImage=function(...args){draw.apply(this,args);if(this.getImageData(256,256,1,1).data[2]>180)blueDrawTimes.push(audio.currentTime);};document.getElementById('preview-play').click();})()");
                until("blueDrawTimes.length>0",10000);
                assertEquals("Blue frame follows the slowed audio clock","true",js("blueDrawTimes[0]>=.95&&blueDrawTimes[0]<=2.15"));
                until("document.getElementById('preview-audio').paused&&document.getElementById('preview-canvas').getContext('2d').getImageData(256,256,1,1).data[1]>100",10000);
                js("document.getElementById('preview-play').click()");until("document.getElementById('preview-audio').currentTime<.65&&document.getElementById('preview-canvas').getContext('2d').getImageData(256,256,1,1).data[0]>180",5000);
            }else{until("document.getElementById('preview-status').textContent.includes('WebView')",3000);assertEquals("true",js("document.getElementById('preview-play').disabled"));}
            js("closeModal()");assertEquals("true",js("stickerPreview===null"));
        }finally{image.delete();sound.delete();if(keptImage!=null)keptImage.delete();if(keptSound!=null)keptSound.delete();}
    }
    public void testNoticesReserveSpaceDismissOnTapAndExpire()throws Exception{
        launch();js("NativeReceive({type:'message',message:'Figurinha excluída do pacote.'})");
        assertEquals("true",js("(()=>{const notice=document.getElementById('toast').getBoundingClientRect(),head=document.querySelector('.app-header').getBoundingClientRect();return notice.top>=0&&head.top>=notice.bottom&&!document.getElementById('toast').hidden;})()"));
        js("modal('<button class=button id=notice-control>Ação</button>');window.noticeClicks=0;document.getElementById('notice-control').onclick=()=>window.noticeClicks++");
        assertEquals("true",js("(()=>{const notice=document.getElementById('toast').getBoundingClientRect(),sheet=document.getElementById('sheet').getBoundingClientRect(),b=document.getElementById('notice-control').getBoundingClientRect();return sheet.top>=notice.bottom&&Boolean(document.elementFromPoint(b.left+b.width/2,b.top+b.height/2)?.closest('#notice-control'));})()"));
        js("document.getElementById('notice-control').click();document.getElementById('toast-message').click()");assertEquals("true",js("noticeClicks===1&&document.getElementById('toast').hidden&&document.getElementById('modal').getBoundingClientRect().top===0"));
        js("toast('Segundo aviso');document.getElementById('dismiss-toast').click()");assertEquals("true",js("document.getElementById('toast').hidden"));
        js("toast('Aviso temporário')");until("document.getElementById('toast').hidden",4500);assertEquals("true",js("document.documentElement.scrollWidth<=innerWidth"));
    }
    public void testRenameByTitlePreservesEditorAndSendsMetadataOnly()throws Exception{
        File file=new File(getInstrumentation().getTargetContext().getCacheDir(),"rename-fixture.mp4");try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4")){Files.write(file.toPath(),bytes(in));}
        try{fixture(file);js("window.renameRequests=[];window.post=value=>window.renameRequests.push(value);document.getElementById('edit-zoom').value=1.8;document.querySelector('.sheet-head [data-action=rename-sticker]').click();document.getElementById('sticker-title').value='Cancel';window.AppBack()");
            assertEquals("true",js("editor&&document.getElementById('edit-zoom').value==='1.8'&&!renameContext&&renameRequests.filter(r=>r.action==='renameSticker').length===0"));
            js("document.querySelector('.sheet-head [data-action=rename-sticker]').click();document.getElementById('sticker-title').value='Meu título';document.querySelector('[data-action=save-sticker-title]').click()");
            assertEquals("true",js("renameRequests.filter(r=>r.action==='renameSticker').length===1&&renameRequests.find(r=>r.action==='renameSticker').label==='Meu título'&&renameRequests.every(r=>r.action!=='edit')"));
            js("NativeReceive({type:'stickerRenamed',packId:'playback-fixture',stickerId:'playback-item',label:'Meu título'})");assertEquals("true",js("editor.sticker.label==='Meu título'&&document.getElementById('edit-label').value==='Meu título'&&document.getElementById('edit-zoom').value==='1.8'&&document.getElementById('edit-media').paused"));
        }finally{file.delete();}
    }
    public void testDeleteConfirmationCancelsAndTargetsOnlyChosenSticker()throws Exception{
        File file=new File(getInstrumentation().getTargetContext().getCacheDir(),"deletion-fixture.mp4");try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4")){Files.write(file.toPath(),bytes(in));}
        try{fixture(file);
            js("window.deletionRequests=[];window.post=value=>window.deletionRequests.push(value);closeModal();render()");
            getInstrumentation().runOnMainSync(()->{android.view.ViewGroup.LayoutParams layout=web.getLayoutParams();layout.width=Math.round(320*activity.getResources().getDisplayMetrics().density);web.setLayoutParams(layout);});
            until("window.innerWidth<=321",3000);
            assertEquals("true",js("Array.from(document.querySelectorAll('.sticker-card')).every(c=>c.scrollWidth<=c.clientWidth)&&document.querySelector('.edit-sticker').getBoundingClientRect().right<=document.querySelector('.sticker-actions .icon-button').getBoundingClientRect().left+1"));
            js("document.querySelector('.sticker-actions [data-action=delete-sticker]').click()");
            assertEquals("true",js("Boolean(deletion&&document.querySelector('[data-action=delete-sticker-confirm]'))&&deletionRequests.filter(r=>r.action==='removeSticker').length===0"));
            js("document.querySelector('[data-action=cancel-sticker-deletion]').click()");assertEquals("true",js("document.getElementById('modal').hidden&&current().stickers.length===1"));
            js("openEditor('playback-item');document.getElementById('edit-zoom').value=1.7;document.querySelector('#panel-details [data-action=delete-sticker]').click();window.AppBack()");
            assertEquals("true",js("Boolean(editor&&document.getElementById('edit-zoom').value==='1.7'&&!deletion)"));
            js("document.querySelector('#panel-details [data-action=delete-sticker]').click();selected='another-pack';document.querySelector('[data-action=delete-sticker-confirm]').click()");
            assertEquals("true",js("deletionRequests.filter(r=>r.action==='removeSticker').length===1&&deletionRequests.find(r=>r.action==='removeSticker').packId==='playback-fixture'&&deletionRequests.find(r=>r.action==='removeSticker').stickerId==='playback-item'&&editor===null"));
        }finally{file.delete();}
    }
    public void testRangeResponsePreservesByteOffsetsAndBoundaries()throws Exception{
        File file=new File(getInstrumentation().getTargetContext().getCacheDir(),"range-test.bin");byte[] bytes=new byte[64];for(int i=0;i<bytes.length;i++)bytes[i]=(byte)i;Files.write(file.toPath(),bytes);
        try{
            android.webkit.WebResourceResponse response=MediaResponse.open(file,"video/mp4",Collections.singletonMap("range","bytes=20-29"));assertEquals(206,response.getStatusCode());assertEquals("bytes 20-29/64",response.getResponseHeaders().get("Content-Range"));
            try(InputStream in=response.getData()){assertEquals(30,in.available());assertEquals(20,in.skip(20));assertEquals(10,in.available());assertEquals(3,in.skip(3));assertEquals(23,in.read());byte[] tail=bytes(in);assertEquals(6,tail.length);assertEquals(24,tail[0]);assertEquals(29,tail[5]);assertEquals(-1,in.read());}
            response=MediaResponse.open(file,"video/mp4",Collections.singletonMap("RaNgE","bytes=-4"));assertEquals(206,response.getStatusCode());try(InputStream in=response.getData()){assertEquals(60,in.skip(60));assertEquals(60,in.read());assertEquals(3,bytes(in).length);}
            response=MediaResponse.open(file,"video/mp4",Collections.singletonMap("Range","bytes=64-"));assertEquals(416,response.getStatusCode());assertEquals("bytes */64",response.getResponseHeaders().get("Content-Range"));response.getData().close();
            launch();PackStore store=PackStore.get(getInstrumentation().getTargetContext());String source=store.keepSource(file,"range-test.bin");temporarySource=store.source(source);
            js("window.rangeCheck=null;fetch('/source/"+source+"',{headers:{Range:'bytes=20-29'}}).then(async r=>{const b=new Uint8Array(await r.arrayBuffer());window.rangeCheck={status:r.status,length:b.length,first:b[0],last:b[b.length-1]};}).catch(e=>window.rangeCheck={error:String(e)});");
            until("window.rangeCheck!==null",5000);String result=js("JSON.stringify(window.rangeCheck)");JSONObject check=new JSONObject((String)new JSONTokener(result).nextValue());assertEquals(206,check.getInt("status"));assertEquals(10,check.getInt("length"));assertEquals(20,check.getInt("first"));assertEquals(29,check.getInt("last"));
        }finally{file.delete();}
    }
    @Override public void tearDown()throws Exception{if(activity!=null)getInstrumentation().runOnMainSync(()->activity.finish());if(temporarySource!=null)temporarySource.delete();super.tearDown();}
}

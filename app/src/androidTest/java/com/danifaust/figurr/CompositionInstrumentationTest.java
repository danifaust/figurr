package com.danifaust.figurr;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.os.SystemClock;
import android.test.InstrumentationTestCase;
import android.util.Base64;
import android.view.*;
import android.webkit.WebView;
import org.json.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

public class CompositionInstrumentationTest extends InstrumentationTestCase {
    private static final String TWO_FRAME_GIF="R0lGODlhEAAQAIEAAPggIAAAAAAAAAAAACH/C05FVFNDQVBFMi4wAwEAAAAh+QQADwAAACwAAAAAEAAQAAAIHQABCBxIsKDBgwgTKlzIsKHDhxAjSpxIsaLFgQEBACH5BAEPAAEALAAAAAAQABAAgRwv+AAAAAAAAAAAAAgdAAEIHEiwoMGDCBMqXMiwocOHECNKnEixosWBAQEAOw==";
    private File sandbox;
    private PackStore store;
    private MediaEngine engine;
    private Activity activity;
    private String testPack;
    private Context context;

    @Override protected void setUp()throws Exception{
        super.setUp();context=getInstrumentation().getTargetContext();
        sandbox=new File(context.getCacheDir(),"test-art-"+UUID.randomUUID());
        assertTrue(sandbox.mkdirs());store=new PackStore(sandbox);engine=new MediaEngine(store);
    }
    private JSONObject text()throws Exception{
        return new JSONObject().put("kind","text").put("text","FIGURR").put("x",256).put("y",420)
                .put("size",70).put("angle",0).put("alpha",1).put("color","#ffffff").put("effect","outline").put("font","sans");
    }
    private JSONObject stroke(String kind,int... points)throws Exception{
        JSONArray coordinates=new JSONArray();for(int point:points)coordinates.put(point);
        return new JSONObject().put("kind",kind).put("width",36).put("color","#ff2222").put("effect","solid").put("points",coordinates);
    }
    private JSONObject composition(JSONArray layers,JSONArray strokes)throws Exception{
        return new JSONObject().put("layers",layers).put("strokes",strokes);
    }
    private File baseImage()throws Exception{
        Bitmap bitmap=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.GREEN);
        Paint paint=new Paint();paint.setColor(Color.BLUE);
        new Canvas(bitmap).drawRect(140,100,370,390,paint);
        File png=new File(sandbox,"subject.png");
        try(OutputStream out=new FileOutputStream(png)){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));}
        finally{bitmap.recycle();}
        return png;
    }
    private JSONObject importItem(PackStore library,MediaEngine media,File file)throws Exception{
        return new JSONObject().put("id",UUID.randomUUID().toString()).put("source",library.keepSource(file,file.getName()))
                .put("originalName",file.getName()).put("info",media.inspect(file,file.getName()));
    }
    private Bitmap webp(byte[] encoded,int time)throws Exception{
        Bitmap frame=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);
        frame.copyPixelsFromBuffer(ByteBuffer.wrap(NativeMedia.webpFrame(encoded,time)));
        return frame;
    }

    public void testStaticExportCompositesTextInkEraserAndTransparentBackground()throws Exception{
        String pack=store.create("Static composition",false).getString("id");
        JSONObject item=importItem(store,engine,baseImage());
        JSONObject art=composition(new JSONArray().put(text()),new JSONArray()
                .put(stroke("draw",150,180,360,180)).put(stroke("erase",256,168,256,194)).put(stroke("mask",256,300)));
        art.put("background",new JSONObject().put("color","#00ff00").put("tolerance",35));
        JSONObject settings=MediaEngine.defaults(item.getJSONObject("info")).put("composition",art);
        JSONObject output=engine.convert(pack,item,settings,ignored->{});store.add(pack,output);
        Bitmap b=webp(Files.readAllBytes(store.asset(pack,output.getString("image")).toPath()),0);
        try{
            assertEquals(0,Color.alpha(b.getPixel(30,30)));
            assertEquals(0,Color.alpha(b.getPixel(256,300)));
            int drawn=b.getPixel(320,180),erased=b.getPixel(256,180);
            assertTrue(Color.red(drawn)>170&&Color.blue(drawn)<100);
            assertTrue(Color.blue(erased)>170&&Color.red(erased)<100);
            int whites=0;
            for(int y=390;y<460;y++)for(int x=40;x<470;x++){
                int p=b.getPixel(x,y);if(Color.alpha(p)>220&&Color.red(p)>200&&Color.blue(p)>200)whites++;
            }
            assertTrue("Text should remain visible outside the subject",whites>250);
            assertTrue(output.getLong("imageBytes")<=Rules.imageLimitBytes(false));
        }finally{b.recycle();}
    }

    public void testAnimatedGifIsEncodedAcrossFramesAndStaysAvailableForEditing()throws Exception{
        File video=new File(sandbox,"mock.mp4"),gif=new File(sandbox,"stamp.gif");
        try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(video)){
            Rules.copy(in,out,2_000_000);
        }
        Files.write(gif.toPath(),Base64.decode(TWO_FRAME_GIF,Base64.DEFAULT));
        Composition.inspectStamp(store,gif,gif.getName());
        String stamp=store.stageStamp(gif,gif.getName()),pack=store.create("Animated composition",true).getString("id");
        JSONObject item=importItem(store,engine,video);
        JSONObject options=MediaEngine.defaults(item.getJSONObject("info")).put("start",.1).put("duration",.8).put("fps",10);
        JSONObject previous=engine.convert(pack,item,options,ignored->{});store.add(pack,previous);
        JSONObject layer=new JSONObject().put("kind","stamp").put("asset",stamp).put("x",260).put("y",260)
                .put("size",120).put("angle",0).put("alpha",1);
        options.put("composition",composition(new JSONArray().put(layer),new JSONArray()));
        assertFalse(MediaPlan.sameImage(previous,item,options));assertTrue(MediaPlan.sameAudio(previous,item,options));
        JSONObject probe=engine.probeSize(item,options,ignored->{});
        JSONObject output=engine.convert(pack,item,options,previous,ignored->{});
        assertTrue(probe.getBoolean("exact"));assertEquals(output.getLong("imageBytes"),probe.getLong("expected"));
        assertEquals(previous.getString("sound"),output.getString("sound"));
        store.keepStamps(options);store.replace(pack,output);
        byte[] bytes=Files.readAllBytes(store.asset(pack,output.getString("image")).toPath());
        Bitmap first=webp(bytes,0),later=webp(bytes,210);
        try{
            assertTrue(Color.red(first.getPixel(260,260))>180);
            assertTrue(Color.blue(later.getPixel(260,260))>180);
        }finally{first.recycle();later.recycle();}
        // The GIF starts at its own zero when the layer becomes visible.
        layer.put("timing",new JSONObject().put("from",200).put("to",500));
        JSONObject timed=engine.convert(pack,item,options,output,ignored->{});
        store.replace(pack,timed);
        byte[] timedBytes=Files.readAllBytes(store.asset(pack,timed.getString("image")).toPath());
        Bitmap before=webp(timedBytes,100),entry=webp(timedBytes,200),during=webp(timedBytes,400),after=webp(timedBytes,500);
        try{
            assertFalse(redStamp(before.getPixel(260,260)));
            assertTrue(redStamp(entry.getPixel(260,260)));
            assertTrue(Color.blue(during.getPixel(260,260))>180&&Color.red(during.getPixel(260,260))<90);
            assertFalse(redStamp(after.getPixel(260,260)));
            assertEquals(output.getString("sound"),timed.getString("sound"));
        }finally{before.recycle();entry.recycle();during.recycle();after.recycle();}
        store.discardStamp(stamp);store.prune();
        assertTrue(store.source(stamp).exists());
        assertEquals(stamp,store.sticker(pack,timed.getString("id")).getJSONObject("settings").getJSONObject("composition").getJSONArray("layers").getJSONObject(0).getString("asset"));
        store.remove(pack);store.prune();assertFalse(store.source(stamp).exists());
    }

    private static boolean redStamp(int p){return Color.red(p)>180&&Color.green(p)<80&&Color.blue(p)<80;}

    public void testGuidedCutoutAndOutlineOnSeveralBackgroundColors()throws Exception{
        String pack=store.create("Guided mask",false).getString("id");
        Bitmap source=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(source);Paint p=new Paint();
        source.eraseColor(Color.BLUE);
        p.setColor(Color.MAGENTA);c.drawRect(256,0,512,512,p);
        p.setColor(Color.GREEN);c.drawRect(0,380,512,512,p);
        p.setColor(Color.YELLOW);c.drawRect(140,110,360,355,p);
        File file=new File(sandbox,"multicolor.png");
        try(OutputStream out=new FileOutputStream(file)){assertTrue(source.compress(Bitmap.CompressFormat.PNG,100,out));}
        finally{source.recycle();}
        JSONObject item=importItem(store,engine,file);
        JSONArray marks=new JSONArray().put(mark("keep",200,180,315,290))
                .put(mark("remove",50,70,50,330)).put(mark("remove",465,70,465,330))
                .put(mark("remove",70,460,460,460));
        JSONObject art=composition(new JSONArray(),new JSONArray())
                .put("cutout",new JSONObject().put("referenceMs",0).put("marks",marks))
                .put("outline",new JSONObject().put("width",12).put("color","#ffffff"));
        JSONObject options=MediaEngine.defaults(item.getJSONObject("info")).put("composition",art);
        byte[] preview=engine.artPreview(item,options,0);
        Bitmap draft=BitmapFactory.decodeByteArray(preview,0,preview.length);
        JSONObject output=engine.convert(pack,item,options,ignored->{});store.add(pack,output);
        Bitmap finalImage=webp(Files.readAllBytes(store.asset(pack,output.getString("image")).toPath()),0);
        try{for(Bitmap bitmap:new Bitmap[]{draft,finalImage}){
            assertEquals(0,Color.alpha(bitmap.getPixel(44,100)));
            assertEquals(0,Color.alpha(bitmap.getPixel(465,260)));
            assertEquals(0,Color.alpha(bitmap.getPixel(100,455)));
            int subject=bitmap.getPixel(258,220),border=bitmap.getPixel(131,230);
            assertTrue(Color.alpha(subject)>240&&Color.red(subject)>200&&Color.green(subject)>200&&Color.blue(subject)<80);
            assertTrue("Expected opaque white outline outside the subject, got "+Integer.toHexString(border),
                       Color.alpha(border)>180&&Color.red(border)>210&&Color.blue(border)>190);
        }}finally{draft.recycle();finalImage.recycle();}
    }
    private static JSONObject mark(String kind,int... points)throws Exception{
        JSONArray coords=new JSONArray();for(int point:points)coords.put(point);
        return new JSONObject().put("kind",kind).put("points",coords);
    }

    public void testCutoutFollowsAColoredSubjectAcrossAnimatedFrames()throws Exception{
        File animation=new File(sandbox,"moving.webp");
        long encoder=NativeMedia.begin(75);
        try{
            for(int x:new int[]{125,280}){
                Bitmap b=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);
                b.eraseColor(Color.BLUE);
                Canvas c=new Canvas(b);Paint p=new Paint();
                p.setColor(Color.MAGENTA);c.drawRect(256,0,512,512,p);
                p.setColor(Color.YELLOW);c.drawRect(x,120,x+115,360,p);
                try{NativeMedia.frame(encoder,b,x==125?0:300);}finally{b.recycle();}
            }
            long finished=encoder;encoder=0;
            Files.write(animation.toPath(),NativeMedia.finish(finished,600));
        }finally{if(encoder!=0)NativeMedia.abandon(encoder);}
        String pack=store.create("Moving guided mask",true).getString("id");
        JSONObject item=importItem(store,engine,animation);
        JSONArray marks=new JSONArray().put(mark("keep",160,150,205,320))
                .put(mark("remove",55,60,55,430)).put(mark("remove",465,60,465,430));
        JSONObject art=composition(new JSONArray(),new JSONArray())
                .put("cutout",new JSONObject().put("referenceMs",0).put("marks",marks));
        JSONObject options=MediaEngine.defaults(item.getJSONObject("info")).put("fps",10).put("composition",art);
        JSONObject probe=engine.probeSize(item,options,ignored->{});
        JSONObject saved=engine.convert(pack,item,options,ignored->{});store.add(pack,saved);
        assertTrue(probe.getBoolean("exact"));assertEquals(saved.getLong("imageBytes"),probe.getLong("expected"));
        byte[] bytes=Files.readAllBytes(store.asset(pack,saved.getString("image")).toPath());
        Bitmap first=webp(bytes,0),second=webp(bytes,400);
        try{
            assertTrue(Color.alpha(first.getPixel(185,220))>240);
            assertEquals(0,Color.alpha(first.getPixel(340,220)));
            assertEquals(0,Color.alpha(second.getPixel(185,220)));
            assertTrue(Color.alpha(second.getPixel(340,220))>240);
        }finally{first.recycle();second.recycle();}
    }

    public void testWebViewGuidesAndOutlineProduceAPreview()throws Exception{
        PackStore library=PackStore.get(context);MediaEngine media=new MediaEngine(library);
        testPack=library.create("Guided bridge",false).getString("id");
        JSONObject item=importItem(library,media,baseImage());
        JSONObject sticker=media.convert(testPack,item,MediaEngine.defaults(item.getJSONObject("info")),ignored->{});
        library.add(testPack,sticker);
        activity=getInstrumentation().startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
        String pack=JSONObject.quote(testPack),id=JSONObject.quote(sticker.getString("id"));
        waitForJs("typeof bindArtEditor==='function' && state.packs.some(p=>p.id==="+pack+")");
        js("selected="+pack+";openEditor("+id+");$('tab-art').click()");
        waitForJs("$('edit-media').naturalWidth>0 && $('art-canvas').getContext('2d').getImageData(16,16,1,1).data[1]>170");
        String gestures="(()=>{const click=k=>document.querySelector('[data-art='+k+']').click();click('tool-background');"
                +"const c=$('art-canvas'),r=c.getBoundingClientRect();c.setPointerCapture=()=>{};"
                +"const tap=(x,y)=>{for(const type of ['pointerdown','pointerup'])c.dispatchEvent(new PointerEvent(type,{pointerId:2,clientX:r.left+r.width*x/512,clientY:r.top+r.height*y/512,button:0}));};"
                +"click('guide-keep');tap(255,220);click('guide-remove');tap(60,120);"
                +"click('view-cutout');click('toggle-outline');return artData().cutout.marks.length===2&&artData().outline.width===10;})()";
        assertEquals("true",js(gestures));
        waitForJs("(()=>{const c=$('art-canvas').getContext('2d');return $('art-frame-status').hidden&&c.getImageData(30,30,1,1).data[3]===0&&c.getImageData(256,240,1,1).data[2]>170;})()");
        js("$('save-edit-button').click()");
        waitForJs("!state.busy && !editor");
        assertTrue(library.sticker(testPack,sticker.getString("id")).getJSONObject("settings").getJSONObject("composition").has("outline"));
    }

    public void testWebViewToolsUndoAndSaveThroughRealBridge()throws Exception{
        PackStore library=PackStore.get(context);MediaEngine media=new MediaEngine(library);
        testPack=library.create("Canvas bridge",false).getString("id");
        JSONObject item=importItem(library,media,baseImage());
        JSONObject sticker=media.convert(testPack,item,MediaEngine.defaults(item.getJSONObject("info")),ignored->{});
        library.add(testPack,sticker);
        activity=getInstrumentation().startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
        String select=JSONObject.quote(testPack),id=JSONObject.quote(sticker.getString("id"));
        waitForJs("typeof bindArtEditor==='function' && state.packs.some(p=>p.id==="+select+")");
        assertEquals("true",js("(()=>{selected="+select+";openEditor("+id+");const zoom=$('edit-zoom');zoom.value='1.4';zoom.dispatchEvent(new Event('change'));$('undo-image').click();$('tab-art').click();return !$('panel-art').hidden&&Number(zoom.value)===1;})()"));
        waitForJs("$('edit-media').naturalWidth>0 && $('art-canvas').getContext('2d').getImageData(16,16,1,1).data[1]>170");
        assertEquals("true",js("(()=>{const click=k=>document.querySelector('[data-art='+k+']').click();click('tool-text');let c=$('art-canvas');const p=(name,x,y)=>{const r=c.getBoundingClientRect();c.dispatchEvent(new PointerEvent(name,{pointerId:7,clientX:r.left+r.width*x/512,clientY:r.top+r.height*y/512,button:0}));};c.setPointerCapture=()=>{};p('pointerdown',180,245);$('art-inline-text').value='Teste de camada';$('art-inline').dispatchEvent(new Event('submit',{cancelable:true}));click('tool-brush');p('pointerdown',50,70);p('pointermove',190,80);p('pointerup',190,80);click('undo');if(artData().strokes.length)return false;click('redo');return artData().strokes.length===1 && artData().layers[0].text==='Teste de camada';})()"));
        assertEquals("true",js("(()=>{document.querySelector('[data-art=tool-stamp]').click();document.querySelector('[data-art=library]').click();const stamp=[...document.querySelectorAll('[data-art=use-sticker]')].find(button=>button.dataset.pack==="+select+");if(!stamp)return false;stamp.click();return true;})()"));
        waitForJs("!state.busy && artData().layers.some(l=>l.kind==='stamp')");
        js("$('save-edit-button').click()");
        waitForJs("!state.busy && !editor");
        JSONObject saved=library.sticker(testPack,sticker.getString("id"));
        JSONObject art=saved.getJSONObject("settings").getJSONObject("composition");
        assertEquals("Teste de camada",art.getJSONArray("layers").getJSONObject(0).getString("text"));
        assertEquals(180,art.getJSONArray("layers").getJSONObject(0).getInt("x"));
        assertEquals(2,art.getJSONArray("layers").length());
        assertEquals(1,art.getJSONArray("strokes").length());
        assertTrue(library.source(art.getJSONArray("layers").getJSONObject(1).getString("asset")).isFile());
    }
    public void testQuickVideoAndSystemThemeThroughWebView()throws Exception{
        PackStore library=PackStore.get(context);MediaEngine media=new MediaEngine(library);
        testPack=library.create("Quick video",true).getString("id");
        File video=new File(sandbox,"demo.mp4");
        try(InputStream in=getInstrumentation().getContext().getAssets().open("synthetic.mp4");OutputStream out=new FileOutputStream(video)){
            Rules.copy(in,out,2_000_000);
        }
        JSONObject item=importItem(library,media,video);
        item.put("settings",MediaEngine.defaults(item.getJSONObject("info")));
        JSONObject draft=media.prepareVideo(testPack,item,ignored->{});library.add(testPack,draft);
        activity=getInstrumentation().startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
        String pack=JSONObject.quote(testPack),id=JSONObject.quote(draft.getString("id"));
        waitForJs("typeof applyQuickEditor==='function' && state.packs.some(p=>p.id==="+pack+")");
        js("$('nav-about').click();");
        waitForJs("Boolean($('app-theme'))");
        String previous=new JSONArray("["+js("$('app-theme').value")+"]").getString(0);
        assertSystemBarIcons(JSONObject.quote("dark").equals(js("document.documentElement.dataset.theme")));
        try{
            for(String theme:new String[]{"dark","light","system"}){
                js("post({action:'setTheme',theme:'"+theme+"'})");
                waitForJs("window.FigurrThemeChoice==='"+theme+"'");
                if(!theme.equals("system")){
                    assertEquals(JSONObject.quote(theme),js("document.documentElement.dataset.theme"));
                    assertSystemBarIcons(theme.equals("dark"));
                }
                if(theme.equals("dark")){
                    assertContrast("#app-theme","color","#app-theme","backgroundColor",4.5);
                    assertContrast("#app-theme","borderTopColor","#app-theme","backgroundColor",3);
                    js("$('nav-home').click()");
                    waitForJs("Boolean(document.querySelector('.hero .button'))");
                    assertContrast(".hero .button","color",".hero .button","backgroundColor",4.5);
                    assertContrast(".hero .eyebrow","color",".hero","backgroundColor",4.5);
                    assertContrast(".bottom-nav button","color",".bottom-nav","backgroundColor",4.5);
                    js("$('nav-about').click()");
                }
            }
            String expected=(context.getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                    ==android.content.res.Configuration.UI_MODE_NIGHT_YES?"dark":"light";
            assertEquals(JSONObject.quote(expected),js("document.documentElement.dataset.theme"));
            assertSystemBarIcons(expected.equals("dark"));
        }finally{
            js("post({action:'setTheme',theme:"+JSONObject.quote(previous)+"})");
            waitForJs("window.FigurrThemeChoice==="+JSONObject.quote(previous));
        }
        js("selected="+pack+";openEditor("+id+");");
        waitForJs("editor.quick&&$('panel-image').dataset.quick==='true'&&!$('quick-import-actions').hidden");
        js("$('tab-art').click()");
        waitForJs("Boolean($('art-play'))&&!$('panel-art').hidden&&getComputedStyle(document.querySelector('.editor-content')).overflowY==='hidden'");
        waitForJs("$('edit-media').readyState>=2&&!$('edit-media').seeking");
        js("window.artPlaybackStarted=false;$('edit-media').addEventListener('playing',()=>{window.artPlaybackStarted=true;});const v=$('edit-media'),play=v.play.bind(v);v.play=()=>play().catch(error=>{window.artPlaybackError=error.name+' '+error.message;throw error;});");
        tapInWebView("art-play");
        waitForJs("window.artPlaybackStarted&&$('edit-media').played.length>0&&Number($('art-scrub').value)>.03");
        js("closeModal();openEditor("+id+");$('save-edit-button').click()");
        waitForJs("!state.busy&&!editor");
        JSONObject saved=library.sticker(testPack,draft.getString("id"));
        assertFalse(saved.optBoolean("draft"));
        assertTrue(saved.getLong("imageBytes")<=Rules.ANIMATED_IMAGE_LIMIT_BYTES);
        assertTrue(saved.getLong("soundBytes")>0);
    }
    private void assertSystemBarIcons(boolean dark){
        boolean insets=android.os.Build.VERSION.SDK_INT>=35;
        int mask=insets?WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                :View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        int[] appearance={-1};
        getInstrumentation().runOnMainSync(()->{
            View decor=activity.getWindow().getDecorView();
            if(insets){
                WindowInsetsController controller=decor.getWindowInsetsController();
                if(controller!=null)appearance[0]=controller.getSystemBarsAppearance();
            }else appearance[0]=decor.getSystemUiVisibility();
        });
        assertTrue(appearance[0]>=0);
        assertEquals(dark?0:mask,appearance[0]&mask);
    }
    private void assertContrast(String front,String frontProperty,String back,String backProperty,double minimum)throws Exception{
        String measured=js("(()=>{const color=(selector,property)=>getComputedStyle(document.querySelector(selector))[property];"
                +"const linear=value=>value<=.04045?value/12.92:Math.pow((value+.055)/1.055,2.4);"
                +"const luminance=value=>value.match(/[0-9.]+/g).slice(0,3).map(n=>linear(Number(n)/255)).reduce((sum,n,i)=>sum+n*[.2126,.7152,.0722][i],0);"
                +"const a=luminance(color("+JSONObject.quote(front)+","+JSONObject.quote(frontProperty)+"));"
                +"const b=luminance(color("+JSONObject.quote(back)+","+JSONObject.quote(backProperty)+"));"
                +"return (Math.max(a,b)+.05)/(Math.min(a,b)+.05);})()");
        assertTrue("Contrast for "+front+" and "+back+": "+measured,Double.parseDouble(measured)>=minimum);
    }
    private void tapInWebView(String button)throws Exception{
        JSONArray point=new JSONArray(js("(()=>{const r=$('"+button+"').getBoundingClientRect();return [(r.left+r.width/2)*devicePixelRatio,(r.top+r.height/2)*devicePixelRatio];})()"));
        int[] location=new int[2];
        getInstrumentation().runOnMainSync(()->findWeb(activity.getWindow().getDecorView()).getLocationOnScreen(location));
        float x=location[0]+(float)point.getDouble(0),y=location[1]+(float)point.getDouble(1);
        long now=SystemClock.uptimeMillis();
        for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
            MotionEvent event=MotionEvent.obtain(now,SystemClock.uptimeMillis(),action,x,y,0);
            try{getInstrumentation().sendPointerSync(event);}finally{event.recycle();}
        }
    }
    private void waitForJs(String expression)throws Exception{
        long deadline=SystemClock.uptimeMillis()+20000;
        do{if("true".equals(js(expression)))return;Thread.sleep(60);}while(SystemClock.uptimeMillis()<deadline);
        fail("WebView did not reach "+expression+" | "+js("JSON.stringify([document.getElementById('toast-message')?.textContent,window.artPlaybackError,$('edit-media')?.error?.message,$('edit-media')?.readyState])"));
    }
    private String js(String expression)throws Exception{
        CountDownLatch done=new CountDownLatch(1);AtomicReference<String> response=new AtomicReference<>();
        getInstrumentation().runOnMainSync(()->findWeb(activity.getWindow().getDecorView()).evaluateJavascript(expression,value->{response.set(value);done.countDown();}));
        assertTrue("WebView response timed out: "+expression,done.await(10,TimeUnit.SECONDS));return response.get();
    }
    private static WebView findWeb(View view){
        if(view instanceof WebView)return (WebView)view;
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){WebView found=findWeb(group.getChildAt(i));if(found!=null)return found;}
        }
        return null;
    }
    private static void clean(File dir){File[] files=dir.listFiles();if(files!=null)for(File file:files)clean(file);dir.delete();}
    @Override protected void tearDown()throws Exception{
        if(activity!=null)getInstrumentation().runOnMainSync(()->activity.finish());
        if(testPack!=null){PackStore library=PackStore.get(context);library.remove(testPack);library.prune();}
        clean(sandbox);super.tearDown();
    }
}

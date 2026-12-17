package com.danifaust.figurr;

import android.app.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Insets;
import android.os.Build;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.*;
import android.webkit.*;
import android.widget.FrameLayout;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private static final String HOST="appassets.androidplatform.net";
    private static final int PICK=100,EXPORT=101,ADD=102,MICROPHONE=103;
    private WebView web;
    private FrameLayout safeArea;
    private volatile String themeChoice="system",themeMode="light";
    private VoiceRecorder voice;
    private String voiceToken="",voiceDraft="";
    private boolean visible=false;
    private PackStore store;
    private SizeHistory sizeHistory;private FitCache fitCache;
    private volatile boolean analyzing=false,analysisCancelled=false;
    private volatile String analysisToken="";
    private JSONObject convertingSettings;
    private String convertingSource="";
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private volatile String artPreviewToken="";
    private volatile ArtPreview artPreview;
    private static final class ArtPreview {
        final String token;final byte[] png;
        ArtPreview(String token,byte[] png){this.token=token;this.png=png;}
    }
    private volatile boolean busy=false,converting=false,cancelRequested=false;
    private JSONObject openAfterJob;
    private String convertingPack="",convertingSticker="";
    private boolean ready=false;
    private volatile String progress="",operation="";private boolean imageRendered=false,audioEncoded=false;
    private String pickMode="",targetPack="",targetSticker="",exportId="";
    private boolean pickerOpen;
    private final Map<String,PackImporter.Source> pending=new ConcurrentHashMap<>();
    private ImportBatch importBatch;

    private static final class ImportBatch {
        final String id=UUID.randomUUID().toString();
        final PackImporter.Selection selection;
        final List<String> thumbnails=new ArrayList<>();
        ImportBatch(PackImporter.Selection selection){this.selection=selection;}
    }

    @Override public void onCreate(Bundle state){
        super.onCreate(state);UiText.configure(this);
        themeChoice=getPreferences(MODE_PRIVATE).getString("appearance","system");
        if(state!=null){
            pickMode=state.getString("pickMode","");
            targetPack=state.getString("targetPack","");
            targetSticker=state.getString("targetSticker","");
            pickerOpen=state.getBoolean("pickerOpen");
        }
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::navigateBack);
        try{store=PackStore.get(this);}catch(Exception e){new AlertDialog.Builder(this).setMessage(UiText.t("Não foi possível abrir a biblioteca local.")).setPositiveButton(UiText.t("Fechar"),(d,w)->finish()).show();return;}
        try{fitCache=new FitCache(getCacheDir());}catch(IOException failure){message(failure.getMessage());finish();return;}
        sizeHistory=new SizeHistory(getSharedPreferences("size-estimates",MODE_PRIVATE));
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        safeArea=new FrameLayout(this);
        web=new WebView(this);
        safeArea.addView(web,new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.MATCH_PARENT));
        // Padding on WebView itself does not move the HTML viewport (or fixed UI).
        // Resize its native parent, then zero handled insets to avoid double spacing.
        safeArea.setOnApplyWindowInsetsListener((view,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                int types=WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime();
                Insets safe=insets.getInsets(types);view.setPadding(safe.left,safe.top,safe.right,safe.bottom);
                return new WindowInsets.Builder(insets).setInsets(types,Insets.NONE).build();
            }
            int left=insets.getSystemWindowInsetLeft(),top=insets.getSystemWindowInsetTop(),right=insets.getSystemWindowInsetRight(),bottom=insets.getSystemWindowInsetBottom();
            DisplayCutout cutout=insets.getDisplayCutout();if(cutout!=null){left=Math.max(left,cutout.getSafeInsetLeft());top=Math.max(top,cutout.getSafeInsetTop());right=Math.max(right,cutout.getSafeInsetRight());bottom=Math.max(bottom,cutout.getSafeInsetBottom());}
            view.setPadding(left,top,right,bottom);
            return insets.consumeSystemWindowInsets().consumeDisplayCutout();
        });
        setContentView(safeArea);safeArea.requestApplyInsets();
        updateAppearance(getResources().getConfiguration());
        voice=new VoiceRecorder(this);
        WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setSupportZoom(false);settings.setBuiltInZoomControls(false);settings.setDisplayZoomControls(false);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setDomStorageEnabled(false);settings.setMediaPlaybackRequiresUserGesture(true);
        CookieManager.getInstance().setAcceptCookie(false);
        web.addJavascriptInterface(new Bridge(),"Android");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return !HOST.equals(request.getUrl().getHost());}
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request){return resource(request);}
            @Override public void onPageFinished(WebView view,String url){ready=true;sendState(null);handleIncoming(getIntent());setIntent(new Intent());restoreEditorOnce();}
        });
        web.loadUrl("https://"+HOST+"/");
    }
    private void updateAppearance(Configuration configuration){
        boolean dark=themeChoice.equals("dark")||themeChoice.equals("system")
                &&(configuration.uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        themeMode=dark?"dark":"light";
        int color=dark?0xff171120:getColor(R.color.figurr_background);
        getWindow().setStatusBarColor(color);
        getWindow().setNavigationBarColor(color);
        if(safeArea!=null)safeArea.setBackgroundColor(color);
        if(web!=null)web.setBackgroundColor(color);
        updateSystemBarIcons();
        if(ready&&web!=null)web.evaluateJavascript("window.SetAppTheme("+JSONObject.quote(themeMode)+","+JSONObject.quote(themeChoice)+")",null);
    }
    private void updateSystemBarIcons(){
        boolean dark=themeMode.equals("dark");
        View decor=getWindow().getDecorView();
        // On Android 11–14, the attached window still uses the decor appearance flags.
        if(Build.VERSION.SDK_INT>=35){
            WindowInsetsController controller=decor.getWindowInsetsController();
            int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if(controller!=null)controller.setSystemBarsAppearance(dark?0:mask,mask);
        }else{
            int mask=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            decor.setSystemUiVisibility(dark?decor.getSystemUiVisibility()&~mask:decor.getSystemUiVisibility()|mask);
        }
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        if(hasFocus)updateSystemBarIcons();
    }
    @Override public void onConfigurationChanged(Configuration configuration){
        super.onConfigurationChanged(configuration);updateAppearance(configuration);
    }
    private final class Bridge {
        @JavascriptInterface public void post(String value){if(value==null||value.length()>65536)return;runOnUiThread(()->{try{action(new JSONObject(value));}catch(Exception e){message(e.getMessage());}});}
    }
    private void emit(String type,JSONObject payload){runOnUiThread(()->{if(!ready||web==null)return;try{payload.put("type",type);web.evaluateJavascript("window.NativeReceive("+JSONObject.quote(payload.toString())+")",null);}catch(Exception ignored){}});}
    private void message(String text){try{emit("message",new JSONObject().put("message",text==null?UiText.t("Não foi possível concluir a operação."):text));}catch(Exception ignored){}}
    // Local maintenance recovery for an unsaved editor across a development APK update.
    // Private cache only, no intent/URL endpoint; consume once and never convert/save.
    private void restoreEditorOnce(){
        if((getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)==0)return;
        File file=new File(getCacheDir(),"editor-recovery-private.json");if(!file.isFile())return;
        try{
            if(file.length()>32768)throw new IOException();
            JSONObject data=new JSONObject(new String(java.nio.file.Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8));
            if(data.optString("kind").equals("view")){String selected=data.optString("selected"),preview=data.optString("previewId");if(!selected.isEmpty())store.pack(selected);if(!preview.isEmpty())store.sticker(selected,preview);file.delete();emit("restoreView",data);return;}
            MediaEngine.checkSettings(data.getJSONObject("settings"));if(!data.isNull("pendingSound"))throw new IOException();
            store.sticker(data.getString("packId"),data.getString("stickerId"));file.delete();emit("restoreEditor",data);
        }catch(Exception invalid){file.delete();}
    }
    private void sendState(String selected){try{JSONObject data=store.snapshot();JSONArray packs=data.getJSONArray("packs");for(int p=0;p<packs.length();p++){JSONArray items=packs.getJSONObject(p).getJSONArray("stickers");for(int i=0;i<items.length();i++){JSONObject item=items.getJSONObject(i);item.put("sizeSamples",sizeHistory.get(item.optString("source"))).put("sizeProbes",sizeHistory.probes(item.optString("source")));}}data.put("busy",busy).put("operation",operation).put("converting",converting).put("progress",progress);if(selected!=null)data.put("selected",selected);data.put("recentImport",recentImport());emit("state",data);}catch(Exception e){message(UiText.t("Não foi possível atualizar a biblioteca."));}}
    private JSONObject recentImport()throws JSONException{
        SharedPreferences prefs=getSharedPreferences("import-destinations",MODE_PRIVATE);
        return new JSONObject().put("static",prefs.getString("static","")).put("animated",prefs.getString("animated",""));
    }
    private interface Job {String run()throws Exception;}
    private void job(Job work){
        if(busy){message(UiText.t("Aguarde a operação atual."));return;}busy=true;analysisCancelled=true;web.setKeepScreenOn(true);cancelRequested=false;openAfterJob=null;progress=UiText.t("Preparando…");sendState(null);
        worker.execute(()->{String selected=null;JSONObject saved=null;
            try{saved=store.checkpoint();selected=work.run();}
            catch(Exception e){
                if(saved!=null)try{store.restore(saved);}catch(Exception restore){message(UiText.t("Não foi possível restaurar a biblioteca após a falha."));}
                if(converting&&e instanceof MediaEngine.TooLargeException){MediaEngine.TooLargeException large=(MediaEngine.TooLargeException)e;if(convertingSettings!=null)sizeHistory.record(convertingSource,convertingSettings,large.bytes);try{emit("conversionTooLarge",new JSONObject().put("packId",convertingPack).put("stickerId",convertingSticker).put("bytes",large.bytes).put("limit",large.limit).put("fps",large.fps).put("quality",large.quality));}catch(Exception ignored){}}
                else message(e.getMessage());
            }finally{try{store.prune();}catch(Exception ignored){}converting=false;convertingSettings=null;convertingSource="";cancelRequested=false;busy=false;runOnUiThread(()->{if(web!=null)web.setKeepScreenOn(busy||analyzing);});progress="";operation="";imageRendered=audioEncoded=false;sendState(selected);if(openAfterJob!=null)emit("openEditor",openAfterJob);openAfterJob=null;}
        });
    }
    private final MediaEngine.Progress conversionProgress=new MediaEngine.Progress(){
        public void planned(boolean image,boolean audio){imageRendered=image;audioEncoded=audio;converting=image||audio;operation=image?"image":audio?"audio":"metadata";sendState(null);}
        public void update(String text){progress(text);}
        public void checkCancelled()throws IOException{if(cancelRequested)throw new InterruptedIOException(UiText.t("Conversão cancelada. O vídeo continua disponível para editar."));}
    };
    private void progress(String value){progress=value;sendState(null);}
    private void action(JSONObject a)throws Exception{
        String type=a.getString("action");
        if(type.equals("openPrivacyPolicy")){
            String language=UiText.language();
            String path=language.equals("pt")?"":language+"/";
            Uri policy=Uri.parse("https://danifaust.github.io/figurr/"+path);
            try{startActivity(new Intent(Intent.ACTION_VIEW,policy).addCategory(Intent.CATEGORY_BROWSABLE));}
            catch(ActivityNotFoundException failure){message(UiText.t("Não foi possível abrir a política de privacidade."));}
            return;
        }
        if(type.equals("setTheme")){
            String requested=a.getString("theme");
            if(Arrays.asList("system","light","dark").contains(requested)){
                themeChoice=requested;
                getPreferences(MODE_PRIVATE).edit().putString("appearance",themeChoice).apply();
                updateAppearance(getResources().getConfiguration());
            }
            return;
        }
        if(type.equals("setLanguage")){if(busy||voice!=null&&voice.isRecording()){message(UiText.t("Aguarde a operação atual."));return;}UiText.choose(this,a.getString("language"),true);web.evaluateJavascript("window.SetAppLanguage("+JSONObject.quote(UiText.language())+","+JSONObject.quote(UiText.choice())+")",null);sendState(null);return;}
        if(type.equals("init")){sendState(null);return;}
        if(type.equals("artPreview")){requestArtPreview(a);return;}
        if(type.equals("cancelArtPreview")){artPreviewToken="";artPreview=null;return;}
        if(type.equals("cancelSizeAnalysis")){if(a.optString("token").equals(analysisToken))analysisCancelled=true;return;}
        if(type.equals("cancelConversion")){if(busy&&converting){cancelRequested=true;progress=UiText.t("Cancelando a conversão…");sendState(null);}return;}
        if(type.equals("cancelRecording")){cancelRecording(a.optString("token"));return;}
        if(type.equals("discardStamp")){String id=a.getString("asset");worker.execute(()->{try{store.discardStamp(id);}catch(IOException ignored){}});return;}
        if(type.equals("discardPending")){dropPending(a.optString("source"));return;}
        if(type.equals("discardImport")){worker.execute(()->discardImport(a.optString("id")));return;}
        if(type.equals("stopRecording")){if(a.optString("token").equals(voiceToken)&&voice!=null)voice.stop();return;}
        if(type.equals("adoptRecording")){if(a.optString("token").equals(voiceToken)){voiceToken="";voiceDraft="";}return;}
        if(type.equals("startRecording")){if(busy)throw new IOException(UiText.t("Aguarde a conversão terminar."));store.sticker(a.getString("packId"),a.getString("stickerId"));requestRecording(a.getString("token"));return;}
        if(voice!=null&&voice.isRecording())throw new IOException(UiText.t("Pare a gravação antes de continuar."));
        if(busy){if(type.equals("analyzeSize")||type.equals("autoFit"))emit("sizeAnalysis",new JSONObject().put("token",a.optString("token")).put("phase","failed").put("message",UiText.t("Aguarde a conversão terminar.")));else message(UiText.t("Aguarde a operação atual."));return;}
        switch(type){
            case "autoFit":
            case "analyzeSize":try{analyzeSize(a);}catch(Exception failure){emit("sizeAnalysis",new JSONObject().put("token",a.optString("token")).put("phase","failed").put("message",failure.getMessage()==null?UiText.t("Confira os ajustes da análise."):failure.getMessage()));}break;
            case "copyText":{String text=a.optString("text");if(text.isEmpty()||text.length()>30000)throw new IOException(UiText.t("O texto do prompt é inválido."));ClipboardManager clipboard=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);clipboard.setPrimaryClip(ClipData.newPlainText(UiText.t("Prompt de figurinhas"),text));message(UiText.t("Prompt copiado. Cole na IA que vai criar seu pacote."));break;}
            case "exit":finish();break;
            case "create":job(()->store.create(a.optString("name",UiText.t("Meu pacote")),a.optBoolean("animated")).getString("id"));break;
            case "rename":job(()->{JSONObject p=store.pack(a.getString("id"));p.put("name",a.getString("name")).put("author",a.optString("author",UiText.t("Você")));store.save(p);return p.getString("id");});break;
            case "removePack":job(()->{store.remove(a.getString("id"));return "";});break;
            case "import":if(!pickerOpen){pickMode=a.getString("mode");targetPack=a.optString("packId","");targetSticker=a.optString("stickerId","");pick();}break;
            case "useStickerStamp":job(()->{
                JSONObject sticker=store.sticker(a.getString("fromPack"),a.getString("fromSticker"));
                if(sticker.optBoolean("draft"))throw new IOException(UiText.t("Salve a figurinha antes de usá-la como carimbo."));
                File image=store.asset(a.getString("fromPack"),sticker.getString("image"));
                stageStamp(image,image.getName(),a.getString("packId"),a.getString("stickerId"));
                return null;
            });break;
            case "confirmImport":job(()->confirmImport(a));break;
            case "grid":job(()->{String source=a.getString("source");PackImporter.Source s=pending.get(source);if(s==null)throw new IOException(UiText.t("Escolha a imagem da grade novamente."));String id=new PackImporter(store,this::progress).grid(s,a.optString("packId",""),a);dropPending(source);getSharedPreferences("import-destinations",MODE_PRIVATE).edit().putString("static",id).apply();emit("gridImported",new JSONObject().put("source",source));message(UiText.t("Grade importada. Revise o pacote antes de adicionar ao WhatsApp."));return id;});break;
            case "edit":converting=false;operation="metadata";imageRendered=audioEncoded=false;convertingPack=a.getString("packId");convertingSticker=a.getString("stickerId");job(()->{
                String id=a.getString("packId");JSONObject previous=store.sticker(id,a.getString("stickerId")),item=new JSONObject(previous.toString());
                if(a.has("pendingSound")){PackImporter.Source sound=pending.get(a.getString("pendingSound"));if(sound==null)throw new IOException(UiText.t("Escolha o som novamente."));item.put("soundSource",store.keepSource(sound.file,sound.name)).put("soundName",sound.name);}
                JSONArray emojis=a.optJSONArray("emojis");if(emojis==null||emojis.length()<1)emojis=new JSONArray().put("😀");if(emojis.length()>3)throw new IOException(UiText.t("Use até três emojis por figurinha."));item.put("emojis",emojis).put("label",PackStore.text(a.optString("label"),item.getString("originalName")));
                convertingSource=item.getString("source");convertingSettings=new JSONObject(a.getJSONObject("settings").toString());
                MediaEngine engine=new MediaEngine(store,fitCache);
                boolean automatic=a.optBoolean("automatic")&&previous.optBoolean("draft");
                if(automatic)convertingSettings=engine.automaticSettings(item,convertingSettings,conversionProgress);
                JSONObject converted=engine.convert(id,item,convertingSettings,previous,conversionProgress);conversionProgress.checkCancelled();store.keepStamps(convertingSettings);store.replace(id,converted);if(!converted.getString("image").equals(previous.optString("image"))&&store.pack(id).optString("coverSticker").equals(item.getString("id")))engine.cover(id,converted);
                conversionProgress.checkCancelled();if(a.has("pendingSound"))dropPending(a.optString("pendingSound"));
                if(!converted.getString("image").equals(previous.optString("image")))sizeHistory.record(convertingSource,converted.getJSONObject("settings"),converted.getLong("imageBytes"));
                emit("conversionDone",new JSONObject().put("packId",id).put("stickerId",item.getString("id")).put("imageBytes",converted.getLong("imageBytes")).put("soundBytes",converted.optLong("soundBytes")).put("imageRendered",imageRendered||automatic).put("audioEncoded",audioEncoded));
                return id;
            });break;
            case "renameSticker":job(()->{String id=a.getString("packId"),stickerId=a.getString("stickerId");String label=store.renameSticker(id,stickerId,a.getString("label"));emit("stickerRenamed",new JSONObject().put("packId",id).put("stickerId",stickerId).put("label",label));return id;});break;
            case "removeSticker":job(()->{String id=a.getString("packId");if(store.removeSticker(id,a.getString("stickerId")))new MediaEngine(store).cover(id,store.pack(id).getJSONArray("stickers").getJSONObject(0));message(UiText.t("Figurinha excluída do pacote."));return id;});break;
            case "transferSticker":job(()->{
                String target=a.getString("targetPackId");
                store.transferSticker(a.getString("packId"),a.getString("stickerId"),target);
                message(UiText.t("Figurinha movida para ")+store.pack(target).getString("name")+".");
                return target;
            });break;
            case "move":job(()->{JSONObject p=store.pack(a.getString("packId"));JSONArray s=p.getJSONArray("stickers");int from=a.getInt("index"),to=from+a.getInt("delta");if(from>=0&&to>=0&&from<s.length()&&to<s.length()){JSONObject first=s.getJSONObject(from);s.put(from,s.getJSONObject(to));s.put(to,first);store.save(p);}return p.getString("id");});break;
            case "cover":job(()->{String id=a.getString("packId");new MediaEngine(store).cover(id,store.sticker(id,a.getString("stickerId")));return id;});break;
            case "export":exportId=a.getString("id");JSONObject p=store.pack(exportId);if(p.getJSONArray("stickers").length()<1)throw new IOException(UiText.t("Adicione uma figurinha antes de exportar."));for(int i=0;i<p.getJSONArray("stickers").length();i++)if(p.getJSONArray("stickers").getJSONObject(i).optBoolean("draft"))throw new IOException(UiText.t("Converta os vídeos carregados antes de exportar o pacote."));Intent export=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE,p.getString("name")+".stickerpack.zip");startActivityForResult(export,EXPORT);break;
            case "whatsapp":addToWhatsApp(a.getString("id"),a.optString("package","com.whatsapp"));break;
            default:throw new IOException(UiText.t("Operação desconhecida."));
        }
    }
    private void requestArtPreview(JSONObject request)throws Exception{
        String token=request.getString("token");Rules.safeName(token);
        artPreviewToken=token;
        String pack=request.getString("packId"),sticker=request.getString("stickerId");
        JSONObject settings=request.getJSONObject("settings");int time=request.getInt("time");boolean renderLayers=request.optBoolean("renderLayers");
        worker.execute(()->{
            if(!token.equals(artPreviewToken))return;
            try{
                JSONObject item=store.sticker(pack,sticker);
                byte[] png=new MediaEngine(store).artPreview(item,settings,time,renderLayers);
                if(!token.equals(artPreviewToken))return;
                artPreview=new ArtPreview(token,png);
                emit("artPreview",new JSONObject().put("token",token).put("ready",true));
            }catch(Exception failure){
                if(token.equals(artPreviewToken))try{emit("artPreview",new JSONObject().put("token",token).put("ready",false));}catch(JSONException ignored){}
            }
        });
    }
    private void analyzeSize(JSONObject request)throws Exception{
        String token=request.getString("token");Rules.safeName(token);final boolean fit=request.optString("action").equals("autoFit");
        if(analyzing){emit("sizeAnalysis",new JSONObject().put("token",token).put("phase","failed").put("message",UiText.t("Aguarde a análise anterior terminar.")));return;}
        String packId=request.getString("packId"),stickerId=request.getString("stickerId");JSONObject item=store.sticker(packId,stickerId),settings=new JSONObject(request.getJSONObject("settings").toString());MediaEngine.checkSettings(settings);
        File audio=null;if(request.has("pendingSound")){PackImporter.Source pendingAudio=pending.get(request.getString("pendingSound"));if(pendingAudio==null)throw new IOException(UiText.t("Escolha o áudio novamente."));audio=pendingAudio.file;}
        final File pendingAudio=audio;analyzing=true;analysisCancelled=false;analysisToken=token;web.setKeepScreenOn(true);
        worker.execute(()->{
            MediaEngine.Progress report=new MediaEngine.Progress(){
                public void checkCancelled()throws IOException{if(analysisCancelled||!token.equals(analysisToken))throw new InterruptedIOException(UiText.t("Análise cancelada."));}
                public void update(String text){try{emit("sizeAnalysis",new JSONObject().put("token",token).put("phase","running").put("message",text));}catch(Exception ignored){}}
            };
            JSONObject terminal=new JSONObject();
            try{
                if(fit){JSONObject fitted=new AutoFit(store,fitCache).fit(item,settings,report);report.checkCancelled();sizeHistory.record(item.getString("source"),fitted.getJSONObject("settings"),fitted.getLong("bytes"));terminal.put("phase","done").put("fit",fitted);}
                else {
                long began=android.os.SystemClock.elapsedRealtime();String source=item.getString("source");JSONObject result=sizeHistory.probe(source,settings);MediaEngine engine=new MediaEngine(store);
                if(result==null){long measured=sizeHistory.measuredBytes(source,settings);if(!item.optBoolean("draft")&&item.optLong("imageBytes")>0&&SizeHistory.key(item.optJSONObject("settings")).equals(SizeHistory.key(settings)))measured=item.optLong("imageBytes");
                    if(measured>0)result=new JSONObject().put("model",2).put("settings",new JSONObject(settings.toString())).put("expected",measured).put("min",measured).put("max",measured).put("margin",0).put("exact",true).put("sampledFrames",0).put("totalFrames",Math.max(2,(int)Math.ceil(Math.min(9.99,settings.optDouble("duration",5))*settings.optInt("fps",12))));
                    else result=engine.probeSize(item,settings,report);
                }else result=new JSONObject(result.toString());
                report.checkCancelled();result.put("settings",new JSONObject(settings.toString()));JSONObject audioResult=engine.probeAudio(item,settings,pendingAudio,report);result.put("audio",audioResult==null?JSONObject.NULL:audioResult).put("audioKey",request.optString("audioKey")).put("elapsedMs",android.os.SystemClock.elapsedRealtime()-began);
                report.checkCancelled();sizeHistory.saveProbe(source,result);terminal.put("phase","done").put("result",result);}
            }catch(InterruptedIOException cancelled){try{terminal.put("phase","cancelled").put("message",UiText.t("Análise cancelada."));}catch(Exception ignored){}}
            catch(Exception failure){try{terminal.put("phase","failed").put("message",failure.getMessage()==null?UiText.t("Não foi possível analisar este trecho."):failure.getMessage());}catch(Exception ignored){}}
            finally{analyzing=false;runOnUiThread(()->{if(web!=null)web.setKeepScreenOn(busy||analyzing);});}
            try{terminal.put("token",token);emit("sizeAnalysis",terminal);sendState(null);}catch(Exception ignored){}
        });
    }
    private void dropPending(String key){PackImporter.Source source=pending.remove(key);if(source!=null)source.file.delete();}
    private void recordingEvent(String token,String phase){try{emit("recording",new JSONObject().put("token",token).put("phase",phase));}catch(Exception ignored){}}
    private void cancelRecording(String token){
        if(!token.equals(voiceToken))return;if(voice!=null)voice.cancel();dropPending(voiceDraft);voiceDraft="";voiceToken="";recordingEvent(token,"idle");
    }
    private void requestRecording(String token)throws Exception{
        Rules.safeName(token);if(!visible)throw new IOException(UiText.t("Abra o app para gravar."));
        if(!voiceToken.isEmpty())cancelRecording(voiceToken);voiceToken=token;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){recordingEvent(token,"requesting");requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MICROPHONE);return;}
        beginRecording(token);
    }
    private void beginRecording(String token){
        if(!visible||!token.equals(voiceToken))return;
        try{voice.start(new VoiceRecorder.Listener(){
            public void started(){recordingEvent(token,"recording");}
            public void failed(String text){if(token.equals(voiceToken)){voiceToken="";recordingEvent(token,"idle");message(text);}}
            public void finished(File file){
                recordingEvent(token,"processing");
                worker.execute(()->{try{
                    JSONObject info=new MediaEngine(store).inspect(file,UiText.t("Minha gravação.m4a"));String key=UUID.randomUUID().toString();
                    runOnUiThread(()->{if(!visible||!token.equals(voiceToken)){file.delete();return;}try{
                        pending.put(key,new PackImporter.Source(file,UiText.t("Minha gravação.m4a")));voiceDraft=key;
                        emit("recording",new JSONObject().put("token",token).put("phase","ready").put("source",key).put("name",UiText.t("Minha gravação.m4a")).put("durationMs",info.getLong("durationMs")).put("url","https://"+HOST+"/pending/"+key));
                    }catch(Exception e){file.delete();cancelRecording(token);message(UiText.t("Não foi possível preparar sua gravação."));}});
                }catch(Exception e){file.delete();runOnUiThread(()->{cancelRecording(token);message(UiText.t("Não foi possível ler sua gravação. Tente novamente."));});}});
            }
        });}catch(Exception e){cancelRecording(token);message(UiText.t("Não foi possível abrir o microfone. Confira a permissão e tente novamente."));}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);if(request!=MICROPHONE||voiceToken.isEmpty())return;
        if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)beginRecording(voiceToken);
        else{String token=voiceToken;cancelRecording(token);message(UiText.t("Microfone não autorizado. Você pode escolher um arquivo de áudio ou permitir o microfone nas configurações do app."));}
    }
    @Override protected void onStart(){super.onStart();visible=true;}
    @Override protected void onStop(){visible=false;analysisCancelled=true;if(web!=null)web.evaluateJavascript("window.pauseAppMedia?.()",null);if(!voiceToken.isEmpty()){String token=voiceToken;boolean active=voice!=null&&voice.isRecording();cancelRecording(token);if(active)message(UiText.t("Gravação descartada ao sair do app."));}super.onStop();}
    private void pick(){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        if(pickMode.equals("files")){intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true).putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","video/*","audio/*"});}
        else if(pickMode.equals("grid")||pickMode.equals("coverImage")||pickMode.equals("stamp"))intent.setType("image/*");
        else if(pickMode.equals("sound"))intent.setType("audio/*");
        else intent.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/zip","application/octet-stream","application/x-zip-compressed"});
        pickerOpen=true;
        try{startActivityForResult(intent,PICK);}catch(RuntimeException failure){pickerOpen=false;throw failure;}
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);
        state.putString("pickMode",pickMode);
        state.putString("targetPack",targetPack);
        state.putString("targetSticker",targetSticker);
        state.putBoolean("pickerOpen",pickerOpen);
    }
    private PackImporter.Source copyUri(Uri uri)throws Exception{
        String name="arquivo";try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}
        if(Rules.extension(name).isEmpty()){String mime=getContentResolver().getType(uri);String ext=MimeTypeMap.getSingleton().getExtensionFromMimeType(mime==null?"":mime);if(ext!=null)name+="."+ext;}
        String ext=Rules.extension(name);if(!ext.matches("[a-z0-9]{1,8}"))ext="bin";
        File file=new File(getCacheDir(),UUID.randomUUID()+"."+ext);
        try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(file)){if(in==null)throw new IOException(UiText.t("Não foi possível abrir o arquivo."));Rules.copy(in,out,Rules.video(name)?200L*1024*1024:Rules.ZIP_LIMIT);}
        catch(Exception failure){file.delete();throw failure;}
        return new PackImporter.Source(file,name);
    }
    private ArrayList<Uri> selected(Intent intent){ArrayList<Uri> uris=new ArrayList<>();if(intent.getClipData()!=null){for(int i=0;i<intent.getClipData().getItemCount();i++)uris.add(intent.getClipData().getItemAt(i).getUri());}else if(intent.getData()!=null)uris.add(intent.getData());return uris;}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request==PICK)pickerOpen=false;
        if(result!=RESULT_OK||data==null){if(request==ADD&&data!=null){String e=data.getStringExtra("validation_error");if(e!=null)message(UiText.t("O WhatsApp recusou o pacote: ")+e);}return;}
        if(request==PICK){String mode=pickMode,pack=targetPack,sticker=targetSticker;ArrayList<Uri> uris=selected(data);job(()->importUris(uris,mode,pack,sticker));}
        if(request==EXPORT){Uri uri=data.getData();String id=exportId;job(()->{OutputStream out=getContentResolver().openOutputStream(uri,"w");if(out==null)throw new IOException(UiText.t("Não foi possível salvar o ZIP."));new PackImporter(store,this::progress).exportPack(id,out);message(UiText.t("Pacote exportado. Você pode compartilhá-lo pelo gerenciador de arquivos."));return id;});}
        if(request==ADD)message(UiText.t("Solicitação aceita pelo WhatsApp. Confira o pacote na aba de figurinhas."));
    }
    private String importUris(List<Uri> uris,String mode,String pack,String sticker)throws Exception{
        if(uris.isEmpty())return pack;if(uris.size()>60)throw new IOException(UiText.t("Selecione até 30 imagens/vídeos e seus sons."));
        ArrayList<PackImporter.Source> sources=new ArrayList<>();
        boolean retained=false;
        try{
        for(Uri uri:uris)sources.add(copyUri(uri));PackImporter importer=new PackImporter(store,this::progress);
        if(mode.equals("grid")){
            PackImporter.Source source=sources.get(0);JSONObject info=new MediaEngine(store).inspect(source.file,source.name);if(!info.getString("kind").equals("image"))throw new IOException(UiText.t("Use uma imagem estática para a grade."));
            String key=UUID.randomUUID().toString();pending.put(key,source);retained=true;emit("gridReady",new JSONObject().put("source",key).put("name",source.name).put("width",info.getInt("width")).put("height",info.getInt("height")).put("packId",pack).put("url","https://"+HOST+"/pending/"+key));return null;
        }
        if(mode.equals("stamp")){
            PackImporter.Source source=sources.get(0);stageStamp(source.file,source.name,pack,sticker);return null;
        }
        if(mode.equals("sound")){
            PackImporter.Source source=sources.get(0);JSONObject info=new MediaEngine(store).inspect(source.file,source.name);if(!info.getString("kind").equals("audio")&&!info.optBoolean("hasAudio"))throw new IOException(UiText.t("Este arquivo não contém áudio."));String key=UUID.randomUUID().toString();pending.put(key,source);retained=true;emit("soundReady",new JSONObject().put("source",key).put("name",source.name).put("durationMs",info.getLong("durationMs")).put("stickerId",sticker));return pack;
        }
        if(mode.equals("coverImage")){importer.setCover(pack,sources.get(0).file);return pack;}
        if(mode.equals("zip")||sources.size()==1&&Rules.extension(sources.get(0).name).equals("zip")){
            File staging=new File(getCacheDir(),"zip-"+UUID.randomUUID());staging.mkdirs();try{List<String> ids=importer.archive(sources.get(0).file,staging);message(UiText.t("Pacote importado. Revise as figurinhas e os sons."));return ids.isEmpty()?null:ids.get(0);}finally{removeTree(staging);}
        }
        prepareImport(importer.inspectSelection(sources),pack);
        retained=true;
        return null;
        }finally{if(!retained)for(PackImporter.Source source:sources)source.file.delete();}
    }
    private void stageStamp(File file,String name,String pack,String sticker)throws Exception{
        store.sticker(pack,sticker);
        JSONObject info=Composition.inspectStamp(store,file,name);
        String id=store.stageStamp(file,name);
        emit("stampReady",new JSONObject().put("asset",id).put("packId",pack).put("stickerId",sticker)
                .put("animated",info.getString("kind").equals("animation")));
    }
    private void prepareImport(PackImporter.Selection selection,String preferredPack)throws Exception{
        if(importBatch!=null)discardImport(importBatch.id);
        ImportBatch batch=new ImportBatch(selection);
        importBatch=batch;
        JSONArray media=new JSONArray();
        for(Map.Entry<PackImporter.Source,JSONObject> entry:selection.media.entrySet()){
            PackImporter.Source source=entry.getKey();
            String kind=entry.getValue().getString("kind");
            JSONObject tile=new JSONObject().put("name",source.name).put("kind",kind);
            if(media.length()<6){
                String thumbnail=prepareImportThumbnail(source,kind);
                if(thumbnail!=null){
                    batch.thumbnails.add(thumbnail);
                    tile.put("thumbnail","/pending/"+thumbnail);
                }
            }
            media.put(tile);
        }
        emit("importReady",new JSONObject().put("id",batch.id).put("media",media)
                .put("preferredPack",preferredPack).put("sounds",selection.sounds.size()));
    }
    private String prepareImportThumbnail(PackImporter.Source source,String kind){
        String key=UUID.randomUUID().toString();
        File thumbnail=new File(getCacheDir(),"import-"+key+".png");
        android.graphics.Bitmap bitmap=null;
        try{
            if(kind.equals("video")){
                try(android.media.MediaMetadataRetriever retriever=new android.media.MediaMetadataRetriever()){
                    retriever.setDataSource(source.file.getPath());
                    bitmap=retriever.getScaledFrameAtTime(0,android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,96,96);
                }
            }else{
                bitmap=android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(source.file),
                        (decoder,info,from)->decoder.setTargetSampleSize(Math.max(1,(int)Math.ceil(Math.max(info.getSize().getWidth(),info.getSize().getHeight())/96.0))));
            }
            if(bitmap==null)return null;
            try(OutputStream out=new FileOutputStream(thumbnail)){
                if(!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out))throw new IOException();
            }
            pending.put(key,new PackImporter.Source(thumbnail,"thumbnail.png"));
            return key;
        }catch(Exception unavailable){thumbnail.delete();return null;}
        finally{if(bitmap!=null)bitmap.recycle();}
    }
    private void discardImport(String id){
        if(importBatch==null||!id.equals(importBatch.id))return;
        for(PackImporter.Source source:importBatch.selection.files)source.file.delete();
        for(String thumbnail:importBatch.thumbnails)dropPending(thumbnail);
        importBatch=null;
    }
    private String confirmImport(JSONObject request)throws Exception{
        String id=request.getString("id");
        if(importBatch==null||!id.equals(importBatch.id))throw new IOException(UiText.t("Selecione os arquivos novamente."));
        PackImporter.Selection selection=importBatch.selection;
        Map<Boolean,String> destinations=new PackImporter(store,this::progress).addSelection(selection,request.getJSONObject("destinations"));
        SharedPreferences.Editor recent=getSharedPreferences("import-destinations",MODE_PRIVATE).edit();
        for(Map.Entry<Boolean,String> destination:destinations.entrySet())
            recent.putString(destination.getKey()?"animated":"static",destination.getValue());
        recent.apply();
        String target=destinations.size()==1?destinations.values().iterator().next():"";
        if(selection.media.size()==1&&!target.isEmpty()){
            JSONArray items=store.pack(target).getJSONArray("stickers");
            JSONObject last=items.getJSONObject(items.length()-1);
            if(last.optBoolean("draft"))openAfterJob=new JSONObject().put("packId",target).put("stickerId",last.getString("id"));
        }
        discardImport(id);
        emit("importCompleted",new JSONObject().put("id",id).put("count",selection.media.size()).put("packCount",destinations.size()));
        return target;
    }
    private void addToWhatsApp(String id,String target)throws Exception{
        if(!target.equals("com.whatsapp")&&!target.equals("com.whatsapp.w4b"))throw new IOException(UiText.t("Destino inválido."));JSONObject p=store.pack(id);JSONArray errors=store.issues(p);if(errors.length()>0)throw new IOException(errors.getString(0));
        try{PackageInfo info=getPackageManager().getPackageInfo(target,0);if(info.versionName==null)throw new IOException();}catch(Exception e){throw new IOException(UiText.t("Instale ou atualize o WhatsApp escolhido. Sons exigem Android WhatsApp 2.26.48.10 ou superior."));}
        Intent intent=new Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").setPackage(target).putExtra("sticker_pack_id",id).putExtra("sticker_pack_authority",StickerProvider.AUTHORITY).putExtra("sticker_pack_name",p.getString("name"));startActivityForResult(intent,ADD);
    }
    private void handleIncoming(Intent intent){
        if(intent==null||busy)return;String action=intent.getAction();ArrayList<Uri> uris=new ArrayList<>();
        if(Intent.ACTION_SEND.equals(action)){Uri uri=intent.getParcelableExtra(Intent.EXTRA_STREAM);if(uri!=null)uris.add(uri);}
        else if(Intent.ACTION_SEND_MULTIPLE.equals(action)){ArrayList<Uri> list=intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);if(list!=null)uris.addAll(list);}
        else if(Intent.ACTION_VIEW.equals(action)&&intent.getData()!=null)uris.add(intent.getData());
        if(!uris.isEmpty())job(()->importUris(uris,"files","",""));
    }
    @Override public void onNewIntent(Intent intent){super.onNewIntent(intent);if(ready)handleIncoming(intent);else setIntent(intent);}
    private void navigateBack(){if(web!=null){web.evaluateJavascript("window.AppBack()",null);}else finish();}
    @Override public void onBackPressed(){navigateBack();}
    @Override protected void onDestroy(){artPreviewToken="";artPreview=null;cancelRequested=true;analysisCancelled=true;if(voice!=null)voice.cancel();ready=false;worker.execute(()->{if(importBatch!=null)discardImport(importBatch.id);for(String key:pending.keySet())dropPending(key);});worker.shutdown();if(web!=null){web.removeJavascriptInterface("Android");web.destroy();web=null;}super.onDestroy();}
    private WebResourceResponse resource(WebResourceRequest request){
        try{
            Uri uri=request.getUrl();if(!HOST.equals(uri.getHost()))return blocked();List<String> path=uri.getPathSegments();
            if(path.isEmpty()||path.size()==1){String name=path.isEmpty()?"index.html":path.get(0);if(name.equals("locale.js")){String script="window.FigurrLocale="+JSONObject.quote(UiText.language())+";window.FigurrLanguageChoice="+JSONObject.quote(UiText.choice())+";document.documentElement.dataset.theme="+JSONObject.quote(themeMode)+";window.FigurrThemeChoice="+JSONObject.quote(themeChoice)+";";return new WebResourceResponse("text/javascript","UTF-8",new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)));}if(!Arrays.asList("index.html","app.js","ai-prompt.js","editor-math.js","size-estimate.js","idle-analysis.js","clip-playback.js","sticker-playback.js","editor-ui.js","composition-ui.js","import-ui.js","style.css","i18n.js","i18n-data.js","tokens.css","figurr-icon.svg","manrope-variable.ttf","licenses.txt").contains(name))return blocked();return new WebResourceResponse(name.endsWith(".js")?"text/javascript":name.endsWith(".css")?"text/css":name.endsWith(".svg")?"image/svg+xml":name.endsWith(".ttf")?"font/ttf":name.endsWith(".txt")?"text/plain":"text/html","UTF-8",getAssets().open(name));}
            if(path.size()==2&&path.get(0).equals("art-preview")){
                ArtPreview ready=artPreview;
                if(ready==null||!ready.token.equals(path.get(1)))return blocked();
                return new WebResourceResponse("image/png",null,new ByteArrayInputStream(ready.png));
            }
            File file;String name;
            if(path.size()==3&&path.get(0).equals("asset")){file=store.asset(path.get(1),path.get(2));name=path.get(2);}
            else if(path.size()==2&&path.get(0).equals("fit")){file=fitCache.file(path.get(1));name="preview.webp";}
            else if(path.size()==2&&path.get(0).equals("source")){file=store.source(path.get(1));name=path.get(1);}
            else if(path.size()==2&&path.get(0).equals("stamp")){file=store.stampFile(path.get(1));name=path.get(1);}
            else if(path.size()==2&&path.get(0).equals("pending")&&pending.containsKey(path.get(1))){PackImporter.Source source=pending.get(path.get(1));file=source.file;name=source.name;}
            else return blocked();
            String mime=MimeTypeMap.getSingleton().getMimeTypeFromExtension(Rules.extension(name));if(name.endsWith(".opus"))mime="audio/ogg";if(mime==null)mime="application/octet-stream";
            return MediaResponse.open(file,mime,request.getRequestHeaders());
        }catch(Exception e){return blocked();}
    }
    private static WebResourceResponse blocked(){return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}

    private static void removeTree(File f){File[] children=f.listFiles();if(children!=null)for(File child:children)removeTree(child);f.delete();}
}

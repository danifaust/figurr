package br.com.figurinhas.audio;

import android.app.Activity;
import android.content.*;
import android.test.InstrumentationTestCase;
import android.view.*;
import android.webkit.WebView;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Real JS bridge, private preference, offline bootstrap and native error text. */
public class LanguageInstrumentationTest extends InstrumentationTestCase {
    private static WebView find(View v){if(v instanceof WebView)return (WebView)v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){WebView w=find(((ViewGroup)v).getChildAt(i));if(w!=null)return w;}return null;}
    private WebView web;
    private String js(String expression)throws Exception{
        CountDownLatch latch=new CountDownLatch(1);AtomicReference<String> result=new AtomicReference<>();
        getInstrumentation().runOnMainSync(()->web.evaluateJavascript(expression,v->{result.set(v);latch.countDown();}));
        assertTrue("WebView response timed out",latch.await(2,TimeUnit.SECONDS));return result.get();
    }
    private void until(String expression)throws Exception{long end=android.os.SystemClock.uptimeMillis()+10000;do{if("true".equals(js(expression)))return;Thread.sleep(50);}while(android.os.SystemClock.uptimeMillis()<end);fail("Language UI did not become ready: "+expression);}
    public void testLanguagePickerPersistsAndNativeMessagesFollowWithoutChangingLibrary()throws Exception{
        Context context=getInstrumentation().getTargetContext();SharedPreferences prefs=context.getSharedPreferences("ui",Context.MODE_PRIVATE);
        boolean had=prefs.contains("language");String previous=prefs.getString("language","system");Activity activity=null;
        try{
            activity=getInstrumentation().startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
            Activity target=activity;getInstrumentation().runOnMainSync(()->web=find(target.getWindow().getDecorView()));
            until("Boolean(window.FigurrI18n&&document.querySelector('main').childElementCount)");
            for(String language:new String[]{"en","es","pt"}){
                js("document.getElementById('nav-about').click()");until("Boolean(document.getElementById('app-language'))");
                js("(()=>{const s=document.getElementById('app-language');s.value='"+language+"';s.dispatchEvent(new Event('change',{bubbles:true}));})()");
                String label=language.equals("en")?"Library":"Biblioteca";
                until("FigurrI18n.language==='"+language+"'&&document.querySelector('#nav-home span').textContent==='"+label+"'&&!document.querySelector('.app-header .local')");
                assertEquals(language,prefs.getString("language",""));assertEquals(language,UiText.language());
                String expected=language.equals("en")?"Check":language.equals("es")?"Comprueba":"Confira";
                try{MediaEngine.checkSettings(new org.json.JSONObject().put("zoom",0));fail("Invalid settings accepted");}catch(java.io.IOException error){assertTrue(error.getMessage(),error.getMessage().startsWith(expected));}
                UiText.configure(context);assertEquals(language,UiText.language());
                js("document.documentElement.dataset.localeTest='old'");getInstrumentation().runOnMainSync(()->web.reload());
                until("!document.documentElement.dataset.localeTest&&window.FigurrI18n?.language==='"+language+"'&&FigurrI18n.choice==='"+language+"'&&document.querySelector('#nav-home span').textContent==='"+label+"'");
            }
            assertEquals("pt",UiText.normalize("fr-FR"));assertEquals("es",UiText.normalize("es-MX"));assertEquals("en",UiText.normalize("en-GB"));
        }finally{
            if(had)prefs.edit().putString("language",previous).commit();else prefs.edit().remove("language").commit();UiText.configure(context);
            if(activity!=null){Activity target=activity;getInstrumentation().runOnMainSync(target::finish);}
        }
    }
}

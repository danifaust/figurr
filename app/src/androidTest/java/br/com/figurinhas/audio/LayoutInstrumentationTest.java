package br.com.figurinhas.audio;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Insets;
import android.os.Build;
import android.test.InstrumentationTestCase;
import android.view.*;
import android.webkit.WebView;

/** The HTML viewport itself must be inside the system bars, including fixed sheets/nav. */
public class LayoutInstrumentationTest extends InstrumentationTestCase {
    private Activity activity;
    private static WebView webView(View view){
        if(view instanceof WebView)return (WebView)view;
        if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++){WebView w=webView(((ViewGroup)view).getChildAt(i));if(w!=null)return w;}
        return null;
    }
    public void testHtmlViewportStaysInsideSystemBarsAndCutout()throws Exception{
        // An already-open editor/library must not satisfy startActivitySync by
        // reusing its existing task: Instrumentation waits for a new instance.
        Intent intent=new Intent(getInstrumentation().getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        activity=getInstrumentation().startActivitySync(intent);
        assertEquals("Figurr",activity.getApplicationInfo().loadLabel(activity.getPackageManager()).toString());
        assertNotNull("Adaptive launcher icon could not inflate",activity.getApplicationInfo().loadIcon(activity.getPackageManager()));
        int[] bounds=new int[12];boolean[] measured={false};
        long deadline=android.os.SystemClock.uptimeMillis()+10000;
        do{
            getInstrumentation().waitForIdleSync();
            getInstrumentation().runOnMainSync(()->{
                View decor=activity.getWindow().getDecorView();WebView web=webView(decor);WindowInsets wi=decor.getRootWindowInsets();
                if(web==null||web.getHeight()==0||wi==null)return;
                int left,top,right,bottom;
                if(Build.VERSION.SDK_INT>=30){Insets i=wi.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());left=i.left;top=i.top;right=i.right;bottom=i.bottom;}
                else{left=wi.getSystemWindowInsetLeft();top=wi.getSystemWindowInsetTop();right=wi.getSystemWindowInsetRight();bottom=wi.getSystemWindowInsetBottom();}
                int[] d=new int[2],w=new int[2];decor.getLocationOnScreen(d);web.getLocationOnScreen(w);
                bounds[0]=w[0];bounds[1]=w[1];bounds[2]=w[0]+web.getWidth();bounds[3]=w[1]+web.getHeight();
                bounds[4]=d[0]+left;bounds[5]=d[1]+top;bounds[6]=d[0]+decor.getWidth()-right;bounds[7]=d[1]+decor.getHeight()-bottom;
                bounds[8]=left;bounds[9]=top;bounds[10]=right;bounds[11]=bottom;measured[0]=true;
            });
            if(!measured[0])Thread.sleep(50);
        }while(!measured[0]&&android.os.SystemClock.uptimeMillis()<deadline);
        assertTrue("Window was not laid out",measured[0]);
        getInstrumentation().runOnMainSync(()->{WebView w=webView(activity.getWindow().getDecorView());assertFalse("Page pinch zoom enabled",w.getSettings().supportZoom());assertFalse(w.getSettings().getBuiltInZoomControls());});
        String details="WebView="+bounds[0]+","+bounds[1]+".."+bounds[2]+","+bounds[3]+" safe="+bounds[4]+","+bounds[5]+".."+bounds[6]+","+bounds[7];
        assertTrue("Status bar overlaps HTML viewport: "+details,bounds[1]>=bounds[5]);
        assertTrue("Navigation bar overlaps HTML viewport: "+details,bounds[3]<=bounds[7]);
        assertTrue("Left cutout overlaps: "+details,bounds[0]>=bounds[4]);
        assertTrue("Right cutout overlaps: "+details,bounds[2]<=bounds[6]);
        android.os.Bundle result=new android.os.Bundle();result.putString("layout_bounds",details);getInstrumentation().sendStatus(0,result);
        // Exercise Android asset interception too: the prompt builder must actually load.
        boolean loaded=false;long pageDeadline=android.os.SystemClock.uptimeMillis()+10000;
        do{
            java.util.concurrent.CountDownLatch callback=new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.atomic.AtomicReference<String> page=new java.util.concurrent.atomic.AtomicReference<>();
            getInstrumentation().runOnMainSync(()->webView(activity.getWindow().getDecorView()).evaluateJavascript("Boolean(document.querySelector('main').childElementCount && window.AIStickerPrompt && typeof window.AIStickerPrompt.build === 'function' && window.StickerEditor && window.StickerSize && window.StickerPlayback && window.IdleAnalysis && window.ClipPlayback && typeof imageEditorPanel === 'function')",value->{page.set(value);callback.countDown();}));
            callback.await(1,java.util.concurrent.TimeUnit.SECONDS);loaded="true".equals(page.get());if(!loaded)Thread.sleep(50);
        }while(!loaded&&android.os.SystemClock.uptimeMillis()<pageDeadline);
        assertTrue("The local app or prompt-builder asset did not load in Android WebView",loaded);
        // Verify the real offline font/SVG routes, not only that CSS names the font.
        boolean brandLoaded=false;long brandDeadline=android.os.SystemClock.uptimeMillis()+10000;
        do{
            java.util.concurrent.CountDownLatch callback=new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.atomic.AtomicReference<String> check=new java.util.concurrent.atomic.AtomicReference<>();
            getInstrumentation().runOnMainSync(()->webView(activity.getWindow().getDecorView()).evaluateJavascript("(()=>{if(!window.__figurrFontCheck){window.__figurrFontCheck='loading';document.fonts.load('800 20px Manrope').then(f=>window.__figurrFontCheck=f.length?'loaded':'missing').catch(()=>window.__figurrFontCheck='error');}const i=document.querySelector('#brand-mark img');return window.__figurrFontCheck==='loaded'&&getComputedStyle(document.documentElement).fontFamily.includes('Manrope')&&i?.complete&&i.naturalWidth>0&&document.documentElement.scrollWidth<=innerWidth;})()",value->{check.set(value);callback.countDown();}));
            callback.await(1,java.util.concurrent.TimeUnit.SECONDS);brandLoaded="true".equals(check.get());if(!brandLoaded)Thread.sleep(50);
        }while(!brandLoaded&&android.os.SystemClock.uptimeMillis()<brandDeadline);
        assertTrue("Offline Figurr font/SVG failed to load or the page overflowed",brandLoaded);
    }
    @Override public void tearDown()throws Exception{if(activity!=null)getInstrumentation().runOnMainSync(()->activity.finish());super.tearDown();}
}

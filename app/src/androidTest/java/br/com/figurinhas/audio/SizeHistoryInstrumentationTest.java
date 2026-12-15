package br.com.figurinhas.audio;
import android.content.*;import android.test.InstrumentationTestCase;import org.json.*;import java.util.UUID;
public class SizeHistoryInstrumentationTest extends InstrumentationTestCase {
    private SharedPreferences preferences;private SizeHistory history;
    @Override public void setUp()throws Exception{super.setUp();preferences=getInstrumentation().getTargetContext().getSharedPreferences("test-estimate-"+UUID.randomUUID(),Context.MODE_PRIVATE);history=new SizeHistory(preferences);}
    public void testKeepsBoundedMeasurementsWithoutMediaOrLabels()throws Exception{
        JSONObject settings=MediaEngine.defaults(new JSONObject().put("durationMs",9990)).put("label","not retained");
        for(int i=0;i<8;i++)history.record("source",settings,1000+i);
        JSONArray samples=history.get("source");assertEquals(6,samples.length());assertEquals(1002,samples.getJSONObject(0).getInt("bytes"));assertEquals(1007,samples.getJSONObject(5).getInt("bytes"));assertFalse(samples.getJSONObject(0).has("label"));assertEquals(0,history.get("another-source").length());
        assertEquals(6,new SizeHistory(preferences).get("source").length());assertEquals(1007,history.measuredBytes("source",settings));assertEquals(0,history.measuredBytes("source",new JSONObject(settings.toString()).put("zoom",2)));
    }
    public void testInvalidMeasurementCannotBreakEstimation()throws Exception{history.record("source",new JSONObject(),100);assertEquals(0,history.get("source").length());history.record("source",new JSONObject(),-1);assertEquals(0,history.get("source").length());preferences.edit().putString("source","invalid").commit();assertEquals(0,history.get("source").length());}
    public void testProbeCacheIsSeparateAndBoundToImageSettings()throws Exception{
        JSONObject settings=MediaEngine.defaults(new JSONObject().put("durationMs",9990));JSONObject probe=new JSONObject().put("model",2).put("settings",settings).put("expected",123456).put("min",111111).put("max",135802).put("exact",false);
        history.saveProbe("source",probe);assertEquals(0,history.get("source").length());assertNotNull(history.probe("source",new JSONObject(settings.toString()).put("audioBitrate",16)));assertNull(history.probe("source",new JSONObject(settings.toString()).put("zoom",2)));assertNull(history.probe("another",settings));
        for(int i=1;i<5;i++)history.saveProbe("source",new JSONObject(probe.toString()).put("settings",new JSONObject(settings.toString()).put("start",i)));
        assertTrue(history.probes("source").length()<=3);assertNull(history.probe("source",settings));
    }
    @Override public void tearDown()throws Exception{preferences.edit().clear().commit();super.tearDown();}
}

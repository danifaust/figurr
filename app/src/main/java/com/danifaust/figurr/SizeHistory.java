package com.danifaust.figurr;

import android.content.SharedPreferences;
import org.json.*;
import java.util.Locale;

/** Small local measurements, separate from sticker packs and exports. No media content. */
final class SizeHistory {
    private final SharedPreferences preferences;
    SizeHistory(SharedPreferences preferences){this.preferences=preferences;}
    synchronized JSONArray get(String source){try{return new JSONArray(preferences.getString(source,"[]"));}catch(Exception invalid){return new JSONArray();}}
    static String key(JSONObject o){if(o==null)return "";return String.format(Locale.ROOT,"%d|%d|%d|%d|%.4f|%.3f|%.3f|%d",Math.round(o.optDouble("start",0)*1000),Math.min(9990,Math.round(o.optDouble("duration",5)*1000)),o.optInt("fps",12),o.optInt("imageQuality",o.optInt("quality",50)),o.optDouble("zoom",1),o.optDouble("panX",0),o.optDouble("panY",0),o.optInt("detailSize",512))+Composition.key(o)+(o.optBoolean("compact")?"|compact":"")+SceneQuality.key(o);}
    synchronized long measuredBytes(String source,JSONObject settings){JSONArray all=get(source);for(int i=all.length()-1;i>=0;i--){JSONObject p=all.optJSONObject(i);if(p!=null&&p.optLong("bytes")>0&&key(p).equals(key(settings)))return p.optLong("bytes");}return 0;}
    synchronized JSONArray probes(String source){return get(source+":probes");}
    synchronized JSONObject probe(String source,JSONObject settings){JSONArray all=probes(source);for(int i=all.length()-1;i>=0;i--){JSONObject p=all.optJSONObject(i);if(p!=null&&p.optInt("model")==2&&key(p.optJSONObject("settings")).equals(key(settings)))return p;}return null;}
    synchronized void saveProbe(String source,JSONObject result){try{if(!Composition.key(result.getJSONObject("settings")).isEmpty())return;JSONArray all=probes(source),next=new JSONArray();String key=key(result.getJSONObject("settings"));for(int i=Math.max(0,all.length()-2);i<all.length();i++){JSONObject p=all.getJSONObject(i);if(!key(p.getJSONObject("settings")).equals(key))next.put(p);}next.put(result);preferences.edit().putString(source+":probes",next.toString()).apply();}catch(Exception ignored){}}
    synchronized void record(String source,JSONObject settings,long bytes){
        try{if(source.isEmpty()||bytes<=0||!Composition.key(settings).isEmpty())return;JSONArray old=get(source),next=new JSONArray();
            JSONObject sample=new JSONObject().put("bytes",bytes);
            for(String key:new String[]{"start","duration","zoom","panX","panY","fps","detailSize"})sample.put(key,key.equals("detailSize")?settings.optInt(key,512):settings.getDouble(key));sample.put("quality",settings.optInt("imageQuality",50));if(settings.optBoolean("compact"))sample.put("compact",true);if(SceneQuality.activeChanges(settings)!=null)sample.put(SceneQuality.FIELD,settings.getJSONObject(SceneQuality.FIELD));
            // Retain at most six recent attempts for this original, including oversize results.
            for(int i=Math.max(0,old.length()-5);i<old.length();i++)next.put(old.getJSONObject(i));next.put(sample);
            preferences.edit().putString(source,next.toString()).apply();
        }catch(Exception ignored){}
    }
}

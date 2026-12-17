package com.danifaust.figurr;

import org.json.*;

/** Effective encoder inputs. Metadata, image and audio have separate identities. */
final class MediaPlan {
    static int startMs(JSONObject o){return (int)Math.round(o.optDouble("start",0)*1000);}
    static int durationMs(JSONObject item,JSONObject o)throws JSONException{return (int)Math.min(item.getJSONObject("info").optLong("durationMs",0)-startMs(o),Math.min(9990,Math.round(o.optDouble("duration",5)*1000)));}
    static String encodingKey(JSONObject o)throws JSONException{return new JSONArray().put(startMs(o)).put(Math.min(9990,Math.round(o.optDouble("duration",5)*1000))).put(o.optInt("fps",12)).put(o.optInt("imageQuality",50)).put(o.optDouble("zoom",1)).put(o.optDouble("panX",0)).put(o.optDouble("panY",0)).put(o.optInt("detailSize",512)).put(Composition.key(o)).put(o.optBoolean("compact")).put(SceneQuality.key(o)).toString();}
    static String imageKey(JSONObject item,JSONObject o)throws JSONException{
        JSONObject info=item.getJSONObject("info");JSONArray key=new JSONArray().put(item.getString("source")).put(item.getString("originalName")).put(info.getString("kind")).put(o.optDouble("zoom",1)).put(o.optDouble("panX",0)).put(o.optDouble("panY",0)).put(o.optInt("detailSize",512));
        if(!info.getString("kind").equals("image"))key.put(startMs(o)).put(durationMs(item,o)).put(o.optInt("fps",12)).put(o.optInt("imageQuality",50)).put(o.optBoolean("compact")).put(SceneQuality.key(o));return key.put(Composition.key(o)).toString();
    }
    static String audioKey(JSONObject item,JSONObject o)throws JSONException{
        if(o.optBoolean("mute"))return "silent";JSONObject info=item.getJSONObject("info");String source;double start,duration;
        if(item.has("soundSource")){source=item.getString("soundSource");start=o.optDouble("soundStart",0);duration=Math.min(9.99,o.optDouble("soundDuration",10));}
        else if(info.optString("kind").equals("video")&&info.optBoolean("hasAudio")){source=item.getString("source");start=startMs(o)/1000.0;duration=durationMs(item,o)/1000.0;}
        else return "silent";
        return new JSONArray().put(source).put((long)(start*1000000)).put((long)((start+duration)*1000000)).put(o.optInt("audioBitrate",32)).put(o.optBoolean("normalize",true)).toString();
    }
    static boolean onlyFramingChanged(JSONObject previous,JSONObject item,JSONObject settings){
        try{
            if(previous.optBoolean("draft")||!previous.has("image")||previous.optLong("imageBytes")<=0||previous.optLong("imageBytes")>Rules.ANIMATED_IMAGE_LIMIT_BYTES||!previous.getString("source").equals(item.getString("source")))return false;
            JSONObject old=previous.getJSONObject("settings");
            JSONObject comparison=new JSONObject(settings.toString());
            for(String key:new String[]{"zoom","panX","panY"})comparison.put(key,old.optDouble(key,key.equals("zoom")?1:0));
            return !imageKey(previous,old).equals(imageKey(item,settings))&&imageKey(previous,old).equals(imageKey(item,comparison));
        }catch(Exception invalid){return false;}
    }
    static boolean sameImage(JSONObject previous,JSONObject current,JSONObject settings){try{return !previous.optBoolean("draft")&&previous.has("image")&&previous.has("settings")&&imageKey(previous,previous.getJSONObject("settings")).equals(imageKey(current,settings));}catch(Exception invalid){return false;}}
    static boolean sameAudio(JSONObject previous,JSONObject current,JSONObject settings){try{return !previous.optBoolean("draft")&&previous.has("settings")&&audioKey(previous,previous.getJSONObject("settings")).equals(audioKey(current,settings));}catch(Exception invalid){return false;}}
}

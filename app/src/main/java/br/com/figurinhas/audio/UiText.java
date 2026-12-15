package br.com.figurinhas.audio;

import android.content.Context;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Offline app-owned messages only. Never translate user content or format keys. */
final class UiText {
    private static volatile JSONObject catalog=new JSONObject();
    private static volatile String language="pt",choice="system";
    static synchronized void configure(Context context){
        try(java.io.InputStream in=context.getAssets().open("i18n-data.json")){
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();byte[] block=new byte[8192];int n;
            while((n=in.read(block))!=-1)bytes.write(block,0,n);
            catalog=new JSONObject(new String(bytes.toByteArray(),StandardCharsets.UTF_8));
        }catch(Exception failure){throw new IllegalStateException("Offline language catalog unavailable",failure);}
        choose(context,context.getSharedPreferences("ui",Context.MODE_PRIVATE).getString("language","system"),false);
    }
    static String normalize(String value){String code=String.valueOf(value).toLowerCase(Locale.ROOT).split("[-_]",2)[0];return code.equals("en")||code.equals("es")?code:"pt";}
    static synchronized void choose(Context context,String selected,boolean persist){
        if(!selected.equals("system")&&!selected.equals("pt")&&!selected.equals("en")&&!selected.equals("es"))throw new IllegalArgumentException("Unsupported app language");
        choice=selected;language=normalize(selected.equals("system")?context.getResources().getConfiguration().getLocales().get(0).toLanguageTag():selected);
        if(persist)context.getSharedPreferences("ui",Context.MODE_PRIVATE).edit().putString("language",selected).apply();
    }
    static String language(){return language;}
    static String choice(){return choice;}
    static String t(String source){
        String key=source.trim();JSONObject messages=catalog.optJSONObject(language);
        if(language.equals("pt")||messages==null||!messages.has(key))return source;
        int offset=source.indexOf(key);return source.substring(0,offset)+messages.optString(key,key)+source.substring(offset+key.length());
    }
}

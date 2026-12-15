package br.com.figurinhas.audio;

import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import org.json.*;
import java.io.*;
import java.util.*;

/** WhatsApp's published, read-only sticker-provider contract. No conversations or auth. */
public final class StickerProvider extends ContentProvider {
    public static final String AUTHORITY="br.com.figurinhas.audio.stickers";
    @Override public boolean onCreate(){UiText.configure(getContext());return true;}
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){
        try{
            PackStore store=PackStore.get(getContext());List<String> path=uri.getPathSegments();if(path.isEmpty())throw new IllegalArgumentException();
            if(path.get(0).equals("metadata")&&(path.size()==1||path.size()==2)){
                MatrixCursor cursor=new MatrixCursor(new String[]{"sticker_pack_identifier","sticker_pack_name","sticker_pack_publisher","sticker_pack_icon","android_play_store_link","ios_app_download_link","sticker_pack_publisher_email","sticker_pack_publisher_website","sticker_pack_privacy_policy_website","sticker_pack_license_agreement_website","image_data_version","whatsapp_will_not_cache_stickers","animated_sticker_pack"});
                JSONArray packs=path.size()==2?new JSONArray().put(store.readyPack(path.get(1))):store.snapshot().getJSONArray("packs");
                for(int i=0;i<packs.length();i++){JSONObject p;try{p=store.readyPack(packs.getJSONObject(i).getString("id"));}catch(Exception pending){continue;}cursor.addRow(new Object[]{p.getString("id"),p.getString("name"),p.getString("author"),p.optString("cover","cover.png"),"","","","","","",p.getString("version"),0,p.getBoolean("animated")?1:0});}return cursor;
            }
            if(path.get(0).equals("stickers")&&path.size()==2){
                MatrixCursor cursor=new MatrixCursor(new String[]{"sticker_file_name","sticker_emoji","sticker_accessibility_text","sticker_sound_file_name"});JSONArray stickers=store.readyPack(path.get(1)).getJSONArray("stickers");
                for(int i=0;i<stickers.length();i++){JSONObject s=stickers.getJSONObject(i);JSONArray e=s.optJSONArray("emojis");ArrayList<String> emoji=new ArrayList<>();if(e!=null)for(int n=0;n<Math.min(3,e.length());n++)emoji.add(e.optString(n));String label=s.optString("label",s.optString("originalName",UiText.t("Figurinha")));label=label.substring(0,Math.min(125,label.length()));cursor.addRow(new Object[]{s.getString("image"),android.text.TextUtils.join(",",emoji),label,s.optString("sound",null)});}return cursor;
            }
            throw new IllegalArgumentException(UiText.t("Rota de pacote inválida."));
        }catch(Exception e){throw new IllegalArgumentException(UiText.t("Pacote indisponível."));}
    }
    private File asset(Uri uri)throws FileNotFoundException{try{List<String> path=uri.getPathSegments();if(path.size()!=3||!path.get(0).equals("stickers_asset"))throw new FileNotFoundException();PackStore store=PackStore.get(getContext());JSONObject ready=store.readyPack(path.get(1));String name=path.get(2);boolean allowed=name.equals(ready.optString("cover"));JSONArray items=ready.getJSONArray("stickers");for(int i=0;i<items.length();i++){JSONObject s=items.getJSONObject(i);allowed|=name.equals(s.optString("image"))||name.equals(s.optString("sound"));}if(!allowed)throw new FileNotFoundException();return store.asset(path.get(1),name);}catch(Exception e){throw new FileNotFoundException(UiText.t("Asset não encontrado."));}}
    @Override public AssetFileDescriptor openAssetFile(Uri uri,String mode)throws FileNotFoundException{if(!mode.equals("r"))throw new FileNotFoundException(UiText.t("Somente leitura."));File file=asset(uri);return new AssetFileDescriptor(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY),0,file.length());}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{if(!mode.equals("r"))throw new FileNotFoundException(UiText.t("Somente leitura."));return ParcelFileDescriptor.open(asset(uri),ParcelFileDescriptor.MODE_READ_ONLY);}
    @Override public String getType(Uri uri){List<String> p=uri.getPathSegments();if(p.isEmpty())return null;if(p.get(0).equals("metadata"))return "vnd.android.cursor."+(p.size()==2?"item":"dir")+"/vnd."+AUTHORITY+".metadata";if(p.get(0).equals("stickers"))return "vnd.android.cursor.dir/vnd."+AUTHORITY+".stickers";String n=uri.getLastPathSegment();return n!=null&&n.endsWith(".opus")?"audio/ogg":n!=null&&n.endsWith(".png")?"image/png":"image/webp";}
    @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException(UiText.t("Somente leitura."));}
    @Override public int update(Uri uri,ContentValues values,String where,String[] args){throw new UnsupportedOperationException(UiText.t("Somente leitura."));}
    @Override public int delete(Uri uri,String where,String[] args){throw new UnsupportedOperationException(UiText.t("Somente leitura."));}
}

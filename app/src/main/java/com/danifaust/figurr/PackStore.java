package com.danifaust.figurr;

import android.content.Context;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

final class PackStore {
    private static PackStore instance;
    final File root,sources,packs;
    private final File stampDrafts;
    private final AtomicFile database;
    private JSONObject catalog;
    static synchronized PackStore get(Context context) throws Exception {if(instance==null)instance=new PackStore(context.getFilesDir(),new File(context.getCacheDir(),"stamp-drafts"));return instance;}
    PackStore(File files) throws Exception {this(files,new File(files,"stamp-drafts"));}
    private PackStore(File files,File stampDrafts) throws Exception {
        this.stampDrafts=stampDrafts;
        File[] abandoned=stampDrafts.listFiles();
        if(abandoned!=null)for(File f:abandoned)if(f.isFile()&&f.lastModified()<System.currentTimeMillis()-3*86400000L)f.delete();
        root=new File(files,"library");sources=new File(root,"sources");packs=new File(root,"packs");sources.mkdirs();packs.mkdirs();database=new AtomicFile(new File(root,"library.json"));
        if(database.getBaseFile().exists())catalog=new JSONObject(new String(database.readFully(),StandardCharsets.UTF_8));
        else catalog=new JSONObject().put("schema",1).put("packs",new JSONArray());
    }
    synchronized JSONObject snapshot() throws Exception {JSONObject result=new JSONObject(catalog.toString());JSONArray array=result.getJSONArray("packs");for(int i=0;i<array.length();i++)array.getJSONObject(i).put("issues",issues(array.getJSONObject(i)));return result;}
    synchronized JSONObject checkpoint()throws Exception{return new JSONObject(catalog.toString());}
    synchronized void restore(JSONObject saved)throws Exception{catalog=new JSONObject(saved.toString());persist();}
    synchronized void prune()throws Exception{
        Set<String> retained=new HashSet<>();JSONArray all=catalog.getJSONArray("packs");
        for(int i=0;i<all.length();i++){JSONObject p=all.getJSONObject(i);File dir=directory(p.getString("id"));if(p.has("cover"))retained.add(new File(dir,p.getString("cover")).getCanonicalPath());JSONArray items=p.getJSONArray("stickers");
            for(int j=0;j<items.length();j++){JSONObject s=items.getJSONObject(j);for(String key:new String[]{"image","sound"})if(s.has(key))retained.add(new File(dir,s.getString(key)).getCanonicalPath());for(String key:new String[]{"source","soundSource"})if(s.has(key))retained.add(source(s.getString(key)).getCanonicalPath());for(String stamp:Composition.assets(s.optJSONObject("settings")))retained.add(source(stamp).getCanonicalPath());}
        }
        pruneFiles(packs,retained);pruneFiles(sources,retained);
    }
    private void pruneFiles(File directory,Set<String> retained)throws IOException{File[] files=directory.listFiles();if(files==null)return;for(File f:files){if(!f.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator))continue;if(f.isDirectory()){pruneFiles(f,retained);File[] remaining=f.listFiles();if(remaining!=null&&remaining.length==0)f.delete();}else if(!retained.contains(f.getCanonicalPath()))f.delete();}}
    synchronized JSONObject pack(String id) throws Exception {JSONArray array=catalog.getJSONArray("packs");for(int i=0;i<array.length();i++)if(array.getJSONObject(i).getString("id").equals(id))return new JSONObject(array.getJSONObject(i).toString());throw new IOException(UiText.t("Pacote não encontrado."));}
    synchronized JSONObject create(String name,boolean animated) throws Exception {
        if(catalog.getJSONArray("packs").length()>=Rules.MAX_PACKS)throw new IOException(UiText.t("O app suporta até dez pacotes. Exporte um antes de remover da biblioteca."));
        JSONObject p=new JSONObject().put("id",UUID.randomUUID().toString()).put("name",text(name,UiText.t("Meu pacote"))).put("author",UiText.t("Você")).put("animated",animated).put("version",UUID.randomUUID().toString()).put("stickers",new JSONArray());
        catalog.getJSONArray("packs").put(p);persist();directory(p.getString("id")).mkdirs();return new JSONObject(p.toString());
    }
    static String text(String value,String fallback){String s=value==null?"":value.replaceAll("[\\p{Cntrl}]","").trim();return s.isEmpty()?fallback:s.substring(0,Math.min(128,s.length()));}
    synchronized void save(JSONObject p) throws Exception {
        JSONArray array=catalog.getJSONArray("packs");String id=p.getString("id");
        p.remove("issues");p.put("name",text(p.optString("name"),UiText.t("Meu pacote")));p.put("author",text(p.optString("author"),UiText.t("Você")));p.put("version",UUID.randomUUID().toString());
        for(int i=0;i<array.length();i++)if(array.getJSONObject(i).getString("id").equals(id)){array.put(i,new JSONObject(p.toString()));persist();return;}
        throw new IOException(UiText.t("Pacote não encontrado."));
    }
    synchronized void remove(String id) throws Exception {JSONArray array=catalog.getJSONArray("packs");for(int i=0;i<array.length();i++)if(array.getJSONObject(i).getString("id").equals(id)){array.remove(i);persist();return;}}
    synchronized void add(String id,JSONObject sticker) throws Exception {JSONObject p=pack(id);if(p.getJSONArray("stickers").length()>=30)throw new IOException(UiText.t("O pacote já tem 30 figurinhas."));if(p.getBoolean("animated")!=sticker.getBoolean("animated"))throw new IOException(UiText.t("Separe as figurinhas estáticas e animadas em pacotes diferentes."));p.getJSONArray("stickers").put(sticker);save(p);}
    synchronized void replace(String id,JSONObject sticker) throws Exception {JSONObject p=pack(id);JSONArray s=p.getJSONArray("stickers");for(int i=0;i<s.length();i++)if(s.getJSONObject(i).getString("id").equals(sticker.getString("id"))){s.put(i,sticker);save(p);return;}throw new IOException(UiText.t("Figurinha não encontrada."));}
    synchronized JSONObject sticker(String packId,String stickerId)throws Exception{JSONArray a=pack(packId).getJSONArray("stickers");for(int i=0;i<a.length();i++)if(a.getJSONObject(i).getString("id").equals(stickerId))return a.getJSONObject(i);throw new IOException(UiText.t("Figurinha não encontrada."));}
    synchronized String renameSticker(String packId,String stickerId,String value)throws Exception{
        String label=text(value,"");if(label.isEmpty())throw new IOException(UiText.t("Digite um nome para a figurinha."));label=label.substring(0,Math.min(125,label.length()));
        JSONObject p=pack(packId);JSONArray items=p.getJSONArray("stickers");for(int i=0;i<items.length();i++)if(items.getJSONObject(i).getString("id").equals(stickerId)){items.getJSONObject(i).put("label",label);save(p);return label;}
        throw new IOException(UiText.t("Figurinha não encontrada."));
    }
    synchronized boolean removeSticker(String packId,String stickerId)throws Exception{
        JSONObject p=pack(packId);JSONArray items=p.getJSONArray("stickers");int index=-1;
        for(int i=0;i<items.length();i++)if(items.getJSONObject(i).getString("id").equals(stickerId)){index=i;break;}
        if(index<0)throw new IOException(UiText.t("Figurinha não encontrada."));items.remove(index);
        boolean replaceCover=stickerId.equals(p.optString("coverSticker"));
        if(replaceCover||items.length()==0){p.remove("cover");p.remove("coverSticker");}
        save(p);return replaceCover&&items.length()>0;
    }
    synchronized void transferSticker(String sourceId,String stickerId,String targetId)throws Exception{
        if(sourceId.equals(targetId))throw new IOException(UiText.t("Escolha outro pacote."));
        JSONObject sourcePack=pack(sourceId),targetPack=pack(targetId);
        JSONArray sourceItems=sourcePack.getJSONArray("stickers"),targetItems=targetPack.getJSONArray("stickers");
        if(sourcePack.getBoolean("animated")!=targetPack.getBoolean("animated"))
            throw new IOException(UiText.t("Separe as figurinhas estáticas e animadas em pacotes diferentes."));
        if(targetItems.length()>=Rules.MAX_ITEMS)throw new IOException(UiText.t("O pacote já tem 30 figurinhas."));

        int index=0;
        while(index<sourceItems.length()&&!stickerId.equals(sourceItems.getJSONObject(index).getString("id")))index++;
        if(index==sourceItems.length())throw new IOException(UiText.t("Figurinha não encontrada."));
        JSONObject sticker=sourceItems.getJSONObject(index);
        File from=directory(sourceId),to=directory(targetId);
        for(String key:new String[]{"image","sound"}){
            if(!sticker.has(key))continue;
            String filename=sticker.getString(key);
            String copy=UUID.randomUUID()+"."+Rules.extension(filename);
            Files.copy(Rules.inside(from,filename).toPath(),Rules.inside(to,copy).toPath());
            sticker.put(key,copy);
        }
        sourceItems.remove(index);
        targetItems.put(sticker);
        MediaEngine engine=new MediaEngine(this);
        if(stickerId.equals(sourcePack.optString("coverSticker"))){
            sourcePack.remove("cover");
            sourcePack.remove("coverSticker");
            if(sourceItems.length()>0)engine.prepareCover(sourcePack,sourceItems.getJSONObject(0));
        }
        if(!targetPack.has("cover"))engine.prepareCover(targetPack,sticker);
        sourcePack.put("version",UUID.randomUUID().toString());
        targetPack.put("version",UUID.randomUUID().toString());
        JSONObject original=catalog;
        JSONObject updated=checkpoint();
        JSONArray all=updated.getJSONArray("packs");
        for(int i=0;i<all.length();i++){
            String id=all.getJSONObject(i).getString("id");
            if(id.equals(sourceId))all.put(i,sourcePack);
            else if(id.equals(targetId))all.put(i,targetPack);
        }
        catalog=updated;
        try{persist();}catch(Exception failure){catalog=original;throw failure;}
    }
    synchronized JSONObject readyPack(String id)throws Exception{
        JSONObject p=pack(id);JSONArray all=p.getJSONArray("stickers"),ready=new JSONArray();for(int i=0;i<all.length();i++)if(!all.getJSONObject(i).optBoolean("draft"))ready.put(all.getJSONObject(i));p.put("stickers",ready);
        if(issues(p).length()>0)throw new IOException(UiText.t("Pacote ainda não está pronto para o WhatsApp."));return p;
    }
    File directory(String id)throws IOException{Rules.safeName(id);File d=Rules.inside(packs,id);d.mkdirs();return d;}
    File source(String filename)throws IOException{Rules.safeName(filename);return Rules.inside(sources,filename);}
    File asset(String id,String filename)throws Exception{
        Rules.safeName(filename);JSONObject p=pack(id);boolean allowed=filename.equals(p.optString("cover"));JSONArray a=p.getJSONArray("stickers");
        for(int i=0;i<a.length();i++){JSONObject s=a.getJSONObject(i);allowed|=filename.equals(s.optString("image"))||filename.equals(s.optString("sound"));}
        if(!allowed)throw new FileNotFoundException(UiText.t("Arquivo não pertence ao pacote."));File file=Rules.inside(directory(id),filename);if(!file.isFile())throw new FileNotFoundException();return file;
    }
    static void checkStampName(String name)throws IOException{
        if(!name.matches("[0-9a-f-]{36}\\.(png|jpe?g|webp|gif|bmp|heic|heif|avif)"))
            throw new IOException(UiText.t("Escolha uma imagem, figurinha WebP ou GIF de até 8 MB."));
    }
    private File stampDraft(String id)throws IOException{checkStampName(id);return Rules.inside(stampDrafts,id);}
    String stageStamp(File original,String name)throws Exception{
        String id=UUID.randomUUID()+"."+Rules.extension(name);
        if(!stampDrafts.exists()&&!stampDrafts.mkdirs())throw new IOException(UiText.t("Não foi possível gravar o carimbo."));
        File draft=stampDraft(id);
        try{Files.copy(original.toPath(),draft.toPath());return id;}
        catch(Exception failure){draft.delete();throw failure;}
    }
    File stampFile(String id)throws IOException{
        File draft=stampDraft(id),saved=source(id);
        if(saved.isFile())return saved;
        if(draft.isFile())return draft;
        throw new IOException(UiText.t("Escolha o carimbo novamente."));
    }
    void keepStamps(JSONObject settings)throws Exception{
        for(String id:Composition.assets(settings)){
            File dest=source(id);
            if(!dest.isFile())Files.copy(stampFile(id).toPath(),dest.toPath());
        }
    }
    void discardStamp(String id)throws IOException{stampDraft(id).delete();}
    String keepSource(File original,String name)throws Exception{String ext=Rules.extension(name);if(!ext.matches("[a-z0-9]{1,8}"))ext="bin";String filename=UUID.randomUUID()+"."+ext;Files.copy(original.toPath(),source(filename).toPath());return filename;}
    synchronized JSONArray issues(JSONObject p)throws Exception{
        JSONArray errors=new JSONArray(),a=p.getJSONArray("stickers");if(a.length()<3)errors.put(UiText.t("Adicione pelo menos três figurinhas para levar ao WhatsApp."));if(a.length()>30)errors.put(UiText.t("O máximo é 30 figurinhas por pacote."));
        for(int i=0;i<a.length();i++){JSONObject s=a.getJSONObject(i);String label=UiText.t("Figurinha ")+(i+1)+": ";
            if(s.optBoolean("draft")){errors.put(label+UiText.t("vídeo carregado, aguardando conversão. Abra o editor para ajustar e converter."));continue;}
            if(s.optBoolean("animated")!=p.optBoolean("animated"))errors.put(label+UiText.t("tipo incompatível com o pacote."));
            if(!new File(directory(p.getString("id")),s.optString("image","missing")).isFile())errors.put(label+UiText.t("imagem indisponível."));
            if(s.optLong("imageBytes")>Rules.imageLimitBytes(p.optBoolean("animated")))errors.put(label+UiText.t("imagem acima do limite."));
            if(s.optInt("durationMs")>10000||s.optInt("soundDurationMs")>10000)errors.put(label+UiText.t("duração acima de 10 segundos."));
            if(s.optLong("soundBytes")>1000000)errors.put(label+UiText.t("áudio acima de 1 MB."));
        }
        if(a.length()>0 && !new File(directory(p.getString("id")),p.optString("cover","missing")).isFile())errors.put(UiText.t("Escolha a capa do pacote."));
        return errors;
    }
    private void persist()throws Exception{FileOutputStream out=null;try{out=database.startWrite();out.write(catalog.toString().getBytes(StandardCharsets.UTF_8));database.finishWrite(out);}catch(Exception e){if(out!=null)database.failWrite(out);throw e;}}
}

package com.danifaust.figurr;

import android.graphics.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

final class PackImporter {
    static final class Source {final File file;final String name;Source(File file,String name){this.file=file;this.name=name;}}
    private final PackStore store;private final MediaEngine engine;private final MediaEngine.Progress progress;
    PackImporter(PackStore store,MediaEngine.Progress progress){this.store=store;this.engine=new MediaEngine(store);this.progress=progress;}
    static final class Selection {
        final List<Source> files;
        final Map<Source,JSONObject> media = new LinkedHashMap<>();
        final Map<String,Source> sounds = new HashMap<>();
        Selection(List<Source> files){this.files=files;}

        int count(boolean animated){
            int count=0;
            for(JSONObject info:media.values())if(isAnimated(info)==animated)count++;
            return count;
        }
    }
    private static boolean isAnimated(JSONObject info){return !info.optString("kind").equals("image");}

    Selection inspectSelection(List<Source> files)throws Exception{
        Selection selection=new Selection(files);
        for(Source file:files){
            if(Rules.image(file.name)||Rules.video(file.name)){
                selection.media.put(file,engine.inspect(file.file,file.name));
            }else if(Rules.audio(file.name)){
                if(selection.sounds.put(Rules.stem(file.name),file)!=null)
                    throw new IOException(UiText.t("Há dois sons com o mesmo nome. Importe-os separadamente e escolha a associação."));
            }else throw new IOException(UiText.t("Arquivo não suportado: ")+file.name);
        }
        if(selection.media.isEmpty())throw new IOException(UiText.t("Escolha ao menos uma imagem ou vídeo. Para áudio avulso, abra uma figurinha e use Adicionar som."));
        if(selection.media.size()>Rules.MAX_ITEMS)throw new IOException(UiText.t("Selecione até 30 figurinhas por importação."));
        return selection;
    }

    Map<Boolean,String> addSelection(Selection selection,JSONObject destinations)throws Exception{
        Map<Boolean,String> ids=new LinkedHashMap<>();
        Map<Boolean,String> names=new LinkedHashMap<>();
        for(boolean animated:new boolean[]{false,true}){
            int count=selection.count(animated);
            if(count==0)continue;
            JSONObject destination=destinations.getJSONObject(animated?"animated":"static");
            String id=destination.optString("packId");
            if(id.isEmpty()){
                String name=PackStore.text(destination.optString("name"),"");
                if(name.isEmpty())throw new IOException(UiText.t("Dê um nome ao novo pacote."));
                names.put(animated,name);
            }else{
                JSONObject pack=store.pack(id);
                if(pack.getBoolean("animated")!=animated)
                    throw new IOException(UiText.t("Separe as figurinhas estáticas e animadas em pacotes diferentes."));
                if(pack.getJSONArray("stickers").length()+count>Rules.MAX_ITEMS)
                    throw new IOException(UiText.t("O máximo é 30 figurinhas por pacote."));
            }
            ids.put(animated,id);
        }
        if(store.checkpoint().getJSONArray("packs").length()+names.size()>Rules.MAX_PACKS)
            throw new IOException(UiText.t("O app suporta até dez pacotes. Exporte um antes de remover da biblioteca."));
        for(Map.Entry<Boolean,String> name:names.entrySet())
            ids.put(name.getKey(),store.create(name.getValue(),name.getKey()).getString("id"));

        int index=0;
        for(Map.Entry<Source,JSONObject> entry:selection.media.entrySet()){
            Source file=entry.getKey();
            JSONObject info=entry.getValue();
            Source sound=selection.sounds.get(Rules.stem(file.name));
            if(sound==null&&selection.media.size()==1&&selection.sounds.size()==1)
                sound=selection.sounds.values().iterator().next();
            progress.update(UiText.t("Importando ")+(++index)+UiText.t(" de ")+selection.media.size()+"…");
            addItem(ids.get(isAnimated(info)),item(file,sound,null,info));
        }
        return ids;
    }
    private JSONObject item(Source source,Source sound,JSONObject specification)throws Exception{
        return item(source,sound,specification,engine.inspect(source.file,source.name));
    }
    private JSONObject item(Source source,Source sound,JSONObject specification,JSONObject info)throws Exception{
        JSONObject item=new JSONObject().put("id",UUID.randomUUID().toString()).put("source",store.keepSource(source.file,source.name)).put("originalName",source.name).put("info",info);
        if(sound!=null)item.put("soundSource",store.keepSource(sound.file,sound.name)).put("soundName",sound.name);
        JSONObject options=MediaEngine.defaults(info);
        if(specification!=null){JSONObject settings=specification.optJSONObject("settings");if(settings!=null){
            for(String key:new String[]{"start","duration","zoom","panX","panY","fps","detailSize","imageQuality","audioBitrate","soundStart","soundDuration"})if(settings.has(key))options.put(key,settings.getDouble(key));
            for(String key:new String[]{"mute","normalize","autoFps"})if(settings.has(key))options.put(key,settings.getBoolean(key));
            MediaEngine.checkSettings(options);
        }
            JSONArray emojis=specification.optJSONArray("emojis");if(emojis!=null&&emojis.length()>0){JSONArray allowed=new JSONArray();for(int i=0;i<Math.min(3,emojis.length());i++)allowed.put(PackStore.text(emojis.optString(i),"😀"));item.put("emojis",allowed);}
            item.put("label",PackStore.text(specification.optString("label",specification.optString("accessibility_text")),source.name));
        }
        return item.put("settings",options);
    }
    private String addItem(String packId,JSONObject item)throws Exception{
        boolean animated=!item.getJSONObject("info").getString("kind").equals("image");JSONObject p=store.pack(packId);
        if(p.getBoolean("animated")!=animated)throw new IOException(UiText.t("O tipo de ")+item.getString("originalName")+UiText.t(" não corresponde ao pacote. Separe estáticas e animadas."));
        JSONObject converted=item.getJSONObject("info").getString("kind").equals("video")?engine.prepareVideo(packId,item,progress):engine.convert(packId,item,item.getJSONObject("settings"),progress);store.add(packId,converted);
        if(!p.has("cover"))engine.cover(packId,converted);return packId;
    }
    List<String> loose(List<Source> files,String target,String name)throws Exception{
        ArrayList<Source> pictures=new ArrayList<>();Map<String,Source> sounds=new HashMap<>();
        for(Source s:files){if(Rules.image(s.name)||Rules.video(s.name))pictures.add(s);else if(Rules.audio(s.name)){
            String stem=Rules.stem(s.name);if(sounds.put(stem,s)!=null)throw new IOException(UiText.t("Há dois sons com o mesmo nome. Importe-os separadamente e escolha a associação."));
        }}
        if(pictures.isEmpty())throw new IOException(UiText.t("Escolha ao menos uma imagem ou vídeo. Para áudio avulso, abra uma figurinha e use Adicionar som."));
        if(pictures.size()>30)throw new IOException(UiText.t("Selecione até 30 figurinhas por importação."));
        LinkedHashSet<String> changed=new LinkedHashSet<>();Map<Boolean,String> groups=new HashMap<>();
        if(target!=null&&!target.isEmpty())groups.put(store.pack(target).getBoolean("animated"),target);
        for(int i=0;i<pictures.size();i++){
            Source source=pictures.get(i);progress.update(UiText.t("Importando ")+(i+1)+UiText.t(" de ")+pictures.size()+"…");
            Source sound=sounds.get(Rules.stem(source.name));if(sound==null&&pictures.size()==1&&sounds.size()==1)sound=sounds.values().iterator().next();
            JSONObject item=item(source,sound,null);boolean animated=!item.getJSONObject("info").getString("kind").equals("image");
            if(!groups.containsKey(animated)){
                if(target!=null&&!target.isEmpty())throw new IOException(UiText.t("O arquivo tem outro tipo. Crie um pacote ")+(animated?UiText.t("animado"):UiText.t("estático"))+UiText.t(" para ele."));
                groups.put(animated,store.create(name+(pictures.size()>1?(animated?UiText.t(" · animadas"):UiText.t(" · estáticas")):""),animated).getString("id"));
            }
            changed.add(addItem(groups.get(animated),item));
        }
        return new ArrayList<>(changed);
    }
    List<String> archive(File zip,File staging)throws Exception{
        Rules.unzip(zip,staging);ArrayList<File> all=new ArrayList<>();walk(staging,all);
        File manifest=null;
        for(File file:all)if(file.getName().equals("manifest.json")||file.getName().equals("contents.json")){
            if(manifest!=null)throw new IOException(UiText.t("O ZIP contém mais de um manifesto. Use um manifest.json ou contents.json único na raiz."));manifest=file;
        }
        if(manifest==null){ArrayList<Source> media=new ArrayList<>();for(File file:all){String n=file.getName();if(n.startsWith(".")||file.getPath().contains("__MACOSX"))continue;if(Rules.image(n)||Rules.video(n)||Rules.audio(n))media.add(new Source(file,n));}return loose(media,null,UiText.t("Pacote importado"));}
        if(manifest.length()>1024*1024)throw new IOException(UiText.t("Manifesto grande demais."));
        JSONObject json=new JSONObject(new String(Files.readAllBytes(manifest.toPath()),StandardCharsets.UTF_8));
        JSONArray definitions=json.optJSONArray("sticker_packs");boolean official=definitions!=null;
        if(definitions==null)definitions=json.optJSONArray("packs");if(definitions==null)definitions=new JSONArray().put(json);
        if(definitions.length()<1||definitions.length()>10)throw new IOException(UiText.t("O ZIP deve conter de um a dez pacotes."));
        ArrayList<String> ids=new ArrayList<>();File base=manifest.getParentFile();
        for(int index=0;index<definitions.length();index++){
            JSONObject definition=definitions.getJSONObject(index);JSONArray entries=definition.getJSONArray("stickers");
            if(entries.length()<1||entries.length()>30)throw new IOException(UiText.t("Cada pacote importado deve ter de uma a 30 figurinhas. São necessárias três para adicionar ao WhatsApp."));
            String name=definition.optString("name",UiText.t("Pacote importado")),author=definition.optString(official?"publisher":"author",UiText.t("Você"));
            HashMap<Boolean,String> groups=new HashMap<>();
            for(int i=0;i<entries.length();i++){
                JSONObject entry=entries.getJSONObject(i);String image=entry.optString(official?"image_file":"image",entry.optString("video",""));String sound=entry.optString(official?"sound_file":"sound","");
                File imageFile=resolveAsset(base,image,official?definition.optString("identifier"):"");File soundFile=sound.isEmpty()?null:resolveAsset(base,sound,official?definition.optString("identifier"):"");
                if(!Rules.image(image)&&!Rules.video(image))throw new IOException(UiText.t("O manifesto referencia uma imagem ou vídeo incompatível."));
                progress.update(UiText.t("Pacote ")+(index+1)+UiText.t(" · figurinha ")+(i+1)+UiText.t(" de ")+entries.length()+"…");
                JSONObject item=item(new Source(imageFile,imageFile.getName()),soundFile==null?null:new Source(soundFile,soundFile.getName()),entry);boolean animated=!item.getJSONObject("info").getString("kind").equals("image");
                if(!groups.containsKey(animated)){JSONObject p=store.create(name,animated);p.put("author",author);store.save(p);groups.put(animated,p.getString("id"));ids.add(p.getString("id"));}
                addItem(groups.get(animated),item);
            }
            if(groups.size()>1)for(Map.Entry<Boolean,String> group:groups.entrySet()){JSONObject p=store.pack(group.getValue());p.put("name",name+(group.getKey()?UiText.t(" · animadas"):UiText.t(" · estáticas")));store.save(p);}
            String cover=definition.optString(official?"tray_image_file":"cover","");
            if(!cover.isEmpty())for(String id:groups.values())setCover(id,resolveAsset(base,cover,official?definition.optString("identifier"):""));
        }
        return ids;
    }
    private static File resolveAsset(File base,String path,String prefix)throws Exception{
        if(path==null||path.isEmpty())throw new IOException(UiText.t("Falta um arquivo no manifesto."));
        File file=Rules.inside(base,path);if(file.isFile())return file;
        if(!prefix.isEmpty()){file=Rules.inside(base,prefix+"/"+path);if(file.isFile())return file;}
        throw new IOException(UiText.t("Arquivo não encontrado no ZIP: ")+path);
    }
    private static void walk(File root,List<File> out)throws IOException{File[] files=root.listFiles();if(files==null)return;Arrays.sort(files,Comparator.comparing(File::getName));for(File file:files){if(file.isDirectory())walk(file,out);else out.add(file);}}
    String grid(Source source,String target,JSONObject spec)throws Exception{
        int rows=spec.optInt("rows",3),columns=spec.optInt("columns",3),margin=spec.optInt("margin",0),gap=spec.optInt("gap",0);JSONArray selected=spec.optJSONArray("selected");
        if(selected==null||selected.length()<1||selected.length()>30)throw new IOException(UiText.t("Selecione de uma a 30 células da grade."));
        JSONObject info=engine.inspect(source.file,source.name);if(!info.getString("kind").equals("image"))throw new IOException(UiText.t("Escolha uma imagem estática para recortar a grade."));
        String id=target==null||target.isEmpty()?store.create(spec.optString("name",UiText.t("Figurinhas da grade")),false).getString("id"):target;
        if(store.pack(id).getBoolean("animated"))throw new IOException(UiText.t("Uma grade gera figurinhas estáticas. Escolha um pacote estático."));
        if(store.pack(id).getJSONArray("stickers").length()+selected.length()>30)throw new IOException(UiText.t("O total ultrapassa 30 figurinhas neste pacote."));
        BitmapRegionDecoder decoder=BitmapRegionDecoder.newInstance(source.file.getPath(),false);
        try{
            for(int i=0;i<selected.length();i++){
                int index=selected.getInt(i);int[] cell=Rules.gridCell(decoder.getWidth(),decoder.getHeight(),rows,columns,margin,gap,index);
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.ARGB_8888;int largest=Math.max(cell[2]-cell[0],cell[3]-cell[1]);opts.inSampleSize=1;while(largest/(opts.inSampleSize*2)>=1024)opts.inSampleSize*=2;
                Bitmap crop=decoder.decodeRegion(new Rect(cell[0],cell[1],cell[2],cell[3]),opts);if(crop==null)throw new IOException(UiText.t("Não foi possível separar uma célula."));
                if(spec.optBoolean("removeWhite",false)){int[] pixels=new int[crop.getWidth()*crop.getHeight()];crop.getPixels(pixels,0,crop.getWidth(),0,0,crop.getWidth(),crop.getHeight());for(int n=0;n<pixels.length;n++)if(Color.red(pixels[n])>245&&Color.green(pixels[n])>245&&Color.blue(pixels[n])>245)pixels[n]=Color.TRANSPARENT;crop.setPixels(pixels,0,crop.getWidth(),0,0,crop.getWidth(),crop.getHeight());}
                String filename=UUID.randomUUID()+".png";File file=store.source(filename);try(OutputStream out=new FileOutputStream(file)){crop.compress(Bitmap.CompressFormat.PNG,100,out);}crop.recycle();
                progress.update(UiText.t("Separando célula ")+(i+1)+UiText.t(" de ")+selected.length()+"…");addItem(id,item(new Source(file,"celula-"+(index+1)+".png"),null,null));
            }
        }finally{decoder.recycle();}
        return id;
    }
    void setCover(String id,File file)throws Exception{String cover="cover-"+UUID.randomUUID()+".png";Bitmap image=engine.decodeImage(file),framed=MediaEngine.frame(image,new JSONObject()),small=Bitmap.createScaledBitmap(framed,96,96,true);try(OutputStream out=new FileOutputStream(new File(store.directory(id),cover))){small.compress(Bitmap.CompressFormat.PNG,100,out);}image.recycle();framed.recycle();small.recycle();JSONObject p=store.pack(id);p.put("cover",cover);p.remove("coverSticker");store.save(p);}
    void exportPack(String id,OutputStream output)throws Exception{
        JSONObject p=store.pack(id);JSONArray items=p.getJSONArray("stickers");for(int i=0;i<items.length();i++)if(items.getJSONObject(i).optBoolean("draft"))throw new IOException(UiText.t("Converta os vídeos carregados antes de exportar o pacote."));JSONObject manifest=new JSONObject().put("format","figurinhas-audio").put("version",1).put("name",p.getString("name")).put("author",p.getString("author")).put("type",p.getBoolean("animated")?"animated":"static").put("cover","cover.png");
        JSONArray entries=new JSONArray();Set<String> included=new HashSet<>();
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(output))){
            if(p.has("cover"))zipFile(zip,"cover.png",store.asset(id,p.getString("cover")),included);
            JSONArray stickers=p.getJSONArray("stickers");for(int i=0;i<stickers.length();i++){
                JSONObject s=stickers.getJSONObject(i),entry=new JSONObject().put("image","assets/"+s.getString("image")).put("emojis",s.optJSONArray("emojis")).put("label",s.optString("label",s.optString("originalName")));
                zipFile(zip,entry.getString("image"),store.asset(id,s.getString("image")),included);
                if(s.has("sound")){entry.put("sound","assets/"+s.getString("sound"));zipFile(zip,entry.getString("sound"),store.asset(id,s.getString("sound")),included);}entries.put(entry);
            }
            manifest.put("stickers",entries);zip.putNextEntry(new ZipEntry("manifest.json"));zip.write(manifest.toString(2).getBytes(StandardCharsets.UTF_8));zip.closeEntry();
        }
    }
    private static void zipFile(ZipOutputStream zip,String name,File file,Set<String> included)throws Exception{if(!included.add(name))return;zip.putNextEntry(new ZipEntry(name));try(InputStream in=new FileInputStream(file)){Rules.copy(in,zip,Rules.ZIP_LIMIT);}zip.closeEntry();}
}

package com.danifaust.figurr;

import java.io.*;import java.nio.file.*;import java.security.*;import java.nio.charset.StandardCharsets;import java.util.*;import org.json.JSONObject;

/** At most two verified fitted images. Private cache, never a sticker pack by itself. */
final class FitCache {
    private final File directory;
    FitCache(File cache)throws IOException{directory=new File(cache,"fitted-images");if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException(UiText.t("Sem espaço para preparar o ajuste."));}
    private static String key(String source,JSONObject settings)throws Exception{
        byte[] hash=MessageDigest.getInstance("SHA-256").digest(("webp-m4-v2|"+source+"|"+MediaPlan.encodingKey(settings)).getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte b:hash)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();
    }
    File file(String key)throws IOException{if(!key.matches("[0-9a-f]{64}"))throw new IOException(UiText.t("Prévia inválida."));File f=new File(directory,key+".webp");if(!f.isFile())throw new IOException(UiText.t("A prévia foi liberada. Ajuste novamente."));return f;}
    byte[] get(String source,JSONObject settings)throws Exception{File f=new File(directory,key(source,settings)+".webp");if(!f.isFile()||f.length()>Rules.ANIMATED_IMAGE_LIMIT_BYTES)return null;f.setLastModified(System.currentTimeMillis());return Files.readAllBytes(f.toPath());}
    String put(String source,JSONObject settings,byte[] bytes)throws Exception{
        if(bytes.length>Rules.ANIMATED_IMAGE_LIMIT_BYTES)throw new IOException(UiText.t("O ajuste ainda ultrapassa 512 KB."));String key=key(source,settings);File f=new File(directory,key+".webp");Files.write(f.toPath(),bytes);
        File[] files=directory.listFiles((dir,name)->name.endsWith(".webp"));if(files!=null){Arrays.sort(files,Comparator.comparingLong(File::lastModified).reversed());int keep=1;for(File other:files)if(!other.equals(f)){if(keep++>=2)other.delete();}}return key;
    }
}

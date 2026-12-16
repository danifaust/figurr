package com.danifaust.figurr;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** File-format and size rules shared by imports, exports and tests. No network access. */
public final class Rules {
    public static final long ZIP_LIMIT=100L*1024*1024, EXPANDED_LIMIT=200L*1024*1024;
    public static final int MAX_ITEMS=30, MAX_PACKS=10;
    static final int ANIMATED_IMAGE_LIMIT_BYTES = 512_000;
    private static final int STATIC_IMAGE_LIMIT_BYTES = 100_000;

    static int imageLimitBytes(boolean animated) {
        return animated ? ANIMATED_IMAGE_LIMIT_BYTES : STATIC_IMAGE_LIMIT_BYTES;
    }
    public static String safeName(String name) throws IOException {
        if(name==null || !name.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,127}") || name.contains("..")) throw new IOException(UiText.t("Nome de arquivo inválido."));
        return name;
    }
    public static File inside(File root,String relative) throws IOException {
        if(relative==null || relative.trim().isEmpty() || relative.contains("\\") || relative.startsWith("/") || relative.matches("^[A-Za-z]:.*")) throw new IOException(UiText.t("Caminho inválido no pacote."));
        File file=new File(root,relative).getCanonicalFile();
        if(!file.getPath().startsWith(root.getCanonicalPath()+File.separator)) throw new IOException(UiText.t("O ZIP contém um caminho fora do pacote."));
        return file;
    }
    public static void copy(InputStream in,OutputStream out,long limit) throws IOException {
        byte[] bytes=new byte[32768];long count=0;int n;
        while((n=in.read(bytes))!=-1){count+=n;if(count>limit)throw new IOException(UiText.t("O arquivo ultrapassa o limite de tamanho."));out.write(bytes,0,n);}
    }
    public static void unzip(File archive,File directory) throws IOException {
        if(archive.length()>ZIP_LIMIT)throw new IOException(UiText.t("O ZIP deve ter até 100 MB."));
        Set<String> names=new HashSet<>();long total=0;int files=0;
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))){
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null){
                if(++files>1000)throw new IOException(UiText.t("O ZIP tem arquivos demais."));
                File target=inside(directory,entry.getName());
                if(!names.add(target.getPath()))throw new IOException(UiText.t("O ZIP contém caminhos duplicados."));
                if(entry.isDirectory()){if(!target.mkdirs()&&!target.isDirectory())throw new IOException(UiText.t("Não foi possível abrir a pasta."));continue;}
                if(entry.getSize()>EXPANDED_LIMIT)throw new IOException(UiText.t("Arquivo muito grande no ZIP."));
                target.getParentFile().mkdirs();
                try(OutputStream out=new BufferedOutputStream(new FileOutputStream(target))){
                    byte[] buffer=new byte[32768];int n;long item=0;
                    while((n=zip.read(buffer))!=-1){total+=n;item+=n;if(total>EXPANDED_LIMIT||item>ZIP_LIMIT)throw new IOException(UiText.t("O ZIP expandido ultrapassa o limite."));out.write(buffer,0,n);}
                }
                zip.closeEntry();
            }
        }
    }
    public static String extension(String name){int dot=name.lastIndexOf('.');return dot<0?"":name.substring(dot+1).toLowerCase(Locale.ROOT);}
    public static boolean image(String name){return Arrays.asList("png","jpg","jpeg","webp","gif","bmp","heic","heif","avif").contains(extension(name));}
    public static boolean video(String name){return Arrays.asList("mp4","mov","mkv","webm","3gp","m4v").contains(extension(name));}
    public static boolean audio(String name){return Arrays.asList("mp3","wav","ogg","opus","m4a","aac","flac").contains(extension(name));}
    public static String stem(String name){String base=new File(name).getName();int dot=base.lastIndexOf('.');return (dot<0?base:base.substring(0,dot)).toLowerCase(Locale.ROOT);}
    public static int[] gridCell(int width,int height,int rows,int columns,int margin,int gap,int index) throws IOException {
        if(rows<1||columns<1||rows>10||columns>10||index<0||index>=rows*columns||margin<0||gap<0)throw new IOException(UiText.t("Confira linhas, colunas, margem e espaçamento da grade."));
        double cw=(width-2.0*margin-(columns-1.0)*gap)/columns, ch=(height-2.0*margin-(rows-1.0)*gap)/rows;
        if(cw<2||ch<2)throw new IOException(UiText.t("As células ficaram pequenas demais."));
        int x=(int)Math.round(margin+(index%columns)*(cw+gap)),y=(int)Math.round(margin+(index/columns)*(ch+gap));
        int right=(int)Math.round(margin+(index%columns)*(cw+gap)+cw),bottom=(int)Math.round(margin+(index/columns)*(ch+gap)+ch);
        return new int[]{x,y,Math.min(width,right),Math.min(height,bottom)};
    }
}

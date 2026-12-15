package br.com.figurinhas.audio;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.file.Files;
import java.util.zip.*;

public class RulesTest {
    @Test public void pathsCannotEscapeArchive()throws Exception{
        File root=Files.createTempDirectory("sticker-zip-").toFile();
        assertEquals(new File(root,"assets/a.png").getCanonicalFile(),Rules.inside(root,"assets/a.png"));
        for(String path:new String[]{"../outside.png","assets/../../outside","/absolute","C:/absolute","a\\b"}){try{Rules.inside(root,path);fail(path);}catch(IOException expected){}}
    }
    @Test public void maliciousZipIsRejectedBeforeWritingOutside()throws Exception{
        File dir=Files.createTempDirectory("sticker-archive-").toFile(),archive=new File(dir,"bad.zip"),out=new File(dir,"output");out.mkdir();
        try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(archive))){zip.putNextEntry(new ZipEntry("../escape.txt"));zip.write(1);zip.closeEntry();}
        try{Rules.unzip(archive,out);fail();}catch(IOException expected){}
        assertFalse(new File(dir,"escape.txt").exists());
    }
    @Test public void archivePreservesNestedAssets()throws Exception{
        File dir=Files.createTempDirectory("sticker-valid-").toFile(),archive=new File(dir,"good.zip"),out=new File(dir,"output");out.mkdir();
        try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(archive))){zip.putNextEntry(new ZipEntry("assets/hello.txt"));zip.write("hello".getBytes());zip.closeEntry();}
        Rules.unzip(archive,out);assertEquals("hello",new String(Files.readAllBytes(new File(out,"assets/hello.txt").toPath())));
    }
    @Test public void gridUsesOriginalPixelsWithMarginAndGap()throws Exception{
        assertArrayEquals(new int[]{10,10,100,100},Rules.gridCell(205,205,2,2,10,5,0));
        assertArrayEquals(new int[]{105,105,195,195},Rules.gridCell(205,205,2,2,10,5,3));
        try{Rules.gridCell(100,100,2,2,60,0,0);fail();}catch(IOException expected){}
        try{Rules.gridCell(100,100,2,2,0,0,4);fail();}catch(IOException expected){}
    }
    @Test public void sourceNamesPairWithoutCaseOrExtension(){assertEquals(Rules.stem("Oi.PNG"),Rules.stem("oi.opus"));assertTrue(Rules.video("movie.MP4"));assertFalse(Rules.image("script.html"));}
    @Test public void filenamesRejectNestedOrTraversalNames()throws Exception{assertEquals("hello-1.opus",Rules.safeName("hello-1.opus"));for(String s:new String[]{"../secret","a/b","a..b","","/x","file.exe/"})try{Rules.safeName(s);fail(s);}catch(IOException expected){}}
    @Test public void archiveRejectsCanonicalDuplicatePaths()throws Exception{
        File dir=Files.createTempDirectory("sticker-duplicate-").toFile(),archive=new File(dir,"duplicate.zip"),out=new File(dir,"output");out.mkdir();
        try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(archive))){for(String name:new String[]{"a.txt","nested/../a.txt"}){zip.putNextEntry(new ZipEntry(name));zip.write(42);zip.closeEntry();}}
        try{Rules.unzip(archive,out);fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("duplicados"));}
    }
    @Test public void boundedCopiesStopBeforeOversizeWrite()throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();try{Rules.copy(new ByteArrayInputStream(new byte[100]),out,50);fail();}catch(IOException expected){}assertTrue(out.size()<=50);
    }
}

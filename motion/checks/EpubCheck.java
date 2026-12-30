import app.readmilton.study.EpubTextKt;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;

class EpubCheck {
    static void entry(ZipOutputStream zip,String path,String text)throws IOException{
        zip.putNextEntry(new ZipEntry(path));
        zip.write(text.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
    public static void main(String[] args)throws Exception{
        File f=File.createTempFile("milton", ".epub");
        f.deleteOnExit();
        try(var archive=new ZipOutputStream(new FileOutputStream(f))){
            entry(archive,"META-INF/container.xml","<container><rootfiles><rootfile full-path='OPS/main.opf'/></rootfiles></container>");
            entry(archive,"OPS/main.opf","<package><manifest><item id='a' href='a.xhtml' media-type='application/xhtml+xml'/><item id='b' href='b%20part.xhtml' media-type='application/xhtml+xml'/></manifest><spine><itemref idref='b'/><itemref idref='a'/></spine></package>");
            entry(archive,"OPS/a.xhtml","<html><body><script>ignore</script><p>Second</p></body></html>");
            entry(archive,"OPS/b part.xhtml","<!DOCTYPE html><html><head><title>ignore</title></head><body><p>First &amp; <i>simple</i></p></body></html>");
        }
        var content=EpubTextKt.epubText(f).replaceAll("\\s+"," ");
        if(!content.equals("First & simple Second"))throw new AssertionError(content);
        System.out.println("EPUB text, spine order and relative paths passed");
        for (var a:args) System.out.println(EpubTextKt.epubText(new File(a)).length()+" characters");
    }
}

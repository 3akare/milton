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
            entry(archive,"OPS/main.opf","<package><metadata><title>Fire &amp; Ice</title><creator>A. Reader</creator></metadata><manifest><item id='cover' properties='cover-image' href='picture.jpg' media-type='image/jpeg'/><item id='a' href='a.xhtml' media-type='application/xhtml+xml'/><item id='b' href='b%20part.xhtml' media-type='application/xhtml+xml'/></manifest><spine><itemref idref='b'/><itemref idref='a'/></spine></package>");
            entry(archive,"OPS/a.xhtml","<html><body><script>ignore</script><p>Second</p></body></html>");
            entry(archive,"OPS/b part.xhtml","<!DOCTYPE html><html><head><title>ignore</title></head><body><h1>First &amp; <i>simple</i></h1></body></html>");
        }
        var content=EpubTextKt.epubText(f).replaceAll("\\s+"," ");
        if(!content.equals("First & simple Second"))throw new AssertionError(content);
        var edition=EpubTextKt.edition(f);
        var source=edition.getSource();
        var heading=source.getChapters().get(0);
        var italic=source.getMarks().stream().filter(m->m.getTag().equals("i")).findFirst().orElseThrow();
        if(!edition.getTitle().equals("Fire & Ice") || !edition.getAuthor().equals("A. Reader") ||
            !edition.getCover().equals("OPS/picture.jpg") || heading.getStart()!=0 ||
            !heading.getTitle().equals("First & simple") ||
            !source.getText().substring(italic.getStart(),italic.getEnd()).equals("simple"))
            throw new AssertionError("Incorrect EPUB metadata or inline style boundaries");
        System.out.println("EPUB metadata, headings, emphasis, spine order and relative paths passed");
        for (var a:args) {
            var book=EpubTextKt.edition(new File(a));
            System.out.printf("%s by %s, %d characters, %d headings, %d styles, cover %s%n",
                book.getTitle(),book.getAuthor(),book.getSource().getText().length(),
                book.getSource().getChapters().size(),book.getSource().getMarks().size(),book.getCover());
        }
    }
}

import app.readmilton.study.EpubTextKt;
import app.readmilton.study.FormatsKt;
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
            entry(archive,"OPS/main.opf","<package><metadata><title>Fire &amp; Ice</title><creator>A. Reader</creator></metadata><manifest><item id='css' href='novel.css' media-type='text/css'/><item id='cover' properties='cover-image' href='picture.jpg' media-type='image/jpeg'/><item id='a' href='a.xhtml' media-type='application/xhtml+xml'/><item id='b' href='b%20part.xhtml' media-type='application/xhtml+xml'/></manifest><spine><itemref idref='b'/><itemref idref='a'/></spine></package>");
            entry(archive,"OPS/novel.css",".heavy { font-weight: bold }");
            entry(archive,"OPS/plate.jpg","dummy");
            entry(archive,"OPS/a.xhtml","<html><body><script>ignore</script><img src='plate.jpg' alt='Drawing'/><p class='heavy'>Second</p></body></html>");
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
        if(source.getPictures().size()!=1 || !source.getPictures().get(0).getPath().equals("OPS/plate.jpg")
            || source.getMarks().stream().noneMatch(m->m.getTag().equals("b")))throw new AssertionError("Image or CSS reference lost");
        var items=FormatsKt.imageOrder(java.util.List.of("10.jpg","2.jpeg","1.png","__MACOSX/a.jpg","notes.txt"));
        if(!items.equals(java.util.List.of("1.png","2.jpeg","10.jpg")))throw new AssertionError("Comic page order");
        File fb=File.createTempFile("milton", ".fb2");
        fb.deleteOnExit();
        java.nio.file.Files.writeString(fb.toPath(),"<FictionBook><description><title-info><author><first-name>Mary</first-name><last-name>Shelley</last-name></author><book-title>Frankenstein</book-title></title-info></description><body><section><title><p>Letter I</p></title><p>To <emphasis>Mrs. Saville</emphasis></p></section></body></FictionBook>");
        var fiction=FormatsKt.fiction(fb);
        if(!fiction.getTitle().equals("Frankenstein") || !fiction.getAuthor().equals("Mary Shelley") ||
            !fiction.getSource().getChapters().get(0).getTitle().equals("Letter I") ||
            !fiction.getSource().getText().contains("To Mrs. Saville"))throw new AssertionError("FB2 text or metadata");
        System.out.println("EPUB images, styles, metadata, spine order, FB2 structure and comic ordering passed");
        for (var a:args) {
            var book=EpubTextKt.edition(new File(a));
            System.out.printf("%s by %s, %d characters, %d headings, %d styles, cover %s%n",
                book.getTitle(),book.getAuthor(),book.getSource().getText().length(),
                book.getSource().getChapters().size(),book.getSource().getMarks().size(),book.getCover());
        }
    }
}

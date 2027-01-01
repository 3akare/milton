package milton

import app.readmilton.study.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import java.io.File

private fun checkEpub(){
    fun book(nav:Boolean,contents:String)=File.createTempFile("milton",".epub").also{f->
        java.util.zip.ZipOutputStream(f.outputStream()).use{z->
            fun put(n:String,s:String){z.putNextEntry(java.util.zip.ZipEntry(n));z.write(s.toByteArray());z.closeEntry()}
            put("META-INF/container.xml","<container><rootfiles><rootfile full-path='OPS/a.opf'/></rootfiles></container>")
            put("OPS/a.opf","<package xmlns:dc='d'><dc:title>T&eacute;st</dc:title><manifest>"+
                (if(nav)"<item id='n' href='nav.xhtml' properties='nav' media-type='application/xhtml+xml'/>" else "<item id='n' href='toc.ncx' media-type='application/x-dtbncx+xml'/>")+
                "<item id='1' href='text/one.xhtml' media-type='application/xhtml+xml'/><item id='2' href='text/two.xhtml' media-type='application/xhtml+xml'/></manifest>"+
                "<spine><itemref idref='1'/><itemref idref='2'/></spine></package>")
            put(if(nav)"OPS/nav.xhtml" else "OPS/toc.ncx",contents)
            put("OPS/text/one.xhtml","<!DOCTYPE html><html><body><p>First&mdash;part &unknown; A&amp;B</p><p id='mid'>Middle</p></body></html>")
            put("OPS/text/two.xhtml","<html><body><h2>Raw heading</h2><p>Second</p></body></html>")
        }
    }
    val links=listOf("Opening" to "text/one.xhtml","The middle" to "text/one.xhtml#mid","Part Two" to "text/two.xhtml")
    val nav="<html xmlns:epub='http://www.idpf.org/2007/ops'><body><nav epub:type='landmarks'><a href='text/two.xhtml'>No</a></nav><nav epub:type='toc'><ol>"+
        links.joinToString(""){(t,h)->"<li><a href='$h'><span>$t</span></a></li>"}+"</ol></nav></body></html>"
    val ncx="<ncx><docTitle><text>Whole</text></docTitle><navMap>"+links.joinToString(""){(t,h)->"<navPoint><navLabel><text>$t</text></navLabel><content src='$h'/></navPoint>"}+"</navMap></ncx>"
    for((isNav,c) in listOf(true to nav,false to ncx)){
        val f=book(isNav,c)
        val e=edition(f)
        f.delete()
        val t=e.source.text
        check(e.title=="T\u00e9st"&&t.startsWith("First\u2014part &unknown; A&B")){t}
        check(e.source.chapters.map{it.title}==links.map{it.first}){e.source.chapters}
        check(e.source.chapters.map{t.substring(it.start).lineSequence().first().take(6)}==listOf("First\u2014","Middle","Raw he")){e.source.chapters}
    }
    // A broken table falls back to the headings.
    val f=book(true,"<broken")
    check(edition(f).source.chapters.map{it.title}==listOf("Raw heading"))
    f.delete()
    println("EPUB entities, navigation, NCX and fallback passed")
}
internal fun checkFormats(){
    checkEpub()
    // The manifest, picker and importer must agree on what Milton opens.
    val manifest=File("src/androidMain/AndroidManifest.xml").readText()
    val filters=Regex("(?s)<intent-filter>(.*?)</intent-filter>").findAll(manifest).map{it.value}.filter{"mimeType" in it}.toList()
    check(filters.size==2)
    val known=BookType.entries.flatMap{it.mimes}.toSet()
    for(f in filters){
        val listed=Regex("mimeType=\"([^\"]+)\"").findAll(f).map{it.groupValues[1]}.toSet()
        check(listed==known){"Manifest differs: ${listed-known} ${known-listed}"}
    }
    check(BookType.of("Notes.MD","text/plain")==BookType.Markdown&&BookType.of("notes.txt","text/markdown")==BookType.Text)
    check(BookType.of("shared","text/markdown; charset=utf-8")==BookType.Markdown&&BookType.of("x.zip",null)==null)
    val word="caf\u00e9"
    check(decodeText(word.toByteArray())==word&&decodeText(byteArrayOf(-1,-2)+word.toByteArray(Charsets.UTF_16LE))==word)
    check(decodeText(word.toByteArray(charset("windows-1252")))==word&&decodeText("a\r\nb\rc".toByteArray())=="a\nb\nc")
    val e=markdown(File("checks/fixtures/reading.md").readText())
    val t=e.source.text
    check(e.title=="Reading a research note"&&e.source.chapters.map{it.title}==listOf("Reading a research note","Supporting note"))
    check("**" !in t&&"](" !in t&&"```" !in t&&"    println(" in t){t}
    check("\n\u00A0\u00A0\u00A0• Nested observation\n" in t&&"☑ Check the text" in t&&"☐ Revisit the table" in t){t}
    check("Baseline\n\u00A0\u00A0\u00A0Time: 25 ms\n\u00A0\u00A0\u00A0Change: 0%" in t){t}
    check(e.source.marks.any{it.tag=="strong"&&t.substring(it.start,it.end)=="not significant"})
    val heard=cues(t).filter{c->e.source.quiet.none{c.at in it.at until it.end}}.joinToString(" "){it.words}
    check("println" !in heard&&"Baseline" !in heard&&"pageIndex" in heard&&"A final paragraph" in heard){heard}
    val raw=plainText(File("checks/fixtures/reading.txt").readText().trim())
    check("**asterisks**" in raw.text&&raw.marks.single().tag=="pre")
    val prose=plainText((1..9).joinToString("\n"){"This line of a hard wrapped book has close to seventy letters $it."}+"\n\n    kept   apart\n\nEnd")
    check(prose.marks.single().let{prose.text.substring(it.start,it.end).trim()=="kept   apart"})
    val sentence="When the reader taps play, the first short clause should be ready long before the end of it."
    check(opening(sentence)==listOf("When the reader taps play,","the first short clause should be ready long before the end of it.")&&opening("Short, sweet.").size==1)
    println("Format registry, manifest, encodings, Markdown and plain text passed")
}
internal fun checkKept(measurer:TextMeasurer,font:FontFamily){
    for(name in listOf("reading.md","reading.txt")){
        val raw=File("checks/fixtures/$name").readText()
        val source=if(name.endsWith("md"))markdown(raw).source else plainText(raw.trim())
        val book=Book(name,name,"",0,name,splitPages(source.text),source=source)
        for(height in listOf(260,900)){
            val layout=Layout(book,measurer,TextStyle(fontFamily=font,fontSize=20.sp,lineHeight=30.sp),font,480,height)
            var at=0
            val read=StringBuilder()
            while(at<book.length){val leaf=layout.page(at);check(leaf.next>at);read.append(leaf.content.text).append("\n");at=leaf.next}
            check(read.filterNot{it.isWhitespace()}.toString()==source.text.filterNot{it.isWhitespace()}){"$name at $height"}
            if(name.endsWith("txt"))check("    Four spaces" in read&&"Two words\tare" in read){read.toString()}
            else check("    println(" in read){read.toString()}
        }
    }
    println("Indentation and line breaks survived pagination")
}

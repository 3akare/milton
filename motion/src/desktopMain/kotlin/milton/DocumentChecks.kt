package milton

import app.readmilton.study.*
import java.io.File
import java.util.zip.*

private fun zipped(vararg parts:Pair<String,String>)=File.createTempFile("milton",".zip").apply{
    deleteOnExit()
    ZipOutputStream(outputStream()).use{z->parts.forEach{(n,v)->z.putNextEntry(ZipEntry(n));z.write(v.toByteArray());z.closeEntry()}}
}
private const val W="xmlns:w='http://schemas.openxmlformats.org/wordprocessingml/2006/main' xmlns:r='http://schemas.openxmlformats.org/officeDocument/2006/relationships' xmlns:a='http://schemas.openxmlformats.org/drawingml/2006/main'"

internal fun checkDocuments(){
    fun Edition.at(l:Link)=source.text.substring(l.start,l.end)
    fun Edition.goes(l:Link)=source.text.substring(l.to).lineSequence().first()
    // A saved page: article only, no menus, no scripts, tidy spaces.
    val page=webPage("""<!doctype html><title>On   reading</title><meta charset=utf-8><meta name=author content="A. Writer">
        <nav>Home About</nav><script>alert(1)</script><article><h1>On reading</h1><p>One <b>bold</b> word&mdash;and
        a <a href="https://example.com/a?b=1">site</a>, <a href="#n1">1</a>, <a href="javascript:x()">no</a>.
        <ul><li>First<li>Second<ol><li><p>Inner</p></ol></ul><pre>if a:
    b()</pre><table><tr><th>Name<th>Age<tr><td>Ada<td>36</table><p id=n1>A note at the end.</p><p style="display:none">hidden</p></article><footer>Terms</footer>""".toByteArray())
    val t=page.source.text
    check(page.title=="On reading"&&page.author=="A. Writer"){page.title}
    check("One bold word\u2014and a site, 1, no." in t){t}
    check(listOf("Home","alert","hidden","Terms").none{it in t}){t}
    check("• First\n• Second\n\u00A0\u00A0\u00A01. Inner" in t){t}
    check("if a:\n    b()" in t&&"Ada\n\u00A0\u00A0\u00A0Age: 36" in t){t}
    check(page.source.links.map{page.at(it)}==listOf("site","1")&&page.source.links[0].web=="https://example.com/a?b=1"){page.source.links}
    check(page.goes(page.source.links[1])=="A note at the end.")
    check(page.source.marks.any{it.tag=="strong"&&t.substring(it.start,it.end)=="bold"})
    check("caf\u00e9" in webPage("<p>caf\u00e9 one</p>".toByteArray(charset("windows-1252"))).source.text)
    // Word: styles by name, lists, a table, a link, a footnote, a deletion and a text box fallback.
    fun p(text:String,props:String="")="<w:p>${if(props.isEmpty())"" else "<w:pPr>$props</w:pPr>"}<w:r><w:t>$text</w:t></w:r></w:p>"
    val word=wordFile(zipped(
        "word/document.xml" to "<w:document $W><w:body>"+p("Annual report","<w:pStyle w:val='Titel'/>")+p("Findings","<w:pStyle w:val='Ber1'/>")+
            "<w:p><w:r><w:t xml:space='preserve'>Sales rose </w:t></w:r><w:r><w:rPr><w:b/><w:i w:val='0'/></w:rPr><w:t>sharply</w:t></w:r><w:r><w:footnoteReference w:id='2'/></w:r><w:del><w:r><w:delText>gone</w:delText></w:r></w:del>"+
            "<w:hyperlink r:id='r1'><w:r><w:t> online</w:t></w:r></w:hyperlink><w:hyperlink w:anchor='end'><w:r><w:t> below</w:t></w:r></w:hyperlink></w:p>"+
            p("One","<w:numPr><w:ilvl w:val='0'/><w:numId w:val='5'/></w:numPr>")+p("Sub","<w:numPr><w:ilvl w:val='1'/><w:numId w:val='5'/></w:numPr>")+p("Two","<w:numPr><w:ilvl w:val='0'/><w:numId w:val='5'/></w:numPr>")+
            "<w:tbl><w:tr><w:tc>${p("City")}</w:tc><w:tc>${p("People")}</w:tc></w:tr><w:tr><w:tc>${p("Lagos")}</w:tc><w:tc>${p("16 million")}</w:tc></w:tr></w:tbl>"+
            "<w:p><w:r><w:drawing><a:blip r:embed='r2'/></w:drawing></w:r></w:p><w:p><w:bookmarkStart w:name='end'/><w:r><w:t>Closing words</w:t></w:r></w:p></w:body></w:document>",
        "word/styles.xml" to "<w:styles $W><w:style w:styleId='Titel'><w:name w:val='Title'/></w:style><w:style w:styleId='Ber1'><w:name w:val='heading 1'/></w:style></w:styles>",
        "word/numbering.xml" to "<w:numbering $W><w:abstractNum w:abstractNumId='0'><w:lvl w:ilvl='0'><w:numFmt w:val='decimal'/></w:lvl><w:lvl w:ilvl='1'><w:numFmt w:val='bullet'/></w:lvl></w:abstractNum><w:num w:numId='5'><w:abstractNumId w:val='0'/></w:num></w:numbering>",
        "word/footnotes.xml" to "<w:footnotes $W><w:footnote w:type='separator' w:id='0'>${p("line")}</w:footnote><w:footnote w:id='2'>${p("Before tax.")}</w:footnote></w:footnotes>",
        "word/media/one.png" to "x",
        "word/_rels/document.xml.rels" to "<Relationships><Relationship Id='r1' Target='https://example.com/' TargetMode='External'/><Relationship Id='r2' Target='media/one.png'/></Relationships>",
        "docProps/core.xml" to "<c:cp xmlns:c='c' xmlns:dc='d'><dc:creator>B. Author</dc:creator></c:cp>"))
    val w=word.source.text
    check(word.title=="Annual report"&&word.author=="B. Author"&&word.source.chapters.map{it.title}==listOf("Annual report","Findings","Notes")){word.source.chapters}
    check("Sales rose sharply[1] online below" in w&&"gone" !in w&&"line" !in w.replace("online","")){w}
    check("1. One\n\u00A0\u00A0\u00A0• Sub\n2. Two" in w){w}
    check("Lagos\n\u00A0\u00A0\u00A0People: 16 million" in w&&w.endsWith("[1] Before tax.")){w}
    check(word.source.links.map{word.at(it).trim()}==listOf("[1]","online","below")){word.source.links}
    check(word.goes(word.source.links[0])=="[1] Before tax."&&word.goes(word.source.links[2])=="Closing words"&&word.source.links[1].web=="https://example.com/")
    check(word.source.pictures.single().path=="word/media/one.png"&&word.source.marks.any{it.tag=="strong"&&w.substring(it.start,it.end)=="sharply"}&&word.source.marks.none{it.tag=="em"&&w.substring(it.start,it.end)=="sharply"})
    // EPUB notes, broken markup and page direction.
    val epub=edition(zipped("META-INF/container.xml" to "<c><rootfile full-path='a.opf'/></c>",
        "a.opf" to "<package><manifest><item id='1' href='one.xhtml' media-type='application/xhtml+xml'/><item id='2' href='two.xhtml' media-type='application/xhtml+xml'/></manifest><spine page-progression-direction='rtl'><itemref idref='1'/><itemref idref='2'/></spine></package>",
        "one.xhtml" to "<html><body><p>A claim<a href='two.xhtml#n'><sup>1</sup></a> and <a href='two.xhtml'>more</a>.</p></body></html>",
        "two.xhtml" to "<html><body><h2>Notes</h2><p>Unclosed <i>tag</p><p>Loose & ampersand<br></p><p id='n'>1. The source.</p></body></html>"))
    val e=epub.source.text
    check(epub.rtl&&"Unclosed tag" in e&&"Loose & ampersand" in e&&e.indexOf("A claim")==e.lastIndexOf("A claim")){e}
    check(epub.source.links.map{epub.at(it) to epub.goes(it)}==listOf("1" to "1. The source.","more" to "Notes")){epub.source.links}
    // Short marks open in place. Other links travel, and the way back is kept.
    val s=State()
    val b=Book("x.epub","T","",0,"",splitPages(e),source=epub.source)
    s.books.add(b)
    s.open(b)
    s.follow(b,epub.source.links[0])
    check(s.panel==Panel.Link&&s.position==0&&s.noteAt(b,s.link!!.to)=="1. The source.")
    s.panel=null
    s.follow(b,epub.source.links[1])
    check(s.panel==null&&s.position==epub.source.links[1].to&&s.origins==0)
    val md=markdown("# One\n\nSee [the end](#the-end) or [home](https://example.com) or [x](file:///etc).\n\n## The end\n\nDone.")
    check(md.source.links.map{md.at(it)}==listOf("the end","home")&&md.goes(md.source.links[0])=="The end"){md.source.links}
    check(!opens("javascript:alert(1)")&&!opens("file:///x")&&!opens("intent://x")&&opens("mailto:a@b.c"))
    println("Web pages, Word files, links, notes and mended chapters passed")
}

/** RTF, OpenDocument, FictionBook notes and pictures, and text files that do not name their encoding. */
internal fun checkMoreDocuments(){
    fun Edition.at(l:Link)=source.text.substring(l.start,l.end)
    fun Edition.goes(l:Link)=source.text.substring(l.to).lineSequence().first()
    val rtf=richText(("{\\rtf1\\ansi\\ansicpg1252\\uc1{\\fonttbl{\\f0\\fcharset0 Times;}{\\f1\\fcharset204 Times Cyr;}{\\f2\\fcharset128 Mincho;}}{\\colortbl;\\red0;}"+
        "{\\stylesheet{\\s0 Normal;}{\\s1\\outlinelevel0 heading 1;}{\\*\\cs10 Default;}}{\\info{\\title A caf\\'e9}{\\author B. Author}}{\\*\\generator Word;}{\\header Page top\\par}"+
        "\\pard\\s1 Findings\\par\\pard\\plain Sales {\\b rose} \\i sharply\\i0 , \\u8220?quoted\\u8221? and caf\\'e9.{\\super\\chftn{\\footnote\\pard {\\super\\chftn} Before tax.}}\\par\n"+
        "\\pard {\\f1\\'cf\\'f0\\'e8\\'e2\\'e5\\'f2} {\\f2\\'93\\'fa\\'96\\'7b}{\\v hidden}\\par"+
        "{\\field{\\*\\fldinst{HYPERLINK \"https://example.com/a\"}}{\\fldrslt{\\ul a site}}} and {\\field{\\*\\fldinst HYPERLINK \\\\l \"end\"}{\\fldrslt below}}\\par"+
        "{\\listtext\\pard 1.\\tab}\\pard\\ls1\\ilvl0 One\\par{\\listtext\\'b7\\tab}\\pard\\ls1\\ilvl1 Sub\\par{\\listtext 2.\\tab}\\pard\\ls1\\ilvl0 Two\\par"+
        "\\trowd\\pard\\intbl City\\cell People\\cell\\row\\trowd\\pard\\intbl Lagos\\cell 16 million\\cell\\row\\pard {\\*\\shppict{\\pict\\pngblip\\picw10\\pich10 89504e47\n0d0a}}{\\nonshppict{\\pict\\wmetafile8 00}}\\par"+
        "\\pard{\\*\\bkmkstart end}Closing \\{words\\} C:\\\\x\\line next\\par}").toByteArray(Charsets.ISO_8859_1))
    val r=rtf.source.text
    check(rtf.title=="A caf\u00e9"&&rtf.author=="B. Author"&&rtf.source.chapters.map{it.title}==listOf("Findings","Notes")){"${rtf.title} ${rtf.source.chapters}"}
    check("Sales rose sharply, \u201cquoted\u201d and caf\u00e9.[1]" in r&&"\u041f\u0440\u0438\u0432\u0435\u0442 \u65e5\u672c" in r){r}
    check(listOf("hidden","Page top","Word","Normal").none{it in r}){r}
    check("1. One\n\u00A0\u00A0\u00A0\u2022 Sub\n2. Two" in r&&"Lagos\n\u00A0\u00A0\u00A0People: 16 million" in r){r}
    check("Closing {words} C:\\x\nnext" in r&&r.endsWith("[1] Before tax.")){r}
    check(rtf.source.links.map{rtf.at(it)}==listOf("[1]","a site","below")&&rtf.goes(rtf.source.links[0])=="[1] Before tax."&&rtf.goes(rtf.source.links[2]).startsWith("Closing")){rtf.source.links}
    check(rtf.source.marks.any{it.tag=="strong"&&r.substring(it.start,it.end)=="rose"}&&rtf.source.marks.any{it.tag=="em"&&r.substring(it.start,it.end)=="sharply"})
    val drawn=File.createTempFile("milton",".rtf").apply{deleteOnExit();writeText("{\\rtf1 A{\\pict\\pngblip 89504e47\n0d0a}\\par}")}
    check(richPicture(drawn,richText(drawn.readBytes()).source.pictures.single().path).toList()==listOf(0x89,0x50,0x4e,0x47,0x0d,0x0a).map{it.toByte()})
    for(bad in listOf("{\\rtf1","{\\rtf1 }","plain","{\\rtf1 "+"{".repeat(5000)))check(runCatching{richText(bad.toByteArray())}.isFailure){bad.take(20)}
    check(richText("{\\rtf1 cut off".toByteArray()).source.text=="cut off")

    val o="xmlns:office='o:office' xmlns:text='o:text' xmlns:style='o:style' xmlns:fo='o:fo' xmlns:table='o:table' xmlns:draw='o:draw' xmlns:svg='o:svg' xmlns:xlink='http://www.w3.org/1999/xlink'"
    fun cell(s:String)="<table:table-cell><text:p>$s</text:p></table:table-cell>"
    val open=openText(zipped(
        "styles.xml" to "<office:document-styles $o><style:style style:name='Text_20_body' style:family='paragraph'/><style:style style:name='Title' style:family='paragraph'/></office:document-styles>",
        "content.xml" to "<office:document-content $o><office:automatic-styles><style:style style:name='P1' style:family='paragraph' style:parent-style-name='Title'/><style:style style:name='T1' style:family='text'><style:text-properties fo:font-weight='bold'/></style:style>"+
            "<text:list-style style:name='L1'><text:list-level-style-number text:level='1' style:num-format='1'/><text:list-level-style-bullet text:level='2'/></text:list-style></office:automatic-styles><office:body><office:text>"+
            "<text:tracked-changes><text:p>gone</text:p></text:tracked-changes><text:p text:style-name='P1'>Annual report</text:p><text:h text:outline-level='1'>Findings</text:h>"+
            "<text:p>Sales  rose\n <text:span text:style-name='T1'>sharply</text:span><text:note text:id='n1'><text:note-citation>1</text:note-citation><text:note-body><text:p>Before tax.</text:p></text:note-body></text:note> <text:a xlink:href='https://example.com/'>online</text:a> <text:a xlink:href='#end'>below</text:a><office:annotation><text:p>comment</text:p></office:annotation></text:p>"+
            "<text:list text:style-name='L1'><text:list-item><text:p>One</text:p><text:list><text:list-item><text:p>Sub</text:p></text:list-item></text:list></text:list-item><text:list-item><text:p>Two</text:p></text:list-item></text:list>"+
            "<table:table><table:table-row>${cell("City")}${cell("People")}</table:table-row><table:table-row>${cell("Lagos")}${cell("16 million")}</table:table-row></table:table>"+
            "<text:p><draw:frame><draw:image xlink:href='Pictures/a.png'/><svg:desc>A chart</svg:desc></draw:frame></text:p><text:p><text:bookmark text:name='end'/>Closing<text:s text:c='2'/>words</text:p></office:text></office:body></office:document-content>",
        "Pictures/a.png" to "x","meta.xml" to "<m xmlns:dc='d' xmlns:meta='m'><meta:initial-creator>B. Author</meta:initial-creator><dc:creator>Editor</dc:creator></m>"))
    val d=open.source.text
    check(open.title=="Annual report"&&open.author=="B. Author"&&open.source.chapters.map{it.title}==listOf("Annual report","Findings","Notes")){open.source.chapters}
    check("Sales rose sharply[1] online below" in d&&listOf("gone","comment").none{it in d}){d}
    check("1. One\n\u00A0\u00A0\u00A0\u2022 Sub\n2. Two" in d&&"Lagos\n\u00A0\u00A0\u00A0People: 16 million" in d&&d.endsWith("[1] Before tax.")){d}
    check(open.source.links.map{open.at(it)}==listOf("[1]","online","below")&&open.goes(open.source.links[2]).startsWith("Closing")&&open.source.pictures.single().description=="A chart"){open.source.links}
    check(open.source.marks.any{it.tag=="strong"&&d.substring(it.start,it.end)=="sharply"})
    check(runCatching{openText(zipped("content.xml" to "x","META-INF/manifest.xml" to "<manifest:encryption-data/>"))}.exceptionOrNull() is Refused)

    val fiction="<?xml version='1.0' encoding='windows-1251'?><FictionBook xmlns:l='http://www.w3.org/1999/xlink'><description><title-info><book-title>\u041a\u043d\u0438\u0433\u0430</book-title></title-info></description>"+
        "<body><section id='s1'><title><p>\u0413\u043b\u0430\u0432\u0430</p></title><p>\u0421\u043b\u043e\u0432\u043e<a l:href='#n1' type='note'>1</a> and <a l:href='#s1'>again</a>.</p><image l:href='#pic.png'/><p>End.</p></section></body>"+
        "<body name='notes'><section id='n1'><title><p>1</p></title><p>The note.</p></section></body><binary id='pic.png' content-type='image/png'>AQID</binary></FictionBook>"
    val plain=File.createTempFile("milton",".fb2").apply{deleteOnExit();writeBytes(fiction.toByteArray(charset("windows-1251")))}
    val packed=File.createTempFile("milton",".fb2").apply{deleteOnExit();ZipOutputStream(outputStream()).use{it.putNextEntry(ZipEntry("book.fb2"));it.write(plain.readBytes());it.closeEntry()}}
    for(f in listOf(plain,packed)){
        val b=fiction(f)
        check(b.title=="\u041a\u043d\u0438\u0433\u0430"&&"\u0421\u043b\u043e\u0432\u043e1 and again." in b.source.text){b.source.text}
        check(b.source.links.map{b.at(it) to b.goes(it)}==listOf("1" to "The note.","again" to "\u0421\u043b\u043e\u0432\u043e1 and again.")){b.source.links}
        check(b.source.pictures.single().let{b.source.text.substring(it.at).startsWith("End.")&&fictionPicture(f,it.path).toList()==listOf<Byte>(1,2,3)})
    }
    check(BookType.of("War and Peace.fb2.zip","application/zip")==BookType.Fiction&&BookType.of("a.zip","application/zip")==null&&BookType.of("A.RTF",null)==BookType.Rich)

    // Encodings: every guess keeps one letter for one byte, so places in older imports hold.
    val russian="\u041f\u0440\u0438\u0432\u0435\u0442, \u044d\u0442\u043e \u043f\u0440\u043e\u0441\u0442\u043e\u0439 \u0442\u0435\u043a\u0441\u0442."
    for(name in listOf("windows-1251","KOI8-R"))decoded(russian.toByteArray(charset(name))).let{check(it.text==russian&&it.guess=="Cyrillic"){name+it.text}}
    decoded("Le caf\u00e9 \u00e9tait ferm\u00e9".toByteArray(charset("windows-1252"))).let{check("caf\u00e9" in it.text&&it.guess=="Western European")}
    check(decoded(russian.toByteArray()).guess.isEmpty()&&decodeText("plain words".toByteArray(Charsets.UTF_16LE))=="plain words"&&decodeText("plain words".toByteArray(Charsets.UTF_16BE))=="plain words")
    val md=markdown("Words ![A map](img/map.png) ![web](https://x.y/a.png) ![root](/etc/a.png)")
    check(md.source.pictures.map{it.path}==listOf("img/map.png")&&"[Image: A map]" in md.source.text)
    println("RTF, OpenDocument, FictionBook notes and pictures, and guessed encodings passed")
}

/** A RAR5 archive with stored files, written by hand because no free tool makes one. */
private fun rar5(solid:Boolean,locked:Boolean,vararg files:Pair<String,ByteArray>):ByteArray {
    val out=java.io.ByteArrayOutputStream()
    fun crc(b:ByteArray)=CRC32().apply{update(b)}.value.let{v->ByteArray(4){(v shr (8*it)).toByte()}}
    fun num(n:Long):ByteArray{var v=n;val o=mutableListOf<Byte>();do{val b=(v and 127).toInt();v=v shr 7;o.add((if(v>0)b or 128 else b).toByte())}while(v>0);return o.toByteArray()}
    fun block(vararg parts:ByteArray){val body=parts.fold(byteArrayOf()){a,b->a+b};val sized=num(body.size.toLong())+body;out.write(crc(sized)+sized)}
    out.write(byteArrayOf(0x52,0x61,0x72,0x21,0x1A,7,1,0))
    block(num(1),num(0),num(if(solid)4 else 0))
    files.forEachIndexed{i,(name,data)->
        val extra=if(locked)(num(1)+num(0)+num(1)+byteArrayOf(10)+ByteArray(32)).let{num(it.size.toLong())+it} else byteArrayOf()
        val n=name.toByteArray()
        block(num(2),num(if(locked)3 else 2),if(locked)num(extra.size.toLong()) else byteArrayOf(),num(data.size.toLong()),num(4),num(data.size.toLong()),num(32),crc(data),num(if(solid&&i>0)64 else 0),num(1),num(n.size.toLong()),n,extra)
        out.write(data)
    }
    block(num(5),num(0),num(0))
    return out.toByteArray()
}
internal fun checkComics(){
    val root=kotlin.io.path.createTempDirectory("comic").toFile()
    try{
        val pages=arrayOf("b/page10.jpg" to byteArrayOf(10,1),"b/page2.jpg" to byteArrayOf(2,2),"b/page1.png" to byteArrayOf(1,3),"readme.txt" to byteArrayOf(9))
        for(solid in listOf(false,true)){
            val f=File(root,"$solid.cbr").apply{writeBytes(rar5(solid,false,*pages))}
            val spare=File(root,"spare$solid")
            val r=RarPages(f,spare)
            check(r.names==listOf("b/page1.png","b/page2.jpg","b/page10.jpg")){r.names}
            check((0..2).map{r.bytes(it)[0].toInt()}==listOf(1,2,10)&&spare.exists()==solid)
            // Android may clear part of the cache.
            if(solid){File(spare,"1").delete();check(r.bytes(1)[0].toInt()==2)}
        }
        fun refusal(b:ByteArray)=try{RarPages(File(root,"x.cbr").apply{writeBytes(b)},File(root,"s"));""}catch(e:Refused){e.message!!}
        check("password" in refusal(rar5(false,true,*pages)))
        check(refusal("not a rar at all".toByteArray()).isNotEmpty())
        println("RAR5, solid, locked and damaged comics passed")
    }finally{root.deleteRecursively()}
}

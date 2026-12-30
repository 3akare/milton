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

/** Heart and George need their file. A saved choice waits for it, and quick voices stand in. */
internal fun checkVoices(){
    fun starts(saved:String,rich:Boolean):Int {
        val s=State()
        if(saved.isNotEmpty())s.put("voice",saved)
        val b=Book("v.txt","V","",0,"",splitPages("One. Two."),source=TextSource("One. Two."))
        val engine=object:Narrator{
            override val natural=rich
            override fun prepare(text:String,upcoming:List<String>,voice:Int,ready:()->Unit,ended:()->Unit,failed:()->Unit){}
            override fun transport(playing:Boolean,speed:Float){}
            override fun stop(){}
        }
        val scope=kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job())
        return Talk(s,b,engine,scope).voice.also{
            scope.coroutineContext[kotlinx.coroutines.Job]!!.cancel()
            check(s.item("voice")==saved)
        }
    }
    check(starts("",false)==QuickVoice&&starts("",true)==0)
    check(starts("1",false)==QuickVoice&&starts("1",true)==1)
    check(starts("2",false)==PhoneVoice&&starts("4",true)==4&&starts("99",false)==voices.lastIndex)
    println("Voice choices passed")
}

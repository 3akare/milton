package app.readmilton.study

import java.io.ByteArrayInputStream
import java.io.File
import java.io.StringReader
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory
import milton.*
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

private const val Longest=2_500_000
private const val Indent="\u00A0\u00A0\u00A0"

/** Collects a document as text with styles, contents and links. Used by web pages and Word files. */
private class Draft{
    val out=StringBuilder()
    val marks=mutableListOf<Emphasis>()
    val headings=mutableListOf<Heading>()
    val pictures=mutableListOf<Illustration>()
    private val quiet=mutableListOf<Passage>()
    private val anchors=mutableMapOf<String,Int>()
    private val links=mutableListOf<Triple<Int,Int,String>>()
    /** Text just after a bullet. A paragraph there must not start a new line. */
    private var beside=-1
    fun label(text:String){out.append(text);beside=out.length}
    fun gap(tight:Boolean=false){
        if(out.isEmpty()||out.length==beside)return
        while(out.isNotEmpty()&&(out.last()==' '||out.last()=='\n'))out.setLength(out.length-1)
        if(out.isNotEmpty())out.append(if(tight)"\n" else "\n\n")
    }
    /** Collapse runs of spaces, as a browser does. */
    fun flow(s:String){
        for(c in s){
            if(c==' '||c=='\n'||c=='\t'||c=='\r'||c=='\u000C'){
                if(out.isNotEmpty()&&out.last()!=' '&&out.last()!='\n')out.append(' ')
            }else out.append(c)
        }
        require(out.length<=Longest){"Too long"}
    }
    fun mark(tag:String,block:()->Unit){
        val from=out.length
        block()
        var end=out.length
        while(end>from&&out[end-1].isWhitespace())end--
        if(end>from&&marks.size<100_000)marks.add(Emphasis(from,end,tag))
    }
    fun link(to:String,block:()->Unit){
        val from=out.length
        block()
        if(out.length>from&&links.size<20_000)links.add(Triple(from,out.length,to))
    }
    fun anchor(name:String){if(anchors.size<50_000)anchors.putIfAbsent(name,out.length)}
    fun heading(tag:String,block:()->Unit){
        gap()
        val from=out.length
        mark(tag,block)
        val title=out.substring(from).trim().replace(Regex("\\s+")," ")
        if(title.isNotEmpty())headings.add(Heading(from,title.take(160)))
        gap()
    }
    fun silent(block:()->Unit){
        val from=out.length
        block()
        if(out.length>from)quiet.add(Passage(from,out.length))
    }
    private fun lift(block:()->Unit):String {
        val from=out.length
        block()
        return out.substring(from).trim().also{out.setLength(from);marks.removeAll{it.start>=from};links.removeAll{it.first>=from}}
    }
    /** One short block per row, so a wide table reads on a narrow phone. */
    fun table(rows:List<List<()->Unit>>,header:Boolean){
        gap()
        silent{
            val names=if(header)rows.first().map(::lift) else emptyList()
            for(row in rows.drop(if(header)1 else 0)){
                row.forEachIndexed{i,cell->
                    if(i==0)mark("strong",cell) else{
                        out.append("\n"+Indent)
                        names.getOrNull(i)?.takeIf{it.isNotBlank()}?.let{mark("small"){out.append("$it: ")}}
                        cell()
                    }
                }
                gap()
            }
        }
        gap()
    }
    fun finish(title:String,author:String,rtl:Boolean=false):Edition {
        while(out.isNotEmpty()&&out.last().isWhitespace())out.setLength(out.length-1)
        val text=out.toString()
        require(text.isNotBlank()){"Empty document"}
        fun shown(at:Int):Int {
            var n=at.coerceIn(0,text.lastIndex)
            while(n<text.lastIndex&&text[n].isWhitespace())n++
            return n
        }
        val found=links.mapNotNull{(from,to,target)->
            val end=minOf(to,text.length)
            val place=if(target.startsWith("#"))anchors[target.drop(1)] else null
            when{
                from>=end->null
                place!=null->Link(from,end,shown(place))
                opens(target)->Link(from,end,web=target)
                else->null
            }
        }
        return Edition(TextSource(text,(marks.filter{it.start<text.length}.map{it.copy(end=minOf(it.end,text.length))}+Emphasis(0,text.length,"pre")).sortedBy{it.start},
            headings.filter{it.start<text.length},pictures.map{it.copy(at=shown(it.at))},
            quiet.filter{it.at<text.length}.map{Passage(it.at,minOf(it.end,text.length))},found.sortedBy{it.start}),
            title.trim().take(300).ifBlank{headings.firstOrNull()?.title.orEmpty()},author.trim().take(300),null,rtl)
    }
}
/** The only addresses Milton will offer to open, and only after a tap and a confirmation. */
internal fun opens(address:String)=address.length<4000&&Regex("(?i)(https?://|mailto:)\\S+").matches(address)

private val skipped=setOf("script","style","noscript","template","head","nav","button","input","select","textarea","svg","iframe","object","video","audio","canvas","dialog")
private val blocky=setOf("p","div","section","article","main","header","footer","figure","figcaption","address","details","summary","dd","dt","dl","form","fieldset","aside","body","center","hgroup")
private val inline=mapOf("b" to "strong","strong" to "strong","i" to "em","em" to "em","cite" to "em","dfn" to "em","var" to "em","u" to "u","ins" to "u",
    "s" to "s","del" to "s","strike" to "s","sup" to "sup","sub" to "sub","small" to "small","code" to "code","kbd" to "code","samp" to "code","tt" to "code")

/** A saved web page. Nothing is fetched and nothing in it runs. */
internal fun webPage(data:ByteArray):Edition {
    var doc=Jsoup.parse(ByteArrayInputStream(data),null,"")
    if('\uFFFD' in doc.wholeText()&&doc.selectFirst("meta[charset],meta[http-equiv=content-type]")==null)doc=Jsoup.parse(decodeText(data))
    val body=doc.body()
    // Leave out menus and sidebars when the page says where its article is.
    val all=body.text().length
    val root=(doc.select("article").toList()+doc.select("main,[role=main]").toList()).firstOrNull{it.text().length>all*.55f}?:body
    val draft=Draft()
    var listDepth=0
    fun visit(n:Node,depth:Int,pre:Boolean){
        fun inside(e:Element,keep:Boolean=pre){for(c in e.childNodes())visit(c,depth+1,keep)}
        if(n is TextNode){if(pre)draft.out.append(n.wholeText.replace("\t","    ")) else draft.flow(n.wholeText);return}
        if(n !is Element)return
        val tag=n.normalName()
        if(tag in skipped||n.hasAttr("hidden")||n.attr("aria-hidden")=="true"||Regex("display\\s*:\\s*none").containsMatchIn(n.attr("style")))return
        n.id().takeIf{it.isNotEmpty()}?.let(draft::anchor)
        if(depth>180){draft.flow(n.text());return}
        when(tag){
            "br"->draft.out.append('\n')
            "hr"->{draft.gap();draft.silent{draft.out.append("⁂")};draft.gap()}
            "h1"->draft.heading("h1"){inside(n)}
            "h2","h3","h4","h5","h6"->draft.heading("t"+tag[1]){inside(n)}
            "pre"->{draft.gap();draft.silent{draft.mark("code"){inside(n,true)}};draft.gap()}
            "blockquote"->{draft.gap();draft.mark("blockquote"){inside(n)};draft.gap()}
            "ul","ol","menu"->{
                draft.gap(listDepth>0)
                listDepth++
                var i=n.attr("start").toIntOrNull()?:1
                for(item in n.childNodes()){
                    if(item is Element&&item.normalName()=="li"){
                        item.id().takeIf{it.isNotEmpty()}?.let(draft::anchor)
                        draft.label(Indent.repeat(listDepth-1)+if(tag=="ol")"${i++}. " else "• ")
                        inside(item)
                        draft.gap(true)
                    }else if(item is Element)visit(item,depth+1,pre)
                }
                listDepth--
                draft.gap(listDepth>0)
            }
            "table"->{
                val rows=n.select("tr").filter{r->r.parents().first{it.normalName()=="table"}===n}.map{r->r.children().filter{it.normalName() in setOf("td","th")}}.filter{it.isNotEmpty()}
                val grid=n.selectFirst("table table")==null&&rows.size>1&&rows.maxOf{it.size}>1&&rows.all{r->r.all{it.text().length<200}}
                if(grid)draft.table(rows.map{r->r.map{c->{->inside(c,false)}}},rows.first().all{it.normalName()=="th"}||n.selectFirst("thead")!=null)
                else rows.forEach{r->r.forEach{draft.gap();inside(it)};draft.gap()}
            }
            "a"->{
                n.attr("name").takeIf{it.isNotEmpty()}?.let(draft::anchor)
                val to=n.attr("href").trim()
                val full=if(to.startsWith("#"))to else n.absUrl("href").ifEmpty{to}
                draft.link(full){inside(n)}
            }
            "img"->n.attr("alt").trim().takeIf{it.length>1}?.let{alt->draft.mark("em"){draft.flow("[Image: ${alt.take(200)}]")}}
            in inline->draft.mark(inline.getValue(tag)){inside(n)}
            in blocky->{draft.gap(listDepth>0);inside(n);draft.gap(listDepth>0)}
            else->inside(n)
        }
    }
    visit(root,0,false)
    return draft.finish(doc.title().ifBlank{doc.selectFirst("h1")?.text().orEmpty()},doc.selectFirst("meta[name=author]")?.attr("content").orEmpty(),
        "rtl" in listOf(root.attr("dir"),body.attr("dir"),doc.selectFirst("html")?.attr("dir").orEmpty()).map{it.lowercase()})
}

/** Well-formed XHTML from a chapter whose markup is broken. */
internal fun mended(xml:String)=Jsoup.parse(xml).apply{
    outputSettings().syntax(Document.OutputSettings.Syntax.xml).escapeMode(org.jsoup.nodes.Entities.EscapeMode.xhtml).prettyPrint(false)
}.selectFirst("html")!!.outerHtml()

private fun Attributes.of(name:String):String? {
    for(i in 0 until length)if(getLocalName(i)==name)return getValue(i)
    return null
}
private fun ZipFile.scan(path:String,limit:Int,handler:DefaultHandler){
    val xml=readBounded(path,limit).decodeToString().removePrefix("\uFEFF")
    require("<!DOCTYPE" !in xml&&"<!ENTITY" !in xml)
    SAXParserFactory.newInstance().apply{isNamespaceAware=true}.newSAXParser().parse(InputSource(StringReader(xml)),handler)
}

private class Piece(val text:String,val tags:Set<String>,val link:String?)
private class Para{
    var style=""
    var level=-1
    var list:String?=null
    var step=0
    val pieces=mutableListOf<Piece>()
    val names=mutableListOf<String>()
    val pictures=mutableListOf<Illustration>()
    val blank get()=pieces.all{it.text.isBlank()}
}
/** Lays paragraphs, lists, tables and notes out in the same way for Word, RTF and OpenDocument files. */
private class Layout(val draft:Draft){
    private val counts=mutableMapOf<Pair<String,Int>,Int>()
    private var inList=false
    fun runs(p:Para){
        p.names.forEach(draft::anchor)
        for(piece in p.pieces){
            fun put(tags:List<String>){if(tags.isEmpty())draft.out.append(piece.text) else draft.mark(tags.first()){put(tags.drop(1))}}
            if(piece.link!=null)draft.link(piece.link){put(piece.tags.toList())} else put(piece.tags.toList())
        }
        require(draft.out.length<=Longest){"Too long"}
    }
    /** Put pictures down. True when nothing else is left to write. */
    private fun shown(p:Para):Boolean {
        for(pic in p.pictures){
            draft.gap()
            draft.pictures.add(pic.copy(at=draft.out.length))
            // A page needs a word to hold on to.
            if(p.blank)draft.silent{draft.mark("em"){draft.out.append(pic.description.ifBlank{"Picture"})}}
        }
        if(p.blank){p.names.forEach(draft::anchor);if(p.pictures.isNotEmpty())draft.gap()}
        return p.blank
    }
    fun text(p:Para,title:Boolean=false,level:Int=-1,quote:Boolean=false){
        if(shown(p))return
        when{
            title->draft.heading("h1"){runs(p)}
            level in 0..8->draft.heading("t${(level+2).coerceAtMost(6)}"){runs(p)}
            quote->{draft.gap();draft.mark("blockquote"){runs(p)};draft.gap()}
            else->{draft.gap();runs(p);draft.gap()}
        }
        inList=false
    }
    fun item(p:Para,step:Int,label:String){
        if(shown(p))return
        draft.gap(inList)
        draft.out.append(Indent.repeat(step.coerceIn(0,8))+label+" ")
        runs(p)
        draft.gap()
        inList=true
    }
    fun count(list:String,step:Int):Int {
        val n=(counts[list to step]?:0)+1
        counts[list to step]=n
        for(deeper in step+1..8)counts.remove(list to deeper)
        return n
    }
    fun grid(g:Grid,emit:(Para)->Unit){
        val rows=g.rows.filter{r->r.any{c->c.any{!it.blank}}}
        fun size(c:List<Para>)=c.sumOf{p->p.pieces.sumOf{it.text.length}}
        inList=false
        if(rows.size>1&&rows.maxOf{it.size}>1&&rows.all{r->r.all{size(it)<200}}&&rows.none{r->r.any{c->c.any{it.pictures.isNotEmpty()}}})
            draft.table(rows.map{r->r.map{c->{->c.filterNot{it.blank}.forEachIndexed{i,p->if(i>0)draft.out.append(' ');runs(p)}}}},g.heading||rows.first().all{c->size(c)>0})
        else rows.forEach{r->r.forEach{c->c.forEach(emit)}}
    }
    /** The notes at the end, in the order the text calls them. */
    fun notes(order:List<String>,notes:Map<String,List<Para>>){
        if(order.isEmpty())return
        draft.heading("t2"){draft.out.append("Notes")}
        order.forEachIndexed{i,key->
            draft.gap()
            draft.anchor(key)
            draft.out.append("[${i+1}] ")
            notes[key].orEmpty().filterNot{it.blank}.forEachIndexed{n,p->
                if(n>0)draft.gap()
                // A space often follows the note's own number.
                if(p.pieces.isNotEmpty())p.pieces[0]=p.pieces[0].let{Piece(it.text.trimStart(),it.tags,it.link)}
                runs(p)
            }
        }
    }
}
private class Style(val name:String,val base:String,val level:Int,val list:String?,val step:Int)
private class Grid{val rows=mutableListOf<MutableList<MutableList<Para>>>();var heading=false}

/** Word documents: paragraphs, headings, lists, tables, links, notes and pictures. Tracked deletions and comments are left out. */
internal fun wordFile(file:File):Edition=ZipFile(file).use{zip->
    require(zip.size()<=10_000)
    val styles=mutableMapOf<String,Style>()
    val kinds=mutableMapOf<String,Map<Int,String>>()
    val numbers=mutableMapOf<String,String>()
    fun optional(path:String,handler:DefaultHandler){if(zip.getEntry(path)!=null)runCatching{zip.scan(path,12_000_000,handler)}}
    optional("word/styles.xml",object:DefaultHandler(){
        var id="";var name="";var base="";var level=-1;var list:String?=null;var step=0
        override fun startElement(uri:String,local:String,q:String,a:Attributes){when(local){
            "style"->{id=a.of("styleId").orEmpty();name="";base="";level=-1;list=null;step=0}
            "name"->name=a.of("val").orEmpty().lowercase()
            "basedOn"->base=a.of("val").orEmpty()
            "outlineLvl"->level=a.of("val")?.toIntOrNull()?:-1
            "numId"->list=a.of("val")
            "ilvl"->step=a.of("val")?.toIntOrNull()?:0
        }}
        override fun endElement(uri:String,local:String,q:String){if(local=="style")styles[id]=Style(name,base,level,list,step)}
    })
    optional("word/numbering.xml",object:DefaultHandler(){
        var id="";var step=0;var now=mutableMapOf<Int,String>();var num=""
        override fun startElement(uri:String,local:String,q:String,a:Attributes){when(local){
            "abstractNum"->{id=a.of("abstractNumId").orEmpty();now=mutableMapOf()}
            "lvl"->step=a.of("ilvl")?.toIntOrNull()?:0
            "numFmt"->now[step]=a.of("val").orEmpty()
            "num"->num=a.of("numId").orEmpty()
            "abstractNumId"->numbers[num]=a.of("val").orEmpty()
        }}
        override fun endElement(uri:String,local:String,q:String){if(local=="abstractNum")kinds[id]=now}
    })
    fun relations(path:String)=buildMap{optional(path,object:DefaultHandler(){
        override fun startElement(uri:String,local:String,q:String,a:Attributes){
            if(local=="Relationship")put(a.of("Id").orEmpty(),(a.of("TargetMode")=="External") to a.of("Target").orEmpty())
        }
    })}
    val draft=Draft()
    val noteOrder=mutableListOf<String>()
    fun inherited(id:String,seen:Int=0):List<Style> = styles[id]?.takeIf{seen<12}?.let{listOf(it)+inherited(it.base,seen+1)}.orEmpty()
    val layout=Layout(draft)
    fun emit(p:Para){
        val chain=inherited(p.style)
        val name=chain.firstOrNull()?.name.orEmpty()
        val level=when{p.level>=0->p.level;else->chain.firstOrNull{it.level>=0}?.level?:Regex("heading ([1-9])").find(name)?.groupValues?.get(1)?.toInt()?.minus(1)?:-1}
        val list=p.list?:chain.firstOrNull{it.list!=null}?.list
        if(name!="title"&&level !in 0..8&&list!=null&&list!="0"&&!p.blank){
            val step=(if(p.list!=null)p.step else chain.first{it.list!=null}.step).coerceIn(0,8)
            val kind=kinds[numbers[list]]?.get(step)?:"bullet"
            val n=layout.count(list,step)
            layout.item(p,step,if(kind=="bullet"||kind=="none")"•" else "$n.")
        }else layout.text(p,name=="title",level,"quote" in name)
    }
    class Body(val links:Map<String,Pair<Boolean,String>>,val done:(Any)->Unit,val note:(String)->Unit={}):DefaultHandler(){
        val open=ArrayDeque<Para>()
        val grids=ArrayDeque<Grid>()
        val tags=linkedSetOf<String>()
        var run=0;var paraProps=0;var text=false;var fallback=0
        var link:String?=null
        var picture=""
        val words=StringBuilder()
        fun add(s:String,extra:String?=null,to:String?=link){
            if(s.isNotEmpty())open.lastOrNull()?.pieces?.add(Piece(s,if(extra==null)tags.toSet() else setOf(extra),to))
        }
        fun on(a:Attributes)=a.of("val") !in setOf("0","false","none","off")
        override fun startElement(uri:String,local:String,q:String,a:Attributes){
            if(local=="Fallback")fallback++
            if(fallback>0)return
            when(local){
                "p"->if(uri.contains("wordprocessingml"))open.addLast(Para())
                "pPr"->paraProps++
                "pStyle"->open.lastOrNull()?.style=a.of("val").orEmpty()
                "outlineLvl"->open.lastOrNull()?.level=a.of("val")?.toIntOrNull()?.takeIf{it<9}?:-1
                "numId"->open.lastOrNull()?.list=a.of("val")
                "ilvl"->open.lastOrNull()?.step=a.of("val")?.toIntOrNull()?:0
                "r"->if(uri.contains("wordprocessingml")){run++;tags.clear()}
                "b"->if(run>0&&paraProps==0&&on(a))tags.add("strong")
                "i"->if(run>0&&paraProps==0&&on(a))tags.add("em")
                "u"->if(run>0&&paraProps==0&&on(a))tags.add("u")
                "strike"->if(run>0&&paraProps==0&&on(a))tags.add("s")
                "vertAlign"->if(run>0&&paraProps==0)when(a.of("val")){"superscript"->tags.add("sup");"subscript"->tags.add("sub")}
                "t"->{text=true;words.clear()}
                "tab"->if(run>0&&paraProps==0)add("  ")
                "br","cr"->if(run>0)add("\n")
                "noBreakHyphen"->add("\u2011")
                "hyperlink"->link=a.of("anchor")?.let{"#$it"}?:links[a.of("id")]?.takeIf{it.first}?.second
                "bookmarkStart"->a.of("name")?.let{open.lastOrNull()?.names?.add(it)}
                "footnoteReference","endnoteReference"->a.of("id")?.let{id->
                    val key=local.removeSuffix("Reference")+":"+id
                    if(key !in noteOrder)noteOrder.add(key)
                    add("[${noteOrder.indexOf(key)+1}]","sup","#$key")
                }
                "footnote","endnote"->note(if(a.of("type")==null)"$local:${a.of("id")}" else "")
                "docPr"->picture=a.of("descr").orEmpty().take(200)
                "blip"->links[a.of("embed")]?.takeIf{!it.first}?.second?.let{target->
                    val path=if(target.startsWith("/"))target.drop(1) else "word/$target"
                    if(path.substringAfterLast('.').lowercase() in setOf("png","jpg","jpeg","webp","gif")&&zip.getEntry(path)!=null&&draft.pictures.size<2500)
                        open.lastOrNull()?.pictures?.add(Illustration(0,path,picture))
                }
                "tbl"->grids.addLast(Grid())
                "tr"->if(uri.contains("wordprocessingml"))grids.lastOrNull()?.rows?.add(mutableListOf())
                "tc"->if(uri.contains("wordprocessingml"))grids.lastOrNull()?.rows?.lastOrNull()?.add(mutableListOf())
                "tblHeader"->if(on(a))grids.lastOrNull()?.heading=true
            }
        }
        override fun characters(ch:CharArray,start:Int,length:Int){if(text&&fallback==0)words.append(ch,start,length)}
        override fun endElement(uri:String,local:String,q:String){
            if(local=="Fallback")fallback--
            if(fallback>0||local=="Fallback")return
            when(local){
                "pPr"->paraProps--
                "t"->{text=false;add(words.toString())}
                "r"->if(uri.contains("wordprocessingml"))run--
                "hyperlink"->link=null
                "p"->if(uri.contains("wordprocessingml")){
                    val p=open.removeLast()
                    val cell=grids.lastOrNull()?.rows?.lastOrNull()?.lastOrNull()
                    if(cell!=null)cell.add(p) else done(p)
                }
                "tbl"->{
                    val g=grids.removeLast()
                    // A table inside a cell is read as that cell's paragraphs.
                    val cell=grids.lastOrNull()?.rows?.lastOrNull()?.lastOrNull()
                    if(cell!=null)g.rows.forEach{r->r.forEach{cell.addAll(it)}} else done(g)
                }
            }
        }
    }
    val finish={x:Any->when(x){is Para->emit(x);is Grid->layout.grid(x,::emit)}}
    zip.scan("word/document.xml",24_000_000,Body(relations("word/_rels/document.xml.rels"),finish))
    if(noteOrder.isNotEmpty()){
        val notes=mutableMapOf<String,MutableList<Para>>()
        for(name in listOf("footnotes","endnotes")){
            var now=""
            optional("word/$name.xml",Body(relations("word/_rels/$name.xml.rels"),{if(it is Para)notes.getOrPut(now){mutableListOf()}.add(it)},{now=it}))
        }
        layout.notes(noteOrder.toList(),notes)
    }
    var title="";var author=""
    optional("docProps/core.xml",object:DefaultHandler(){
        val words=StringBuilder()
        override fun startElement(uri:String,local:String,q:String,a:Attributes){words.clear()}
        override fun characters(ch:CharArray,start:Int,length:Int){if(words.length<1000)words.append(ch,start,length)}
        override fun endElement(uri:String,local:String,q:String){when(local){"title"->title=words.toString();"creator"->author=words.toString()}}
    })
    draft.finish(title.ifBlank{draft.headings.firstOrNull()?.title.orEmpty()},author)
}

/** OpenDocument text, as LibreOffice and Google Docs write it. Tracked deletions and comments are left out. */
internal fun openText(file:File):Edition=ZipFile(file).use{zip->
    require(zip.size()<=10_000)
    if(zip.getEntry("META-INF/manifest.xml")!=null&&"encryption-data" in zip.readBounded("META-INF/manifest.xml",3_000_000).decodeToString())
        throw Refused("This document has a password. Save a copy without one and import that.")
    class Look(val name:String,val base:String,val level:Int){val tags=linkedSetOf<String>()}
    val looks=mutableMapOf<String,Look>()
    val lists=mutableMapOf<String,MutableMap<Int,Boolean>>()
    fun plain(name:String)=Regex("_([0-9a-f]{2})_").replace(name){it.groupValues[1].toInt(16).toChar().toString()}.lowercase()
    var look:Look?=null
    var bullets=""
    fun style(local:String,a:Attributes)=when(local){
        "style"->look=Look(plain(a.of("name").orEmpty()),a.of("parent-style-name").orEmpty(),a.of("default-outline-level")?.toIntOrNull()?.minus(1)?:-1).also{looks[a.of("family")+":"+a.of("name")]=it}
        "text-properties"->look?.tags?.run{
            if(a.of("font-weight").let{it=="bold"||(it?.toIntOrNull()?:0)>=600})add("strong")
            if(a.of("font-style") in setOf("italic","oblique"))add("em")
            if(a.of("text-underline-style").let{it!=null&&it!="none"})add("u")
            if(a.of("text-line-through-style").let{it!=null&&it!="none"})add("s")
            a.of("text-position")?.let{if(it.startsWith("super")||it.trimStart('-').first().isDigit()&&!it.startsWith("-")&&!it.startsWith("0"))add("sup") else if(it.startsWith("sub")||it.startsWith("-"))add("sub")}
        }
        "list-style"->bullets=a.of("name").orEmpty()
        "list-level-style-number"->lists.getOrPut(bullets){mutableMapOf()}[a.of("level")?.toIntOrNull()?:1]=!a.of("num-format").isNullOrEmpty()
        else->null
    }
    runCatching{zip.scan("styles.xml",12_000_000,object:DefaultHandler(){
        override fun startElement(uri:String,local:String,q:String,a:Attributes){style(local,a)}
        override fun endElement(uri:String,local:String,q:String){if(local=="style")look=null}
    })}
    fun chain(id:String,seen:Int=0):List<Look> = looks[id]?.takeIf{seen<12}?.let{listOf(it)+chain(id.substringBefore(':')+":"+it.base,seen+1)}.orEmpty()
    val draft=Draft()
    val layout=Layout(draft)
    val order=mutableListOf<String>()
    val notes=mutableMapOf<String,MutableList<Para>>()
    fun emit(p:Para){
        val chain=chain("paragraph:"+p.style)
        val names=chain.map{it.name}
        val level=if(p.level>=0)p.level else chain.firstOrNull{it.level>=0}?.level?:-1
        val label=p.list
        if(label!=null&&level !in 0..8&&!p.blank)layout.item(p,p.step,label) else layout.text(p,"title" in names,level,names.any{"quot" in it})
    }
    zip.scan("content.xml",24_000_000,object:DefaultHandler(){
        val skipped=setOf("tracked-changes","annotation","sequence-decls","forms","note-citation","variable-decls","user-field-decls","ruby-text")
        val indexes=setOf("table-of-content","illustration-index","table-index","alphabetical-index","object-index","user-index","bibliography")
        var skip=0;var body=false;var index=0
        val open=ArrayDeque<Para>()
        val grids=ArrayDeque<Grid>()
        val spans=ArrayDeque<Set<String>>()
        val links=ArrayDeque<String?>()
        /** Name and identity of each open list. */
        val nest=ArrayDeque<Pair<String,String>>()
        var made=0;var label:String?=null
        var note:String?=null
        var frame:Illustration?=null
        var describing=false
        val words=StringBuilder()
        fun add(s:String,extra:String?=null,to:String?=links.lastOrNull()){
            val p=open.lastOrNull()?:return
            if(s.isNotEmpty())p.pieces.add(Piece(s,if(extra==null)spans.lastOrNull().orEmpty() else setOf(extra),to))
        }
        fun flush(){
            if(words.isEmpty())return
            // White space collapses here as it does in a web page.
            var s=Regex("[ \\t\\r\\n]+").replace(words," ")
            words.clear()
            val last=open.lastOrNull()?.pieces?.lastOrNull()?.text
            if(s.startsWith(" ")&&(last==null||last.endsWith(" ")||last.endsWith("\n")))s=s.drop(1)
            add(s)
        }
        fun tags(id:String)=chain(id).flatMap{it.tags}
        override fun startElement(uri:String,local:String,q:String,a:Attributes){
            if(!body){if(local=="text"&&"office" in uri)body=true else style(local,a);return}
            if(skip>0||local in skipped){skip++;return}
            flush()
            when(local){
                "p","h"->if("text" in uri){
                    val id=a.of("style-name").orEmpty()
                    open.addLast(Para().apply{
                        style=id
                        if(local=="h")level=(a.of("outline-level")?.toIntOrNull()?:1)-1
                        list=label
                        step=(nest.size-1).coerceAtLeast(0)
                    })
                    if(note==null)label=null
                    spans.addLast(if(local=="h")emptySet() else tags("paragraph:$id").toSet())
                    links.addLast(null)
                }
                "span"->spans.addLast(spans.lastOrNull().orEmpty()+tags("text:"+a.of("style-name")))
                "s"->add("\u00A0".repeat((a.of("c")?.toIntOrNull()?:1).coerceIn(1,60)-1)+" ")
                "tab"->add("  ")
                "line-break"->add("\n")
                "a"->if("text" in uri)links.addLast(a.of("href")?.let{if(it.startsWith("#"))"#"+it.drop(1).substringBefore('|') else it})
                "bookmark","bookmark-start"->a.of("name")?.let{open.lastOrNull()?.names?.add(it)}
                "list"->{
                    val own=a.of("style-name")?:nest.lastOrNull()?.first.orEmpty()
                    nest.addLast(own to if(a.of("continue-numbering")=="true")own else "$own#${made++}")
                }
                "list-item"->nest.lastOrNull()?.let{(style,list)->
                    val step=nest.size-1
                    val n=layout.count(list,step)
                    label=if(lists[style]?.get(step+1)==true)"$n." else "•"
                }
                "note"->{
                    val key="note:"+(a.of("id")?:"${order.size}")
                    order.add(key)
                    add("[${order.size}]","sup","#$key")
                    note=key
                }
                "table"->if("table" in uri)grids.addLast(Grid())
                "table-header-rows"->grids.lastOrNull()?.heading=true
                "table-row"->grids.lastOrNull()?.rows?.add(mutableListOf())
                "table-cell","covered-table-cell"->grids.lastOrNull()?.rows?.lastOrNull()?.add(mutableListOf())
                "image"->a.of("href")?.removePrefix("./")?.let{path->
                    if(frame==null&&path.substringAfterLast('.').lowercase() in setOf("png","jpg","jpeg","webp","gif")&&zip.getEntry(path)!=null)frame=Illustration(0,path,"")
                }
                "title","desc"->if("svg" in uri)describing=true
                in indexes->index++
            }
        }
        override fun characters(ch:CharArray,start:Int,length:Int){if(body&&skip==0&&(open.isNotEmpty()||describing))words.append(ch,start,length)}
        override fun endElement(uri:String,local:String,q:String){
            if(!body){if(local=="style")look=null;return}
            if(skip>0){skip--;return}
            if(describing&&(local=="title"||local=="desc")){
                frame=frame?.copy(description=words.toString().trim().take(200))
                words.clear()
                describing=false
                return
            }
            flush()
            when(local){
                "p","h"->if("text" in uri){
                    spans.removeLast();links.removeLast()
                    val p=open.removeLast()
                    val cell=grids.lastOrNull()?.rows?.lastOrNull()?.lastOrNull()
                    val held=note
                    when{
                        held!=null->notes.getOrPut(held){mutableListOf()}.add(p)
                        cell!=null->cell.add(p)
                        index>0->draft.silent{emit(p)}
                        else->emit(p)
                    }
                }
                "span"->spans.removeLast()
                "a"->if("text" in uri)links.removeLast()
                "list"->nest.removeLast()
                "list-item"->label=null
                "note"->note=null
                "frame"->{
                    frame?.let{pic->
                        if(draft.pictures.size<2500)open.lastOrNull()?.pictures?.add(pic)?:emit(Para().apply{pictures.add(pic)})
                    }
                    frame=null
                }
                "table"->if("table" in uri){
                    val g=grids.removeLast()
                    val cell=grids.lastOrNull()?.rows?.lastOrNull()?.lastOrNull()
                    if(cell!=null)g.rows.forEach{r->r.forEach{cell.addAll(it)}} else layout.grid(g,::emit)
                }
                "text"->if("office" in uri)body=false
                in indexes->index--
            }
        }
    })
    layout.notes(order,notes)
    var title="";var author=""
    runCatching{zip.scan("meta.xml",3_000_000,object:DefaultHandler(){
        val words=StringBuilder()
        override fun startElement(uri:String,local:String,q:String,a:Attributes){words.clear()}
        override fun characters(ch:CharArray,start:Int,length:Int){if(words.length<1000)words.append(ch,start,length)}
        override fun endElement(uri:String,local:String,q:String){when(local){
            "title"->title=words.toString()
            "initial-creator"->author=words.toString()
            "creator"->if(author.isBlank())author=words.toString()
        }}
    })}
    draft.finish(title.ifBlank{draft.headings.firstOrNull()?.title.orEmpty()},author)
}

private enum class Into{Body,Skip,Shape,Fonts,Styles,Info,Title,Author,Field,Label,Mark,Picture}
/** Where paragraphs go: the document, or one note. */
private class Sink(val note:MutableList<Para>?){
    var p=Para();var label:String?=null;var row=false;var step=0;var listed=false
}
private class Group(var into:Into,var set:java.nio.charset.Charset,var skip:Int,var tags:Set<String>,var hidden:Boolean,var link:String?,var field:StringBuilder?,var sink:Sink){
    fun child()=Group(into,set,skip,tags,hidden,link,field,sink)
}
private fun known(name:String)=runCatching{java.nio.charset.Charset.forName(name)}.getOrNull()
private val rtfSets=mapOf(77 to "x-MacRoman",128 to "windows-31j",129 to "x-windows-949",134 to "GBK",136 to "Big5",161 to "windows-1253",162 to "windows-1254",
    163 to "windows-1258",177 to "windows-1255",178 to "windows-1256",186 to "windows-1257",204 to "windows-1251",222 to "TIS-620",238 to "windows-1250")
private val rtfMarks=mapOf("b" to "strong","i" to "em","ul" to "u","uldb" to "u","ulw" to "u","strike" to "s","striked" to "s","super" to "sup","sub" to "sub")
private val rtfWords=mapOf("emdash" to "\u2014","endash" to "\u2013","bullet" to "\u2022","lquote" to "\u2018","rquote" to "\u2019","ldblquote" to "\u201C","rdblquote" to "\u201D",
    "tab" to "  ","line" to "\n","emspace" to "\u2003","enspace" to "\u2002","qmspace" to "\u2005","zwj" to "\u200D","zwnj" to "\u200C","lbr" to "\n")
private val rtfSkipped=setOf("colortbl","header","headerl","headerr","headerf","footer","footerl","footerr","footerf","nonshppict","shprslt","pntxta","pntxtb","xe","tc","tcn","rxe","txe",
    "revtbl","listtable","listoverridetable","filetbl","generator","annotation","ftnsep","ftnsepc","ftncn","aftnsep","aftnsepc","aftncn","nonesttables","objdata","objclass","bkmkend","picprop","rsidtbl")

/** Rich Text Format, as WordPad, TextEdit and Word save it. Macros, objects and anything unknown are left out. */
internal fun richText(data:ByteArray):Edition {
    require(data.size>6&&String(data,0,5,Charsets.US_ASCII)=="{\\rtf"){"Not an RTF file"}
    val west=known("windows-1252")!!
    var ansi=west
    val fonts=mutableMapOf<Int,java.nio.charset.Charset?>()
    val names=mutableMapOf<Int,String>()
    val levels=mutableMapOf<Int,Int>()
    var font=0;var style=0;var opening=0
    val title=StringBuilder();val author=StringBuilder();val mark=StringBuilder();val label=StringBuilder();val name=StringBuilder()
    val draft=Draft();val layout=Layout(draft)
    val order=mutableListOf<String>();val notes=mutableMapOf<String,List<Para>>()
    val stack=ArrayDeque<Group>()
    val main=Sink(null)
    var g=Group(Into.Body,west,1,emptySet(),false,null,null,main)
    val bytes=java.io.ByteArrayOutputStream()
    var pass=0
    var picture=-1;var usable=false
    var grid:Grid?=null
    fun emit(p:Para){
        val id=p.style.toIntOrNull()?:0
        val called=names[id].orEmpty()
        val level=if(p.level>=0)p.level else levels[id]?:Regex("heading ([1-9])").find(called)?.groupValues?.get(1)?.toInt()?.minus(1)?:-1
        val label=p.list
        if(label!=null&&level !in 0..8&&!p.blank)layout.item(p,p.step,label) else layout.text(p,called=="title",level,"quote" in called)
    }
    fun table(){grid?.let{layout.grid(it,::emit)};grid=null}
    fun text(s:String){
        if(s.isEmpty())return
        when(g.into){
            Into.Body->if(!g.hidden){
                val list=g.sink.p.pieces
                val last=list.lastOrNull()
                if(last!=null&&last.tags==g.tags&&last.link==g.link&&last.text.length<400)list[list.lastIndex]=Piece(last.text+s,g.tags,g.link)
                else list.add(Piece(s,g.tags,g.link))
            }
            Into.Title->if(title.length<1000)title.append(s)
            Into.Author->if(author.length<1000)author.append(s)
            Into.Field->g.field?.let{if(it.length<8000)it.append(s)}
            Into.Label->if(label.length<40)label.append(s)
            Into.Mark->if(mark.length<200)mark.append(s)
            Into.Styles->if(name.length<200)name.append(s)
            else->{}
        }
    }
    fun flush(){
        if(bytes.size()==0)return
        text(bytes.toString(g.set.name()))
        bytes.reset()
    }
    fun byte(b:Int){if(pass>0)pass-- else bytes.write(b)}
    /** Finish a paragraph. [cell] ends a table cell too. */
    fun end(cell:Boolean=false){
        val k=g.sink
        val p=k.p.apply{list=k.label?:if(k.listed)"•" else null;step=k.step}
        k.p=Para().apply{this.style=p.style;level=p.level}
        k.label=null
        val note=k.note
        if(note!=null){note.add(p);return}
        if(!k.row&&!cell){table();emit(p);return}
        val into=grid?:Grid().also{grid=it;it.rows.add(mutableListOf())}
        val row=into.rows.last()
        if(row.isEmpty()||opening==1){row.add(mutableListOf());opening=0}
        row.last().add(p)
        if(cell)opening=1
    }
    fun control(word:String,n:Int?,starred:Boolean,at:Int){
        val on=n!=0
        if(starred&&word !in setOf("fldinst","bkmkstart","shppict","shpinst","pnseclvl")||word in rtfSkipped){if(g.into!=Into.Skip)g.into=Into.Skip;return}
        when(word){
            "fonttbl"->g.into=Into.Fonts
            "stylesheet"->g.into=Into.Styles
            "info"->g.into=Into.Info
            "title"->if(g.into==Into.Info)g.into=Into.Title
            "author"->if(g.into==Into.Info)g.into=Into.Author
            "shpinst"->g.into=Into.Shape
            "shptxt"->if(g.into==Into.Shape)g.into=Into.Body
            "ansicpg"->n?.let{known("windows-$it")?:known("x-windows-$it")?:known("IBM$it")}?.let{ansi=it;g.set=it}
            "mac"->known("x-MacRoman")?.let{ansi=it;g.set=it}
            "fcharset"->if(g.into==Into.Fonts)fonts[font]=rtfSets[n]?.let(::known)
            "uc"->g.skip=(n?:1).coerceIn(0,20)
            "u"->{text(((n?:0) and 0xFFFF).toChar().toString());pass=g.skip}
            "f"->{if(g.into==Into.Fonts)font=n?:0 else g.set=fonts[n?:0]?:ansi}
            "s"->if(g.into==Into.Styles)style=n?:0 else if(g.into==Into.Body)g.sink.p.style="${n?:0}"
            "outlinelevel"->if(g.into==Into.Styles)levels[style]=n?:9 else if(g.into==Into.Body)g.sink.p.level=n?.takeIf{it<9}?:-1
        }
        if(g.into==Into.Skip||g.into==Into.Fonts||g.into==Into.Styles)return
        when(word){
            "field"->g.field=StringBuilder()
            "fldinst"->g.into=Into.Field
            "fldrslt"->Regex("HYPERLINK\\s+(?:\\\\l\\s+\"([^\"]+)\"|\"?([^\"\\s]+)\"?(?:\\s+\\\\l\\s+\"([^\"]+)\")?)").find(g.field.toString())?.groupValues?.let{(_,here,to,place)->
                g.link=if(here.isNotEmpty())"#$here" else if(place.isNotEmpty()&&!opens(to))"#$place" else to
            }
            "bkmkstart"->{g.into=Into.Mark;mark.clear()}
            "listtext","pntext"->{g.into=Into.Label;label.clear()}
            "footnote"->if(g.sink===main){
                val key="note:${order.size}"
                order.add(key)
                val back=g.into
                g.into=Into.Body
                main.p.pieces.add(Piece("[${order.size}]",setOf("sup"),"#$key"))
                if(back==Into.Body){
                    val list=mutableListOf<Para>()
                    notes[key]=list
                    g.sink=Sink(list);g.tags=emptySet();g.link=null
                }
            }else g.into=Into.Skip
            "pict"->{g.into=Into.Picture;picture=-1;usable=false}
            "pngblip","jpegblip"->if(g.into==Into.Picture)usable=true
        }
        if(g.into!=Into.Body&&g.into!=Into.Label&&g.into!=Into.Title&&g.into!=Into.Author&&g.into!=Into.Field)return
        if(word=="par"&&g.into!=Into.Body){text(" ");return}
        rtfWords[word]?.let{text(it)}
        rtfMarks[word]?.let{g.tags=if(on)g.tags+it else g.tags-it}
        when(word){
            "plain"->{g.tags=emptySet();g.hidden=false}
            "ulnone"->g.tags-="u"
            "nosupersub"->g.tags=g.tags-"sup"-"sub"
            "v","deleted"->g.hidden=on
        }
        if(g.into!=Into.Body)return
        when(word){
            "pard"->g.sink.run{p.style="";p.level=-1;row=false;step=0;listed=false}
            "intbl"->g.sink.row=true
            "ls"->g.sink.listed=(n?:0)>0
            "ilvl"->g.sink.step=(n?:0).coerceIn(0,8)
            "par","sect","nestcell"->end()
            "cell"->end(true)
            "row"->{opening=0;grid?.rows?.add(mutableListOf())}
            "trhdr"->(grid?:Grid().also{grid=it;it.rows.add(mutableListOf())}).let{if(it.rows.size==1)it.heading=true}
        }
    }
    var i=0
    var starred=false
    while(i<data.size){
        val c=data[i].toInt() and 255
        when(c){
            '{'.code->{flush();pass=0;require(stack.size<2000){"Nested too deeply"};stack.addLast(g);g=g.child();starred=false;i++}
            '}'.code->{
                flush();pass=0
                val done=g
                if(stack.isEmpty())break
                g=stack.removeLast()
                if(done.into==Into.Label&&g.into!=Into.Label){
                    val s=label.toString().trim()
                    g.sink.label=if(s.any{it.isLetterOrDigit()&&it.code<0xF000}&&s.length<12&&s!="o")s else "•"
                }
                if(done.into==Into.Mark&&g.into!=Into.Mark&&g.into==Into.Body)g.sink.p.names.add(mark.toString().trim())
                if(done.into==Into.Picture&&g.into!=Into.Picture&&usable&&picture>=0&&draft.pictures.size<2500)g.sink.p.pictures.add(Illustration(0,"$picture:$i",""))
                if(done.into==Into.Styles&&name.isNotEmpty()){
                    val s=name.toString().substringBefore(';').trim().lowercase()
                    if(s.isNotEmpty())names.putIfAbsent(style,s)
                    name.clear();style=0
                }
                if(done.sink!==g.sink){val now=g;g=done;if(!g.sink.p.blank)end();g=now}
                starred=false;i++
            }
            '\\'.code->{
                val next=if(i+1<data.size)(data[i+1].toInt() and 255).toChar() else ' '
                if(next in 'a'..'z'||next in 'A'..'Z'){
                    flush()
                    var j=i+1
                    while(j<data.size&&(data[j].toInt().toChar().let{it in 'a'..'z'||it in 'A'..'Z'}))j++
                    val word=String(data,i+1,minOf(j-i-1,40),Charsets.US_ASCII)
                    val from=j
                    if(j<data.size&&data[j].toInt().toChar()=='-')j++
                    while(j<data.size&&data[j].toInt().toChar() in '0'..'9')j++
                    val n=if(j>from)String(data,from,minOf(j-from,11),Charsets.US_ASCII).toIntOrNull() else null
                    if(j<data.size&&data[j]==32.toByte())j++
                    i=j
                    if(word=="bin")i=(i.toLong()+(n?:0).coerceAtLeast(0)).coerceAtMost(data.size.toLong()).toInt()
                    else control(word,n,starred,i)
                    starred=false
                }else{
                    when(next){
                        '\''->{
                            val hex=if(i+3<data.size)String(data,i+2,2,Charsets.US_ASCII).toIntOrNull(16) else null
                            if(hex!=null)byte(hex)
                            i+=2
                        }
                        '*'->starred=true
                        '~'->{flush();text("\u00A0")}
                        '_'->{flush();text("\u2011")}
                        '\n','\r'->{flush();if(g.into==Into.Body)end()}
                        '\\','{','}'->byte(next.code)
                        else->{}
                    }
                    i+=2
                }
            }
            10,13->i++
            else->{
                if(g.into==Into.Picture){if(picture<0&&c>32)picture=i} else if(g.into!=Into.Skip)byte(c)
                i++
            }
        }
        require(draft.out.length<=Longest){"Too long"}
    }
    flush()
    g=Group(Into.Body,ansi,1,emptySet(),false,null,null,main)
    if(!main.p.blank||main.p.pictures.isNotEmpty())end()
    table()
    layout.notes(order,notes)
    return draft.finish(title.toString(),author.toString())
}
/** The bytes of a picture that [richText] found at [path]. */
internal fun richPicture(file:File,path:String):ByteArray {
    val (from,to)=path.split(':').map{it.toInt()}
    require(from in 0 until to&&to<=file.length()&&to-from<24_000_000)
    val hex=ByteArray(to-from)
    java.io.RandomAccessFile(file,"r").use{it.seek(from.toLong());it.readFully(hex)}
    val out=java.io.ByteArrayOutputStream(hex.size/2)
    var half=-1
    for(b in hex){
        val n=Character.digit(b.toInt().toChar(),16)
        if(n<0)continue
        if(half<0)half=n else{out.write(half*16+n);half=-1}
    }
    return out.toByteArray()
}

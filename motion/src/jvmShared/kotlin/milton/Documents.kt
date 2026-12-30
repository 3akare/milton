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
    val counts=mutableMapOf<Pair<String,Int>,Int>()
    fun inherited(id:String,seen:Int=0):List<Style> = styles[id]?.takeIf{seen<12}?.let{listOf(it)+inherited(it.base,seen+1)}.orEmpty()
    fun runs(p:Para){
        p.names.forEach(draft::anchor)
        for(piece in p.pieces){
            fun put(tags:List<String>){if(tags.isEmpty())draft.out.append(piece.text) else draft.mark(tags.first()){put(tags.drop(1))}}
            if(piece.link!=null)draft.link(piece.link){put(piece.tags.toList())} else put(piece.tags.toList())
        }
        require(draft.out.length<=Longest){"Too long"}
    }
    var inList=false
    fun emit(p:Para){
        val chain=inherited(p.style)
        val name=chain.firstOrNull()?.name.orEmpty()
        val level=when{p.level>=0->p.level;else->chain.firstOrNull{it.level>=0}?.level?:Regex("heading ([1-9])").find(name)?.groupValues?.get(1)?.toInt()?.minus(1)?:-1}
        for(pic in p.pictures){
            draft.gap()
            draft.pictures.add(pic.copy(at=draft.out.length))
            // A page needs a word to hold on to.
            if(p.blank)draft.silent{draft.mark("em"){draft.out.append(pic.description.ifBlank{"Picture"})}}
        }
        if(p.blank){p.names.forEach(draft::anchor);if(p.pictures.isNotEmpty())draft.gap();return}
        val list=p.list?:chain.firstOrNull{it.list!=null}?.list
        when{
            name=="title"->draft.heading("h1"){runs(p)}
            level in 0..8->draft.heading("t${(level+2).coerceAtMost(6)}"){runs(p)}
            list!=null&&list!="0"->{
                draft.gap(inList)
                val step=(if(p.list!=null)p.step else chain.first{it.list!=null}.step).coerceIn(0,8)
                val kind=kinds[numbers[list]]?.get(step)?:"bullet"
                val n=(counts[list to step]?:0)+1
                counts[list to step]=n
                for(deeper in step+1..8)counts.remove(list to deeper)
                draft.out.append(Indent.repeat(step)+if(kind=="bullet"||kind=="none")"• " else "$n. ")
                runs(p)
                draft.gap()
                inList=true
                return
            }
            "quote" in name->{draft.gap();draft.mark("blockquote"){runs(p)};draft.gap()}
            else->{draft.gap();runs(p);draft.gap()}
        }
        inList=false
    }
    fun emit(g:Grid){
        val rows=g.rows.filter{r->r.any{c->c.any{!it.blank}}}
        fun size(c:List<Para>)=c.sumOf{p->p.pieces.sumOf{it.text.length}}
        inList=false
        if(rows.size>1&&rows.maxOf{it.size}>1&&rows.all{r->r.all{size(it)<200}}&&rows.none{r->r.any{c->c.any{it.pictures.isNotEmpty()}}})
            draft.table(rows.map{r->r.map{c->{->c.filterNot{it.blank}.forEachIndexed{i,p->if(i>0)draft.out.append(' ');runs(p)}}}},g.heading||rows.first().all{c->size(c)>0})
        else rows.forEach{r->r.forEach{c->c.forEach(::emit)}}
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
    val finish={x:Any->when(x){is Para->emit(x);is Grid->emit(x)}}
    zip.scan("word/document.xml",24_000_000,Body(relations("word/_rels/document.xml.rels"),finish))
    if(noteOrder.isNotEmpty()){
        val notes=mutableMapOf<String,MutableList<Para>>()
        for(name in listOf("footnotes","endnotes")){
            var now=""
            optional("word/$name.xml",Body(relations("word/_rels/$name.xml.rels"),{if(it is Para)notes.getOrPut(now){mutableListOf()}.add(it)},{now=it}))
        }
        draft.heading("t2"){draft.out.append("Notes")}
        noteOrder.toList().forEachIndexed{i,key->
            draft.gap()
            draft.anchor(key)
            draft.out.append("[${i+1}] ")
            notes[key].orEmpty().filterNot{it.blank}.forEachIndexed{n,p->if(n>0)draft.gap();runs(p)}
        }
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

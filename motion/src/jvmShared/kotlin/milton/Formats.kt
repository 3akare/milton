package app.readmilton.study

import milton.*
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import org.xml.sax.InputSource
import java.io.StringReader

internal fun imageOrder(entries:List<String>):List<String>{
    require(entries.size<=10000)
    return entries.filter{
        !it.contains("__MACOSX") && !it.substringAfterLast('/').startsWith(".") &&
            it.substringAfterLast('.').lowercase() in setOf("jpeg","jpg","png","webp")
    }.sortedBy { name->natural.replace(name.lowercase()){it.value.padStart(18,'0')} }
}
private val natural=Regex("[0-9]+")

internal fun ZipFile.readBounded(path:String,limit:Int=12_000_000):ByteArray {
    val entry=requireNotNull(getEntry(path))
    require(entry.size in 1..limit.toLong())
    val bytes=ByteArray(entry.size.toInt())
    java.io.DataInputStream(getInputStream(entry)).use { it.readFully(bytes); require(it.read()==-1) }
    return bytes
}

/** The XML of a book, which may be zipped, in the encoding its first line names. */
private fun fictionXml(file:File):String {
    require(file.length() in 1..12_000_000L)
    val zipped=file.inputStream().use{it.read()=='P'.code&&it.read()=='K'.code}
    val data=if(!zipped)file.readBytes() else ZipFile(file).use{zip->
        zip.readBounded(zip.entries().asSequence().first{!it.isDirectory&&it.name.endsWith(".fb2",true)&&!it.name.startsWith("__MACOSX")}.name)
    }
    val head=String(data,0,minOf(data.size,200),Charsets.ISO_8859_1)
    val named=when{
        head.startsWith("\u00FF\u00FE")->"UTF-16LE"
        head.startsWith("\u00FE\u00FF")->"UTF-16BE"
        else->Regex("encoding\\s*=\\s*[\"']([A-Za-z0-9_-]+)").find(head)?.groupValues?.get(1)?:"UTF-8"
    }
    return String(data,runCatching{charset(named)}.getOrDefault(Charsets.UTF_8)).removePrefix("\uFEFF")
}
/** One embedded picture, by its name in the book. */
internal fun fictionPicture(file:File,id:String):ByteArray {
    val xml=fictionXml(file)
    val tag=Regex("<binary\\b[^>]*\\bid\\s*=\\s*[\"']"+Regex.escape(id)+"[\"'][^>]*>").find(xml)!!
    return java.util.Base64.getMimeDecoder().decode(xml.substring(tag.range.last+1,xml.indexOf("</binary",tag.range.last)))
}
/** FictionBook XML in reading order, with its notes, pictures and cover. Text offsets are those of 0.4, so old notes still fit. */
internal fun fiction(file:File):Edition{
    val xml=fictionXml(file)
    require("<!DOCTYPE" !in xml && "<!ENTITY" !in xml)
    var body=0
    var depth=0
    val content=StringBuilder()
    val marks=mutableListOf<Emphasis>()
    val headings=mutableListOf<Heading>()
    val starts=mutableMapOf<Int,Int>()
    var title=""
    val author=mutableListOf<String>()
    val fields=mutableMapOf<Int,StringBuilder>()
    var inInfo=false
    var firstAuthor=false
    var cover=false
    var imageId:String?=null
    var artwork:String?=null
    val anchors=mutableMapOf<String,Int>()
    val links=mutableListOf<Triple<Int,Int,String>>()
    val pictures=mutableListOf<Illustration>()
    val binaries=mutableSetOf<String>()
    var linkTo:String?=null
    var linkFrom=0
    var noteMark=false
    /** Names waiting for the first paragraph after a note's own number. */
    val waiting=mutableListOf<String>()
    var inTitle=0
    val parser=SAXParserFactory.newInstance().apply{isNamespaceAware=true}.newSAXParser()
    parser.parse(InputSource(StringReader(xml)),object:DefaultHandler(){
        override fun resolveEntity(publicId:String?,systemId:String?)=InputSource(StringReader(""))
        override fun startElement(uri:String,local:String,q:String,a:Attributes){
            require(++depth<128)
            if(local=="title-info")inInfo=true
            if(inInfo && local=="author" && author.isEmpty())firstAuthor=true
            if(inInfo && local=="coverpage")cover=true
            if(cover&&local=="image")imageId=a.getValue("http://www.w3.org/1999/xlink","href")?.removePrefix("#")
            if((inInfo&&local=="book-title") || (firstAuthor&&local in listOf("first-name","middle-name","last-name","nickname"))
                || (local=="binary"&&imageId!=null&&imageId==a.getValue("id")))fields[depth]=StringBuilder()
            if(local=="binary")a.getValue("id")?.let(binaries::add)
            if(local=="body")body++
            if(body>0){
                if(local=="title")inTitle++
                a.getValue("id")?.let{if(waiting.size<1000)waiting.add(it)}
                if(waiting.isNotEmpty()&&inTitle==0&&local in listOf("p","v","subtitle","image","table")){waiting.forEach{anchors.putIfAbsent(it,content.length)};waiting.clear()}
                if(local=="image"&&pictures.size<2500)a.getValue("http://www.w3.org/1999/xlink","href")?.removePrefix("#")?.let{
                    pictures.add(Illustration(content.length,it,a.getValue("alt").orEmpty().take(200)))
                }
                if(local=="a"){
                    linkTo=a.getValue("http://www.w3.org/1999/xlink","href")
                    linkFrom=content.length
                    noteMark=a.getValue("type")=="note"
                }
            }
            if(body>0 && local in listOf("title","strong","emphasis","subtitle","cite"))starts[depth]=content.length
        }
        override fun characters(ch:CharArray,start:Int,length:Int){
            if(body>0)content.append(ch,start,length)
            fields[depth]?.append(ch,start,length)
            require(content.length<=2_500_000)
        }
        override fun endElement(uri:String,local:String,q:String){
            fields.remove(depth)?.toString()?.trim()?.let{v->
                when(local){
                    "book-title"->title=v.take(300)
                    "binary"->if(v.length<=5_000_000)artwork=v
                    else->if(v.isNotEmpty())author.add(v.take(120))
                }
            }
            if(local=="title-info")inInfo=false
            if(local=="coverpage")cover=false
            if(local=="author")firstAuthor=false
            if(local=="title"&&body>0)inTitle--
            if(local=="a")linkTo?.let{to->
                linkTo=null
                if(content.length>linkFrom&&links.size<20_000){
                    links.add(Triple(linkFrom,content.length,to))
                    if(noteMark&&marks.size<100_000)marks.add(Emphasis(linkFrom,content.length,"sup"))
                }
            }
            starts.remove(depth)?.let{n->
                val end=content.length
                val tag=when(local){"title"->"h2";"subtitle"->"b";"strong"->"strong";else->"i"}
                var start=n
                while(start<end&&content[start].isWhitespace())start++
                if(end>start){
                    require(marks.size<100000)
                    marks.add(Emphasis(start,end,tag))
                    if(tag=="h2")headings.add(Heading(start,content.substring(start,minOf(end,start+160)).trim()))
                }
            }
            if(body>0&&local in listOf("p","title","subtitle","empty-line","v"))content.append("\n\n")
            if(local=="body")body--
            depth--
        }
    })
    val first=content.indexOfFirst{!it.isWhitespace()}
    require(first>=0)
    val raw=content.toString().trim()
    fun shown(at:Int):Int {
        var n=(at-first).coerceIn(0,raw.lastIndex)
        while(n<raw.lastIndex&&raw[n].isWhitespace())n++
        return n
    }
    val found=links.mapNotNull{(from,to,target)->
        val start=(from-first).coerceIn(0,raw.length)
        val end=(to-first).coerceIn(0,raw.length)
        val place=if(target.startsWith("#"))anchors[target.drop(1)] else null
        if(end<=start)null else if(place!=null)Link(start,end,shown(place)) else if(opens(target))Link(start,end,web=target) else null
    }
    return Edition(TextSource(raw,marks.map{Emphasis(it.start-first,minOf(raw.length,it.end-first),it.tag)}.sortedBy{it.start},
        headings.map{Heading(it.start-first,it.title)},pictures.filter{it.path in binaries}.map{it.copy(at=shown(it.at))},links=found),title,author.joinToString(" "),artwork)
}

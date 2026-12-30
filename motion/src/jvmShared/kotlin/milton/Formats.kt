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

/** FictionBook XML. Keep only its reading order and optional embedded cover. */
internal fun fiction(file:File):Edition{
    require(file.length() in 1..12_000_000L)
    val xml=file.readText().removePrefix("\uFEFF")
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
            if(local=="body")body++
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
    return Edition(TextSource(raw,marks.map{Emphasis(it.start-first,minOf(raw.length,it.end-first),it.tag)}.sortedBy{it.start},
        headings.map{Heading(it.start-first,it.title)}),title,author.joinToString(" "),artwork)
}

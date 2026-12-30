package app.readmilton.study

import milton.Emphasis
import milton.Heading
import milton.TextSource
import java.io.File
import java.io.StringReader
import java.net.URI
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

internal data class Edition(val source:TextSource,val title:String,val author:String,val cover:String?)
internal fun epubText(file: File): String = edition(file).source.text

/** Keep source character offsets from 0.1 so existing notes still map to the same passage. */
internal fun edition(file: File): Edition = ZipFile(file).use { zip ->
    val marks=mutableListOf<Emphasis>()
    val headings=mutableListOf<Heading>()
    val meta=mutableMapOf<String,String>()
    fun localPath(base:String,relative:String):String? {
        val ref=URI(relative.replace(" ","%20"))
        if(ref.isAbsolute||ref.authority!=null)return null
        return URI(null,null,"/"+base,null).resolve(ref).normalize().path.removePrefix("/")
    }
    require(zip.size() <= 10000)
    var remaining = 12_000_000L
    val parser = SAXParserFactory.newInstance().apply { isNamespaceAware=true }.newSAXParser()
    fun read(path: String, onTag: (String,Attributes)->Unit = {_,_->}, output: StringBuilder?=null){
        val item = requireNotNull(zip.getEntry(path))
        require(item.size in 1..minOf(remaining,3_000_000L))
        remaining -= item.size
        val data=ByteArray(item.size.toInt())
        zip.getInputStream(item).buffered().use { stream ->
            java.io.DataInputStream(stream).readFully(data)
            require(stream.read()==-1)
        }
        val xml=data.decodeToString(throwOnInvalidSequence=true).removePrefix("\uFEFF")
        require("<!ENTITY" !in xml && "<![" !in xml.replace("<![CDATA[",""))
        val safe=xml.replace(Regex("<!DOCTYPE[^>]*>"),"").replace("&nbsp;","&#160;")
        require("<!DOCTYPE" !in safe)
        parser.parse(InputSource(StringReader(safe)),object:DefaultHandler(){
            var depth=0
            var field:String?=null
            val value=StringBuilder()
            val spans=mutableMapOf<Int,Int>()
            var body=false
            var skip=0
            override fun resolveEntity(publicId:String?,systemId:String?)=InputSource(StringReader(""))
            override fun startElement(uri:String,local:String,q:String,a:Attributes){
                require(++depth<128)
                onTag(local,a)
                if(output==null && (local=="title"||local=="creator")&&local !in meta){
                    value.clear()
                    field=local
                }
                if(local=="body")body=true
                if(local=="style"||local=="script")skip++
                if(output!=null&&body&&skip==0&&local in styled)spans[depth]=output.length
                if(local=="br"&&body)output?.append('\n')
            }
            override fun characters(ch:CharArray,start:Int,length:Int){
                if(field!=null&&value.length<1024)value.append(ch,start,length)
                if(body&&skip==0)output?.append(ch,start,length)
            }
            override fun endElement(uri:String,local:String,q:String){
                if(local==field){
                    meta[local]=value.toString().trim().take(300)
                    field=null
                }
                val start=spans.remove(depth)
                if(start!=null&&output!=null&&output.length>start){
                    require(marks.size<100000)
                    marks.add(Emphasis(start,output.length,local))
                    if(local.startsWith("h")){
                        val title=output.substring(start,minOf(output.length,start+180)).trim().replace(Regex("\\s+")," ")
                        if(title.isNotEmpty())headings.add(Heading(start,title))
                    }
                }
                if(local=="body")body=false
                if(local=="style"||local=="script")skip--
                if(body&&local in blocks)output?.append("\n\n")
                depth--
            }
        })
    }
    var packagePath=""
    read("META-INF/container.xml",{tag,a->if(tag=="rootfile"&&packagePath.isEmpty())packagePath=a.getValue("full-path")})
    val spine=mutableListOf<String>()
    val manifest=mutableMapOf<String,String>()
    var coverId=""
    val images=mutableMapOf<String,String>()
    read(packagePath,{tag,a->
        if(tag=="meta"&&a.getValue("name")=="cover")coverId=a.getValue("content").orEmpty()
        if(tag=="item"){
            val id=a.getValue("id")
            val path=localPath(packagePath,a.getValue("href"))
            if(path!=null)when(a.getValue("media-type")){
                "application/xhtml+xml","text/html" -> manifest[id]=path
                "image/jpeg","image/png","image/webp" -> {
                    images[id]=path
                    if(a.getValue("properties").orEmpty().split(" ").contains("cover-image"))coverId=id
                }
            }
        }
        if(tag=="itemref"&&a.getValue("linear")!="no")spine.add(a.getValue("idref"))
    })
    val text=StringBuilder()
    for(id in spine){
        val path=manifest[id]?:continue
        read(path,output=text)
        require(text.length<=2_500_000)
        text.append("\n\n")
    }
    val first=text.indexOfFirst{!it.isWhitespace()}
    require(first>=0)
    val raw=text.toString().trim()
    val styles=marks.mapNotNull{
        val start=(it.start-first).coerceIn(0,raw.length)
        val end=(it.end-first).coerceIn(0,raw.length)
        if(end<=start)null else Emphasis(start,end,it.tag)
    }.sortedBy{it.start}
    val chapters=headings.map{h->
        var n=(h.start-first).coerceIn(0,raw.lastIndex)
        while(n<raw.lastIndex&&raw[n].isWhitespace())n++
        Heading(n,h.title)
    }.distinctBy{it.start}.sortedBy{it.start}
    Edition(TextSource(raw,styles,chapters),meta["title"].orEmpty(),meta["creator"].orEmpty(),images[coverId])
}
private val blocks=setOf("p","div","h1","h2","h3","h4","h5","h6","li","blockquote","section","tr")

private val styled=setOf("strong","b","em","i","h1","h2","h3","h4","h5","h6","blockquote","u")

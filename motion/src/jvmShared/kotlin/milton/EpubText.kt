package app.readmilton.study

import milton.Emphasis
import milton.Heading
import milton.Illustration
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
    val illustrations=mutableListOf<Illustration>()
    val css=mutableMapOf<String,Set<String>>()
    val sheets=mutableListOf<String>()
    fun styles(rules:String):Set<String>{
        val fields=rules.lowercase().replace(Regex("\\s+"),"")
        return buildSet{
            if("font-style:italic" in fields || "font-style:oblique" in fields)add("i")
            if("font-weight:bold" in fields || "font-weight:700" in fields)add("b")
            if("text-decoration:underline" in fields)add("u")
            if("text-decoration:line-through" in fields)add("strike")
            if("font-variant:small-caps" in fields)add("caps")
        }
    }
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
            val styledRuns=mutableMapOf<Int,Pair<Int,Set<String>>>()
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
                if(output!=null&&body&&skip==0){
                    if(local=="img" && illustrations.size<2500){
                        a.getValue("src")?.let{src->runCatching{localPath(path,src)}.getOrNull()}?.let{ref->
                            if(zip.getEntry(ref)!=null)illustrations.add(Illustration(output.length,ref,a.getValue("alt").orEmpty().take(200)))
                        }
                    }
                    val rules=mutableSetOf<String>()
                    a.getValue("class")?.split(' ')?.forEach{rules.addAll(css[it].orEmpty())}
                    a.getValue("style")?.let{rules.addAll(styles(it.take(2048)))}
                    if(local in setOf("sup","sub","s","small"))rules.add(local)
                    if(rules.isNotEmpty())styledRuns[depth]=output.length to rules
                }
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
                styledRuns.remove(depth)?.let{(lo,tags)->
                    if(output!=null && output.length>lo)for(tag in tags){
                        require(marks.size<100000)
                        marks.add(Emphasis(lo,output.length,tag))
                    }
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
                "text/css"->sheets.add(path)
                "image/jpeg","image/png","image/webp" -> {
                    images[id]=path
                    if(a.getValue("properties").orEmpty().split(" ").contains("cover-image"))coverId=id
                }
            }
        }
        if(tag=="itemref"&&a.getValue("linear")!="no")spine.add(a.getValue("idref"))
    })
    for(path in sheets.take(12)){
        val rules=runCatching{zip.readBounded(path,128000).decodeToString()}.getOrNull()?:continue
        Regex("""[.]([a-zA-Z0-9_-]+)\s*\{([^{}]{1,1024})}""").findAll(rules).take(500).forEach{rule->
            css[rule.groupValues[1]]=styles(rule.groupValues[2])
        }
    }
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
    val pics=illustrations.filter{it.path!=images[coverId]}.map{pic->
        var at=(pic.at-first).coerceIn(0,raw.lastIndex)
        while(at<raw.lastIndex&&raw[at].isWhitespace())at++
        pic.copy(at=at)
    }
    Edition(TextSource(raw,styles,chapters,pics),meta["title"].orEmpty(),meta["creator"].orEmpty(),images[coverId])
}
private val blocks=setOf("p","div","h1","h2","h3","h4","h5","h6","li","blockquote","section","tr")

private val styled=setOf("strong","b","em","i","h1","h2","h3","h4","h5","h6","blockquote","u")

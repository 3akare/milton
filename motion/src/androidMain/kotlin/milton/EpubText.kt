package app.readmilton.study

import java.io.File
import java.io.StringReader
import java.net.URI
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

/** A bounded text-only preview. No resource requests, extracted files or script execution. */
internal fun epubText(file: File): String = ZipFile(file).use { zip ->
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
            var body=false
            var skip=0
            override fun resolveEntity(publicId:String?,systemId:String?)=InputSource(StringReader(""))
            override fun startElement(uri:String,local:String,q:String,a:Attributes){
                require(++depth<128)
                onTag(local,a)
                if(local=="body")body=true
                if(local=="style"||local=="script")skip++
                if(local=="br"&&body)output?.append('\n')
            }
            override fun characters(ch:CharArray,start:Int,length:Int){
                if(body&&skip==0)output?.append(ch,start,length)
            }
            override fun endElement(uri:String,local:String,q:String){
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
    read(packagePath,{tag,a->
        if(tag=="item"&&a.getValue("media-type") in listOf("application/xhtml+xml","text/html")){
            val href=URI(a.getValue("href").replace(" ","%20"))
            require(!href.isAbsolute && href.authority==null)
            manifest[a.getValue("id")]=URI(null,null,"/"+packagePath,null).resolve(href).normalize().path.removePrefix("/")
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
    text.toString().trim()
}
private val blocks=setOf("p","div","h1","h2","h3","h4","h5","h6","li","blockquote","section","tr")

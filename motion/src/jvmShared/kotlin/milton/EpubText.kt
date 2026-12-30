package app.readmilton.study

import milton.Emphasis
import milton.Heading
import milton.Illustration
import milton.Link
import milton.TextSource
import java.io.File
import java.io.StringReader
import java.net.URI
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

internal data class Edition(val source:TextSource,val title:String,val author:String,val cover:String?,val rtl:Boolean=false)
internal fun epubText(file: File): String = edition(file).source.text

/** Keep source character offsets from 0.1 so existing notes still map to the same passage. */
internal fun edition(file: File): Edition = ZipFile(file).use { zip ->
    val marks=mutableListOf<Emphasis>()
    val headings=mutableListOf<Heading>()
    val illustrations=mutableListOf<Illustration>()
    val css=mutableMapOf<String,Set<String>>()
    /** Where each file and each id begins, for the table of contents. */
    val anchors=mutableMapOf<String,Int>()
    val links=mutableListOf<Triple<Int,Int,String>>()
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
        val safe=xml.replace(Regex("<!DOCTYPE[^>]*>"),"").let(::plainEntities)
        require("<!DOCTYPE" !in safe)
        fun handler()=object:DefaultHandler(){
            var href:String?=null
            var linkStart=0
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
                if(output!=null&&anchors.size<50000)(a.getValue("id")?:if(local=="a")a.getValue("name") else null)?.let{anchors.putIfAbsent(path+"#"+it,output.length)}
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
                if(local=="a"&&output!=null&&body){href=a.getValue("href");linkStart=output.length}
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
                if(local=="a"&&output!=null)href?.let{to->
                    href=null
                    if(output.length>linkStart&&links.size<20000){
                        val target=if(opens(to))to else runCatching{
                            val file=if(to.startsWith("#"))path else localPath(path,to.substringBefore('#'))
                            file?.let{if('#' in to)it+"#"+java.net.URLDecoder.decode(to.substringAfter('#').replace("+","%2B"),"UTF-8") else it}
                        }.getOrNull()
                        if(target!=null)links.add(Triple(linkStart,output.length,target))
                    }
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
        }
        val before=listOf(output?.length?:0,marks.size,headings.size,illustrations.size,links.size)
        val known=anchors.keys.toSet()
        try{parser.parse(InputSource(StringReader(safe)),handler())}
        catch(e:org.xml.sax.SAXParseException){
            // Many books hold a chapter that browsers accept and XML does not. Mend it and read it again.
            if(output==null)throw e
            output.setLength(before[0])
            listOf(marks,headings,illustrations,links).forEachIndexed{i,list->while(list.size>before[i+1])list.removeAt(list.lastIndex)}
            anchors.keys.retainAll(known)
            parser.parse(InputSource(StringReader(mended(safe))),handler())
        }
    }
    var packagePath=""
    var rtl=false
    read("META-INF/container.xml",{tag,a->if(tag=="rootfile"&&packagePath.isEmpty())packagePath=a.getValue("full-path")})
    val spine=mutableListOf<String>()
    val manifest=mutableMapOf<String,String>()
    var coverId=""
    val images=mutableMapOf<String,String>()
    var nav=""
    var ncx=""
    read(packagePath,{tag,a->
        if(tag=="meta"&&a.getValue("name")=="cover")coverId=a.getValue("content").orEmpty()
        if(tag=="item"){
            val id=a.getValue("id")
            val path=localPath(packagePath,a.getValue("href"))
            if(path!=null&&"nav" in a.getValue("properties").orEmpty().split(" "))nav=path
            if(path!=null)when(a.getValue("media-type")){
                "application/xhtml+xml","text/html" -> manifest[id]=path
                "text/css"->sheets.add(path)
                "application/x-dtbncx+xml"->ncx=path
                "image/jpeg","image/png","image/webp" -> {
                    images[id]=path
                    if(a.getValue("properties").orEmpty().split(" ").contains("cover-image"))coverId=id
                }
            }
        }
        if(tag=="spine")rtl=a.getValue("page-progression-direction")=="rtl"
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
        anchors.putIfAbsent(path,text.length)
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
    // The publisher's own contents, when it leads somewhere. Headings otherwise.
    val listed=listOf(nav,ncx).filter{it.isNotEmpty()}.firstNotNullOfOrNull{path->
        runCatching{
            tableOfContents(zip.readBounded(path,3_000_000).decodeToString()).mapNotNull{(title,href)->
                val target=localPath(path,href.substringBefore('#'))?.takeIf{href.substringBefore('#').isNotEmpty()}?:path
                val spot=java.net.URLDecoder.decode(href.substringAfter('#',"").replace("+","%2B"),"UTF-8")
                (if(spot.isEmpty())anchors[target] else anchors["$target#$spot"]?:anchors[target])?.let{Heading(it,title)}
            }
        }.getOrNull()?.takeIf{list->list.distinctBy{it.start}.size>1}
    }
    val chapters=(listed?:headings).map{h->
        var n=(h.start-first).coerceIn(0,raw.lastIndex)
        while(n<raw.lastIndex&&raw[n].isWhitespace())n++
        Heading(n,h.title)
    }.distinctBy{it.start}.sortedBy{it.start}
    val pics=illustrations.filter{it.path!=images[coverId]}.map{pic->
        var at=(pic.at-first).coerceIn(0,raw.lastIndex)
        while(at<raw.lastIndex&&raw[at].isWhitespace())at++
        pic.copy(at=at)
    }
    fun shown(at:Int):Int {
        var n=(at-first).coerceIn(0,raw.lastIndex)
        while(n<raw.lastIndex&&raw[n].isWhitespace())n++
        return n
    }
    val found=links.mapNotNull{(from,to,target)->
        val start=(from-first).coerceIn(0,raw.length)
        val end=(to-first).coerceIn(0,raw.length)
        val place=anchors[target]?:anchors[target.substringBefore('#')]
        if(end<=start)null else if(opens(target))Link(start,end,web=target) else place?.let{Link(start,end,shown(it))}
    }.sortedBy{it.start}
    Edition(TextSource(raw,styles,chapters,pics,links=found),meta["title"].orEmpty(),meta["creator"].orEmpty(),images[coverId],rtl)
}
/** Titles and targets from an EPUB 3 navigation document or an EPUB 2 NCX. */
internal fun tableOfContents(source:String):List<Pair<String,String>> {
    val safe=plainEntities(source.removePrefix("\uFEFF").replace(Regex("<!DOCTYPE[^>]*>"),""))
    require("<!DOCTYPE" !in safe&&"<!ENTITY" !in safe)
    val found=mutableListOf<Pair<String,String>>()
    SAXParserFactory.newInstance().apply{isNamespaceAware=true}.newSAXParser().parse(InputSource(StringReader(safe)),object:DefaultHandler(){
        var inside=0
        var href:String?=null
        val words=StringBuilder()
        var label=false
        var depth=0
        override fun resolveEntity(publicId:String?,systemId:String?)=InputSource(StringReader(""))
        fun add(to:String?){
            val title=words.toString().trim().replace(Regex("\\s+")," ").take(180)
            if(to!=null&&title.isNotEmpty()&&found.size<5000)found.add(title to to)
        }
        override fun startElement(uri:String,local:String,q:String,a:Attributes){
            require(++depth<128)
            when{
                local=="nav"->if(inside>0||a.getValue("http://www.idpf.org/2007/ops","type").orEmpty().split(' ').contains("toc"))inside++
                local=="a"&&inside>0->{href=a.getValue("href");words.clear();label=true}
                local=="navLabel"->{words.clear();label=true}
                local=="content"->add(a.getValue("src"))
            }
        }
        override fun characters(ch:CharArray,start:Int,length:Int){if(label&&words.length<1024)words.append(ch,start,length)}
        override fun endElement(uri:String,local:String,q:String){
            depth--
            when{
                local=="nav"&&inside>0->inside--
                local=="a"&&inside>0->{add(href);href=null;label=false}
                local=="navLabel"->label=false
            }
        }
    })
    return found
}
/** XML knows five names. Books use the HTML ones too, and an unknown name should not lose the book. */
internal fun plainEntities(xml:String)=Regex("&([A-Za-z][A-Za-z0-9]{1,31});").replace(xml){m->
    val name=m.groupValues[1]
    if(name in setOf("amp","lt","gt","quot","apos"))m.value else entities[name]?.let{"&#x$it;"}?:"&amp;$name;"
}
private val entities by lazy{("AElig:c6 Aacute:c1 Acirc:c2 Agrave:c0 Alpha:391 Aring:c5 Atilde:c3 Auml:c4 Beta:392 Ccedil:c7 Chi:3a7 Dagger:2021 Delta:394 ETH:d0 Eacute:c9 Ecirc:ca "+
    "Egrave:c8 Epsilon:395 Eta:397 Euml:cb Gamma:393 Iacute:cd Icirc:ce Igrave:cc Iota:399 Iuml:cf Kappa:39a Lambda:39b Mu:39c Ntilde:d1 Nu:39d OElig:152 "+
    "Oacute:d3 Ocirc:d4 Ograve:d2 Omega:3a9 Omicron:39f Oslash:d8 Otilde:d5 Ouml:d6 Phi:3a6 Pi:3a0 Prime:2033 Psi:3a8 Rho:3a1 Scaron:160 Sigma:3a3 THORN:de "+
    "Tau:3a4 Theta:398 Uacute:da Ucirc:db Ugrave:d9 Upsilon:3a5 Uuml:dc Xi:39e Yacute:dd Yuml:178 Zeta:396 aacute:e1 acirc:e2 acute:b4 aelig:e6 agrave:e0 "+
    "alefsym:2135 alpha:3b1 and:2227 ang:2220 aring:e5 asymp:2248 atilde:e3 auml:e4 bdquo:201e beta:3b2 brvbar:a6 bull:2022 cap:2229 ccedil:e7 cedil:b8 "+
    "cent:a2 chi:3c7 circ:2c6 clubs:2663 cong:2245 copy:a9 crarr:21b5 cup:222a curren:a4 dArr:21d3 dagger:2020 darr:2193 deg:b0 delta:3b4 diams:2666 "+
    "divide:f7 eacute:e9 ecirc:ea egrave:e8 empty:2205 emsp:2003 ensp:2002 epsilon:3b5 equiv:2261 eta:3b7 eth:f0 euml:eb euro:20ac exist:2203 fnof:192 "+
    "forall:2200 frac12:bd frac14:bc frac34:be frasl:2044 gamma:3b3 ge:2265 hArr:21d4 harr:2194 hearts:2665 hellip:2026 iacute:ed icirc:ee iexcl:a1 "+
    "igrave:ec image:2111 infin:221e int:222b iota:3b9 iquest:bf isin:2208 iuml:ef kappa:3ba lArr:21d0 lambda:3bb lang:2329 laquo:ab larr:2190 lceil:2308 "+
    "ldquo:201c le:2264 lfloor:230a lowast:2217 loz:25ca lrm:200e lsaquo:2039 lsquo:2018 macr:af mdash:2014 micro:b5 middot:b7 minus:2212 mu:3bc nabla:2207 "+
    "nbsp:a0 ndash:2013 ne:2260 ni:220b not:ac notin:2209 nsub:2284 ntilde:f1 nu:3bd oacute:f3 ocirc:f4 oelig:153 ograve:f2 oline:203e omega:3c9 "+
    "omicron:3bf oplus:2295 or:2228 ordf:aa ordm:ba oslash:f8 otilde:f5 otimes:2297 ouml:f6 para:b6 part:2202 permil:2030 perp:22a5 phi:3c6 pi:3c0 piv:3d6 "+
    "plusmn:b1 pound:a3 prime:2032 prod:220f prop:221d psi:3c8 rArr:21d2 radic:221a rang:232a raquo:bb rarr:2192 rceil:2309 rdquo:201d real:211c reg:ae "+
    "rfloor:230b rho:3c1 rlm:200f rsaquo:203a rsquo:2019 sbquo:201a scaron:161 sdot:22c5 sect:a7 shy:ad sigma:3c3 sigmaf:3c2 sim:223c spades:2660 sub:2282 "+
    "sube:2286 sum:2211 sup:2283 sup1:b9 sup2:b2 sup3:b3 supe:2287 szlig:df tau:3c4 there4:2234 theta:3b8 thetasym:3d1 thinsp:2009 thorn:fe tilde:2dc "+
    "times:d7 trade:2122 uArr:21d1 uacute:fa uarr:2191 ucirc:fb ugrave:f9 uml:a8 upsih:3d2 upsilon:3c5 uuml:fc weierp:2118 xi:3be yacute:fd yen:a5 yuml:ff "+
    "zeta:3b6 zwj:200d zwnj:200c").split(' ').associate{it.substringBefore(':') to it.substringAfter(':')}}
private val blocks=setOf("p","div","h1","h2","h3","h4","h5","h6","li","blockquote","section","tr")

private val styled=setOf("strong","b","em","i","h1","h2","h3","h4","h5","h6","blockquote","u")

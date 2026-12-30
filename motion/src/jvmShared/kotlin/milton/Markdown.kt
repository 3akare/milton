package app.readmilton.study

import milton.Emphasis
import milton.Heading
import milton.Illustration
import milton.Link
import milton.Passage
import milton.TextSource
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import org.commonmark.ext.gfm.strikethrough.*
import org.commonmark.ext.gfm.tables.*
import org.commonmark.ext.task.list.items.*
import org.commonmark.node.*
import org.commonmark.parser.Parser

/** One registry for the picker, intents, folder scans and the manifest check. */
internal enum class BookType(val names:List<String>,val mimes:List<String>,val megabytes:Int){
    Pdf(listOf("pdf"),listOf("application/pdf"),128),
    Epub(listOf("epub"),listOf("application/epub+zip"),32),
    Markdown(listOf("md","markdown"),listOf("text/markdown","text/x-markdown"),1),
    Text(listOf("txt"),listOf("text/plain"),1),
    Word(listOf("docx"),listOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document"),32),
    Web(listOf("html","htm","xhtml"),listOf("text/html","application/xhtml+xml"),12),
    Rich(listOf("rtf"),listOf("application/rtf","text/rtf"),24),
    Odt(listOf("odt"),listOf("application/vnd.oasis.opendocument.text"),32),
    /** A zipped book keeps its bytes, and so its digest. The reader looks inside. */
    Fiction(listOf("fb2","fbz"),listOf("application/x-fictionbook+xml","application/x-zip-compressed-fb2"),11),
    Cbz(listOf("cbz"),listOf("application/vnd.comicbook+zip","application/x-cbz"),128),
    Cbr(listOf("cbr"),listOf("application/vnd.comicbook-rar","application/x-cbr"),128);
    val suffix get()=names.first()
    companion object{
        fun named(name:String)=name.lowercase().removeSuffix(".zip").let{if(it.endsWith(".fb2"))it else name.lowercase()}.substringAfterLast('.',"").let{s->entries.firstOrNull{s in it.names}}
        /** A known suffix is more specific than a provider's text/plain. */
        fun of(name:String,mime:String?)=named(name)?:mime?.substringBefore(';')?.trim()?.lowercase()?.let{m->entries.firstOrNull{m in it.mimes}}
    }
}

/** Text, and the language family assumed when the file did not say how its letters were written. */
internal class Decoded(val text:String,val guess:String="")
internal fun decodeText(data:ByteArray)=decoded(data).text
/** Decode without ever inserting replacement characters. The guesses all use one byte for a letter, so places in an
 * older import stay right whichever one is made. */
internal fun decoded(data:ByteArray):Decoded {
    fun at(i:Int)=data.getOrNull(i)?.toInt()?.and(255)
    var guess=""
    val text=when{
        at(0)==0xFF&&at(1)==0xFE->String(data,2,data.size-2,Charsets.UTF_16LE)
        at(0)==0xFE&&at(1)==0xFF->String(data,2,data.size-2,Charsets.UTF_16BE)
        wide(data,1)->String(data,Charsets.UTF_16LE)
        wide(data,0)->String(data,Charsets.UTF_16BE)
        else->try{
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(data)).toString()
        }catch(_:java.nio.charset.CharacterCodingException){
            val high=data.map{it.toInt() and 255}.filter{it>=0xC0}
            // Cyrillic words are made of high bytes only, mostly small letters. Accents stand alone.
            val letters=data.count{(it.toInt() and 0xDF).toChar() in 'A'..'Z'}
            val cyrillic=high.size>letters
            val small=high.count{it>=0xE0}
            val name=if(cyrillic&&small>high.size*.7f)"windows-1251" else if(cyrillic&&small<high.size*.3f)"KOI8-R" else "windows-1252"
            guess=if(name=="windows-1252")"Western European" else "Cyrillic"
            String(data,charset(name))
        }
    }
    require('\u0000' !in text){"Not a text file"}
    // CRLF must give the same offsets as 0.5, which only removed carriage returns.
    return Decoded(text.replace("\r\n","\n").replace('\r','\n').trim(),guess)
}
/** Two bytes a letter without saying so: in European text one of each pair is zero. */
private fun wide(data:ByteArray,zero:Int):Boolean {
    val pairs=minOf(data.size/2,2000)
    return pairs>1&&data.size%2==0&&(0 until pairs).count{data[it*2+zero]==0.toByte()}>pairs*.6f&&(0 until pairs).none{data[it*2+1-zero]==0.toByte()}
}

/** Literal text. Reflow hard-wrapped prose, but keep the line breaks of notes,
 * verse and lists, and the spacing of indented passages. */
internal fun plainText(text:String):TextSource {
    val lines=text.split('\n')
    val filled=lines.filter{it.isNotBlank()}
    val wrapped=filled.size>3 && filled.count{it.length in 52..90}>filled.size*.5f
    if(!wrapped)return TextSource(text,listOf(Emphasis(0,text.length,"pre")))
    val marks=mutableListOf<Emphasis>()
    var at=0
    var from=-1
    for(line in lines){
        val indented=line.isNotBlank()&&(line.startsWith("    ")||line.startsWith("\t"))
        if(indented&&from<0)from=at
        if(!indented&&from>=0){marks.add(Emphasis(from,at-1,"pre"));from=-1}
        at+=line.length+1
    }
    if(from>=0)marks.add(Emphasis(from,text.length,"pre"))
    return TextSource(text,marks)
}

private val parser by lazy{
    Parser.builder().extensions(listOf(TablesExtension.create(),StrikethroughExtension.create(),TaskListItemsExtension.create())).build()
}
private val frontMatter=Regex("\\A---\\n(?:[^\\n]*\\n){1,60}?---\\n")

/** A picture beside the document, not on the web and not anywhere else on the phone. */
private fun near(path:String)=path.isNotEmpty()&&path.length<500&&!path.startsWith("/")&&!path.startsWith("#")&&!Regex("[A-Za-z][A-Za-z0-9+.-]*:.*").matches(path)&&
    path.substringBefore('?').substringAfterLast('.').lowercase() in setOf("png","jpg","jpeg","webp","gif")

/** Lay Markdown out as a book. Raw HTML stays inert and nothing is fetched. */
internal fun markdown(raw:String):Edition {
    val out=StringBuilder()
    val marks=mutableListOf<Emphasis>()
    val headings=mutableListOf<Heading>()
    val quiet=mutableListOf<Passage>()
    val links=mutableListOf<Triple<Int,Int,String>>()
    val pictures=mutableListOf<Illustration>()
    var depth=0
    var tight=false
    fun gap(){
        if(out.isEmpty())return
        while(out.last()==' '||out.last()=='\n')out.setLength(out.length-1)
        out.append(if(tight)"\n" else "\n\n")
    }
    fun mark(tag:String,block:()->Unit){
        val from=out.length
        block()
        if(out.length>from)marks.add(Emphasis(from,out.length,tag))
    }
    fun quietly(block:()->Unit){
        val from=out.length
        block()
        if(out.length>from)quiet.add(Passage(from,out.length))
    }
    fun code(text:String){
        gap()
        quietly{mark("code"){out.append(text.trimEnd('\n').replace("\t","    "))}}
        val was=tight
        tight=false
        gap()
        tight=was
    }
    val visitor=object:AbstractVisitor(){
        override fun visit(n:org.commonmark.node.Heading){
            gap()
            val from=out.length
            // Only a top-level title starts a page. Sections flow on.
            mark(if(n.level==1)"h1" else "t${n.level}"){visitChildren(n)}
            val title=out.substring(from).trim()
            if(title.isNotEmpty())headings.add(Heading(from,title.take(160)))
            out.append("\n\n")
        }
        override fun visit(n:Paragraph){
            visitChildren(n)
            gap()
        }
        override fun visit(n:Text){out.append(n.literal)}
        override fun visit(n:SoftLineBreak){out.append(' ')}
        override fun visit(n:HardLineBreak){out.append('\n')}
        override fun visit(n:org.commonmark.node.Emphasis){mark("em"){visitChildren(n)}}
        override fun visit(n:StrongEmphasis){mark("strong"){visitChildren(n)}}
        override fun visit(n:Code){mark("code"){out.append(n.literal)}}
        override fun visit(n:FencedCodeBlock)=code(n.literal)
        override fun visit(n:IndentedCodeBlock)=code(n.literal)
        override fun visit(n:org.commonmark.node.Link){
            val from=out.length
            mark("u"){visitChildren(n)}
            if(out.length>from)links.add(Triple(from,out.length,n.destination.orEmpty()))
        }
        override fun visit(n:Image){
            val from=out.length
            visitChildren(n)
            val words=out.substring(from)
            out.setLength(from)
            marks.removeAll{it.start>=from}
            links.removeAll{it.first>=from}
            // The words stay even when the picture is there, so places count the same text either way.
            if(near(n.destination.orEmpty())&&pictures.size<200)pictures.add(Illustration(from,n.destination,words.trim().take(200)))
            mark("em"){out.append("[Image"+(if(words.isBlank())"" else ": $words")+"]")}
        }
        override fun visit(n:ThematicBreak){gap();quietly{out.append("⁂")};out.append("\n\n")}
        override fun visit(n:BlockQuote){gap();mark("blockquote"){visitChildren(n)};gap()}
        override fun visit(n:HtmlInline){if(n.literal.startsWith("<br",true))out.append('\n')}
        override fun visit(n:HtmlBlock){
            val words=n.literal.replace(Regex("(?s)<(script|style).*?</\\1>|<!--.*?-->|<[^>]*>")," ").trim()
            if(words.isNotEmpty()){out.append(words);gap()}
        }
        private fun list(n:ListBlock,label:(Int)->String){
            gap()
            val was=tight
            tight=n.isTight
            depth++
            var item=n.firstChild
            var i=0
            while(item!=null){
                out.append("\u00A0\u00A0\u00A0".repeat(depth-1))
                val task=item.firstChild as? TaskListItemMarker
                out.append(if(task!=null)(if(task.isChecked)"☑ " else "☐ ") else label(i)+" ")
                visitChildren(item)
                gap()
                item=item.next
                i++
            }
            depth--
            tight=was
            gap()
        }
        override fun visit(n:BulletList)=list(n){"•"}
        override fun visit(n:OrderedList)=list(n){"${(n.markerStartNumber?:1)+it}."}
        override fun visit(n:CustomBlock){
            if(n is TableBlock)table(n) else visitChildren(n)
        }
        override fun visit(n:CustomNode){
            when(n){
                is Strikethrough->mark("s"){visitChildren(n)}
                is TaskListItemMarker->Unit
                else->visitChildren(n)
            }
        }
        /** One short block per row, so a wide table reads on a narrow phone. */
        private fun table(n:TableBlock){
            fun rows(section:Node?):List<List<Node>> = buildList{
                var row=section?.firstChild
                while(row!=null){add(buildList{var c=row.firstChild;while(c!=null){add(c);c=c.next}});row=row.next}
            }
            gap()
            quietly{
                val head=rows(n.firstChild).firstOrNull().orEmpty()
                val names=head.map{cell->val from=out.length;visitChildren(cell);out.substring(from).also{out.setLength(from);marks.removeAll{it.start>=from};links.removeAll{it.first>=from}}}
                val body=rows(n.firstChild?.next)
                if(body.isEmpty())out.append(names.joinToString("  ·  "))
                for(row in body){
                    row.forEachIndexed{i,cell->
                        if(i==0)mark("strong"){visitChildren(cell)} else {
                            out.append("\n\u00A0\u00A0\u00A0")
                            names.getOrNull(i)?.takeIf{it.isNotBlank()}?.let{mark("small"){out.append("$it: ")}}
                            visitChildren(cell)
                        }
                    }
                    out.append("\n\n")
                }
            }
            gap()
        }
    }
    parser.parse(frontMatter.replace(raw,"")).accept(visitor)
    val text=out.toString().trimEnd()
    require(text.isNotBlank()){"Empty document"}
    // Headings get the same names GitHub gives them, so "#a-section" works.
    val names=mutableMapOf<String,Int>()
    for(h in headings){
        val slug=h.title.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s_-]"),"").trim().replace(Regex("\\s"),"-")
        var name=slug
        var n=0
        while(name in names)name="$slug-${++n}"
        names[name]=h.start
    }
    val found=links.mapNotNull{(from,to,target)->
        val end=minOf(to,text.length)
        val place=if(target.startsWith("#"))names[target.drop(1).lowercase()] else null
        if(from>=end)null else if(place!=null)Link(from,end,place) else if(opens(target))Link(from,end,web=target) else null
    }
    fun keep(e:Emphasis)=if(e.start>=text.length)null else e.copy(end=minOf(e.end,text.length))
    return Edition(TextSource(text,(marks.mapNotNull(::keep)+Emphasis(0,text.length,"pre")).sortedBy{it.start},headings.filter{it.start<text.length},pictures.filter{it.at<text.length},
        quiet=quiet.map{Passage(it.at,minOf(it.end,text.length))},links=found),headings.firstOrNull()?.title.orEmpty(),"",null)
}

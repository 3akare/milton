package milton

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap

internal fun splitPages(src: String): List<String> {
    // Stable v0.1 storage locations, independent of the current line wrapping.
    val result = mutableListOf<String>()
    var start = 0
    while (start < src.length) {
        val stop = minOf(start + 640, src.length)
        var end = stop
        if (stop < src.length) {
            val i = src.lastIndexOfAny(listOf(". ","\n\n","? ","! "),stop-2)
            val j = src.lastIndexOf(' ',stop)
            if (i > start+365) end=i+1 else if(j>start) end=j
        }
        src.substring(start,end).trim().takeIf { it.isNotEmpty() }?.let { result.add(it) }
        start=end
    }
    return result
}

internal interface Pdf {
    val count:Int
    val baseWidth:Int get()=1080
    fun cached(index:Int,width:Int):ImageBitmap?=null
    suspend fun render(index:Int,width:Int):ImageBitmap
}

internal data class Emphasis(val start:Int,val end:Int,val tag:String)
internal data class Heading(val start:Int,val title:String)
internal class TextSource(val text:String,val marks:List<Emphasis> = emptyList(),val chapters:List<Heading> = emptyList())

internal data class Book(
    val id:String, val title:String, val author:String, val cover:Int, val chapter:String,
    val pages:List<String>, val pdf:Pdf?=null,
    val source:TextSource?=null, val artwork:ImageBitmap?=null
) {
    val count get()=pdf?.count ?: pages.size
    val text by lazy { source?.text ?: pages.joinToString(" ") }
    val starts by lazy {
        // Older notes used section numbers. Recover the original offsets in one pass.
        var from=0
        IntArray(pages.size){ i->
            val start=text.indexOf(pages[i],from)
            check(start>=0)
            from=start+pages[i].length
            start
        }
    }
    val length get()=pdf?.count?:text.length
    fun offset(n:Int)=if(pdf!=null)n else starts[n]
    fun section(position:Int):Int {
        if(pdf!=null)return position
        val i=starts.binarySearch(position)
        return if(i<0)maxOf(0,-i-2) else i
    }
    fun key(position:Int):String{
        val loc=section(position)
        return if(offset(loc)==position)"$id:$loc" else "$id:@$position"
    }
    fun label(position:Int)=if(pdf!=null)"Page ${position+1}" else "${position*100/length}%"

    val kind get()=when {pdf!=null->"PDF"; id.endsWith(".epub")->"EPUB"; cover==0->"TXT";else->"Sample"}
}

internal enum class Panel { Appearance, Sort, Options, Notes, Edit, Contents, Find, LibrarySettings }
internal class State(
    val load:(String)->String?={null},
    val save:(String,String)->Unit={_,_->},
    val haptic:()->Unit={},
) {
    private fun number(key:String,d:Int)=load(key)?.toIntOrNull()?:d
    val books=mutableStateListOf<Book>().apply { addAll(samples()) }
    var selected by mutableStateOf<Book?>(null)
    var recent by mutableStateOf(load("recent")?:"2701")
    var reader by mutableStateOf<Book?>(null)
    var panel by mutableStateOf<Panel?>(null)
    var tab by mutableStateOf(0)
    var query by mutableStateOf("")
    var sort by mutableStateOf(0)
    var filter by mutableStateOf("")
    var position by mutableStateOf(0)
        private set
    val page get()=reader?.section(position)?:0
    val turns = mutableListOf<Int>()
    var match by mutableStateOf("")
    var chrome by mutableStateOf(true)
    var message by mutableStateOf("")
    var size by mutableStateOf(number("size",20))
    var spacing by mutableStateOf(number("spacing",3))
    var margin by mutableStateOf(number("margin",24))
    var theme by mutableStateOf(number("theme",0))
    var sans by mutableStateOf(load("sans")=="true")
    var reduce by mutableStateOf(load("reduce")=="true")
    var feedback by mutableStateOf(load("feedback")!="false")
    var systemReduce by mutableStateOf(false)
    var zoom by mutableStateOf(1f)
    val motion get()=!reduce&&!systemReduce
    var editing by mutableStateOf("")
    private val cache=mutableStateMapOf<String,String>()
    fun item(key:String)=cache[key]?:load(key).orEmpty()
    fun put(key:String,s:String){
        if(item(key)==s)return
        cache[key]=s
        save(key,s)
    }
    fun tick(){if(feedback) haptic()}
    fun toggle(key:String){
        put(key,if(item(key)=="1") "" else "1")
        tick()
    }
    fun resume(b:Book):Int {
        val old=(item("p"+b.id).toIntOrNull()?:0).coerceIn(0,b.count-1)
        return (item("pos:"+b.id).toIntOrNull()?:b.offset(old)).coerceIn(0,b.length-1)
    }
    fun progress(b:Book):Int {
        if(item("p"+b.id).isEmpty())return 0
        if(item("done:"+b.id)=="1")return 100
        val pos=resume(b)
        return (if(b.pdf!=null)(pos+1)*100/b.count else pos*100/b.length).coerceIn(1,100)
    }
    fun move(n:Int){
        val b=reader?:return
        jump(b.offset(n.coerceIn(0,b.count-1)))
    }
    fun jump(pos:Int,viaTurn:Boolean=false,query:String=""){
        val b=reader?:return
        if(!viaTurn)turns.clear()
        position=pos.coerceIn(0,b.length-1)
        match=query
        zoom=1f
        put("pos:"+b.id,position.toString())
        put("p"+b.id,page.toString())
        if(position==0)put("done:"+b.id,"")
    }
    fun open(b:Book) {
        panel=null
        recent=b.id
        save("recent",recent)
        reader=b
        chrome=true
        jump(resume(b))
    }
    fun saved(b:Book):List<Int> {
        val legacy=(0 until b.count).asSequence().filter{n->annotated("${b.id}:$n")}.map{b.offset(it)}
        return (legacy+item("anchors:"+b.id).split(',').asSequence().mapNotNull{it.toIntOrNull()}
            .filter{it in 0 until b.length && annotated(b.key(it))}).distinct().sorted().toList()
    }
    fun recordAnchor(){
        val b=reader?:return
        if(b.offset(page)==position)return
        val key="anchors:"+b.id
        val positions=item(key).split(',').filter{it.isNotEmpty()}.toMutableSet()
        if(annotated(b.key(position)))positions.add(position.toString()) else positions.remove(position.toString())
        put(key,positions.joinToString(","))
    }
    fun back(){
        when {
            panel!=null -> panel=null
            reader!=null -> reader=null
            filter!="" -> filter=""
            else -> {tab=0;query=""}
        }
    }
    fun preferences(){
        mapOf("theme" to theme,"size" to size,"margin" to margin,"spacing" to spacing,
            "feedback" to feedback,"reduce" to reduce,"sans" to sans).forEach{(k,v)->save(k,v.toString())}
    }
    fun annotated(key:String)=item("note$key").isNotEmpty()||item("highlight$key")=="1"||item("bookmark$key")=="1"
}

internal suspend fun Pdf.warm(index:Int){
    if(index !in 0 until count || cached(index,baseWidth)!=null)return
    try { render(index,baseWidth) }
    catch(e:kotlinx.coroutines.CancellationException){throw e}
    catch(_:Exception){ /* Let the visible page report any failure on demand. */ }
}

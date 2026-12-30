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
internal data class Illustration(val at:Int,val path:String,val description:String)
internal class TextSource(val text:String,val marks:List<Emphasis> = emptyList(),val chapters:List<Heading> = emptyList(),val pictures:List<Illustration> = emptyList())

internal data class Book(
    val id:String, val title:String, val author:String, val cover:Int, val chapter:String,
    val pages:List<String>, val pdf:Pdf?=null,
    val source:TextSource?=null, val artwork:ImageBitmap?=null,
    val illustrate:(suspend (String)->ImageBitmap)?=null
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

    val kind get()=if(cover==0)id.substringAfterLast('.', "txt").uppercase() else "Sample"
    val wordCount by lazy{
        var words=0
        var gap=true
        for(c in text){
            if(gap&&!c.isWhitespace())words++
            gap=c.isWhitespace()
        }
        words
    }
    fun remaining(at:Int):String {
        if(pdf!=null)return "${count-at} pages left"
        val end=source?.chapters?.firstOrNull{it.start>at}?.start?:length
        val minutes=kotlin.math.ceil(wordCount*(end-at).toDouble()/length/220).toInt().coerceAtLeast(1)
        return "≈ $minutes min left"+if(end!=length)" in chapter" else ""
    }
}

internal enum class Panel { Appearance, Sort, Options, Notes, Edit, Contents, Find, LibrarySettings, Shelves, History }
internal data class Passage(val at:Int,val end:Int)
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
    var batterySaver by mutableStateOf(false)
    var systemReduce by mutableStateOf(false)
    var zoom by mutableStateOf(1f)
    var continuous by mutableStateOf(load("continuous")=="true")
    var direction by mutableIntStateOf(1)
    var active by mutableStateOf(true)
    var define:(String)->Unit={message="No dictionary available"}
    val coverBounds=mutableMapOf<String,androidx.compose.ui.geometry.Rect>()
    var origin:androidx.compose.ui.geometry.Rect?=null
    var selection by mutableStateOf<Passage?>(null)
    var resetSelection by mutableIntStateOf(0)
    var requestScroll by mutableIntStateOf(0)
    fun clearSelection(){selection=null;resetSelection++}
    fun savePassage(){
        val b=reader?:return
        val range=selection?:return
        val key="ranges:"+b.id
        val entries=passages(b)
        val next=if(range in entries)entries-range else entries+range
        put(key,next.joinToString(","){"${it.at}-${it.end}"})
        message=if(range in entries)"Highlight removed" else "Highlighted"
        clearSelection()
        tick()
    }
    fun passages(b:Book)=item("ranges:"+b.id).split(',').mapNotNull{entry->
        val at=entry.substringBefore('-').toIntOrNull()
        val end=entry.substringAfter('-').toIntOrNull()
        if(at!=null&&end!=null&&at>=0&&end in at+1..b.length)Passage(at,end) else null
    }
    val shelves get()=item("shelves").lines().filter{it.isNotBlank()}
    fun addShelf(name:String,b:Book){
        val label=name.trim().replace("\\s+".toRegex()," ").take(40)
        if(label.isEmpty())return
        if(label !in shelves)put("shelves",(shelves+label).joinToString("\n"))
        put("shelf:$label:"+b.id,"1")
        tick()
    }
    val history get()=item("history").split(',').filter{it.isNotEmpty()}
    fun recordTime(book:Book,elapsed:Int){
        if(elapsed>0)put("seconds:"+book.id,(seconds(book)+elapsed).toString())
    }
    fun seconds(book:Book)=item("seconds:"+book.id).toIntOrNull()?:0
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
    fun jump(pos:Int,viaTurn:Boolean=false,query:String="",fromScroll:Boolean=false){
        val b=reader?:return
        if(!viaTurn)turns.clear()
        if(pos!=position)direction=if(pos>position)1 else -1
        if(!fromScroll){requestScroll++;clearSelection()}
        position=pos.coerceIn(0,b.length-1)
        match=query
        if(!fromScroll)zoom=1f
        put("pos:"+b.id,position.toString())
        put("p"+b.id,page.toString())
        if(position==0)put("done:"+b.id,"")
    }
    fun open(b:Book) {
        panel=null
        origin=coverBounds[b.id]
        put("history",(listOf(b.id)+(history-b.id)).take(500).joinToString(","))
        recent=b.id
        save("recent",recent)
        reader=b
        chrome=true
        jump(resume(b))
        direction=1
    }
    fun saved(b:Book):List<Int> {
        val legacy=(0 until b.count).asSequence().filter{n->annotated("${b.id}:$n")}.map{b.offset(it)}
        return (legacy+passages(b).map{it.at}+item("anchors:"+b.id).split(',').asSequence().mapNotNull{it.toIntOrNull()}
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
            "continuous" to continuous,"feedback" to feedback,"reduce" to reduce,"sans" to sans).forEach{(k,v)->save(k,v.toString())}
    }
    fun annotated(key:String)=item("note$key").isNotEmpty()||item("highlight$key")=="1"||item("bookmark$key")=="1"
}

internal suspend fun Pdf.warm(index:Int){
    if(index !in 0 until count || cached(index,baseWidth)!=null)return
    try { render(index,baseWidth) }
    catch(e:kotlinx.coroutines.CancellationException){throw e}
    catch(_:Exception){ /* Let the visible page report any failure on demand. */ }
}

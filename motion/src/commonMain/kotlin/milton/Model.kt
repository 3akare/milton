package milton

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap

internal fun splitPages(src: String): List<String> {
    // Fixed locations for the prototype. Allow scrolling when type gets larger.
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
    suspend fun render(index:Int,width:Int):ImageBitmap
}

internal data class Book(
    val id:String, val title:String, val author:String, val cover:Int, val chapter:String,
    val pages:List<String>, val pdf:Pdf?=null
) {
    val count get()=pdf?.count ?: pages.size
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
    var page by mutableStateOf(0)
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
    fun put(key:String,s:String){cache[key]=s;save(key,s)}
    fun tick(){if(feedback) haptic()}
    fun toggle(key:String){
        put(key,if(item(key)=="1") "" else "1")
        tick()
    }
    fun progress(b:Book):Int {
        val position=item("p"+b.id).toIntOrNull()?:return 0
        return ((position+1)*100/b.count).coerceIn(1,100)
    }
    fun move(n:Int){
        val b=reader?:return
        page=n.coerceIn(0,b.count-1)
        zoom=1f
        put("p"+b.id,page.toString())
    }
    fun open(b:Book,n:Int=item("p"+b.id).toIntOrNull()?:0) {
        panel=null
        recent=b.id
        save("recent",recent)
        reader=b
        chrome=true
        move(n)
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
    fun annotated(b:Book,n:Int)=item("note${b.id}:$n").isNotEmpty()||item("highlight${b.id}:$n")=="1"||item("bookmark${b.id}:$n")=="1"
}

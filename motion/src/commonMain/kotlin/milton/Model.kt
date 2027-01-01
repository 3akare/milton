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
    suspend fun extract(index:Int):String=""
    suspend fun render(index:Int,width:Int):ImageBitmap
    /** Page height over width. A guess is fine until the page has been opened. */
    fun ratio(index:Int):Float=1.414f
    /** Redraw part of a page, given as fractions, as if the page were [width] pixels wide. */
    suspend fun tile(index:Int,box:androidx.compose.ui.geometry.Rect,width:Int):ImageBitmap?=null
    /** False for comics and photographs, which should keep their own colors. */
    val printed:Boolean get()=true
    /** Positioned text in reading order. Null when a page has none or extraction is denied. */
    suspend fun layer(index:Int):PageText?=null
    /** A page analyzed earlier, without waiting. */
    fun known(index:Int):PageText?=null
    /** Heading.start holds the page index. */
    suspend fun outline():List<Heading> = emptyList()
}
/** Speech and pin offsets at or above this refer to [PageText]. Smaller values
 * were saved by 0.5 against its flat page text and are matched by their words. */
internal const val PageAnchor=1_000_000

internal data class Emphasis(val start:Int,val end:Int,val tag:String)
internal data class Heading(val start:Int,val title:String)
internal data class Illustration(val at:Int,val path:String,val description:String)
internal class TextSource(val text:String,val marks:List<Emphasis> = emptyList(),val chapters:List<Heading> = emptyList(),val pictures:List<Illustration> = emptyList(),
    /** Shown but not read aloud, such as listings and tables. */
    val quiet:List<Passage> = emptyList(),
    val links:List<Link> = emptyList())
/** Tappable words. [to] is a place in the same book, or -1 when [web] has an address. */
internal data class Link(val start:Int,val end:Int,val to:Int=-1,val web:String="")

internal data class Book(
    val id:String, val title:String, val author:String, val cover:Int, val chapter:String,
    val pages:List<String>, val pdf:Pdf?=null,
    val source:TextSource?=null, val artwork:ImageBitmap?=null,
    val illustrate:(suspend (String)->ImageBitmap)?=null,
    val indexedCount:Int=0,val indexedLength:Int=0,
    /** The publisher says pages turn from right to left. */
    val rtl:Boolean=false,
    /** The file's own text, for a format that is written by hand. */
    val raw:String="",
    /** The language family assumed for a text file that does not say how it was written. */
    val guess:String=""
) {
    val stub get()=indexedCount>0
    val count get()=if(stub)indexedCount else pdf?.count ?: pages.size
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
    /** Where a paragraph begins, at or before [at]. Null when that is further back than [far]. */
    private fun paragraph(at:Int,far:Int):Int? {
        var i=at
        var begin=at
        while(i>0){
            if(at-i>far)return null
            var gap=i
            var lines=0
            while(gap>0&&text[gap-1].isWhitespace()){gap--;if(text[gap]=='\n')lines++}
            if(lines>1)return begin
            i=if(gap<i)gap else i-1
            if(!text[i].isWhitespace())begin=i
        }
        return begin
    }
    /** The pieces of a long column. [starts] can fall inside a paragraph, and a line would break there, so each
     * moves back to where its paragraph begins. Only a paragraph of several screens is still cut. */
    val blocks by lazy {
        val most=6000
        val list=ArrayList<Int>()
        for(at in starts){
            val from=paragraph(at,most)
            if(list.isEmpty())list.add(from?:at)
            else if(from!=null&&from>list.last())list.add(from)
            else if(at-list.last()>most)list.add(at)
        }
        list.toIntArray()
    }
    val length get()=if(stub)indexedLength else pdf?.count?:text.length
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
    /** The author to show. Files that name none are stored with a stand-in. */
    val writer get()=if(author=="On this device")"" else author
    fun label(position:Int)=if(pdf!=null)"Page ${position+1}" else if(position>=length-1)"100%" else "${position*100/length}%"

    val kind get()=if(cover==0)id.substringAfterLast('.', "txt").uppercase() else "Sample"
}

internal enum class Panel { Appearance, Sort, Options, Notes, Note, Contents, Find, Shelves, Shelf, Unshelve, Remove, Link, Sleep }
internal data class Passage(val at:Int,val end:Int)
/** What a key on a computer does to the page. [Page] and [PageBack] go a screen at a time. */
internal enum class Move { Next, Previous, Page, PageBack, Down, Up }
internal class State(
    val load:(String)->String?={null},
    val save:(String,String)->Unit={_,_->},
    val haptic:()->Unit={},
) {
    private fun number(key:String,d:Int)=load(key)?.toIntOrNull()?:d
    val books=mutableStateListOf<Book>().apply { addAll(samples()) }
    /** Linked folders, as address to name. */
    val folders=mutableStateMapOf<String,String>()
    /** Milton runs on a computer, with a mouse, a keyboard and no vibration. */
    var computer=false
    /** On a computer: the open menu, the sidebar over a narrow window, and the collection being named ("" for a new one) or deleted. */
    var menu by mutableStateOf<Menu?>(null)
    var rail by mutableStateOf(false)
    var naming by mutableStateOf<String?>(null)
    var doomed=""
    /** Books as lines instead of covers. */
    var rows by mutableStateOf(load("rows")=="true")
    /** Where each panel's button is, and the pointer. */
    val anchors=mutableMapOf<Panel,androidx.compose.ui.geometry.Rect>()
    var pointer=androidx.compose.ui.geometry.Offset.Zero
    var pressed by mutableStateOf(false)
    /** Pixels for one step of the mouse wheel. */
    var wheel=48f
    val moves=kotlinx.coroutines.flow.MutableSharedFlow<Move>(0,2,kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
    var backUp:(()->Unit)?=null
    var version=""
    var restore:()->Unit={}
    /** A backup or restore in progress. */
    var busy by mutableStateOf("")
    var share:((String,String)->Unit)?=null
    var bytes by mutableLongStateOf(0L)
    var scanning by mutableStateOf(false)
    var scanInfo by mutableStateOf("")
    var addFolder:(()->Unit)?=null
    var scanFolder:()->Unit={}
    var unlink:(String)->Unit={}
    var removeBook:(Book)->Unit={}
    var hydrate:(Book,Boolean)->Unit={_,_->}
    var narrator:Narrator?=null
    var listening by mutableStateOf(false)
    var talk:Talk?=null
    /** Tells the platform what is being read, or null once listening ends. */
    var announce:(Now?)->Unit={}
    var speakFrom by mutableIntStateOf(0)
    var playing by mutableStateOf(false)
    var speakHint=""
    /** Where listening begins at [at]: the last sentence spoken there, or the top of the page. */
    fun spot(b:Book,at:Int):Int {
        if(b.pdf==null)return at
        val saved=item("speech:"+b.id).split(':')
        return if(saved.firstOrNull()==at.toString())saved.getOrNull(1)?.toIntOrNull()?:0 else 0
    }
    fun listen(at:Int=position,line:Int?=null,autoplay:Boolean=true,hint:String=""){
        val b=reader?:return
        speakHint=hint
        grab=null
        held=null
        clearSelection()
        panel=null
        jump(at)
        speakFrom=line?:spot(b,at)
        listening=true
        playing=autoplay
        chrome=true
    }
    fun endListening(){
        playing=false
        listening=false
        narrator?.stop()
    }
    fun pins(b:Book)=item("pins:"+b.id).lines().mapNotNull{
        val parts=it.split(':',limit=3)
        if(parts.size!=3)return@mapNotNull null
        val at=parts[0].toIntOrNull()?:return@mapNotNull null
        val start=parts[1].toIntOrNull()?:return@mapNotNull null
        if(at !in 0 until b.length || start<0)return@mapNotNull null
        Pin(at,start,parts[2])
    }
    fun pin(b:Book,at:Int,line:Int,label:String){
        val pins=pins(b)
        val kept=pins.filterNot{it.at==at&&it.start==line}
        val adding=kept.size==pins.size
        val next=if(adding)kept+Pin(at,line,label.take(90).replace(Regex("""\s+""")," ")) else kept
        put("pins:"+b.id,next.joinToString("\n"){"${it.at}:${it.start}:${it.label}"})
        message=if(adding)"Saved to Highlights & notes" else "Removed from Highlights & notes"
        tick()
    }
    var grab by mutableStateOf<Grab?>(null)
    var held by mutableStateOf<Quad?>(null)
    var found by mutableStateOf<Found?>(null)
    fun quads(b:Book)=item("quads:"+b.id).lines().mapNotNull{Quad.parse(it)}
    fun addQuad(b:Book,g:Grab):Quad {
        val new=Quad.parse(Quad(g.page,g.rects,g.words.replace(Regex("\\s+")," ").take(400)).toString())!!
        quads(b).firstOrNull{it.place==new.place}?.let{return it}
        // Insert in reading order. Lines already saved are kept exactly as they are.
        val lines=item("quads:"+b.id).lines().filter{it.isNotBlank()}
        val before=lines.indexOfFirst{line->Quad.parse(line)?.let{it.page>g.page||it.page==g.page&&(it.first(g.text)?:0)>g.lo}==true}
        put("quads:"+b.id,lines.toMutableList().apply{add(if(before<0)size else before,new.toString())}.joinToString("\n"))
        return new
    }
    private fun Quad.first(text:PageText)=rects.first().let{text.nearest(androidx.compose.ui.geometry.Offset(it.left,it.center.y))}

    /** The highlight whose note is open, and whether the keyboard should come up. */
    var noting by mutableStateOf<Mark?>(null)
    var typing=false
    fun mark(b:Book,p:Passage)=Mark(p.at,if(b.stub||b.pdf!=null)"" else tidy(b.text.substring(p.at,p.end)),"note${b.id}#${p.at}-${p.end}",passage=p)
    fun mark(b:Book,q:Quad)=Mark(q.page,q.label,"note${b.id}#${q.place}",quad=q)
    private fun tidy(s:String)=s.trim().replace(Regex("\\s+")," ")
    fun note(m:Mark)=item(m.key)
    fun putNote(m:Mark,text:String)=put(m.key,text.ifBlank{""})
    fun openNote(m:Mark,type:Boolean){noting=m;typing=type;panel=Panel.Note}
    /** A tap on a highlight opens its note, or offers to remove it when there is none. */
    fun touch(m:Mark){
        if(note(m).isNotBlank())openNote(m,false)
        else{
            selection=m.passage
            held=m.quad
            chrome=true
        }
    }
    /** Highlight exactly what is selected, or find the highlight that is already there. */
    fun highlight(b:Book):Mark? {
        selection?.let{p->
            if(p !in passages(b))put("ranges:"+b.id,(item("ranges:"+b.id).split(',').filter{it.isNotBlank()}+"${p.at}-${p.end}").joinToString(","))
            return mark(b,p)
        }
        grab?.let{return mark(b,addQuad(b,it))}
        return held?.let{mark(b,it)}
    }
    /** Removes a highlight and its note together. */
    fun unmark(b:Book,m:Mark){
        m.passage?.let{p->put("ranges:"+b.id,item("ranges:"+b.id).split(',').filter{it!="${p.at}-${p.end}"}.joinToString(","))}
        m.quad?.let{q->put("quads:"+b.id,item("quads:"+b.id).lines().filter{Quad.parse(it)?.place!=q.place}.joinToString("\n"))}
        put(m.key,"")
        tick()
    }
    /** Highlights, pins, bookmarks, and the page notes and paragraph highlights of earlier builds. */
    fun entries(b:Book):List<Entry> {
        val list=mutableListOf<Entry>()
        val fixed=b.pdf!=null||b.stub
        passages(b).forEach{val m=mark(b,it);list.add(Entry(it.at,it.at,m.words,"",note(m),m))}
        quads(b).forEachIndexed{i,q->
            val m=mark(b,q)
            list.add(Entry(q.page,b.pdf?.known(q.page)?.let{q.first(it)}?:i,q.label,"",note(m),m))
        }
        pins(b).forEach{list.add(Entry(it.at,if(b.pdf!=null)it.start%PageAnchor else it.at,it.label,"Listening",pin=it))}
        saved(b).forEach{at->
            val key=b.key(at)
            fun opening(max:Int)=if(fixed)"" else tidy(b.text.substring(at,(b.text.indexOf("\n\n",at).let{if(it<0)b.length else it}).coerceIn(at,minOf(b.length,at+max))))
            if(item("bookmark$key")=="1")list.add(Entry(at,-1,opening(90),"Bookmark",key="bookmark$key"))
            if(item("note$key").isNotBlank())list.add(Entry(at,-1,"","Page note",item("note$key"),key="note$key"))
            if(item("highlight$key")=="1")list.add(Entry(at,at,opening(400),"Paragraph",key="highlight$key"))
        }
        return list.sortedWith(compareBy({it.at},{it.sub}))
    }
    fun remove(b:Book,e:Entry){
        if(e.mark!=null)unmark(b,e.mark)
        else if(e.pin!=null)pin(b,e.pin.at,e.pin.start,e.pin.label)
        else{
            put(e.key,"")
            recordAnchor(e.at)
            tick()
        }
    }
    /** Where the reader was before a jump from Contents, search or the slider. */
    var origins by mutableStateOf<Int?>(null)
    fun leap(pos:Int,query:String=""){
        val before=position
        jump(pos,query=query)
        origins=if(position==before)null else before
    }
    /** Changes with every open or back, so slow work can tell it is out of date. */
    var visit=0
        private set
    var zoomStep by mutableIntStateOf(0)
    var lastFind=""
    private var words:Pair<String,MutableMap<Int,String>>?=null
    /** Plain text of pages already searched, kept for the current book only. */
    fun pageWords(b:Book)=words?.takeIf{it.first==b.id}?.second?:mutableMapOf<Int,String>().also{words=b.id to it}
    var tint by mutableStateOf(load("tint")=="true")
    var loadCover by mutableStateOf<(suspend (String)->ImageBitmap?)?>(null)
    /** Progress of a system back gesture, so the page can lean out before it leaves. */
    var leaving by mutableFloatStateOf(0f)
    val covers=Covers()
    var selected by mutableStateOf<Book?>(null)
    var recent by mutableStateOf(load("recent")?:"2701")
    var reader by mutableStateOf<Book?>(null)
    var panel by mutableStateOf<Panel?>(null)
    /** The button chosen in the dock: library, collections or settings. */
    var tab by mutableStateOf(0)
    val settings get()=tab==2
    var query by mutableStateOf("")
    var sort by mutableStateOf(0)
    /** The list that [Panel.Shelf] shows: "Favorites", "Highlights & notes" or a collection as "folder:name". */
    var filter by mutableStateOf("")
    /** The collection a book's menu was opened from, or empty. */
    var within by mutableStateOf("")
    var searching by mutableStateOf(false)
    /** Show a Markdown file as it was written. */
    fun source(b:Book)=b.raw.isNotEmpty()&&item("source:"+b.id)=="1"
    fun search(on:Boolean){searching=on;query="";if(on)tab=0}
    fun listed(b:Book)=when(filter){
        "Favorites"->item("favorite"+b.id)=="1"
        "Reading"->progress(b) in 1..99
        "Finished"->progress(b)==100
        "Highlights & notes"->hasMarks(b)
        else->item("shelf:"+filter.removePrefix("folder:")+":"+b.id)=="1"
    }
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
    private var chosen by mutableStateOf(number("theme",0))
    /** Follow Android's light or dark setting until a theme is picked. */
    var auto by mutableStateOf(load("auto")?.let{it=="true"}?:(chosen==0))
    var systemDark by mutableStateOf(false)
    var theme:Int
        get()=if(auto){if(systemDark)2 else 0} else chosen
        set(value){auto=false;chosen=value}
    var sans by mutableStateOf(load("sans")=="true")
    var reduce by mutableStateOf(load("reduce")=="true")
    var feedback by mutableStateOf(load("feedback")!="false")
    var batterySaver by mutableStateOf(false)
    var systemReduce by mutableStateOf(false)
    var zoom by mutableStateOf(1f)
    var continuous by mutableStateOf(load("continuous")=="true")
    var direction by mutableIntStateOf(1)
    var active by mutableStateOf(true)
    var define:(String)->Unit={message="No dictionary app found"}
    val coverBounds=mutableMapOf<String,androidx.compose.ui.geometry.Rect>()
    var origin:androidx.compose.ui.geometry.Rect?=null
    var selection by mutableStateOf<Passage?>(null)
    var resetSelection by mutableIntStateOf(0)
    var requestScroll by mutableIntStateOf(0)
    fun clearSelection(){selection=null;resetSelection++}
    fun passages(b:Book)=item("ranges:"+b.id).split(',').mapNotNull{entry->
        val at=entry.substringBefore('-').toIntOrNull()
        val end=entry.substringAfter('-').toIntOrNull()
        if(at!=null&&end!=null&&at>=0&&end in at+1..b.length)Passage(at,end) else null
    }
    val shelves get()=item("shelves").lines().filter{it.isNotBlank()}
    private fun shelfName(name:String)=name.trim().replace("\\s+".toRegex()," ").take(40)
    /** Take a collection away. Its books stay in the library. */
    fun dropShelf(label:String){
        put("shelves",(shelves-label).joinToString("\n"))
        books.forEach{if(item("shelf:$label:"+it.id).isNotEmpty())put("shelf:$label:"+it.id,"")}
        tick()
    }
    fun renameShelf(label:String,name:String):String {
        val next=shelfName(name)
        if(next.isEmpty()||next==label)return label
        val held=books.filter{item("shelf:$label:"+it.id)=="1"}
        // A name already in use joins the two.
        put("shelves",shelves.map{if(it==label)next else it}.distinct().joinToString("\n"))
        held.forEach{put("shelf:$label:"+it.id,"");put("shelf:$next:"+it.id,"1")}
        tick()
        return next
    }
    fun newShelf(name:String):String {
        val label=shelfName(name)
        if(label.isNotEmpty()&&label !in shelves)put("shelves",(shelves+label).joinToString("\n"))
        return label
    }
    fun addShelf(name:String,b:Book){
        val label=newShelf(name)
        if(label.isEmpty())return
        put("shelf:$label:"+b.id,"1")
        tick()
    }
    val history get()=item("history").split(',').filter{it.isNotEmpty()}
    fun recordTime(book:Book,elapsed:Int){
        if(elapsed>0)put("seconds:"+book.id,(seconds(book)+elapsed).toString())
    }
    fun seconds(book:Book)=item("seconds:"+book.id).toIntOrNull()?:0
    val motion get()=!reduce&&!systemReduce
    private val cache=mutableStateMapOf<String,String>()
    fun item(key:String)=cache[key]?:load(key).orEmpty()
    fun put(key:String,s:String){
        if(item(key)==s)return
        cache[key]=s
        save(key,s)
    }
    /** Read everything again, after a restore has changed what is saved. */
    fun reload(){
        cache.clear()
        size=number("size",20);spacing=number("spacing",3);margin=number("margin",24)
        chosen=number("theme",0)
        auto=load("auto")?.let{it=="true"}?:(chosen==0)
        sans=load("sans")=="true";reduce=load("reduce")=="true";tint=load("tint")=="true"
        continuous=load("continuous")=="true"
        recent=load("recent")?:"2701"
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
        if(b.stub){
            val value=item("pos:"+b.id).toIntOrNull()?:0
            val offset=if(b.kind in setOf("PDF","CBZ","CBR"))1 else 0
            return ((value+offset)*100L/b.length).toInt().coerceIn(1,100)
        }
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
        if(!fromScroll){requestScroll++;clearSelection();grab=null;held=null;found=null}
        position=pos.coerceIn(0,b.length-1)
        match=query
        if(!fromScroll)zoom=1f
        put("pos:"+b.id,position.toString())
        put("p"+b.id,page.toString())
        if(position==0)put("done:"+b.id,"")
    }
    fun open(b:Book,notes:Boolean=false) {
        visit++
        origins=null
        if(b.id!=reader?.id&&b.id!=recent)lastFind=""
        if(b.stub){panel=null;hydrate(b,notes);return}
        if(listening)endListening()
        panel=null
        if(settings)tab=0
        origin=coverBounds[b.id]
        put("history",(listOf(b.id)+(history-b.id)).take(500).joinToString(","))
        recent=b.id
        save("recent",recent)
        reader=b
        chrome=true
        jump(resume(b))
        direction=1
        if(notes)panel=Panel.Notes
    }
    fun hasMarks(b:Book):Boolean{
        if(item("quads:"+b.id).isNotEmpty()||item("pins:"+b.id).isNotEmpty()||item("ranges:"+b.id).isNotEmpty()||item("anchors:"+b.id).isNotEmpty())return true
        return (0 until b.count).any{annotated("${b.id}:$it")}
    }
    /** Places with a bookmark, or with a page note or paragraph highlight from earlier builds. */
    fun saved(b:Book):List<Int> {
        val legacy=(0 until b.count).asSequence().filter{n->annotated("${b.id}:$n")}.map{b.offset(it)}
        return (legacy+item("anchors:"+b.id).split(',').asSequence().mapNotNull{it.toIntOrNull()}
            .filter{it in 0 until b.length && annotated(b.key(it))}).distinct().sorted().toList()
    }
    /** Titles whose files have gone. Importing the same file brings back its notes. */
    var lost by mutableStateOf<List<String>>(emptyList())
    var audioBytes by mutableLongStateOf(0L)
    var clearAudio:()->Unit={}
    fun rtl(b:Book)=item("rtl:"+b.id).let{if(it.isEmpty())b.rtl else it=="1"}
    var browse:((String)->Unit)?=null
    var link by mutableStateOf<Link?>(null)
    /** The link under a finger that has just gone down. */
    var under:Link?=null
    /** The highlight or note marker under it. */
    var touched:Mark?=null
    fun follow(b:Book,l:Link){
        val words=b.text.substring(l.start,l.end).trim()
        // A short mark such as 12, [3] or * leads to a note. Show it without leaving the page.
        val mark=words.length<=6&&words.any{it.isDigit()||it in "*†‡§¶"}&&words.none{it.isLetter()}
        if(l.to<0||mark&&l.to>l.end){link=l;panel=Panel.Link}
        else leap(l.to)
    }
    fun noteAt(b:Book,at:Int):String {
        var end=at
        while(end<b.length){
            val stop=b.text.indexOf("\n\n",end).let{if(it<0)b.length else it}
            end=stop
            while(end<b.length&&b.text[end].isWhitespace())end++
            // A number alone on its line belongs to the paragraph after it.
            if(b.text.substring(at,stop).count{it.isLetter()}>2||end>=b.length||stop-at>1200)return b.text.substring(at,minOf(stop,at+1200)).trim()
        }
        return b.text.substring(at).trim()
    }
    /** Every note and highlight in one book, as Markdown. */
    fun written(b:Book)=buildString{
        append("# ${b.title}\n")
        if(b.writer.isNotBlank())append("${b.writer}\n")
        fun quote(at:Int,words:String,note:String=""){
            append("\n**${b.label(at)}**\n")
            if(words.isNotBlank())append("\n> ${words.trim().replace(Regex("\\s+")," ")}\n")
            if(note.isNotBlank())append("\n${note.trim()}\n")
        }
        val (pages,marks)=entries(b).partition{it.kind=="Bookmark"}
        marks.forEach{quote(it.at,it.words,it.note)}
        if(pages.isNotEmpty())append("\nBookmarks: "+pages.joinToString(", "){b.label(it.at)}+"\n")
    }
    fun recordAnchor(at:Int=position){
        val b=reader?:return
        if(b.offset(b.section(at))==at)return
        val key="anchors:"+b.id
        val positions=item(key).split(',').filter{it.isNotEmpty()}.toMutableSet()
        if(annotated(b.key(at)))positions.add(at.toString()) else positions.remove(at.toString())
        put(key,positions.joinToString(","))
    }
    fun back(){
        visit++
        when {
            menu!=null -> menu=null
            naming!=null -> naming=null
            rail -> rail=false
            panel==null&&(selection!=null||grab!=null||held!=null) -> {clearSelection();grab=null;held=null}
            panel!=null -> panel=null
            listening -> endListening()
            reader!=null -> reader=null
            searching -> search(false)
            else -> tab=0
        }
    }
    fun preferences(){
        mapOf("auto" to auto,"theme" to theme,"size" to size,"margin" to margin,"spacing" to spacing,
            "continuous" to continuous,"feedback" to feedback,"reduce" to reduce,"sans" to sans,"tint" to tint).forEach{(k,v)->save(k,v.toString())}
    }
    fun annotated(key:String)=item("note$key").isNotEmpty()||item("highlight$key")=="1"||item("bookmark$key")=="1"
}

/** Decoded cover thumbnails. Bounded, so a large shelf costs no more than a small one. */
internal class Covers(private val limit:Int=60){
    private val images=LinkedHashMap<String,ImageBitmap>()
    fun peek(id:String)=images[id]
    fun keep(id:String,image:ImageBitmap){
        images.remove(id)
        while(images.size>=limit)images.remove(images.keys.first())
        images[id]=image
    }
    fun drop(id:String){images.remove(id)}
}

internal suspend fun Pdf.warm(index:Int){
    if(index !in 0 until count || cached(index,baseWidth)!=null)return
    try { render(index,baseWidth) }
    catch(e:kotlinx.coroutines.CancellationException){throw e}
    catch(_:Exception){ /* Let the visible page report any failure on demand. */ }
}

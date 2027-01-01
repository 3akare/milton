@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package milton

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.geometry.Offset
import java.io.File
import java.util.zip.ZipFile
import app.readmilton.study.readBounded
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull

import androidx.compose.runtime.remember
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import org.jetbrains.compose.resources.Font
import milton.assets.*
import app.readmilton.study.edition

private fun checkPool()=kotlinx.coroutines.runBlocking {
    val pool=PagePool(2L*32*32*4)
    val a=PageKey("one.pdf",1,32)
    val b=a.copy(index=2)
    val c=a.copy(file="two.pdf")
    val image=androidx.compose.ui.graphics.ImageBitmap(32,32)
    val renders=java.util.concurrent.atomic.AtomicInteger()
    val requests=List(12){
        async { pool.load(a){renders.incrementAndGet();image} }
    }
    requests.forEach{check(it.await()===image)}
    check(renders.get()==1)
    pool.load(b){image}
    check(pool.peek(a)===image)
    pool.load(c){image}
    check(pool.peek(b)==null && pool.peek(a)===image && pool.peek(c)===image)
    val zoom=a.copy(width=90)
    pool.load(zoom){androidx.compose.ui.graphics.ImageBitmap(90,90)}
    check(pool.peek(zoom)==null && pool.peek(a)===image)
    pool.clear()
    check(pool.peek(a)==null && pool.peek(c)==null)
    val entered=kotlinx.coroutines.CompletableDeferred<Unit>()
    val latch=java.util.concurrent.CountDownLatch(1)
    val slow=async {pool.load(a){entered.complete(Unit);latch.await();image}}
    entered.await()
    val canceled=async(start=kotlinx.coroutines.CoroutineStart.UNDISPATCHED){
        pool.load(b){error("Canceled render was executed")}
    }
    canceled.cancel()
    pool.clear()
    latch.countDown()
    slow.await()
    canceled.join()
    check(pool.peek(a)==null)
    println("12 requests shared one decode. Eviction, size limits, cancellation and cache trim passed")
}

private fun checkAnchors(){
    val storage=mutableMapOf("p2701" to "2","bookmark2701:2" to "1","note2701:2" to "old note")
    fun fresh()=State(load={storage[it]},save={key,value->storage[key]=value})
    val s=fresh()
    val b=s.books.first()
    val old=b.offset(2)
    s.open(b)
    check(s.page==2 && s.position==old && s.saved(b)==listOf(old))
    check(s.item("note"+b.key(s.position))=="old note")
    val precise=old+33
    s.jump(precise)
    s.toggle("bookmark"+b.key(precise))
    s.recordAnchor()
    val restored=fresh()
    restored.open(restored.books.first())
    check(restored.position==precise && restored.saved(b)==listOf(old,precise))
    restored.toggle("bookmark"+b.key(precise))
    restored.recordAnchor()
    check(restored.saved(b)==listOf(old))
    restored.addShelf("Weekend",b)
    restored.recordTime(b,79)
    restored.continuous=true
    restored.preferences()
    restored.selection=Passage(3,28)
    restored.highlight(b)
    val next=fresh()
    check(next.shelves==listOf("Weekend") && next.item("shelf:Weekend:"+b.id)=="1")
    check(next.continuous && next.seconds(b)==79 && next.history.first()==b.id)
    check(next.passages(b)==listOf(Passage(3,28)) && next.entries(b).first{it.at==3}.words==b.text.substring(3,28).trim())
    println("Collection membership, reading history, scrolling preference and highlights persisted")
    println("Legacy locations and precise bookmarks survived a restart")
}

private fun checkFlow(book:Book,measurer:TextMeasurer,font:FontFamily){
    val source=book.text.filterNot{it.isWhitespace()}
    for((width,size) in listOf(390 to 24,515 to 20,820 to 16)){
        val style=TextStyle(fontFamily=font,fontSize=size.sp,lineHeight=(size*1.5f).sp)
        val layout=Layout(book,measurer,style,font,width,960,640)
        val read=StringBuilder()
        var pos=0
        var count=0
        while(pos<book.length){
            val leaf=layout.page(pos)
            check(leaf.next in (pos+1)..book.length)
            val measured=measurer.measure(leaf.content,style,constraints=Constraints(maxWidth=width))
            check(measured.size.height<=960){"Overflow on page $count at width $width, height ${measured.size.height}"}
            val content=leaf.content.text.drop(leaf.prefix)
            check(content.isNotBlank())
            read.append(content)
            count++
            pos=leaf.next
        }
        check(read.toString().filterNot{it.isWhitespace()}==source)
        val blocks=layout.blocks
        for(at in blocks.drop(1))check(at in layout.openings||book.text.substring(0,at).takeLastWhile{it.isWhitespace()}.count{it=='\n'}>1||at-blocks.last{it<at}>6000){
            "The long column breaks inside a paragraph: “${book.text.substring((at-30).coerceAtLeast(0),at)}|${book.text.substring(at).take(20)}”"}
        val continuous=blocks.mapIndexed{i,at->
            val part=layout.block(at,blocks.getOrNull(i+1)?:book.length)
            part.content.text.drop(part.prefix)
        }.joinToString("").filterNot{it.isWhitespace()}
        check(continuous==source)
        val first=layout.page(0)
        check(layout.previous(first.next)==0)
        repeat(100){check(layout.page(0)===first)}
        println("$count pages at $width px and $size sp without skipped or duplicated text")
    }
}

/** Runs the interface on the thread that draws it, as Android does. A timer that resumed
 * elsewhere could change state in the middle of a frame, or leave a check waiting forever. */
internal class OneThread:CoroutineDispatcher(){
    private val queue=java.util.concurrent.LinkedBlockingQueue<Runnable>()
    override fun dispatch(context:kotlin.coroutines.CoroutineContext,block:Runnable){queue.add(block)}
    /** Run what is ready, and wait up to [patience] ms for more. */
    fun pump(patience:Long=0){
        while(true)(if(patience>0)queue.poll(patience,java.util.concurrent.TimeUnit.MILLISECONDS) else queue.poll())?.run()?:return
    }
}

/** A PDF of plain page texts. "!" cannot be read. [gate] may hold a page back. */
private fun pages(vararg text:String,gate:suspend (Int)->Unit={}):Pdf=object:Pdf{
    override val count=text.size
    override suspend fun render(index:Int,width:Int)=ImageBitmap(100,140)
    override suspend fun extract(index:Int):String{gate(index);check(text[index]!="!");return text[index]}
}

/** Renders the shared screen with a controlled frame clock and simulated taps. */
fun main(){
    if(System.getenv("MILTON_LAYOUT_REVIEW")=="1"){
        reviewLayouts()
        return
    }
    if(System.getenv("MILTON_DEMO")=="1"){
        recordDemo()
        return
    }
    val out=File("build/review").apply{mkdirs()}
    // MILTON_PART=screens or =parts runs one half, to work on it faster.
    val part=System.getenv("MILTON_PART").orEmpty()
    if(part=="eyes"){checkEyes();return}
    if(part!="screens"){
    checkPool()
    checkAnchors()
    checkMarks()
    checkPages()
    checkSpoken()
    checkFormats()
    checkBackup()
    checkDocuments()
    checkMoreDocuments()
    checkComics()
    checkScale()
    checkTurns()
    checkPlay()
    checkTakes()
    }
    if(part=="parts")return
    val s=State()
    val cueTest="Dr. Milton walked. Then came rain! "+"unbroken".repeat(40)
    val pieces=cues(cueTest)
    check(pieces.first().words=="Dr. Milton walked." && pieces[1].words=="Then came rain!")
    check(pieces.all{cueTest.startsWith(it.words,it.at)&&it.words.length<=Longest})
    // Slower than speech, a head start covers the next minute. It never asks for more than that.
    check(headStart(2f)==450&&headStart(1f) in 100..120&&headStart(50f)<900)
    // A long first sentence can start with its first clause.
    val long="When she opened the letter, the room was already dark, and the rain had not stopped since morning."
    check(opening(long).let{it.size==2&&it.joinToString(" ")==long})
    val storage=mutableMapOf<String,String>()
    val before=State({storage[it]},{key,value->storage[key]=value})
    val volume=before.books.first()
    before.pin(volume,32,32,"Saved: passage")
    val restored=State({storage[it]})
    check(restored.pins(volume).single()==Pin(32,32,"Saved: passage"))
    check(restored.hasMarks(volume))
    val audio=object:Narrator{
        var playing=false
        var speed=1f
        var finish:()->Unit={}
        var passage=""
        var ahead=emptyList<String>()
        var early=emptyList<String>()
        var takes=0
        override fun early(takes:List<Take>,part:Int){early=takes.flatMap{it.parts}.drop(part)}
        // Says one sentence at a time, as a listener hears it, whatever is recorded together.
        override fun prepare(take:Take,part:Int,upcoming:List<Take>,ready:()->Unit,reached:(Int)->Unit,ended:()->Unit,failed:()->Unit){
            takes++
            val call=takes
            val later=upcoming.flatMap{it.parts}
            fun say(n:Int){
                passage=take.parts[n]
                ahead=take.parts.drop(n+1)+later
                finish={if(n<take.parts.lastIndex){say(n+1);reached(n+1)} else if(call==takes)ended()}
            }
            say(part)
            ready()
        }
        override fun ahead(upcoming:List<Take>){ahead=ahead+upcoming.flatMap{it.parts}.filter{it !in ahead}}
        override fun transport(playing:Boolean,speed:Float){this.playing=playing;this.speed=speed}
        override fun stop(){playing=false}
    }
    s.narrator=audio
    val epub=System.getenv("MILTON_TEST_EPUB")?.let{path->
        val e=edition(File(path))
        Book("test.epub",e.title,e.author,0,e.title,splitPages(e.source.text),source=e.source)
    }
    val density=1.5f
    val turns=OneThread()
    val scene=ImageComposeScene(588,1266,density=Density(density), coroutineContext=turns) {
        val measurer=rememberTextMeasurer()
        val type=FontFamily(Font(Res.font.novel))
        remember(measurer){
            checkFlow(s.books.first(),measurer,type)
            checkKept(measurer,type)
            if(epub!=null){
                check(epub.source!!.chapters.isNotEmpty())
                val start=epub.source.chapters.firstOrNull{it.title.startsWith("CHAPTER I")}?.start?:0
                val page=Layout(epub,measurer,TextStyle(fontFamily=type,fontSize=20.sp,lineHeight=30.sp),type,515,960).page(start)
                check(page.content.spanStyles.isNotEmpty())
                check(page.content.text.isNotBlank() && page.next>start)
            }
            true
        }
        Milton(s){}
    }
    var clock=0L
    var index=0
    val movie=System.getenv("MILTON_REEL")=="1"
    val fps=if(movie)60 else 24
    fun ticks(at24:Int)=(at24*fps+12)/24
    fun frame(save:Boolean=true){
        clock+=1000000000L/fps
        turns.pump()
        scene.render(clock).use{ img->
            if(movie&&save)img.encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG,97)!!.use{
                File(out,"f${index++}.jpg").writeBytes(it.bytes)
            }
        }
    }
    fun hold(name:String,frames:Int=15){
        if(!movie)repeat(3){clock+=180000000;frame(false);turns.pump(25)}
        scene.render(clock).use{img->img.encodeToData()!!.use{File(out,"$name.png").writeBytes(it.bytes)}}
        println("$name  panel=${s.panel} page=${s.page} theme=${s.theme} chrome=${s.chrome}")
        if(movie)scene.render(clock).use{img->
            img.encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG,97)!!.use{jpeg->
                val data=jpeg.bytes
                repeat(ticks(frames)){ File(out,"f${index++}.jpg").writeBytes(data) }
            }
        }
    }
    fun tap(x:Int,y:Int,settle:Int=12,quick:Boolean=false){
        fun touch(type:PointerEventType){
            scene.sendPointerEvent(type,Offset(x*density,y*density),type=PointerType.Touch,timeMillis=clock/1000000)
        }
        touch(PointerEventType.Press)
        // Encode time is wall time for long-press detection. Never encode while holding the page.
        if (!quick) repeat(if(movie)ticks(3) else 1){frame()}
        touch(PointerEventType.Release)
        repeat(if(movie)ticks(settle) else 2){frame()}
    }
    fun drag(x:Int,y:Int,toX:Int,toY:Int){
        fun point(t:PointerEventType,a:Int,b:Int){
            scene.sendPointerEvent(t,Offset(a*density,b*density),type=PointerType.Touch,timeMillis=clock/1000000)
        }
        point(PointerEventType.Press,x,y)
        repeat(10){i->
            point(PointerEventType.Move,x+(toX-x)*(i+1)/10,y+(toY-y)*(i+1)/10)
            frame()
        }
        repeat(4){frame()}
        point(PointerEventType.Release,toX,toY)
        repeat(if(movie)22 else 2){frame()}
    }
    try{
        repeat(4){frame(false)}
        hold("library",23)
        tap(196,798)
        hold("collections",8)
        check(s.tab==1)
        // One can begin without a book in it.
        tap(361,247)
        check(s.naming==""){"The plus beside My collections has moved"}
        s.naming="Papers"
        hold("naming",8)
        tap(346,301)
        check(s.shelves==listOf("Papers")&&s.naming==null)
        s.dropShelf("Papers")
        // A collection opens in place. A book can leave it from its own menu, and the collection can go.
        s.addShelf("Weekend",s.books[2])
        s.addShelf("Weekend",s.books[3])
        s.filter="folder:Weekend"
        s.panel=Panel.Shelf
        hold("collection")
        check(s.books.count(s::listed)==2)
        s.selected=s.books[2];s.within="Weekend"
        s.panel=Panel.Options
        hold("collectionBook")
        s.panel=Panel.Shelf
        check(s.renameShelf("Weekend","  Holiday  ")=="Holiday"&&s.shelves==listOf("Holiday"))
        s.filter="folder:Holiday"
        check(s.books.count(s::listed)==2)
        s.dropShelf("Holiday")
        check(s.shelves.isEmpty()&&s.books.none(s::listed)&&s.books.size>4)
        s.panel=null
        hold("collectionGone")
        tap(86,798)
        hold("return",8)
        check(s.tab==0)
        // Search opens above the covers it filters, and Back puts the shelf as it was.
        tap(300,51)
        check(s.searching)
        s.query="carroll"
        hold("search",7)
        s.back()
        hold("searchClosed",8)
        check(!s.searching&&s.query.isEmpty()&&s.tab==0)
        tap(165,566)
        hold("options",8)
        check(s.panel==Panel.Options)
        drag(196,582,196,631)
        hold("shortPull",6)
        check(s.panel==Panel.Options)
        drag(196,582,196,750)
        hold("dismissed",6)
        check(s.panel==null)
        tap(150,145)
        check(s.reader?.id=="2701")
        hold("firstOpen",10)
        tap(40,34)
        hold("firstClose",9)
        check(s.reader==null)
        tap(78,382,quick=true)
        hold("secondOpen",12)
        check(s.reader?.id=="64317")
        tap(40,34)
        hold("secondClose",9)
        check(s.reader==null)
        tap(78,382,quick=true)
        check(s.reader?.id=="2701")
        hold("reader",18)
        drag(300,326,72,326)
        hold("swipeNext",6)
        check(s.position>0)
        drag(80,326,313,326)
        hold("swipeBack",6)
        check(s.position==0)
        for(i in 1..100){if(audio.early.isNotEmpty())break;clock+=180000000;frame(false);turns.pump(50)}
        val early=audio.early
        tap(301,34)
        hold("listening",10)
        check(s.listening)
        repeat(8){frame(false)}
        // A few minutes go to the voice, never the whole book.
        check(audio.ahead.size>1&&audio.ahead.sumOf{it.length}<=Talk.Ahead+Longest)
        check(audio.playing&&audio.passage.isNotBlank())
        // What was made while the book was only open is what Play asks for.
        check(early.size>1&&early==(listOf(audio.passage)+audio.ahead).take(early.size)){"$early, not ${audio.passage}"}
        tap(196,798)
        hold("paused",7)
        check(!audio.playing)
        tap(308,798)
        hold("speed",5)
        check(audio.speed==1.5f)
        if(!movie){
            tap(308,798)
            hold("twice")
            check(audio.speed==2f&&!audio.playing)
            tap(84,262,quick=true)
            hold("seek")
            check(s.position>0&&audio.playing)
            tap(140,798)
            hold("previousSentence")
            check(s.position==0)
        }
        tap(252,798)
        hold("nextSentence",8)
        check(audio.playing&&s.position>0)
        val previous=s.position
        audio.finish()
        hold("follow",7)
        check(s.position>previous)
        tap(350,34)
        hold("pin",6)
        check(s.pins(s.reader!!).isNotEmpty())
        tap(40,34)
        hold("unlisten",5)
        check(!audio.playing&&!s.listening)
        s.jump(0)
        s.message=""
        hold("restart",5)
        tap(350,34)
        check(s.item("bookmark2701:0")=="1")
        hold("bookmark",9)
        tap(220,805)
        check(s.panel==Panel.Appearance)
        hold("settings",18)
        tap(195,626)
        hold("type",8)
        check(s.sans)
        tap(300,624)
        tap(149,389)
        hold("paper",10)
        check(s.theme==1)
        tap(320,387)
        hold("nightSettings",10)
        check(s.theme==3)
        tap(40,170)
        hold("night",15)
        check(s.panel==null)
        tap(353,741)
        hold("turn",11)
        check(s.position>0)
        if(!movie){
            // The arrows, the swipe and the slider all turn pages.
            tap(39,741)
            hold("arrowBack")
            check(s.position==0)
            drag(300,326,72,326)
            hold("swipeAhead")
            check(s.position>0)
        }
        if(!movie){
            // Three flicks, each starting before the last one has settled.
            s.size=34
            hold("flickSize")
            s.jump(0)
            hold("flickStart")
            val start=s.turns.size
            repeat(3){
                fun flick(t:PointerEventType,x:Int){
                    scene.sendPointerEvent(t,Offset(x*density,400*density),type=PointerType.Touch,timeMillis=clock/1000000)
                }
                flick(PointerEventType.Press,320)
                for(x in listOf(280,220,150)){clock+=16000000;flick(PointerEventType.Move,x);scene.render(clock).close()}
                flick(PointerEventType.Release,150)
                clock+=16000000;scene.render(clock).close()
            }
            hold("flicks")
            check(s.turns.size==start+3){"Quick swipes turned ${s.turns.size-start} of 3 pages at ${s.position} of ${s.reader?.length}"}
            repeat(3){drag(80,326,313,326);hold("unflick")}
            // A quick swipe on a busy phone: 90 ms of touch, handled over most of a second.
            run{
                val before=s.turns.size
                val began=clock/1000000
                fun late(t:PointerEventType,x:Int,ms:Long)=scene.sendPointerEvent(t,Offset(x*density,400*density),type=PointerType.Touch,timeMillis=began+ms)
                late(PointerEventType.Press,320,0)
                clock+=300000000;frame(false)
                late(PointerEventType.Move,190,80)
                clock+=300000000;frame(false)
                late(PointerEventType.Release,190,90)
                hold("lateSwipe")
                check(s.turns.size==before+1){"A swipe that was handled late did not turn the page"}
                drag(80,326,313,326)
                hold("lateBack")
            }
            check(s.turns.size==start)
            // A short nudge returns, and the start of the book resists.
            val rest=s.position
            drag(200,326,160,326)
            hold("nudge")
            check(s.position==rest)
            s.size=20
            hold("normalSize")
            drag(300,326,72,326)
            hold("ahead")
        }
        tap(182,350,quick=true)
        hold("quiet",25)
        check(!s.chrome)
        if(!movie){
            val pos=s.position
            s.size=28
            hold("large")
            check(s.position==pos)
            s.size=20
            s.theme=0
            s.back()
            hold("resumed")
            tap(150,145)
            hold("reopened")
            check(s.reader?.id=="2701" && s.position==pos)
            // Reverse a close while the outgoing reader is still on screen.
            s.back()
            frame(false)
            s.open(s.books[1])
            hold("interrupted")
            check(s.reader?.id=="64317" && s.position==0)
            s.back()
            hold("switched")
            s.addFolder={}
            s.backUp={}
            s.folders["a"]="Books"
            s.folders["b"]="Papers/2026"
            s.version="0.9"
            s.tab=0
            hold("shelf")
            tap(306,798)
            check(s.settings)
            s.scanInfo="2 couldn’t be opened"
            hold("settings")
            repeat(8){drag(196,700,196,120)}
            hold("settingsEnd")
            s.back()
            check(s.tab==0)
            hold("settingsClosed")
            s.filter="Favorites";s.panel=Panel.Shelf
            hold("history")
            checkTouch(s,scene,density,{clock},{frame(false)},{hold(it)})
            s.open(s.books.first())
            s.jump(0)
            s.selection=Passage(0,36)
            s.highlight(s.books.first())
            s.clearSelection()
            hold("highlight")
            s.put("note"+s.books.first().key(0),"A thought")
            s.written(s.books.first()).let{check("> "+s.books.first().text.take(36).trim().replace(Regex("\\s+")," ") in it&&"A thought" in it){it}}
            s.continuous=true
            hold("scroll")
            s.continuous=false
            s.back()
            hold("back")
            val pdf=object:Pdf{
                override val count=4
                override suspend fun render(index:Int,width:Int)=ImageBitmap(100,140)
            }
            val spokenPdf=pages("This is page one. Last sentence.","Read this page.","")
            val speaking=Book("spoken.pdf","Audio PDF","Test",0,"",emptyList(),spokenPdf)
            s.books.add(speaking)
            s.open(speaking)
            s.listen()
            hold("listenPdf")
            check(audio.playing&&audio.passage=="This is page one.")
            audio.finish()
            hold("pdfSecond")
            check(audio.passage=="Last sentence.")
            tap(350,34)
            hold("pdfPin")
            val pin=s.pins(speaking).single()
            check(pin.at==0&&pin.start==18)
            audio.finish()
            hold("pdfFollow")
            check(s.position==1&&audio.passage=="Read this page.")
            audio.finish()
            hold("scan")
            // The last page is a scan. The paper ends with the last words it has.
            check(!s.playing&&s.position==1&&s.talk!!.error.isEmpty())
            s.endListening()
            hold("endSpeech")
            s.listen(0,0)
            hold("napStart")
            tap(84,798)
            hold("napMenu")
            check(s.panel==Panel.Sleep)
            s.panel=null
            s.talk!!.sleep(4)
            hold("nap")
            check(s.talk!!.napLabel=="Page")
            audio.finish()
            check(s.playing&&audio.passage=="Last sentence.")
            audio.finish()
            hold("napDone")
            check(!s.playing&&!audio.playing&&s.position==1&&audio.passage=="Read this page."&&s.talk!!.nap==0)
            s.talk!!.play(true)
            hold("napWoke")
            check(audio.playing)
            s.talk!!.previous()
            check(s.position==0&&audio.passage=="Last sentence."&&audio.playing)
            s.endListening()
            hold("napEnd")
            s.listen(pin.at,pin.start,false)
            hold("savedPdf")
            check(!audio.playing&&audio.passage=="Last sentence.")
            s.endListening()
            s.back()
            hold("bookClosed")
            s.books.remove(speaking)
            println("Speed, transcript seek, PDF page advance, scan and passage return passed")
            fun listenTo(at:Int,pdf:Pdf,line:Int?=null):Talk {
                if(s.reader!=null){s.endListening();s.back();hold("shelf")}
                s.books.removeAll{it.id=="long.pdf"}
                s.put("speech:long.pdf","")
                val b=Book("long.pdf","Whole document","Test",0,"",emptyList(),pdf)
                s.books.add(b)
                s.open(b)
                s.jump(at)
                val next=if(line==null)kotlinx.coroutines.runBlocking{withTimeoutOrNull(300){beginning(s,b,at).let{(takes,part)->takes.flatMap{it.parts}.drop(part)}}} else null
                s.listen(at,line)
                hold("whole")
                // What was made ready while the book was only open is what is spoken.
                if(!next.isNullOrEmpty())check(next.take(6)==(listOf(audio.passage)+audio.ahead).take(minOf(6,next.size))){"$next, not ${audio.passage}"}
                return s.talk!!
            }
            /** The pixels between two heights in dp. */
            fun screen(from:Int=0,to:Int=844)=scene.render(clock).use{img->img.encodeToData()!!.use{it.bytes}}.let{
                javax.imageio.ImageIO.read(it.inputStream())}.let{it.getRGB(0,(from*density).toInt(),it.width,((to-from)*density).toInt(),null,0,it.width)}
            // Page 3 ends inside a sentence, page 6 is a blank plate and page 7 cannot be read.
            var t=listenTo(1,pages("This is line one. This is line two.","This is line three. This is line four.","This is line five. We recorded","the time to the first match. This is line six.","This is line seven.","","!","This is line eight.","This is line nine. This is line ten."))
            check(t.list.map{it.page}.distinct()==listOf(0,1,2,3,4,7,8)){t.list}
            check(t.list.single{"recorded" in it.words}.let{it.words=="We recorded the time to the first match."&&it.page==2}&&t.list.none{it.words.startsWith("the time")})
            check(audio.passage=="This is line three."&&"This is line seven." in audio.ahead&&"This is line ten." in audio.ahead){audio.ahead}
            repeat(3){audio.finish()}
            check(audio.passage.startsWith("We recorded")&&s.position==2&&s.item("speech:long.pdf")=="2:19")
            audio.finish()
            check(audio.passage=="This is line six."&&s.position==3)
            repeat(2){audio.finish()}
            check(audio.passage=="This is line eight."&&s.position==7&&s.playing)
            t.previous()
            check(audio.passage=="This is line seven."&&s.position==4)
            repeat(20){t.previous()}
            check(audio.passage=="This is line one."&&s.position==0&&s.playing)
            repeat(20){audio.finish()}
            check(audio.passage=="This is line ten."&&s.position==8&&!s.playing)
            // A place saved in the second half of a shared sentence opens the whole sentence.
            t=listenTo(2,pages("This is line one.","This is line five. We recorded","the time to the first match. This is line six."),4)
            check(t.current!!.words.startsWith("We recorded")&&s.position==1)
            // Starting in the middle of a document waits for no other page, and pages above slide in unseen.
            val gate=kotlinx.coroutines.CompletableDeferred<Unit>()
            val body=(1..8).joinToString(" "){"Sentence number $it fills some of this page with words."}
            t=listenTo(2,pages(body,body,"We can start here. Then we can stop.",body,gate={if(it!=2)gate.await()}))
            check(audio.passage=="We can start here."&&t.list.size==2)
            audio.finish()
            audio.finish()
            check(s.playing&&audio.passage=="Then we can stop.")
            // A pause while the next page is still being read must hold.
            t.play(false)
            hold("waiting")
            t.previous()
            t.play(false)
            hold("beforeAbove")
            val still=screen(110,230)
            gate.complete(Unit)
            hold("afterAbove")
            check(t.list.size==26&&t.above==16&&audio.passage=="We can start here."&&!audio.playing&&!s.playing){"${t.list.size} ${t.above} ${audio.passage} ${audio.playing} ${s.playing}"}
            check(screen(110,230).contentEquals(still)){"Pages arriving above moved the transcript"}
            // Looking around is not undone by the next sentence.
            t.play(true)
            repeat(3){drag(196,250,196,640)}
            hold("lookingAround")
            val around=screen()
            audio.finish()
            hold("stillAround")
            check(audio.passage=="Then we can stop."&&screen().contentEquals(around)){"The transcript moved under the reader"}
            // The same pause when the voice, not the reader, is waiting.
            val late=kotlinx.coroutines.CompletableDeferred<Unit>()
            t=listenTo(0,pages("There is only this.","Then comes later on.",gate={if(it==1)late.await()}))
            audio.finish()
            t.play(false)
            late.complete(Unit)
            hold("pausedBetween")
            check(t.current!!.words=="Then comes later on."&&s.position==1&&!s.playing&&!audio.playing)
            t.play(true)
            hold("resumedBetween")
            check(audio.playing)
            // Five hundred pages stay a window around the voice.
            t=listenTo(250,pages(*Array(500){"Page $it begins. $body It ends."}))
            fun settled()=repeat(12){hold("window")}
            settled()
            check(t.span.first<=242&&t.span.last>=258&&t.span.count()<30){t.span}
            t.look(266..268)
            settled()
            check(t.span.last==276&&t.current!!.page==250){t.span}
            repeat(9){t.seek(t.list.lastIndex);settled()}
            check(s.position>310&&t.span.first>=s.position-41&&t.span.count()<=81&&t.list.size<=81*10){t.span}
            check(t.list.map{it.page}.distinct()==t.span.toList()&&t.list[t.index]===t.current)
            // Only a document with no words at all says so.
            t=listenTo(1,pages("","",""))
            hold("nothing")
            check(t.list.isEmpty()&&"No words" in t.error&&!s.playing)
            t=listenTo(2,pages("These are words.","",""))
            check(t.current!!.words=="These are words."&&t.error.isEmpty())
            s.endListening()
            s.back()
            hold("wholeClosed")
            s.books.removeAll{it.id=="long.pdf"}
            println("Whole document listed, page breaks crossed both ways, blank and damaged pages passed over, long documents bounded")
            val fixed=Book("test.pdf","Fixed page","Test",0,"",emptyList(),pdf)
            s.books.add(fixed)
            s.open(fixed)
            hold("fixed")
            fun pointer(type:PointerEventType,x:Int,y:Int){
                scene.sendPointerEvent(type,Offset(x*density,y*density),type=PointerType.Touch,timeMillis=clock/1000000)
                clock+=52000000
            }
            repeat(2){
                pointer(PointerEventType.Press,170,300)
                pointer(PointerEventType.Release,170,300)
            }
            hold("zoom")
            check(s.zoom>1f)
            s.jump(1)
            s.message=""
            hold("zoomReset")
            check(s.zoom==1f)
            checkZoom(s,scene,density,{clock},{frame(false)},{hold(it)})
            // Manga turns the other way, and so do the swipe and both arrows.
            s.put("rtl:"+fixed.id,"1")
            s.jump(1)
            hold("rtl")
            tap(39,741)
            hold("rtlLeft")
            check(s.position==2)
            tap(353,741)
            hold("rtlRight")
            check(s.position==1)
            drag(72,326,300,326)
            hold("rtlSwipe")
            check(s.position==2)
            s.put("rtl:"+fixed.id,"")
            val words="Plain words come first.\n\nThen a mark[1] here.\n\n[1] The note itself."
            val noted=Book("noted.epub","Noted","Test",0,"",splitPages(words),source=TextSource(words,links=listOf(Link(words.indexOf("[1]"),words.indexOf("[1]")+3,words.lastIndexOf("[1]")))))
            s.books.add(noted)
            s.open(noted)
            hold("linkPage")
            tap(148,146)
            hold("linkNote")
            check(s.panel==Panel.Link){"No tap reached the link"}
            s.panel=null
            hold("linkClosed")
            s.back()
            s.books.remove(noted)
            hold("linkDone")
            s.open(fixed)
            hold("fixedAgain")
            s.jump(1)
            s.continuous=true
            hold("fixedScroll")
            check(s.zoom==1f && s.position==1)
            s.continuous=false
            hold("beforeDrag")
            pointer(PointerEventType.Press,188,34)
            pointer(PointerEventType.Move,188,150)
            frame(false)
            pointer(PointerEventType.Release,188,169)
            hold("afterDrag")
            check(s.reader==null)
            s.books.remove(fixed)
            println("Double tap, continuous fixed pages and drag to close passed")
            System.getenv("MILTON_ART_EPUB")?.let{path->
                val file=File(path)
                val e=edition(file)
                val pic=e.source.pictures.first{it.at>e.source.text.length/5}
                val illustrated=Book("illustrated.epub",e.title,e.author,0,e.title,splitPages(e.source.text),source=e.source,
                    illustrate={src->ZipFile(file).use{org.jetbrains.skia.Image.makeFromEncoded(it.readBounded(src)).toComposeImageBitmap()}})
                s.books.add(illustrated)
                s.open(illustrated)
                s.jump(pic.at)
                hold("illustration")
                s.back()
                hold("afterArt")
            }
            if(epub!=null){
                s.books.add(0,epub)
                s.open(epub)
                val chapters=epub.source!!.chapters
                s.jump(chapters.firstOrNull{it.title.startsWith("CHAPTER I")}?.start?:chapters.first().start)
                hold("epub")
                s.panel=Panel.Contents
                hold("chapters")
            }
        }
    }finally{scene.close()}
}

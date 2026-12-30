package milton

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import milton.assets.*

internal data class Pin(val at:Int,val start:Int,val label:String)
/** One spoken line. [at] is its place in the book's text or in the text of PDF page [page]. */
internal data class Cue(val at:Int,val words:String,val say:String=words,val page:Int=0){
    /** The same for a line however much of the document is loaded, so the list can hold its place. */
    val key get()=page.toLong() shl 32 or at.toLong()
}
internal interface Narrator {
    /** What the voice is doing before sound is ready. */
    val status:String get()=""
    /** Speech takes longer to make than to play. */
    val slow:Boolean get()=false
    /** Load [text] now, then make [upcoming] in order while it plays. */
    fun prepare(text:String,upcoming:List<String>,voice:Int,ready:()->Unit,ended:()->Unit,failed:()->Unit)
    /** Make [upcoming] without touching what is playing. */
    fun ahead(upcoming:List<String>,voice:Int){}
    fun transport(playing:Boolean,speed:Float)
    fun stop()
    /** Heart and George are a separate file. True once it is on this phone. */
    val natural:Boolean get()=false
    /** Progress or a problem while adding that file. */
    val adding:String get()=""
    val addNatural:(()->Unit)? get()=null
    fun removeNatural(){}
}
/** Where the natural voices are published. Milton itself never connects. The browser does. */
internal const val VoiceFile="https://github.com/3akare/milton/releases/download/voices-1/Milton-voices-1.zip"

private val shortForms=setOf("Mr.","Mrs.","Ms.","Dr.","Prof.","St.","Fig.","Figs.","Eq.","Eqs.","Sec.","Ref.","Refs.","No.","Vol.",
    "pp.","vs.","cf.","e.g.","i.e.","al.","approx.","ca.")
private val captions=setOf("Figure","Fig.","Table","Algorithm","Listing","Section","Chapter")
// Keep the original offsets. Bound the network's input even for unpunctuated OCR.
internal fun cues(text:String):List<Cue> = buildList {
    var i=0
    while(i<text.length){
        while(i<text.length && text[i].isWhitespace())i++
        if(i>=text.length)break
        val start=i
        var space=-1
        var comma=-1
        while(i<text.length){
            val c=text[i++]
            if(c.isWhitespace()){
                if(i-2>start && text[i-2] in ",;:—")comma=i
                space=i
            }
            if(c in ".!?…"){
                while(i<text.length && i-start<128 && text[i] in "”’\"')")i++
                if(i==text.length||text[i].isWhitespace()){
                    val last=text.substring(maxOf(start,space),i).trimStart('(','[')
                    // "Figure 1." labels a caption. It does not end a sentence.
                    val label=last.length<6 && last.dropLast(1).all{it.isDigit()} &&
                        text.substring(start,maxOf(start,space)).trim() in captions
                    if(!label && last !in shortForms && !(last.length==2 && last.first().isLetter()))break
                }
            }
            if(c=='\n' && (i==text.length||text[i]=='\n'))break
            if(i-start>=128){
                // A clause boundary sounds more natural than the last word that fits.
                if(comma-start>56)i=comma
                else if(space>start)i=space
                else if(c.isHighSurrogate())i--
                break
            }
        }
        val words=text.substring(start,i).trimEnd()
        if(words.any{it.isLetterOrDigit()})add(Cue(start,words))
    }
}

/** Split a long sentence at an early clause, so sound can start before all of it exists. */
internal fun opening(text:String):List<String> {
    if(text.length<72)return listOf(text)
    val cut=Regex("[,;:—]\\s").findAll(text).map{it.range.last+1}.firstOrNull{it in 20..80&&text.length-it>16}?:return listOf(text)
    return listOf(text.take(cut).trim(),text.drop(cut).trim())
}
/** Saved by position, so new voices go at the end. The first two need the natural voice file. */
internal val voices=listOf("Heart","George","Phone voice","Clara","Miles")
internal const val PhoneVoice=2
internal const val QuickVoice=3
private fun line(at:Int,words:String,page:Int=0)=Cue(at,words,speech(words),page).takeIf{cue->cue.say.any{it.isLetterOrDigit()}}
/** The whole of a book that is not a PDF. */
private fun lines(b:Book,from:Int):List<Cue> {
    val quiet=b.source?.quiet.orEmpty()
    val parts=cues(b.text).filter{cue->quiet.none{cue.at in it.at until it.end}}.toMutableList()
    // A selection or saved line may start inside a longer sentence.
    val hit=parts.indexOfLast{it.at<=from}
    val cue=parts.getOrNull(hit)
    if(cue!=null && from>cue.at && from<cue.at+cue.words.length &&
        b.text[from].isLetterOrDigit() && !b.text[from-1].isLetterOrDigit()){
        val split=from-cue.at
        parts[hit]=Cue(cue.at,cue.words.take(split).trimEnd())
        parts.add(hit+1,Cue(from,cue.words.drop(split)))
    }
    return parts.mapNotNull{line(it.at,it.words)}
}

/** What one PDF page says. [map] leads back to its [PageText], and is null for plain extracted text.
 * [opens] and [closes] mark body text at its two ends, which a neighboring page may share. */
private class Side(val page:Int,val text:String,val map:IntArray?,val opens:Boolean,val closes:Boolean){
    val parts=cues(text)
    val silent=parts.isEmpty()
    val start=text.indexOfFirst{!it.isWhitespace()}
    /** Begins in the middle of a sentence. */
    val carries=start>=0&&opens&&text[start].isLowerCase()
    /** Stops in the middle of one. */
    val broken get()=closes&&!silent&&parts.last().words.last().let{it.isLetterOrDigit()||it in ",;-–—"}
}
/** The line that runs over a page break, and where the second page carries on after it. */
private class Seam(val parts:List<Cue>,val until:Int)
private val leading=setOf("a","an","the","of","to","in","on","at","by","for","from","with","and","or","but","that","than","as","is","are","was","were","be","his","her","their","its","our","my","your","this","these")
private fun seam(a:Side,b:Side):Seam? {
    if(!a.broken||!b.opens||b.silent)return null
    val last=a.parts.last()
    val tail=last.words
    if(!b.carries){
        // A capital can carry on too, as in "by / Davis", when the last word cannot end a sentence.
        if(b.text.length<300||!b.text[b.start].isLetterOrDigit()||tail.last()!=','&&tail.substringAfterLast(' ').lowercase() !in leading)return null
    }
    // On a very short page the end could be the very words its previous page took.
    if(last.at<140&&a.carries)return null
    val glue=if(tail.endsWith('-')&&tail.length>1&&tail[tail.length-2].isLetter()&&b.carries)tail.dropLast(1) else "$tail "
    val stop=b.text.indexOf("\n\n",b.start).let{if(it<0)b.text.length else it}
    val both=cues(glue+b.text.substring(b.start,minOf(stop,b.start+200)))
    val n=both.indexOfFirst{it.at+it.words.length>glue.length}
    if(n<0||both[n].at>=glue.length)return null
    return Seam(both.take(n+1).map{Cue(last.at+it.at,it.words)},b.start+both[n].at+both[n].words.length-glue.length)
}
/** Reads a PDF's pages as one text. A page's lines depend only on it and its neighbors, never on the
 * order in which pages were asked for. A sentence over a page break belongs to the page it starts on. */
private class Script(private val b:Book,private val pdf:Pdf){
    private val sides=LinkedHashMap<Int,Side>()
    /** Playback began here before the page above was read, so its first line stays as it is. */
    private var uncut=-1
    var failed=0
        private set
    private suspend fun side(n:Int):Side {
        sides.remove(n)?.let{sides[n]=it;return it}
        val made=try{
            val layer=pdf.layer(n)
            if(layer!=null){
                val spoken=layer.rows.filter{it.kind.spoken&&it.to>it.from}
                Side(n,layer.spoken.text,layer.spoken.map,spoken.firstOrNull()?.kind==Kind.Body,spoken.lastOrNull()?.kind==Kind.Body)
            }else Side(n,pdf.extract(n),null,true,true)
        }catch(e:CancellationException){throw e}
        // One bad page never stops the rest.
        catch(_:Exception){failed++;Side(n,"",null,false,false)}
        while(sides.size>=16)sides.remove(sides.keys.first())
        sides[n]=made
        return made
    }
    /** The nearest page with words. A plate between two pages does not end a sentence. */
    private suspend fun beside(n:Int,step:Int):Side? {
        for(i in 1..3){
            val k=n+step*i
            if(k !in 0 until b.count)return null
            side(k).takeIf{!it.silent}?.let{return it}
        }
        return null
    }
    /** With [quick], stop at what this page alone can settle. The flag says that its last line is still to come. */
    suspend fun page(n:Int,quick:Boolean=false):Pair<List<Cue>,Boolean> =withContext(Dispatchers.Default){
        val here=side(n)
        if(here.silent)return@withContext emptyList<Cue>() to false
        val hasty=quick&&n+1<b.count&&(here.parts.size>1||!here.broken)
        if(hasty&&!here.carries)uncut=n
        val before=if(uncut==n)null else beside(n,-1)?.let{seam(it,here)}
        val after=if(hasty)null else beside(n,1)?.takeIf{it.page!=uncut}?.let{seam(here,it)}
        val from=before?.until?:0
        val to=after?.parts?.first()?.at?:here.text.length
        val own=cues(here.text.substring(from,maxOf(from,to))).map{it.copy(at=it.at+from)}
        val short=hasty&&here.broken
        // The only line on the page. Wait for the rest of it.
        if(short&&own.size<2)return@withContext page(n)
        ((if(short)own.dropLast(1) else own)+after?.parts.orEmpty()).mapNotNull{part->
            line(here.map?.let{PageAnchor+it[part.at]}?:part.at,part.words,n)
        } to short
    }
    /** The line before page [n] when it ends on that page, for a place saved inside it. */
    suspend fun shared(n:Int)=withContext(Dispatchers.Default){
        val here=side(n)
        beside(n,-1)?.takeIf{seam(it,here)!=null}?.page
    }
}

/** The first sentences listening would speak at [at], so they can be made while the book is only open. */
internal suspend fun beginning(s:State,b:Book,at:Int):List<String> {
    val room=900
    var from=s.spot(b,at)
    val out=mutableListOf<Cue>()
    val pdf=b.pdf
    if(pdf==null)out.addAll(withContext(Dispatchers.Default){lines(b,from)})
    else {
        val script=Script(b,pdf)
        val head=script.page(at,quick=from==0).first.firstOrNull()
        if(head!=null&&head.at>=PageAnchor&&from<PageAnchor)from=0
        val first=if(from>0&&head!=null&&from<head.at)script.shared(at)?:at else at
        for(n in first until minOf(b.count,at+Talk.Reach)){
            out.addAll(script.page(n).first)
            if(out.sumOf{it.say.length}>room*2)break
        }
    }
    var used=0
    return out.drop(if(from==0)0 else out.indexOfLast{pdf!=null&&it.page<at||it.at<=from}.coerceAtLeast(0))
        .map{it.say}.takeWhile{used+=it.length;used<=room}
}

/** The cue that best matches words saved by an earlier version. */
internal fun passage(list:List<Cue>,label:String):Int? {
    fun plain(t:String)=t.filter{it.isLetterOrDigit()}.lowercase()
    val want=plain(label)
    if(want.length<4)return null
    return list.indexOfFirst{plain(it.words).let{w->w.startsWith(want.take(28))||want.startsWith(w)&&w.length>12}}.takeIf{it>=0}
        ?:list.indexOfFirst{plain(it.words).contains(want.take(18))}.takeIf{it>=0}
}

/** What the lock screen and the notification show. */
internal data class Now(val book:Book,val passage:String,val place:String,val playing:Boolean,val speed:Float)
/** Reads a book aloud. It runs on [scope] and never waits for a frame, because Android stops
 * drawing and recomposing when the screen turns off. */
internal class Talk(private val s:State,private val b:Book,private val engine:Narrator?,private val scope:CoroutineScope){
    var voice by mutableIntStateOf(s.item("voice").toIntOrNull()?.coerceIn(voices.indices).let{saved->
        val natural=engine?.natural==true
        // Someone who already has Heart keeps it. A saved choice returns with its file.
        if(saved==null)if(natural)0 else QuickVoice else if(saved<PhoneVoice&&!natural)QuickVoice else saved
    })
        private set
    var rate by mutableIntStateOf(s.item("speed").toIntOrNull()?.coerceIn(speeds.indices)?:0)
        private set
    var index by mutableIntStateOf(-1)
        private set
    /** Changes on every request, even one for the same sentence. */
    var serial by mutableIntStateOf(0)
        private set
    var error by mutableStateOf("")
        private set
    var ready by mutableStateOf(false)
        private set
    /** The document as far as it has been read. A long PDF keeps the pages around the voice. */
    var lines by mutableStateOf<List<Cue>?>(null)
        private set
    /** How many lines were ever added above the first, less those let go. */
    var above by mutableIntStateOf(0)
        private set
    /** An index into [naps], or 0 when off. */
    var nap by mutableIntStateOf(0)
        private set
    var napLeft by mutableIntStateOf(0)
        private set
    /** Time is up. The current sentence may finish. */
    private var drowsy=false
    private var napping:Job?=null
    val napLabel get()=if(nap==0)"" else if(nap==naps.lastIndex)if(b.pdf!=null)"Page end" else "Chapter end" else "$napLeft min"
    fun sleepLater(){
        napping?.cancel()
        drowsy=false
        nap=(nap+1)%naps.size
        val minutes=naps[nap]
        if(minutes>0)napping=scope.launch{
            for(left in minutes downTo 1){napLeft=left;delay(60_000)}
            // Never cut a sentence short.
            if(s.playing)drowsy=true else nap=0
        }
    }
    private fun finished(){
        if(owed!=0)return
        val from=current
        val next=list.getOrNull(index+1)
        val turned=if(b.pdf!=null)next?.page!=from?.page&&!short
            else next==null||from!=null&&b.source?.chapters.orEmpty().any{it.start>from.at&&it.start<=next.at}
        val rest=drowsy||nap==naps.lastIndex&&turned
        if(rest){drowsy=false;nap=0;napping?.cancel()}
        seek(index+1,play=!rest,following=!rest)
    }
    private val script=b.pdf?.let{Script(b,it)}
    /** Pages in [lines], including those with nothing to say. */
    var span=IntRange.EMPTY
        private set
    /** Pages on screen. */
    private var seen:IntRange?=null
    /** The last line of the first page is still missing its other half. */
    private var short=false
    /** The listener is waiting for the page after (1) or before (-1) the span. */
    private var owed=0
    private var reading:Job?=null
    private val first=s.position
    val list get()=lines.orEmpty()
    val current get()=list.getOrNull(index)
    val at get()=if(b.pdf==null)current?.at?:s.position else current?.page?:first
    init{
        engine?.stop()
        reading=scope.launch{begin(s.speakFrom);while(step()){}}
        scope.launch{snapshotFlow{s.playing to rate}.collect{drive()}}
        scope.launch{
            snapshotFlow{if(!s.listening)null else Now(b,current?.words.orEmpty(),b.label(at),s.playing,speeds[rate])}.collect{s.announce(it)}
        }
    }
    // Between pages there is nothing to start. The next sentence calls again.
    private fun drive(){if(owed==0||!s.playing)engine?.transport(s.playing,speeds[rate])}
    /** Find the place to start and speak it. The rest of the document follows in [step]. */
    private suspend fun begin(from:Int){
        val pages=script
        if(pages==null){
            val all=withContext(Dispatchers.Default){lines(b,from)}
            lines=all
            if(all.isEmpty()){nothing();return}
            index=all.indexOfLast{it.at<=from}.coerceAtLeast(0)
            speak()
            return
        }
        val hint=s.speakHint
        s.speakHint=""
        val exact=from>0||hint.isNotEmpty()
        // Pages with only pictures, code or references pass without a pause.
        for(n in (first until b.count)+(first-1 downTo 0)){
            val (here,more)=pages.page(n,quick=!exact||n!=first)
            if(here.isEmpty())continue
            var all=here
            span=n..n
            if(exact&&n==first){
                val old=from in 1 until PageAnchor&&here[0].at>=PageAnchor
                pages.shared(n)?.takeIf{old||from<here[0].at}?.let{all=pages.page(it).first+here;span=it..n}
                val near=all.size-here.size-(if(all.size>here.size)1 else 0)
                index=if(old&&hint.isNotEmpty()){
                    // A 0.5 pin counted characters in differently ordered text. Trust its words.
                    val match=passage(all.drop(near),hint)
                    if(match==null)s.playing=false
                    if(match==null)all.size-here.size else near+match
                }else if(old)all.size-here.size
                else all.indexOfLast{it.page<n||it.at<=from}.coerceAtLeast(0)
            }else index=0
            short=more
            lines=all
            speak()
            return
        }
        lines=emptyList()
        nothing()
    }
    private fun nothing(){
        error=if((script?.failed?:0)>0)"Couldn’t read the text in this document." else "No readable text here. Scanned pages need OCR."
        s.playing=false
        engine?.stop()
    }
    /** Read one more page where it is needed most. False once enough is ready on both sides. */
    private suspend fun step():Boolean {
        val pages=script?:return false
        val here=current?.page?:return false
        if(short){
            val whole=pages.page(span.last).first
            short=false
            lines=list.filter{it.page<span.last}+whole
            settle()
            return true
        }
        val top=minOf(here,seen?.first?:here)
        val end=maxOf(here,seen?.last?:here)
        val low=maxOf(top-Reach,here-Limit,0)
        val high=minOf(end+Reach,here+Limit,b.count-1)
        val (a,z)=span.first to span.last
        when {
            owed>0&&z+1<b.count||owed==0&&z<high&&(a<=low||z-end<=top-a)->{
                val more=pages.page(z+1).first
                val thin=index>=0&&list.drop(index+1).sumOf{it.say.length}<Ahead
                span=a..z+1
                if(more.isNotEmpty())lines=list+more
                settle()
                if(thin&&more.isNotEmpty()&&owed==0)engine?.ahead(upcoming(),voice)
            }
            a>0&&(owed<0||a>low)->{
                val more=pages.page(a-1).first
                span=a-1..z
                add(more.size,more+list)
                settle()
            }
            owed!=0->settle()
            else->{
                // Forget pages far behind and far ahead. They are read again if the voice returns.
                val keep=maxOf(a,here-Limit)..minOf(z,here+Limit)
                if(keep==span)return false
                val kept=list.filter{it.page in keep}
                span=keep
                add(-list.count{it.page<keep.first},kept)
            }
        }
        return true
    }
    private fun add(count:Int,next:List<Cue>){
        if(count==0&&next.size==list.size)return
        lines=next
        index+=count
        above+=count
    }
    /** Carry on if the page someone was waiting for has come, or if there is none. */
    private fun settle(){
        when {
            owed>0&&index<list.lastIndex->seek(index+1,s.playing,true)
            owed<0&&index>0->seek(index-1,s.playing,true)
            owed>0&&span.last+1>=b.count->{owed=0;s.playing=false;speak()}
            owed<0&&span.first==0->{owed=0;speak()}
        }
    }
    private fun tend(){if(reading?.isActive!=true)reading=scope.launch{while(step()){}}}
    /** The transcript shows these pages. Read more before the reader scrolls to the end of them. */
    fun look(pages:IntRange){
        if(pages==seen)return
        seen=pages
        tend()
    }
    private fun upcoming():List<String> {
        // Keep about three minutes in hand. Finished speech stays on the phone.
        val room=if(s.batterySaver)450 else Ahead
        var used=0
        return list.asSequence().drop(index+1).map{it.say}.takeWhile{used+=it.length;used<=room}.toList()
    }
    private fun speak(){
        val cue=current?:return
        serial++
        if(b.pdf==null)s.jump(cue.at)
        else {
            if(s.position!=cue.page)s.jump(cue.page)
            s.put("speech:"+b.id,"${cue.page}:${cue.at}")
        }
        ready=false
        error=""
        if(engine==null){error="Audio is unavailable in this preview.";s.playing=false;return}
        engine.prepare(cue.say,upcoming(),voice,
            ready={ready=true},
            ended={finished()},
            failed={error=if(voice==PhoneVoice)"The phone’s voice is unavailable. Check Text-to-speech in Android settings." else "Audio unavailable. Check free space and tap play to retry.";s.playing=false})
        drive()
    }
    fun seek(to:Int,play:Boolean=true,following:Boolean=false){
        // Running on to the next sentence keeps the audio session.
        if(!following)engine?.stop()
        owed=0
        s.playing=play
        val more=script!=null&&current!=null
        when {
            to in list.indices->{index=to;speak()}
            // The page is not here yet. Wait for it with the same intent to play or not.
            more&&to<0&&span.first>0->{owed=-1;ready=false}
            more&&to>=list.size&&(short||span.last+1<b.count)->{owed=1;ready=false}
            to<0->speak()
            else->{s.playing=false;speak()}
        }
        tend()
    }
    fun previous(){if(lines!=null)seek(index-1)}
    fun next(){if(lines!=null)seek(index+1)}
    fun play(on:Boolean){
        // Between pages there is no sentence yet, but a pause must still hold.
        if(!on||lines==null||owed!=0){s.playing=on;drive();return}
        if(current==null)return
        if(error.isNotEmpty())seek(index) else {s.playing=on;drive()}
    }
    fun speak(with:Int){
        engine?.stop()
        voice=with
        s.put("voice",with.toString())
        speak()
    }
    fun faster(){rate=(rate+1)%speeds.size;s.put("speed",rate.toString())}
    fun close(){engine?.stop();s.announce(null)}
    companion object{
        val speeds=listOf(1f,1.5f,2f)
        /** Off, minutes, then the end of the page or chapter. */
        val naps=listOf(0,15,30,60,-1)
        /** Pages read on each side of the voice and of what is on screen. */
        const val Reach=8
        /** A long document keeps at most this many pages on each side of the voice. */
        const val Limit=40
        /** Characters of speech to have ready, about three minutes. */
        const val Ahead=2700
    }
}

@Composable internal fun Listening(s:State,b:Book){
    val p=colors.current
    val engine=s.narrator
    val scope=rememberCoroutineScope()
    val talk=remember(b,engine){Talk(s,b,engine,scope).also{s.talk=it}}
    DisposableEffect(talk){onDispose{talk.close();if(s.talk===talk)s.talk=null}}
    var follow by remember{mutableIntStateOf(0)}
    val scroll=rememberLazyListState()
    val list=talk.list
    val index=talk.index
    val current=talk.current
    val error=talk.error
    val ready=talk.ready
    val voice=talk.voice
    val at=talk.at
    val pinned=current!=null&&s.pins(b).any{it.at==at&&it.start==current.at}
    // Lines added above keep their place by key. The list only finds a key that moved a little, so a
    // very full page, or many pages read while the screen was off, needs the new position as well.
    val shift=remember(talk){intArrayOf(talk.above)}
    if(shift[0]!=talk.above){
        val moved=talk.above-shift[0]
        shift[0]=talk.above
        Snapshot.withoutReadObservation{
            if(moved !in -90..90)scroll.requestScrollToItem((scroll.firstVisibleItemIndex+moved).coerceAtLeast(0),scroll.firstVisibleItemScrollOffset)
        }
    }
    // Someone looking around the transcript is left alone until the spoken line is back in view.
    var away by remember{mutableStateOf(false)}
    LaunchedEffect(scroll){
        scroll.interactionSource.interactions.collect{if(it is DragInteraction.Start)away=true}
    }
    LaunchedEffect(scroll,talk){
        snapshotFlow{scroll.isScrollInProgress}.collect{moving->
            if(!moving&&scroll.layoutInfo.visibleItemsInfo.any{it.key==talk.current?.key})away=false
        }
    }
    LaunchedEffect(scroll,talk){
        snapshotFlow{scroll.layoutInfo.visibleItemsInfo.let{v->if(v.isEmpty())null else ((v.first().key as Long) shr 32).toInt()..((v.last().key as Long) shr 32).toInt()}}
            .collect{if(it!=null&&b.pdf!=null)talk.look(it)}
    }
    // Lines arriving above change the index of the spoken line but not what is on screen.
    val shown=remember(talk){intArrayOf(-1,0)}
    LaunchedEffect(talk.serial,follow,if(shown[0]==talk.serial&&shown[1]==follow)0 else talk.above){
        if(index<0||shown[0]==talk.serial&&shown[1]==follow)return@LaunchedEffect
        if(away&&scroll.layoutInfo.visibleItemsInfo.none{it.key==current?.key})return@LaunchedEffect
        away=false
        if(s.motion&&shown[0]>=0)scroll.animateScrollToItem(index) else scroll.scrollToItem(index)
        shown[0]=talk.serial
        shown[1]=follow
    }
    fun back(){away=false}
    Column(Modifier.fillMaxSize().background(p.bg).padding(horizontal=16.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Row(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
            Tap(Res.drawable.icchevrondown,"Return to book",true){s.endListening()}
            Text(b.title,Modifier.weight(1f).padding(horizontal=8.dp),maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
            Tap(if(pinned)Res.drawable.icbookmarkfilled else Res.drawable.icbookmark,if(pinned)"Remove passage" else "Save passage",true){
                if(current!=null)s.pin(b,at,current.at,current.words)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
            if(list.isEmpty())Text(error.ifEmpty{"Finding text…"},textAlign=TextAlign.Center)
            else LazyColumn(Modifier.fillMaxSize(),state=scroll,contentPadding=PaddingValues(top=24.dp,bottom=240.dp)){
                itemsIndexed(list,key={_,line->line.key}){i,cue->
                    val active=index==i
                    if(b.pdf!=null&&list.getOrNull(i-1)?.page!=cue.page)Text(b.label(cue.page),Modifier.fillMaxWidth().padding(14.dp,18.dp,14.dp,4.dp),color=muted,fontSize=13.sp)
                    Text(cue.words,Modifier.fillMaxWidth().heightIn(min=48.dp)
                        .background(if(active)p.accent.copy(.12f) else Color.Transparent,RoundedCornerShape(16.dp))
                        .semantics{selected=active}.clickable(onClickLabel="Read from here"){back();talk.seek(i)}
                        .padding(14.dp,10.dp),fontFamily=if(s.sans)androidx.compose.ui.text.font.FontFamily.SansSerif else prose.current,
                        fontSize=s.size.sp,lineHeight=(s.size*1.45).sp,color=if(active)p.ink else muted)
                }
            }
        }
        if(error.isNotEmpty()&&list.isNotEmpty())Detail(error)
        else if(engine?.slow==true&&voice!=PhoneVoice)Text(if(voice<PhoneVoice)"This voice is slow on your phone. Use Clara instead" else "This voice is slow on your phone. Use the phone’s own voice",
            Modifier.press("Use a faster voice"){talk.speak(if(voice<PhoneVoice)QuickVoice else PhoneVoice)}.padding(12.dp),color=p.accent,fontSize=14.sp,textAlign=TextAlign.Center)
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            Text(voices[voice]+"  ⇄",Modifier.press("Choose a voice"){s.panel=Panel.Voices}.padding(vertical=14.dp))
            Spacer(Modifier.weight(1f))
            // One place for progress, the timer or the page, so large text never crowds it.
            val waiting=if(!ready&&error.isEmpty())engine?.status?.ifEmpty{null}?:"Preparing speech…" else null
            Row(Modifier.heightIn(min=48.dp).widthIn(min=48.dp).press("Sleep timer"){talk.sleepLater()},verticalAlignment=Alignment.CenterVertically){
                CompositionLocalProvider(colors provides if(talk.nap>0)p.copy(ink=p.accent) else p){Glyph(Res.drawable.icmoon,18)}
                Spacer(Modifier.width(8.dp))
                Detail(waiting?:talk.napLabel.ifEmpty{b.label(at)})
            }
        }
        Row(Modifier.padding(bottom=14.dp).frost().padding(8.dp,6.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.heightIn(min=48.dp).widthIn(min=48.dp).press("Change speed"){talk.faster()},contentAlignment=Alignment.Center){
                Text(listOf("1×","1.5×","2×")[talk.rate],softWrap=false)
            }
            Tap(Res.drawable.icprev,"Previous sentence"){back();talk.previous()}
            Box(Modifier.background(p.accent,CircleShape)){
                CompositionLocalProvider(colors provides p.copy(ink=p.bg)){
                    Tap(if(s.playing)Res.drawable.icpause else Res.drawable.icplay,if(s.playing)"Pause" else "Play"){talk.play(!s.playing)}
                }
            }
            Tap(Res.drawable.icnext,"Next sentence"){back();talk.next()}
            Tap(Res.drawable.iclist,"Follow current sentence"){back();follow++}
        }
    }
}

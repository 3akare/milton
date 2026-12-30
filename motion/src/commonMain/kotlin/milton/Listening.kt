package milton

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import milton.assets.*

internal data class Pin(val at:Int,val start:Int,val label:String)
internal data class Cue(val at:Int,val words:String,val say:String=words)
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
/** Speakable sentences of one PDF page, or of the whole text. The flag marks column-aware text. */
private suspend fun transcript(b:Book,page:Int,from:Int):Pair<List<Cue>,Boolean> =withContext(Dispatchers.Default){
    val layer=b.pdf?.layer(page)
    if(layer!=null){
        val flow=layer.spoken
        return@withContext cues(flow.text).map{Cue(PageAnchor+flow.map[it.at],it.words,speech(it.words))}
            .filter{cue->cue.say.any{it.isLetterOrDigit()}} to true
    }
    val source=b.pdf?.extract(page)?:b.text
    val quiet=b.source?.quiet.orEmpty()
    val parts=cues(source).filter{cue->quiet.none{cue.at in it.at until it.end}}
    // A selection or saved line may start inside a longer sentence.
    val hit=parts.indexOfLast{it.at<=from}
    val cue=parts.getOrNull(hit)
    if(cue!=null && from>cue.at && from<cue.at+cue.words.length &&
        source[from].isLetterOrDigit() && !source[from-1].isLetterOrDigit()){
        val split=from-cue.at
        parts.toMutableList().apply{
            set(hit,Cue(cue.at,cue.words.take(split).trimEnd()))
            add(hit+1,Cue(from,cue.words.drop(split)))
        } to false
    }else parts to false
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
    var page by mutableIntStateOf(if(b.pdf==null)0 else s.position)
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
    var lines by mutableStateOf<List<Cue>?>(null)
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
        val from=current
        val next=list.getOrNull(index+1)
        val turned=next==null||b.pdf==null&&from!=null&&b.source?.chapters.orEmpty().any{it.start>from.at&&it.start<=next.at}
        val rest=drowsy||nap==naps.lastIndex&&turned
        if(rest){drowsy=false;nap=0;napping?.cancel()}
        seek(index+1,play=!rest,following=!rest)
    }
    /** The following page, read early so speech can run on across the turn. */
    private var after=emptyList<Cue>()
    private var loading:Job?=null
    val list get()=lines.orEmpty()
    val current get()=list.getOrNull(index)
    val at get()=if(b.pdf==null)current?.at?:s.position else page
    init{
        load(page,s.speakFrom,false)
        scope.launch{snapshotFlow{s.playing to rate}.collect{drive()}}
        scope.launch{
            snapshotFlow{if(!s.listening)null else Now(b,current?.words.orEmpty(),b.label(at),s.playing,speeds[rate])}.collect{s.announce(it)}
        }
    }
    private fun drive(){engine?.transport(s.playing,speeds[rate])}
    private fun load(to:Int,from:Int,following:Boolean){
        if(!following)engine?.stop()
        loading?.cancel()
        page=to
        index=-1
        lines=null
        after=emptyList()
        error=""
        ready=false
        if(b.pdf!=null)s.jump(to)
        loading=scope.launch{
            try{
                val (data,layered)=transcript(b,to,from)
                var start=data.indexOfLast{it.at<=from}.coerceAtLeast(0)
                if(layered && from in 1 until PageAnchor && s.speakHint.isNotEmpty()){
                    // A 0.5 pin counted characters in differently ordered text. Trust its words.
                    val match=passage(data,s.speakHint)
                    start=match?:0
                    if(match==null)s.playing=false
                }
                s.speakHint=""
                if(data.isEmpty() && layered && to+1<b.count){
                    // Only figures, code or references here. Carry on without an empty pause.
                    load(to+1,0,following)
                    return@launch
                }
                lines=data
                index=start
                if(data.isEmpty()){
                    error="No readable text here. Scanned pages need OCR."
                    s.playing=false
                    engine?.stop()
                    return@launch
                }
                speak()
                if(b.pdf!=null&&to+1<b.count){
                    delay(400)
                    after=transcript(b,to+1,0).first
                    if(list.drop(index+1).sumOf{it.say.length}<900)speakAhead()
                }
            }catch(e:CancellationException){throw e}
            catch(_:Exception){if(lines==null){error="Couldn’t extract text from this page.";s.playing=false;engine?.stop()}}
        }
    }
    private fun upcoming():List<String> {
        // Keep about three minutes in hand. Finished speech stays on the phone.
        val room=if(s.batterySaver)450 else 2700
        var used=0
        return (list.asSequence().drop(index+1)+after.asSequence()).map{it.say}.takeWhile{used+=it.length;used<=room}.toList()
    }
    private fun speakAhead(){engine?.ahead(upcoming(),voice)}
    private fun speak(){
        val cue=current?:return
        serial++
        if(b.pdf==null)s.jump(cue.at) else s.put("speech:"+b.id,"$page:${cue.at}")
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
        when {
            to in list.indices -> {s.playing=play;index=to;speak()}
            to<0&&page>0 -> {s.playing=play;load(page-1,Int.MAX_VALUE,following)}
            to>=list.size&&b.pdf!=null&&page+1<b.count -> {s.playing=play;load(page+1,0,following)}
            to<0 -> {s.playing=play;speak()}
            else -> {s.playing=false;speak()}
        }
    }
    fun previous(){if(lines!=null)seek(index-1)}
    fun next(){if(lines!=null)seek(index+1)}
    fun play(on:Boolean){
        // Between pages there is no sentence yet, but a pause must still hold.
        if(!on||lines==null){s.playing=on;return}
        if(current==null)return
        if(error.isNotEmpty())seek(index) else s.playing=on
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
    LaunchedEffect(talk.lines){if(talk.index>0)scroll.scrollToItem(talk.index)}
    LaunchedEffect(index,talk.serial,follow){
        if(index>=0){
            if(s.motion)scroll.animateScrollToItem(index) else scroll.scrollToItem(index)
        }
    }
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
                itemsIndexed(list,key={_,line->line.at}){i,cue->
                    val active=index==i
                    Text(cue.words,Modifier.fillMaxWidth().heightIn(min=48.dp)
                        .background(if(active)p.accent.copy(.12f) else Color.Transparent,RoundedCornerShape(16.dp))
                        .semantics{selected=active}.clickable(onClickLabel="Read from here"){talk.seek(i)}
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
            Tap(Res.drawable.icprev,"Previous sentence"){talk.previous()}
            Box(Modifier.background(p.accent,CircleShape)){
                CompositionLocalProvider(colors provides p.copy(ink=p.bg)){
                    Tap(if(s.playing)Res.drawable.icpause else Res.drawable.icplay,if(s.playing)"Pause" else "Play"){talk.play(!s.playing)}
                }
            }
            Tap(Res.drawable.icnext,"Next sentence"){talk.next()}
            Tap(Res.drawable.iclist,"Follow current sentence"){follow++}
        }
    }
}

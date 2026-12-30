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
internal data class Cue(val at:Int,val words:String)
internal interface Narrator {
    fun prepare(text:String,next:String?,voice:Int,ready:()->Unit,ended:()->Unit,failed:()->Unit)
    fun transport(playing:Boolean,speed:Float)
    fun stop()
}

// Keep the original offsets. Bound the network's input even for unpunctuated OCR.
internal fun cues(text:String):List<Cue> = buildList {
    var i=0
    while(i<text.length){
        while(i<text.length && text[i].isWhitespace())i++
        if(i>=text.length)break
        val start=i
        var space=-1
        while(i<text.length){
            val c=text[i++]
            if(c.isWhitespace())space=i
            if(c in ".!?…"){
                while(i<text.length && i-start<128 && text[i] in "”’\"')")i++
                if(i==text.length||text[i].isWhitespace()){
                    val last=text.substring(maxOf(start,space),i)
                    if(last !in listOf("Mr.","Mrs.","Ms.","Dr.","Prof.","St.") && !(last.length==2 && last.first().isLetter()))break
                }
            }
            if(c=='\n' && (i==text.length||text[i]=='\n'))break
            if(i-start>=128){
                if(space>start)i=space
                else if(c.isHighSurrogate())i--
                break
            }
        }
        val words=text.substring(start,i).trimEnd()
        if(words.any{it.isLetterOrDigit()})add(Cue(start,words))
    }
}

@Composable internal fun Listening(s:State,b:Book){
    val p=colors.current
    val engine=s.narrator
    var voice by remember{mutableIntStateOf(if(s.item("voice")=="1")1 else 0)}
    val speeds=listOf(1f,1.5f,2f)
    var rate by remember{mutableIntStateOf(s.item("speed").toIntOrNull()?.coerceIn(0,2)?:0)}
    var page by remember{mutableIntStateOf(if(b.pdf==null)0 else s.position)}
    var requested by remember{mutableIntStateOf(s.speakFrom)}
    var index by remember(page){mutableIntStateOf(-1)}
    var serial by remember{mutableIntStateOf(0)}
    var error by remember(page){mutableStateOf("")}
    var follow by remember{mutableIntStateOf(0)}
    var ready by remember{mutableStateOf(false)}
    var lines by remember(page){mutableStateOf<List<Cue>?>(null)}
    val scroll=rememberLazyListState()
    val list=lines.orEmpty()
    val current=list.getOrNull(index)
    val at=if(b.pdf==null)current?.at?:s.position else page
    val pinned=current!=null&&s.pins(b).any{it.at==at&&it.start==current.at}
    DisposableEffect(engine){onDispose{engine?.stop()}}
    LaunchedEffect(page){
        engine?.stop()
        if(b.pdf!=null)s.jump(page)
        try{
            val from=requested
            val data=withContext(Dispatchers.Default){
                val source=b.pdf?.extract(page)?:b.text
                val parts=cues(source)
                // A selection or saved line may start inside a longer sentence.
                val hit=parts.indexOfLast{it.at<=from}
                val cue=parts.getOrNull(hit)
                if(cue!=null && from>cue.at && from<cue.at+cue.words.length &&
                    source[from].isLetterOrDigit() && !source[from-1].isLetterOrDigit()){
                    val split=from-cue.at
                    parts.toMutableList().apply{
                        set(hit,Cue(cue.at,cue.words.take(split).trimEnd()))
                        add(hit+1,Cue(from,cue.words.drop(split)))
                    }
                }else parts
            }
            lines=data
            index=data.indexOfLast{it.at<=requested}.coerceAtLeast(0)
            if(data.isEmpty()){
                error="No readable text here. Scanned pages need OCR."
                s.playing=false
            }else scroll.scrollToItem(index)
        }catch(e:CancellationException){throw e}
        catch(_:Exception){error="Couldn’t extract text from this page.";s.playing=false}
    }
    fun seek(to:Int,play:Boolean=true){
        engine?.stop()
        ready=false
        when {
            to in list.indices -> {index=to;serial++;error=""}
            to<0&&page>0 -> {requested=Int.MAX_VALUE;page--}
            to>=list.size&&b.pdf!=null&&page+1<b.count -> {requested=0;page++}
            else -> {s.playing=false;serial++;return}
        }
        s.playing=play
    }
    LaunchedEffect(current,page,serial,voice){
        val cue=current?:return@LaunchedEffect
        if(b.pdf==null)s.jump(cue.at) else s.put("speech:"+b.id,"$page:${cue.at}")
        ready=false
        if(engine==null){error="Audio is unavailable in this preview.";s.playing=false;return@LaunchedEffect}
        engine.prepare(cue.words,list.getOrNull(index+1)?.words,voice,
            ready={ready=true},
            ended={seek(index+1)},
            failed={error="Audio unavailable. Check free space and tap play to retry.";s.playing=false})
    }
    LaunchedEffect(index,serial,page,follow){
        if(index>=0){
            if(s.motion)scroll.animateScrollToItem(index) else scroll.scrollToItem(index)
        }
    }
    LaunchedEffect(ready,s.playing,rate,s.active){
        engine?.transport(ready&&s.playing&&s.active,speeds[rate])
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
                        .semantics{selected=active}.clickable(onClickLabel="Read from here"){seek(i)}
                        .padding(14.dp,10.dp),fontFamily=if(s.sans)androidx.compose.ui.text.font.FontFamily.SansSerif else prose.current,
                        fontSize=s.size.sp,lineHeight=(s.size*1.45).sp,color=if(active)p.ink else muted)
                }
            }
        }
        if(error.isNotEmpty()&&list.isNotEmpty())Detail(error)
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            Text(if(voice==0)"Heart  ⇄" else "George  ⇄",Modifier.press("Switch voice"){
                engine?.stop();ready=false;voice=1-voice;s.put("voice",voice.toString());error=""
            }.padding(vertical=14.dp))
            Detail(if(!ready&&error.isEmpty())"Preparing audio…" else b.label(at))
        }
        Row(Modifier.padding(bottom=14.dp).frost().padding(8.dp,6.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(48.dp).press("Change speed"){rate=(rate+1)%3;s.put("speed",rate.toString())},contentAlignment=Alignment.Center){
                Text(listOf("1×","1.5×","2×")[rate])
            }
            Tap(Res.drawable.icprev,"Previous sentence"){if(index>0||page>0)seek(index-1)}
            Box(Modifier.background(p.accent,CircleShape)){
                CompositionLocalProvider(colors provides p.copy(ink=p.bg)){
                    Tap(if(s.playing)Res.drawable.icpause else Res.drawable.icplay,if(s.playing)"Pause" else "Play"){
                        if(current!=null){
                            if(error.isNotEmpty())seek(index) else s.playing=!s.playing
                        }
                    }
                }
            }
            Tap(Res.drawable.icnext,"Next sentence"){seek(index+1)}
            Tap(Res.drawable.iclist,"Follow current sentence"){follow++}
        }
    }
}

package milton

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.jetbrains.compose.resources.*
import milton.assets.*
import androidx.compose.ui.text.*
import androidx.compose.ui.platform.LocalDensity

/** What the bars over and under a book take on a computer. */
internal val DeskTop=52.dp
internal val DeskEnd=42.dp

/** A Markdown file as it was written, for reading and copying only. It opens at the words last read. */
@Composable private fun Source(s:State,b:Book){
    val lines=remember(b){b.raw.split('\n')}
    val start=remember(b){
        val words=b.text.substring(s.position.coerceIn(0,b.length-1)).trimStart().lineSequence().first().split(' ').take(4).joinToString(" ")
        val near=(b.raw.length.toLong()*s.position/b.length).toInt()
        // The nearest line that holds these words, or the same share of the way through.
        val found=Regex(Regex.escape(words)).findAll(b.raw).map{it.range.first}.minByOrNull{kotlin.math.abs(it-near)}?.takeIf{words.length>3}
        b.raw.substring(0,found?:near).count{it=='\n'}
    }
    val list=androidx.compose.foundation.lazy.rememberLazyListState(if(s.position==0)0 else start)
    androidx.compose.foundation.text.selection.SelectionContainer(Modifier.fillMaxSize().background(colors.current.bg)){
        androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize().pageTaps(s),list,contentPadding=PaddingValues(s.margin.dp,72.dp,s.margin.dp,128.dp)){
            items(lines.size){Text(lines[it],Modifier.fillMaxWidth().widthIn(max=680.dp),fontFamily=FontFamily.Monospace,fontSize=(s.size*.8f).sp,lineHeight=(s.size*1.25f).sp)}
        }
    }
}

/** Reuse measured pages on a return trip to the library, including a quick
 * switch between books. A geometry or typography change invalidates the set. */
@Composable internal fun BoxWithConstraintsScope.readingLayout(s:State,b:Book?):Layout?{
    val density=LocalDensity.current
    // Compose's internal LRU isn't thread-safe. Cache final leaves ourselves.
    val measurer=rememberTextMeasurer(cacheSize=0)
    val news=titleFont.current
    val label=plain
    val textStyle=TextStyle(
        fontFamily=if(s.sans)plain else prose.current,
        fontSize=s.size.sp,lineHeight=(s.size*(1.22+s.spacing*.095)).sp,
        letterSpacing=0.sp,lineBreak=LineBreak.Simple, textAlign=TextAlign.Start
    )
    val columnWidth=(maxWidth-s.margin.dp*2).coerceIn(1.dp,680.dp)
    val pixels=with(density){columnWidth.roundToPx().coerceAtLeast(1)}
    val bars=bookTop
    val height=with(density){(maxHeight-if(s.computer)bars+DeskTop+DeskEnd+56.dp else 214.dp).roundToPx().coerceAtLeast(1)}
    val recent=remember(measurer,textStyle,pixels,height,news){mutableListOf<Layout>()}
    return remember(recent,b,measurer,textStyle,pixels,height,news){
        if(b==null||b.pdf!=null)null else {
            val cached=recent.firstOrNull{it.book===b}
            val window=with(density){
                val lines=height/textStyle.lineHeight.toPx()+1
                (lines*pixels*2.85f/textStyle.fontSize.toPx()).toInt().coerceIn(320,5400)
            }
            val layout=cached?:Layout(b,measurer,textStyle,news,pixels,height,window,label)
            recent.remove(layout)
            recent.add(0,layout)
            if(recent.size>3)recent.removeAt(3)
            layout
        }
    }
}

@Composable internal fun Reader(s:State,b:Book,layout:Layout?){
    if(s.listening){Listening(s,b);return}
    val p=colors.current
    val ms=if(s.motion)1 else 0
    val id=b.key(s.position)
    val saved=s.item("bookmark$id")=="1"
    val source=s.source(b)
    // On a wide screen a printed page needs something to lie on.
    val under=if(s.computer&&b.pdf!=null)side(p) else p.bg
    // A mouse that goes to where the hidden buttons were brings them back.
    val reach=if(s.computer)Modifier.pointerInput(s){awaitPointerEventScope{while(true){
        val e=awaitPointerEvent(PointerEventPass.Initial)
        val y=e.changes.first().position.y
        if(e.type==PointerEventType.Move&&!s.chrome&&(y<DeskTop.toPx()||y>size.height-DeskEnd.toPx()))s.chrome=true
    }}} else Modifier
    BoxWithConstraints(Modifier.fillMaxSize().then(reach).background(under)){
        DisposableEffect(layout){s.turns.clear();onDispose{}}
        val pos=s.position.coerceIn(0,b.length-1)
        val zoomed by remember(s){derivedStateOf{s.zoom>1.001f}}
        val next=if(s.continuous && layout!=null){
            layout.blocks.firstOrNull{it>pos}?:b.length
        }else layout?.page(pos)?.next ?: pos+1
        LaunchedEffect(b,pos,layout,s.reader,zoomed,s.active,s.batterySaver){
            if(s.reader!==b || zoomed || !s.active)return@LaunchedEffect
            // A quick swipe or scrub cancels the old neighborhood before doing work.
            delay(90)
            if(b.pdf!=null){
                val direction=s.direction
                b.pdf.warm(pos+direction)
                if(b.pdf.cached(pos,b.pdf.baseWidth)!=null){
                    b.pdf.warm(pos-direction)
                    if(b.pdf.cached(pos,b.pdf.baseWidth)!=null && b.pdf.cached(pos+direction,b.pdf.baseWidth)!=null && !s.batterySaver){
                        delay(220)
                        b.pdf.warm(pos+2*direction)
                    }
                }
                // Have the words ready for selection and column zoom.
                if(b.pdf.printed)try{b.pdf.layer(pos)}catch(e:CancellationException){throw e}catch(_:Exception){}
            }else if(!s.continuous)layout?.warm(next)
        }
        // Make the first speech now, so Play answers at once. Turning a page stops this and starts again.
        LaunchedEffect(b,pos,s.reader,s.active,s.batterySaver){
            val voice=s.narrator?:return@LaunchedEffect
            voice.early(emptyList())
            if(s.reader!==b||!s.active||s.batterySaver||b.kind in listOf("CBZ","CBR"))return@LaunchedEffect
            delay(900)
            try{
                beginning(s,b,pos).let{(takes,part)->voice.early(takes,part)}
                // Half an hour ahead in a book they listen to. Someone who only reads should not pay for speech.
                if(s.item("heard:"+b.id).isEmpty())return@LaunchedEffect
                delay(6000)
                beginning(s,b,pos,27_000).let{(takes,part)->voice.early(takes,part)}
            }catch(e:CancellationException){throw e}catch(_:Exception){}
        }
        DisposableEffect(s.narrator){onDispose{s.narrator?.early(emptyList())}}
        fun after(at:Int)=if(s.continuous && layout!=null){
            layout.blocks.firstOrNull{it>at}?:b.length
        }else layout?.page(at)?.next?:at+1
        fun before(at:Int)=if(s.continuous)layout?.blocks?.lastOrNull{it<at}?:(at-1).coerceAtLeast(0)
            else s.turns.lastOrNull()?:layout?.previous(at)?:at-1
        // Gestures outrun recomposition, so always work from the live position.
        fun turn(direction:Int):Boolean {
            val at=s.position
            if(direction>0){
                val to=after(at)
                if(to>=b.length){
                    s.put("done:"+b.id,"1")
                    s.message=if(b.cover==0)"End of book" else "End of sample"
                    return false
                }
                s.turns.add(at)
                s.jump(to,true)
            }else {
                if(at<=0)return false
                val to=before(at)
                s.turns.removeLastOrNull()
                s.jump(to,true)
            }
            return true
        }
        val density=LocalDensity.current.density
        // Pages lie in a stack, the earlier one on top. It slides away over the next page, which
        // is already lying underneath, so the background never shows between two pages. The extra
        // width keeps the sliding page's soft edge off the screen at rest.
        val wide=constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val edge=16*density
        val span=wide+edge
        val scope=rememberCoroutineScope()
        val delta=remember(layout,s.continuous){mutableFloatStateOf(0f)}
        val slide=remember(b,layout,s.continuous){object{
            var job:Job?=null
            var pending=0
            var revision=-1
            var held=false
            var from=0f
            var last=0f
            /** How far the finger went, and for how long, by the screen's own clock. */
            var stroke=0f
            var ms=1L
        }}
        // Land the turn that is still settling. The page keeps its place under the
        // finger, so quick swipes flow into each other and none is lost.
        fun land(){
            slide.job?.cancel()
            slide.job=null
            val way=slide.pending
            slide.pending=0
            if(way!=0 && s.requestScroll==slide.revision && s.reader===b && turn(way)){
                slide.revision=s.requestScroll
                delta.floatValue+=way*span
            }
        }
        fun settle(direction:Int,velocity:Float=0f){
            // A column of words has no pages, so an arrow moves it by one screen.
            if(s.continuous&&layout!=null&&direction!=0){s.moves.tryEmit(if(direction>0)Move.Page else Move.PageBack);return}
            land()
            val can=if(direction>0)after(s.position)<b.length else direction<0&&s.position>0
            if(s.continuous||!s.motion){
                delta.floatValue=0f
                if(direction!=0)turn(direction)
                return
            }
            if(direction!=0&&!can)turn(direction)
            val way=if(can)direction else 0
            slide.pending=way
            slide.revision=s.requestScroll
            slide.job=scope.launch{
                // Carry the finger's speed into a spring that never overshoots the page.
                animate(delta.floatValue,-way*span,velocity,spring(1f,if(way==0)520f else 340f,1f)){x,_->
                    delta.floatValue=if(way==0)x else x.coerceIn(-span,span)
                }
                slide.job=null
                land()
                delta.floatValue=0f
            }
        }
        LaunchedEffect(s.requestScroll){
            // Contents, search or a bookmark moved the book during a turn.
            if(slide.revision!=s.requestScroll && !slide.held){
                slide.job?.cancel()
                slide.job=null
                slide.pending=0
                delta.floatValue=0f
            }
        }
        val rtl=s.rtl(b)
        LaunchedEffect(b,layout,s.continuous){
            s.moves.collect{m->
                // A long column scrolls by itself, and so does a PDF page that is taller than the window.
                val alone=!s.continuous&&b.pdf==null
                when(m){
                    Move.Next->settle(1)
                    Move.Previous->settle(-1)
                    Move.Page,Move.Down->if(alone)settle(1)
                    Move.PageBack,Move.Up->if(alone)settle(-1)
                }
            }
        }
        // A busy phone hands over a whole swipe late and at once. Only the touches themselves know how quick it was.
        val gesture=Modifier.pointerInput(slide){
            awaitPointerEventScope{
                var last=0L
                var armed=true
                var sum=0f
                while(true){
                    val e=awaitPointerEvent()
                    if(e.type!=PointerEventType.Scroll)continue
                    val c=e.changes.first()
                    // One push of the wheel or the trackpad turns one page, and never the one that only reached its end.
                    if(c.uptimeMillis-last>220){armed=true;sum=0f}
                    last=c.uptimeMillis
                    if(c.isConsumed){armed=false;continue}
                    sum+=c.scrollDelta.x+c.scrollDelta.y
                    if(armed&&kotlin.math.abs(sum)*s.wheel>=40f){armed=false;settle(if(sum>0)1 else -1)}
                }
            }
        }.pointerInput(slide){
            awaitEachGesture{
                val down=awaitFirstDown(false,PointerEventPass.Initial)
                do{
                    val c=awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull{it.id==down.id}?:break
                    slide.stroke=c.position.x-down.position.x
                    slide.ms=(c.uptimeMillis-down.uptimeMillis).coerceAtLeast(16)
                }while(c.pressed)
            }
        }.draggable(rememberDraggableState{dx->
            val d=delta.floatValue
            if(dx!=0f)slide.last=dx
            // Past the first or last page the sheet follows with resistance.
            val stuck=if(d+dx>0)s.position<=0 else after(s.position)>=b.length
            delta.floatValue=if(stuck)(d+dx*(.42f*(1-kotlin.math.abs(d)/(span*.3f)).coerceIn(0f,1f))) else (d+dx).coerceIn(-span,span)
        },Orientation.Horizontal,reverseDirection=rtl,enabled=s.selection==null&&s.grab==null,
            onDragStarted={slide.held=true;land();slide.from=delta.floatValue;slide.last=0f},
            onDragStopped={velocity->
                slide.held=false
                val d=delta.floatValue
                // A dropped frame leaves too few samples for a sound estimate. Trust the
                // finger's last movement for direction, and the whole stroke for speed.
                val stroke=if(slide.ms<350)slide.stroke*(if(rtl)-1000f else 1000f)/slide.ms else 0f
                val v=listOf(velocity,stroke).filter{it*slide.last>0f}.maxByOrNull{kotlin.math.abs(it)}?:0f
                val speed=v/density
                val flick=-speed.compareTo(0f)
                val way=-d.compareTo(0f)
                settle(when{
                    // A flick counts from where the finger landed, even mid-turn.
                    kotlin.math.abs(speed)>280 && (slide.from-d)*flick>5*density ->
                        if(way==0||way==flick||slide.from*way<0)flick else 0
                    kotlin.math.abs(d)>span*.3f && way==flick || kotlin.math.abs(d)>span*.45f&&kotlin.math.abs(speed)<280 -> way
                    else->0
                },v)
            })
        val pageActions=Modifier.semantics{customActions=listOf(
            CustomAccessibilityAction("Next page"){settle(1);true},
            CustomAccessibilityAction("Previous page"){settle(-1);true})}
        if(s.continuous){if(b.pdf!=null)FixedColumn(s,b,b.pdf) else if(layout!=null)Continuous(s,b,layout)}
        // A single page on a computer lies between the bars, never under them.
        else Box(Modifier.fillMaxSize().then(if(s.computer)Modifier.padding(top=DeskTop,bottom=DeskEnd) else Modifier).clipToBounds().then(pageActions).then(gesture)){
            // Both neighbors are laid out while the page is still, so the first
            // frame of a swipe only moves layers.
            var idle by remember(layout){mutableIntStateOf(-1)}
            LaunchedEffect(pos,layout){
                delay(140)
                layout?.warm(next)
                layout?.warmPrevious(pos,s.turns.lastOrNull())
                idle=pos
            }
            val side by remember(delta){derivedStateOf{delta.floatValue.compareTo(0f)}}
            val previous=if(pos>0&&(side>0||idle==pos))remember(pos,layout){before(pos)} else null
            val following=if(next<b.length&&(side<0||idle==pos))next else null
            for(n in listOfNotNull(previous,pos,following).asReversed())key(n){
                val origin=if(n==pos)0f else if(n>pos)span else -span
                Box(Modifier.fillMaxSize().graphicsLayer{
                    val x=origin+delta.floatValue
                    // The page underneath drifts a quarter as far, and is in place when the top one has gone.
                    // Whole pixels, because a half-covered edge lets a bright line through.
                    translationX=kotlin.math.round(if(x>0f)(x-edge).coerceAtLeast(0f)*.25f else x)*if(rtl)-1 else 1
                }.drawBehind{
                    val left=if(rtl)-edge else size.width
                    drawRect(Brush.horizontalGradient(if(rtl)listOf(Color.Transparent,Color.Black.copy(.13f)) else listOf(Color.Black.copy(.13f),Color.Transparent),left,left+edge),Offset(left,0f),androidx.compose.ui.geometry.Size(edge,size.height))
                }.background(under).clipToBounds()
                    .then(if(n==pos)Modifier else Modifier.clearAndSetSemantics{})){
                    if(layout!=null){
                        Column(Modifier.fillMaxSize().pageTaps(s).verticalScroll(rememberScrollState()).padding(top=if(s.computer)32.dp else 72.dp,bottom=if(s.computer)24.dp else 128.dp),
                            horizontalAlignment=Alignment.CenterHorizontally){
                            ReadText(s,b,layout.page(n),layout,n)
                        }
                    }else if(b.pdf!=null)FixedPage(s,b,b.pdf,n,n==pos)
                }
            }
        }
        if(source)Source(s,b)
        AnimatedVisibility(!s.chrome&&!source&&!s.computer,Modifier.align(Alignment.BottomCenter),enter=fadeIn(tween(ms*140)),exit=fadeOut(tween(ms*110))){
            Box(Modifier.background(p.bg).padding(12.dp)){Detail(if(b.pdf==null)b.label(pos) else "${pos+1}  /  ${b.count}",12)}
        }
        AnimatedVisibility(s.chrome,Modifier.align(Alignment.TopCenter),enter=fadeIn(tween(ms*140))+slideInVertically(tween(ms*210)){-it/4},exit=fadeOut(tween(ms*130))){
            if(s.computer)DeskBar("Library",{s.back()},b.title,{
                Opens(s,Panel.Contents,Res.drawable.iclist,"Contents")
                Opens(s,Panel.Notes,Res.drawable.icnotebookpen,"Highlights & notes")
            }){
                if(b.kind !in listOf("CBZ","CBR"))Tap(Res.drawable.icheadphones,"Listen"){s.listen()}
                Opens(s,Panel.Appearance,null,"Appearance")
                if(b.pdf?.printed!=false)Opens(s,Panel.Find,Res.drawable.icsearch,"Find text")
                Tap(if(saved)Res.drawable.icbookmarkfilled else Res.drawable.icbookmark,if(saved)"Remove bookmark" else "Bookmark page"){s.toggle("bookmark$id");s.recordAnchor()}
            }else Row(Modifier.fillMaxWidth().background(if(s.continuous)Brush.verticalGradient(0f to p.bg,.78f to p.bg,1f to p.bg.copy(0f)) else Brush.verticalGradient(listOf(p.bg,p.bg.copy(.0f)))).padding(16.dp,10.dp),verticalAlignment=Alignment.CenterVertically){
                Tap(Res.drawable.icx,"Close book",true){s.back()}
                Text(b.title,Modifier.weight(1f).padding(horizontal=6.dp),fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
                val bump=remember{Animatable(1f)}
                LaunchedEffect(saved){
                    if(saved&&ms==1){bump.animateTo(1.22f,tween(90));bump.animateTo(1f,spring(.63f,620f))}
                    else bump.snapTo(1f)
                }
                Row(Modifier.frost()){
                    if(b.kind !in listOf("CBZ","CBR"))Tap(Res.drawable.icheadphones,"Listen"){s.listen()}
                    Box(Modifier.scale(bump.value)){
                        Tap(if(saved)Res.drawable.icbookmarkfilled else Res.drawable.icbookmark,if(saved)"Remove bookmark" else "Bookmark page"){s.toggle("bookmark$id");s.recordAnchor()}
                    }
                }
            }
        }
        // On a phone the actions for chosen words take the place of these buttons, so they never cover the page.
        val picked=s.selection!=null||s.grab!=null||s.held!=null
        AnimatedVisibility(s.chrome&&(s.computer||!picked),Modifier.align(Alignment.BottomCenter),
            enter=fadeIn(tween(ms*165))+slideInVertically(tween(ms*230)){it/4},
            exit=fadeOut(tween(ms*125))+slideOutVertically(tween(ms*155)){it/5}){
            Column(Modifier.fillMaxWidth().then(if(s.computer)Modifier.solid().background(p.bg).height(DeskEnd) else Modifier
                // A column runs on below the slider, so it has to be gone before it gets there.
                .then(if(s.continuous)Modifier.background(Brush.verticalGradient(0f to p.bg.copy(0f),.22f to p.bg,1f to p.bg)).padding(top=24.dp) else Modifier.background(Brush.verticalGradient(listOf(p.bg.copy(0f),p.bg,p.bg))))
                .padding(12.dp,12.dp)),horizontalAlignment=Alignment.CenterHorizontally){
                if(!source)Row(Modifier.widthIn(max=640.dp),verticalAlignment=Alignment.CenterVertically){
                    Tap(Res.drawable.icarrowleft,if(rtl)"Next page" else "Previous page"){settle(if(rtl)1 else -1)}
                    var target by remember(pos){mutableStateOf(pos.toFloat())}
                    var scrubbing by remember(pos){mutableStateOf(false)}
                    val progress by animateFloatAsState(target,if(s.motion&&!scrubbing)tween(210) else snap())
                    BoxWithConstraints(Modifier.weight(1f).height(if(s.computer)DeskEnd else 48.dp).graphicsLayer{scaleX=if(rtl)-1f else 1f},contentAlignment=Alignment.CenterStart){
                        val fraction=(progress/maxOf(1,b.length-1)).coerceIn(0f,1f)
                        Box(Modifier.padding(horizontal=6.dp).fillMaxWidth().height(4.dp).clip(CircleShape).background(p.ink.copy(.15f))){
                            Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(p.accent))
                        }
                        Box(Modifier.offset(x=(maxWidth-16.dp)*fraction).size(16.dp).shadow(3.dp,CircleShape).background(p.accent,CircleShape))
                        Slider(target,{scrubbing=true;target=it},Modifier.fillMaxWidth().alpha(0f).semantics{contentDescription="Page"},enabled=b.length>1,valueRange=0f..maxOf(1,b.length-1).toFloat(),
                        onValueChangeFinished={
                            scrubbing=false
                            val index=(target+.5f).toInt().coerceIn(0,b.length-1)
                            if(b.pdf!=null)s.leap(index)
                            else{
                                var offset=index
                                while(offset>0&&!b.text[offset-1].isWhitespace())offset--
                                s.leap(offset)
                                target=offset.toFloat()
                            }
                        })
                    }
                    Detail(if(b.pdf==null)"  "+b.label(target.toInt()) else " ${(target+.5f).toInt()+1}/${b.count}",12)
                    Tap(Res.drawable.icarrowright,if(rtl)"Previous page" else "Next page"){settle(if(rtl)-1 else 1)}
                }
                if(!s.computer)Row(Modifier.frost().padding(6.dp,4.dp),verticalAlignment=Alignment.CenterVertically){
                    Tap(Res.drawable.iclist,"Contents"){s.panel=Panel.Contents}
                    if(b.pdf?.printed!=false)Tap(Res.drawable.icsearch,"Find text"){s.panel=Panel.Find}
                    Box(Modifier.size(48.dp).press("Appearance"){s.panel=Panel.Appearance},contentAlignment=Alignment.Center){H("Aa",(21/LocalDensity.current.fontScale.coerceAtLeast(1f)).toInt())}
                    Tap(Res.drawable.icnotebookpen,"Highlights & notes"){s.panel=Panel.Notes}
                }
            }
        }
        AnimatedVisibility(s.origins!=null&&s.chrome&&!picked,Modifier.align(Alignment.BottomCenter).padding(bottom=if(s.computer)56.dp else 111.dp),
            enter=fadeIn(tween(ms*160)),exit=fadeOut(tween(ms*120))){
            val last=remember{mutableIntStateOf(0)}
            s.origins?.let{last.intValue=it}
            // Slim, to fit between the page and the slider, with room around it for a finger.
            Box(Modifier.heightIn(min=if(s.computer)34.dp else 48.dp).press("Go back"){
                s.origins?.let{s.jump(it)}
                s.origins=null
            },contentAlignment=Alignment.Center){
                Text("Back to "+b.label(last.intValue).replaceFirstChar{it.lowercase()},Modifier.frost().padding(16.dp,6.dp),fontSize=13.5.sp,lineHeight=19.sp,fontWeight=FontWeight.Medium)
            }
        }
        if(picked&&s.computer)NearPointer(s){SelectionBar(s,b,Modifier)}
        else if(picked)SelectionBar(s,b,Modifier.align(Alignment.BottomCenter).padding(bottom=14.dp))
    }
}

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
import androidx.compose.ui.input.pointer.pointerInput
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

@Composable internal fun PdfView(pdf:Pdf,index:Int,width:Int,mod:Modifier){
    var image by remember(pdf,index,width){mutableStateOf(pdf.cached(index,width))}
    val fallback=remember(pdf,index,width){
        if(width>pdf.baseWidth)pdf.cached(index,pdf.baseWidth) else if(width>160)pdf.cached(index,160) else null
    }
    var waiting by remember(pdf,index,width){mutableStateOf(false)}
    if(image==null && fallback==null)LaunchedEffect(pdf,index,width){delay(160);waiting=true}
    var failed by remember(pdf,index,width){mutableStateOf(false)}
    LaunchedEffect(pdf,index,width){
        try {if(image==null)image=pdf.render(index,width)}catch(e:CancellationException){throw e}catch(e:Exception){failed=true}
    }
    Box(mod,contentAlignment=Alignment.Center){
        val ready=image?:fallback
        if(ready!=null) Image(ready,"Page ${index+1}",Modifier.fillMaxWidth(),contentScale=ContentScale.FillWidth)
        else if(failed) Detail("Page unavailable") else if(waiting)CircularProgressIndicator(Modifier.size(28.dp))
    }
}
/** Reuse measured pages on a return trip to the library, including a quick
 * switch between books. A geometry or typography change invalidates the set. */
@Composable internal fun BoxWithConstraintsScope.readingLayout(s:State,b:Book?):Layout?{
    val density=LocalDensity.current
    // Compose's internal LRU isn't thread-safe. Cache final leaves ourselves.
    val measurer=rememberTextMeasurer(cacheSize=0)
    val news=titleFont.current
    val textStyle=TextStyle(
        fontFamily=if(s.sans)FontFamily.SansSerif else prose.current,
        fontSize=s.size.sp,lineHeight=(s.size*(1.22+s.spacing*.095)).sp,
        letterSpacing=0.sp,lineBreak=LineBreak.Simple, textAlign=TextAlign.Start
    )
    val columnWidth=(maxWidth-s.margin.dp*2).coerceIn(1.dp,680.dp)
    val pixels=with(density){columnWidth.roundToPx().coerceAtLeast(1)}
    val height=with(density){(maxHeight-208.dp).roundToPx().coerceAtLeast(1)}
    val recent=remember(measurer,textStyle,pixels,height,news){mutableListOf<Layout>()}
    return remember(recent,b,measurer,textStyle,pixels,height,news){
        if(b==null||b.pdf!=null)null else {
            val cached=recent.firstOrNull{it.book===b}
            val window=with(density){
                val lines=height/textStyle.lineHeight.toPx()+1
                (lines*pixels*2.85f/textStyle.fontSize.toPx()).toInt().coerceIn(320,5400)
            }
            val layout=cached?:Layout(b,measurer,textStyle,news,pixels,height,window)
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
    val marked=s.item("highlight$id")=="1"
    BoxWithConstraints(Modifier.fillMaxSize().background(p.bg)){
        val viewport=maxWidth
        DisposableEffect(layout){s.turns.clear();onDispose{}}
        val pos=s.position.coerceIn(0,b.length-1)
        val next=if(s.continuous && layout!=null){
            if(s.page+1<b.count)b.offset(s.page+1) else b.length
        }else layout?.page(pos)?.next ?: pos+1
        LaunchedEffect(b,pos,layout,s.reader,s.zoom,s.active,s.batterySaver){
            if(s.reader!==b || s.zoom>1f || !s.active || s.batterySaver)return@LaunchedEffect
            // A quick swipe or scrub cancels the old neighborhood before doing work.
            delay(90)
            if(b.pdf!=null){
                val direction=s.direction
                b.pdf.warm(pos+direction)
                if(b.pdf.cached(pos,b.pdf.baseWidth)!=null){
                    b.pdf.warm(pos-direction)
                    if(b.pdf.cached(pos,b.pdf.baseWidth)!=null && b.pdf.cached(pos+direction,b.pdf.baseWidth)!=null){
                        delay(220)
                        b.pdf.warm(pos+2*direction)
                    }
                }
            }else if(!s.continuous)layout?.warm(next)
        }
        fun turn(direction:Int){
            if(direction>0){
                if(next>=b.length){
                    s.put("done:"+b.id,"1")
                    s.message=if(b.cover==0)"End of book" else "End of sample"
                    return
                }
                s.turns.add(pos)
                s.jump(next,true)
            }else if(pos>0){
                val previous=if(s.continuous)b.offset((s.page-1).coerceAtLeast(0))
                    else s.turns.removeLastOrNull() ?: layout?.previous(pos) ?: pos-1
                s.jump(previous,true)
            }
        }
        val width=constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val density=LocalDensity.current.density
        val scope=rememberCoroutineScope()
        var delta by remember(pos,layout,s.continuous){mutableFloatStateOf(0f)}
        var settling by remember{mutableStateOf<Job?>(null)}
        val side by remember(pos,layout,s.continuous){derivedStateOf{delta.compareTo(0f)}}
        fun settle(direction:Int){
            settling?.cancel()
            val revision=s.requestScroll
            val target=if(direction>0&&next<b.length || direction<0&&pos>0)-direction*width else 0f
            if(s.continuous||!s.motion||target==delta){
                delta=0f
                if(direction!=0)turn(direction)
                return
            }
            settling=scope.launch{
                val fraction=(kotlin.math.abs(target-delta)/width).coerceAtMost(1f)
                animate(delta,target,animationSpec=tween(90+(130*fraction).toInt(),easing=LinearOutSlowInEasing)){x,_->delta=x}
                if(s.requestScroll==revision && s.reader===b && direction!=0)turn(direction)
                delta=0f
            }
        }
        val gesture=Modifier.draggable(rememberDraggableState{dx->
            val d=delta+dx
            delta=d.coerceIn(if(next>=b.length)0f else -width,if(pos==0)0f else width)
        },Orientation.Horizontal,enabled=s.zoom==1f&&s.selection==null,
            onDragStarted={settling?.cancel()},
            onDragStopped={velocity->
                val speed=velocity/density
                settle(when{
                    kotlin.math.abs(speed)>630 && kotlin.math.abs(delta)>6*density && speed*delta>0 -> -delta.compareTo(0f)
                    kotlin.math.abs(delta)>width*.23f && speed*delta.compareTo(0f)>-320 -> -delta.compareTo(0f)
                    else->0
                })
            })
        if(s.continuous)Continuous(s,b,layout,viewport)
        else Box(Modifier.fillMaxSize().clipToBounds().then(gesture).then(if(b.pdf!=null)Modifier.pinch(s) else Modifier)){
            val adjacent=when {
                side<0 && next<b.length -> next
                side>0 && pos>0 -> remember(pos,layout){s.turns.lastOrNull() ?: layout?.previous(pos) ?: pos-1}
                else -> null
            }
            for(n in listOfNotNull(pos,adjacent))key(n){
                val origin=if(n==pos)0f else if(n>pos)width else -width
                Box(Modifier.fillMaxSize().graphicsLayer{translationX=origin+delta}.clipToBounds()){
                    if(layout!=null){
                        Column(Modifier.fillMaxSize().pageTaps(s).verticalScroll(rememberScrollState()).padding(top=72.dp,bottom=128.dp),
                            horizontalAlignment=Alignment.CenterHorizontally){
                            ReadText(s,b,layout.page(n),layout,n)
                        }
                    }else if(b.pdf!=null)FixedPage(s,b.pdf,n,viewport,false)
                }
            }
        }
        AnimatedVisibility(!s.chrome,Modifier.align(Alignment.BottomCenter),enter=fadeIn(tween(ms*140)),exit=fadeOut(tween(ms*110))){
            Box(Modifier.background(p.bg).padding(12.dp)){Detail(if(b.pdf==null)b.label(pos)+"  ·  "+b.remaining(pos) else "${pos+1}  /  ${b.count}",12)}
        }
        AnimatedVisibility(s.chrome,Modifier.align(Alignment.TopCenter),enter=fadeIn(tween(ms*140))+slideInVertically(tween(ms*210)){-it/4},exit=fadeOut(tween(ms*130))){
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(p.bg,p.bg.copy(.0f)))).padding(16.dp,10.dp),verticalAlignment=Alignment.CenterVertically){
                Tap(Res.drawable.icx,"Close book",true){s.back()}
                Text(b.title,Modifier.weight(1f).padding(horizontal=6.dp),fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
                if(b.kind !in listOf("CBZ","CBR"))Tap(Res.drawable.icheadphones,"Listen"){s.listen()}
                val bump=remember{Animatable(1f)}
                LaunchedEffect(saved){
                    if(saved&&ms==1){bump.animateTo(1.22f,tween(90));bump.animateTo(1f,spring(.63f,620f))}
                    else bump.snapTo(1f)
                }
                Box(Modifier.scale(bump.value)){
                    Tap(if(saved)Res.drawable.icbookmarkfilled else Res.drawable.icbookmark,if(saved)"Remove bookmark" else "Bookmark page",true){s.toggle("bookmark$id");s.recordAnchor()}
                }
            }
        }
        AnimatedVisibility(s.chrome,Modifier.align(Alignment.BottomCenter),
            enter=fadeIn(tween(ms*165))+slideInVertically(tween(ms*230)){it/4},
            exit=fadeOut(tween(ms*125))+slideOutVertically(tween(ms*155)){it/5}){
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(p.bg.copy(0f),p.bg,p.bg)))
                .padding(12.dp,12.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Tap(Res.drawable.icarrowleft,"Previous page"){settle(-1)}
                    var target by remember(pos){mutableStateOf(pos.toFloat())}
                    var scrubbing by remember(pos){mutableStateOf(false)}
                    val progress by animateFloatAsState(target,if(s.motion&&!scrubbing)tween(210) else snap())
                    BoxWithConstraints(Modifier.weight(1f).height(48.dp),contentAlignment=Alignment.CenterStart){
                        val fraction=(progress/maxOf(1,b.length-1)).coerceIn(0f,1f)
                        Box(Modifier.padding(horizontal=6.dp).fillMaxWidth().height(4.dp).clip(CircleShape).background(p.ink.copy(.15f))){
                            Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(p.accent))
                        }
                        Box(Modifier.offset(x=(maxWidth-16.dp)*fraction).size(16.dp).shadow(3.dp,CircleShape).background(p.accent,CircleShape))
                        Slider(target,{scrubbing=true;target=it},Modifier.fillMaxWidth().alpha(0f).semantics{contentDescription="Page"},enabled=b.length>1,valueRange=0f..maxOf(1,b.length-1).toFloat(),
                        onValueChangeFinished={
                            scrubbing=false
                            val index=(target+.5f).toInt().coerceIn(0,b.length-1)
                            if(b.pdf!=null)s.move(index)
                            else{
                                var offset=index
                                while(offset>0&&!b.text[offset-1].isWhitespace())offset--
                                s.jump(offset)
                                target=offset.toFloat()
                            }
                        })
                    }
                    Detail(if(b.pdf==null)"  "+b.label(target.toInt()) else " ${(target+.5f).toInt()+1}/${b.count}",12)
                    Tap(Res.drawable.icarrowright,"Next page"){settle(1)}
                }
                Row(Modifier.frost().padding(6.dp,4.dp),verticalAlignment=Alignment.CenterVertically){
                    Tap(Res.drawable.iclist,"Contents"){s.panel=Panel.Contents}
                    if(b.pdf==null){
                        Tap(Res.drawable.icsearch,"Find text"){s.panel=Panel.Find}
                        Box(Modifier.size(48.dp).press("Appearance"){s.panel=Panel.Appearance},contentAlignment=Alignment.Center){H("Aa",21)}
                        Box(Modifier.background(if(marked)Color(0x58FCB430) else Color.Transparent,CircleShape)){
                            Tap(Res.drawable.ichighlighter,"Highlight text"){
                                if(s.selection!=null)s.savePassage()
                                else if(s.passages(b).any{it.at==pos}){
                                    s.selection=s.passages(b).first{it.at==pos};s.savePassage()
                                }else {
                                    s.toggle("highlight$id");s.recordAnchor()
                                    s.message=if(!marked)"First paragraph highlighted" else "Highlight removed"
                                }
                            }
                        }
                    }else{
                        Tap(Res.drawable.icsettings,"Appearance"){s.panel=Panel.Appearance}
                        Tap(Res.drawable.iczoomout,"Zoom out"){s.zoom=(s.zoom-.5f).coerceAtLeast(1f)}
                        Tap(Res.drawable.iczoomin,"Zoom in"){s.zoom=(s.zoom+.5f).coerceAtMost(3f)}
                    }
                    Tap(Res.drawable.icnotebookpen,"Notes"){s.panel=Panel.Notes}
                }
            }
        }
        s.selection?.let{selection->
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom=138.dp).frost().padding(horizontal=12.dp),
                horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically){
                Text(if(selection in s.passages(b))"Remove" else "Highlight",Modifier.press("Highlight selection"){s.savePassage()}.padding(12.dp))
                Text("Define",Modifier.press("Define selected word"){
                    s.define(b.text.substring(selection.at,selection.end).trim().take(120))
                }.padding(12.dp))
                Tap(Res.drawable.icbookmark,"Save passage"){
                    s.pin(b,selection.at,selection.at,b.text.substring(selection.at,selection.end))
                    s.clearSelection()
                }
                Tap(Res.drawable.icheadphones,"Listen from selection"){s.listen(selection.at)}
                Tap(Res.drawable.icx,"Clear selection"){s.clearSelection()}
            }
        }
    }
}

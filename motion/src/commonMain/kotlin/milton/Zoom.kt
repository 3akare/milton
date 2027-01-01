package milton

import androidx.compose.animation.core.*
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

internal const val MaxZoom=6f
/** The widest a page gets before the reader zooms in. In a wide window it stays a comfortable size. */
internal val Sheetful=860.dp
private fun wheelZoom(y:Float)=kotlin.math.exp(-y.coerceIn(-3f,3f)*.12f)
internal fun PointerEvent.zooms()=keyboardModifiers.isCtrlPressed||keyboardModifiers.isMetaPressed

/** What is on screen, as fractions of the page, at [width] device pixels per page. */
internal data class Visible(val box:Rect,val width:Float)
private class Sharp(val box:Rect,val width:Float,val image:ImageBitmap)

/** Recolor a white page for the reading theme. Dark inversion keeps each hue. */
internal fun pageFilter(p:Palette,theme:Int):ColorFilter? {
    if(theme==0)return null
    val lo=if(theme==1)Color.Black else p.bg
    val hi=if(theme==1)p.bg else p.ink
    if(theme==1)return ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        hi.red,0f,0f,0f,0f, 0f,hi.green,0f,0f,0f, 0f,0f,hi.blue,0f,0f, 0f,0f,0f,1f,0f)))
    // Invert, then rotate the hue half a turn: c' = 1 - (2/3)(r+g+b) + c
    val a=1/3f
    val b=-2/3f
    fun row(from:Float,to:Float,x:Float,y:Float,z:Float):List<Float>{
        val k=to-from
        return listOf(x*k,y*k,z*k,0f,(from+k)*255f)
    }
    return ColorFilter.colorMatrix(ColorMatrix((row(lo.red,hi.red,a,b,b)+row(lo.green,hi.green,b,a,b)+
        row(lo.blue,hi.blue,b,b,a)+listOf(0f,0f,0f,1f,0f)).toFloatArray()))
}

/** A page bitmap that never blanks. A cached or smaller rendering shows first.
 * Once movement stops, the visible part is redrawn at the screen's resolution. */
@Composable internal fun PageImage(pdf:Pdf,index:Int,mod:Modifier,filter:ColorFilter?=null,width:Int=pdf.baseWidth,
    visible:()->Visible?={null},onRatio:(Float)->Unit={},overlay:DrawScope.()->Unit={}){
    var image by remember(pdf,index,width){mutableStateOf(pdf.cached(index,width))}
    val fallback=remember(pdf,index,width){if(width>160)pdf.cached(index,160) else null}
    var failed by remember(pdf,index,width){mutableStateOf(false)}
    var slow by remember(pdf,index,width){mutableStateOf(false)}
    var sharp by remember(pdf,index){mutableStateOf<Sharp?>(null)}
    val view by rememberUpdatedState(visible)
    LaunchedEffect(pdf,index,width){
        if(image==null)coroutineScope{
            val wait=launch{delay(400);slow=true}
            try{image=pdf.render(index,width)}catch(e:CancellationException){throw e}catch(_:Exception){failed=true}
            wait.cancel()
            slow=false
        }
    }
    LaunchedEffect(image){image?.let{onRatio(it.height.toFloat()/it.width)}}
    LaunchedEffect(pdf,index){
        snapshotFlow{view()}.collectLatest{v->
            if(v==null)return@collectLatest // Moving. Keep the last tile until it settles.
            if(v.width<=pdf.baseWidth*1.06f){sharp=null;return@collectLatest}
            val old=sharp
            if(old!=null && abs(old.width/v.width-1)<.04f && old.box.left<=v.box.left+.001f && old.box.top<=v.box.top+.001f &&
                old.box.right>=v.box.right-.001f && old.box.bottom>=v.box.bottom-.001f)return@collectLatest
            delay(90)
            // A small margin hides the edge of the tile during a short pan.
            val dx=v.box.width*.12f
            val dy=v.box.height*.12f
            val box=Rect((v.box.left-dx).coerceAtLeast(0f),(v.box.top-dy).coerceAtLeast(0f),
                (v.box.right+dx).coerceAtMost(1f),(v.box.bottom+dy).coerceAtMost(1f))
            if(box.width<=0f||box.height<=0f)return@collectLatest
            try{
                pdf.tile(index,box,v.width.roundToInt())?.let{sharp=Sharp(box,v.width,it)}
            }catch(e:CancellationException){throw e}catch(_:Exception){}
        }
    }
    val picture=image?:fallback
    Box(mod.background(if(filter==null)Color.White else colors.current.bg).semantics{contentDescription="Page ${index+1}"}
        .drawWithCache{
            onDrawBehind{
                if(picture!=null)drawImage(picture,dstSize=IntSize(size.width.roundToInt(),size.height.roundToInt()),
                    colorFilter=filter,filterQuality=FilterQuality.Medium)
                sharp?.let{s->
                    drawIntoCanvas{canvas->
                        // Subpixel placement keeps the tile aligned with the page beneath it.
                        canvas.save()
                        canvas.translate(s.box.left*size.width,s.box.top*size.height)
                        canvas.scale(s.box.width*size.width/s.image.width,s.box.height*size.height/s.image.height)
                        canvas.drawImage(s.image,Offset.Zero,Paint().apply{colorFilter=filter;filterQuality=FilterQuality.Medium})
                        canvas.restore()
                    }
                }
                overlay()
            }
        },contentAlignment=Alignment.Center){
        if(failed)Detail("This page didn’t open") else if(picture==null&&slow)CircularProgressIndicator(Modifier.size(26.dp),strokeWidth=2.dp)
    }
}

/** Position of one page inside the viewport. Read in draw and gesture code only,
 * so a pinch or a pan never recomposes or lays the page out again. */
@Stable internal class Zoomer(private val s:State,private val live:()->Boolean){
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
    var width by mutableFloatStateOf(1f)
    var height by mutableFloatStateOf(1f)
    /** The widest the page may be at its normal size. */
    var most=Float.MAX_VALUE
    val paper get()=minOf(width,most)
    var ratio by mutableFloatStateOf(1.414f)
    var top=0f
    var bottom=0f
    var busy by mutableStateOf(false)
    private var job:Job?=null
    val zoom get()=if(live())s.zoom else 1f
    private fun spanX(z:Float):ClosedFloatingPointRange<Float> = (paper*z).let{if(it<=width+.5f)(width-it)/2..(width-it)/2 else width-it..0f}
    private fun spanY(z:Float):ClosedFloatingPointRange<Float> {
        val page=paper*ratio*z
        val room=height-top-bottom
        return if(page<=room)(top+(room-page)/2).let{it..it} else height-bottom-page..top
    }
    fun atX(z:Float=zoom)=if(busy)x else x.coerceIn(spanX(z))
    fun atY(z:Float=zoom)=if(busy)y else y.coerceIn(spanY(z))
    fun clamp(){if(!busy){x=atX();y=atY()}}
    fun stop(){
        job?.cancel()
        job=null
        val a=atX()
        val b=atY()
        x=a
        y=b
    }
    fun canPan(d:Offset):Boolean {
        val z=zoom
        if(abs(d.x)>abs(d.y)){
            val span=spanX(z)
            if(z<=1.001f)return false
            // At the edge of a zoomed page the same drag turns it.
            return if(d.x>0)x<span.endInclusive-1f else x>span.start+1f
        }
        return z>1.001f||spanY(z).let{it.endInclusive-it.start>1f}
    }
    fun pan(d:Offset){
        val z=zoom
        x=(x+d.x).coerceIn(spanX(z))
        y=(y+d.y).coerceIn(spanY(z))
    }
    fun pinch(center:Offset,move:Offset,factor:Float){
        val old=zoom
        // Give a little past either limit, then spring back on release.
        val soft=if(old<1f&&factor<1f || old>MaxZoom&&factor>1f)1f+(factor-1f)*.35f else factor
        val next=(old*soft).coerceIn(.72f,MaxZoom*1.25f)
        val from=center-move
        x=center.x-(from.x-x)*next/old
        y=center.y-(from.y-y)*next/old
        s.zoom=next
    }
    fun animateTo(scope:CoroutineScope,target:Float,focus:Offset,center:Offset=focus,motion:Boolean=true,raw:Boolean=false){
        // A released pinch can start outside the page's limits. Keep that position.
        if(raw){job?.cancel();job=null} else stop()
        val z0=zoom
        val x0=x
        val y0=y
        val z1=target.coerceIn(1f,MaxZoom).let{if(it<1.03f)1f else it}
        val x1=(center.x-(focus.x-x0)*z1/z0).coerceIn(spanX(z1))
        val y1=(center.y-(focus.y-y0)*z1/z0).coerceIn(spanY(z1))
        if(!motion){busy=false;s.zoom=z1;x=x1;y=y1;return}
        busy=true
        val visit=s.requestScroll
        job=scope.launch(start=CoroutineStart.UNDISPATCHED){
            try{
                animate(0f,1f,animationSpec=spring(1f,430f,.0005f)){t,_->
                    // A jump resets the zoom while the outgoing page is still settling.
                    if(s.requestScroll!=visit)throw CancellationException("Moved")
                    // Interpolating the scale geometrically keeps the focal point steady.
                    val z=z0*kotlin.math.exp(kotlin.math.ln(z1/z0)*t)
                    val k=if(abs(z1-z0)<.001f)t else (z-z0)/(z1-z0)
                    s.zoom=z
                    x=x0+(x1-x0)*k
                    y=y0+(y1-y0)*k
                }
                s.zoom=z1
            }finally{busy=false}
        }
    }
    fun fling(scope:CoroutineScope,velocity:Velocity,density:Density){
        stop()
        val spec=splineBasedDecay<Float>(density)
        job=scope.launch{
            val z=zoom
            launch{AnimationState(x,velocity.x).animateDecay(spec){x=value.coerceIn(spanX(z));if(x!=value)cancelAnimation()}}
            launch{AnimationState(y,velocity.y).animateDecay(spec){y=value.coerceIn(spanY(z));if(y!=value)cancelAnimation()}}
        }
    }
    fun toPage(p:Offset)=Offset((p.x-atX())/(paper*zoom),(p.y-atY())/(paper*ratio*zoom))
    fun visible():Visible? {
        if(!live()||busy||width<=1f)return null
        val z=zoom
        val w=paper*z
        val h=w*ratio
        val a=atX(z)
        val b=atY(z)
        val box=Rect((-a/w).coerceIn(0f,1f),(-b/h).coerceIn(0f,1f),((width-a)/w).coerceIn(0f,1f),((height-b)/h).coerceIn(0f,1f))
        return if(box.width<=0f||box.height<=0f)null else Visible(box,w)
    }
}

/** Zoom without a pinch or a double tap, for TalkBack and switch access. */
private fun zoomActions(s:State)=Modifier.semantics{
    customActions=listOf(CustomAccessibilityAction("Zoom in"){s.zoomStep=1;true},CustomAccessibilityAction("Zoom out"){s.zoomStep=-1;true})
}
/** One paginated fixed page. Pinch anywhere, pan and fling while zoomed, and
 * double-tap a column to fit it to the screen. */
@Composable internal fun FixedPage(s:State,b:Book,pdf:Pdf,n:Int,current:Boolean){
    val live by rememberUpdatedState(current)
    val zoomer=remember(pdf,n){Zoomer(s){live}.apply{ratio=pdf.ratio(n)}}
    val scope=rememberCoroutineScope()
    val density=LocalDensity.current
    val motion by rememberUpdatedState(s.motion)
    with(density){val room=if(s.computer)16.dp.toPx() else 70.dp.toPx();zoomer.top=room;zoomer.bottom=room;zoomer.most=Sheetful.toPx()}
    LaunchedEffect(zoomer){snapshotFlow{listOf(s.zoom,zoomer.width,zoomer.height,zoomer.ratio)}.collect{zoomer.clamp()}}
    LaunchedEffect(zoomer,s.zoomStep){
        val step=s.zoomStep
        if(current&&step!=0){
            s.zoomStep=0
            val middle=Offset(zoomer.width/2,zoomer.height/2)
            zoomer.animateTo(scope,stepped(s.zoom,step),middle,motion=motion)
        }
    }
    if(current)LaunchedEffect(zoomer){
        s.moves.collect{m->
            val step=with(density){when(m){Move.Down->90.dp.toPx();Move.Up->-90.dp.toPx();Move.Page->zoomer.height*.8f;Move.PageBack->-zoomer.height*.8f;else->0f}}
            if(step==0f)return@collect
            zoomer.stop()
            val from=zoomer.y
            zoomer.pan(Offset(0f,-step))
            val to=zoomer.y
            // At the end of the page, go to the next one.
            if(to==from)s.moves.tryEmit(if(step>0)Move.Next else Move.Previous)
            else if(motion)animate(from,to,animationSpec=tween(130)){y,_->zoomer.y=y}
        }
    }
    val marks=pageMarks(s,b,n)
    val filter=if(s.tint&&pdf.printed)pageFilter(colors.current,s.theme) else null
    Box(Modifier.fillMaxSize().then(if(current)zoomActions(s) else Modifier).onSizeChanged{
        zoomer.width=it.width.toFloat().coerceAtLeast(1f)
        zoomer.height=it.height.toFloat()
        zoomer.clamp()
    }.then(if(current)Modifier.grabHandles(s,n){zoomer.toPage(it)}.mouseSelect(s,b,n){zoomer.toPage(it)} else Modifier)
    .pointerInput(zoomer){
        detectTapGestures(onTap={at->pageTap(s,b,n,zoomer.toPage(at))},onDoubleTap={at->
            s.tick()
            if(s.zoom>1.02f)zoomer.animateTo(scope,1f,at,motion=motion)
            else scope.launch{
                // Text that is already analyzed can be fitted. Never wait for it here.
                val column=pdf.known(n)?.column(zoomer.toPage(at))
                if(column==null||column.width>.8f)zoomer.animateTo(scope,2.4f,at,motion=motion)
                else {
                    val z=(1f/(column.width+.05f)).coerceIn(1.4f,4f)
                    val focus=Offset(zoomer.atX()+column.center.x*zoomer.paper,at.y)
                    zoomer.animateTo(scope,z,focus,Offset(zoomer.width/2,at.y),motion)
                }
            }
        },onLongPress={at->scope.launch{grabWord(s,b,n,zoomer.toPage(at))}})
    }.pointerInput(zoomer){
        awaitPointerEventScope{
            while(true){
                val e=awaitPointerEvent()
                if(e.type!=PointerEventType.Scroll||!live)continue
                val c=e.changes.first()
                zoomer.stop()
                if(e.zooms()){
                    zoomer.pinch(c.position,Offset.Zero,wheelZoom(c.scrollDelta.y).coerceIn(1f/zoomer.zoom,MaxZoom/zoomer.zoom))
                    zoomer.clamp()
                    c.consume()
                }else{
                    val before=Offset(zoomer.x,zoomer.y)
                    zoomer.pan(-c.scrollDelta*s.wheel*density.density)
                    // Left over for turning the page once its end is reached.
                    if(Offset(zoomer.x,zoomer.y)!=before)c.consume()
                }
            }
        }
    }.pointerInput(zoomer){
        awaitEachGesture{
            val down=awaitFirstDown(false)
            zoomer.stop()
            val tracker=VelocityTracker()
            tracker.addPosition(down.uptimeMillis,down.position)
            var total=Offset.Zero
            var panning=false
            var pinched=false
            var yielded=false
            var complete=false
            try{
                while(true){
                    val event=awaitPointerEvent()
                    val held=event.changes.filter{it.pressed}
                    if(held.isEmpty())break
                    if(held.size>1&&live){
                        pinched=true
                        zoomer.busy=true
                        val factor=event.calculateZoom()
                        val center=event.calculateCentroid()
                        if(factor.isFinite()&&center.isSpecified)zoomer.pinch(center,event.calculatePan(),factor)
                        event.changes.forEach{it.consume()}
                        tracker.resetTracking()
                    }else if(!yielded){
                        val c=held.first()
                        val move=c.positionChange()
                        tracker.addPosition(c.uptimeMillis,c.position)
                        if(pinched){
                            zoomer.x+=move.x
                            zoomer.y+=move.y
                            c.consume()
                        }else if(panning){zoomer.pan(move);c.consume()}
                        else if(c.isConsumed)yielded=true
                        else {
                            total+=move
                            if(total.getDistance()>viewConfiguration.touchSlop){
                                if(zoomer.canPan(total)){panning=true;c.consume()} else yielded=true
                            }
                        }
                    }
                }
                complete=true
            }finally{if(!pinched||!complete)zoomer.busy=false}
            if(pinched){
                val middle=Offset(size.width/2f,size.height/2f)
                zoomer.animateTo(scope,s.zoom.coerceIn(1f,MaxZoom),middle,motion=motion,raw=true)
            }else if(panning){
                val v=tracker.calculateVelocity()
                if(motion)zoomer.fling(scope,v,this)
            }
        }
    }){
        PageImage(pdf,n,Modifier.markActions(s,b,n).layout{m,c->
            val w=zoomer.paper.roundToInt().coerceIn(1,c.maxWidth)
            val h=(w*zoomer.ratio).roundToInt().coerceAtLeast(1)
            val placed=m.measure(Constraints.fixed(w,h))
            layout(c.maxWidth,c.maxHeight){
                placed.placeWithLayer(0,0){
                    val z=zoomer.zoom
                    transformOrigin=TransformOrigin(0f,0f)
                    scaleX=z
                    scaleY=z
                    translationX=zoomer.atX(z)
                    translationY=zoomer.atY(z)
                }
            }
        },filter,visible={zoomer.visible()},onRatio={zoomer.ratio=it;zoomer.clamp()}){marks()}
    }
}

/** The keys that scroll a long column. */
@Composable internal fun ScrollKeys(s:State,list:LazyListState){
    val density=LocalDensity.current
    LaunchedEffect(list){
        s.moves.collect{m->
            val page=list.layoutInfo.viewportSize.height*.82f
            val step=with(density){when(m){Move.Down->90.dp.toPx();Move.Up->-90.dp.toPx();Move.Page->page;Move.PageBack->-page;else->0f}}
            if(step!=0f)list.animateScrollBy(step,tween(if(!s.motion)1 else if(kotlin.math.abs(step)==page)220 else 90,easing=if(kotlin.math.abs(step)==page)FastOutSlowInEasing else LinearEasing))
        }
    }
}
private fun stepped(zoom:Float,step:Int)=(zoom*if(step>0)1.5f else 1/1.5f).let{if(it<1.2f)1f else it.coerceAtMost(MaxZoom)}

/** Every fixed page in one column. The whole column zooms around the fingers. */
@Composable internal fun FixedColumn(s:State,b:Book,pdf:Pdf){
    val scope=rememberCoroutineScope()
    val density=LocalDensity.current
    val filter=if(s.tint&&pdf.printed)pageFilter(colors.current,s.theme) else null
    val ratios=remember(pdf){mutableStateMapOf<Int,Float>()}
    var base by remember{mutableIntStateOf(1)}
    var shift by remember{mutableFloatStateOf(0f)}
    // Lay out at the committed zoom. The live pinch is a single layer transform.
    var committed by remember{mutableFloatStateOf(s.zoom)}
    var pinch by remember{mutableFloatStateOf(1f)}
    var origin by remember{mutableStateOf(Offset.Zero)}
    var drift by remember{mutableStateOf(Offset.Zero)}
    val most=with(density){Sheetful.roundToPx()}
    fun paper()=minOf(base,most)
    fun bound(v:Float,z:Float=committed)=(paper()*z).let{if(it<=base)(base-it)/2 else v.coerceIn(base-it,0f)}
    key(s.requestScroll){
        val state=rememberLazyListState(s.position)
        LaunchedEffect(state){
            snapshotFlow{
                if(!state.isScrollInProgress)null
                else if(!state.canScrollForward)b.count-1
                else {
                    // Name the page that fills the middle of the screen.
                    val middle=(state.layoutInfo.viewportStartOffset+state.layoutInfo.viewportEndOffset)/2
                    state.layoutInfo.visibleItemsInfo.lastOrNull{it.offset<=middle}?.index
                }
            }.collect{i->if(i!=null&&s.reader===b&&i!=s.position)s.jump(i,fromScroll=true)}
        }
        suspend fun commit(center:Offset,factor:Float,move:Offset=Offset.Zero){
            val z=(committed*factor).coerceIn(1f,MaxZoom).let{if(it<1.03f&&factor<1f)1f else it}
            val real=z/committed
            val anchor=center-move
            val item=state.layoutInfo.visibleItemsInfo.lastOrNull{it.offset<=anchor.y}
            shift=bound(center.x-(anchor.x-bound(shift))*real,z)
            if(item!=null){
                val into=((anchor.y-item.offset)/item.size.coerceAtLeast(1)).coerceIn(0f,1f)*item.size*real
                state.requestScrollToItem(item.index,(into-center.y+state.layoutInfo.beforeContentPadding+state.layoutInfo.viewportStartOffset).roundToInt())
            }
            committed=z
            s.zoom=z
            pinch=1f
            drift=Offset.Zero
        }
        LaunchedEffect(s.zoomStep){
            val step=s.zoomStep
            if(step!=0){
                s.zoomStep=0
                commit(Offset(base/2f,state.layoutInfo.viewportSize.height/2f),stepped(committed,step)/committed)
            }
        }
        ScrollKeys(s,state)
        LaunchedEffect(Unit){snapshotFlow{s.zoom}.collect{if(it==1f&&committed!=1f&&pinch==1f){committed=1f;shift=0f}}}
        Box(Modifier.fillMaxSize().then(zoomActions(s)).clipToBounds().onSizeChanged{base=it.width.coerceAtLeast(1)}
        .pointerInput(state){
            awaitPointerEventScope{
                while(true){
                    val e=awaitPointerEvent(PointerEventPass.Initial)
                    if(e.type!=PointerEventType.Scroll)continue
                    val c=e.changes.first()
                    if(e.zooms()){
                        val at=c.position
                        val factor=wheelZoom(c.scrollDelta.y)
                        c.consume()
                        scope.launch{commit(at,factor)}
                    }else if(c.scrollDelta.x!=0f&&committed>1f)shift=bound(bound(shift)-c.scrollDelta.x*s.wheel*density.density)
                }
            }
        }.pointerInput(state){
            // Watch from outside the list. Two fingers belong to the pinch and a
            // sideways drag moves a zoomed column without stopping its scroll.
            awaitEachGesture{
                awaitFirstDown(false,PointerEventPass.Initial)
                var pinching=false
                var total=Offset.Zero
                while(true){
                    val event=awaitPointerEvent(PointerEventPass.Initial)
                    val held=event.changes.filter{it.pressed}
                    if(held.isEmpty())break
                    if(held.size>1){
                        val factor=event.calculateZoom()
                        val center=event.calculateCentroid(false)
                        if(!pinching){pinching=true;origin=center;drift=Offset.Zero}
                        if(factor.isFinite())pinch=(pinch*factor).coerceIn(.72f/committed,MaxZoom*1.2f/committed)
                        drift+=event.calculatePan()
                    }else if(!pinching && committed>1f){
                        val move=held.first().positionChange()
                        total+=move
                        if(total.getDistance()>viewConfiguration.touchSlop)shift=bound(bound(shift)+move.x)
                    }
                    if(pinching)event.changes.forEach{it.consume()}
                }
                if(pinching)scope.launch{commit(origin+drift,pinch,drift)}
            }
        }){
            LazyColumn(state=state,modifier=Modifier.fillMaxSize().graphicsLayer{
                if(pinch!=1f||drift!=Offset.Zero){
                    transformOrigin=TransformOrigin(0f,0f)
                    scaleX=pinch
                    scaleY=pinch
                    translationX=origin.x+drift.x-origin.x*pinch
                    translationY=origin.y+drift.y-origin.y*pinch
                }
            },contentPadding=PaddingValues(top=76.dp,bottom=148.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                items(b.count,key={it}){n->
                    val ratio=ratios[n]?:pdf.ratio(n)
                    val marks=pageMarks(s,b,n)
                    fun toPage(at:Offset)=Offset((at.x-bound(shift))/(paper()*committed),at.y/(paper()*committed*ratio))
                    PageImage(pdf,n,Modifier.fillMaxWidth().markActions(s,b,n).grabHandles(s,n){toPage(it)}.mouseSelect(s,b,n){toPage(it)}.pointerInput(pdf,n,ratio){
                        detectTapGestures(onTap={at->pageTap(s,b,n,toPage(at))},onDoubleTap={at->
                            s.tick()
                            val item=state.layoutInfo.visibleItemsInfo.find{it.index==n}
                            val y=at.y+(item?.offset?:0)-state.layoutInfo.viewportStartOffset
                            scope.launch{commit(Offset(at.x,y),if(committed>1.02f)1/committed else 2.2f)}
                        },onLongPress={at->scope.launch{grabWord(s,b,n,toPage(at))}})
                    }.layout{m,c->
                        val w=(minOf(c.maxWidth,most)*committed).roundToInt()
                        val placed=m.measure(Constraints.fixed(w,(w*ratio).roundToInt().coerceAtLeast(1)))
                        layout(c.maxWidth,placed.height){placed.place(bound(shift).roundToInt(),0)}
                    },filter,visible={
                        val item=state.layoutInfo.visibleItemsInfo.find{it.index==n}
                        if(state.isScrollInProgress||pinch!=1f||item==null||item.size<=0)null else {
                            val w=paper()*committed
                            val h=item.size.toFloat()
                            val offset=item.offset-state.layoutInfo.viewportStartOffset
                            val screen=state.layoutInfo.viewportSize.height
                            val box=Rect((-bound(shift)/w).coerceIn(0f,1f),(-offset/h).coerceIn(0f,1f),
                                ((base-bound(shift))/w).coerceIn(0f,1f),((screen-offset)/h).coerceIn(0f,1f))
                            if(box.width<=0f||box.height<=0f)null else Visible(box,w)
                        }
                    },onRatio={if(abs((ratios[n]?:0f)-it)>.0005f)ratios[n]=it}){marks()}
                }
            }
        }
    }
}

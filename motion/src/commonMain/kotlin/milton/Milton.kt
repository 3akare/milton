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
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import kotlin.time.TimeSource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.*
import milton.assets.*

internal data class Palette(val bg:Color,val ink:Color,val accent:Color,val glass:Color,val field:Color)
private val palettes=listOf(
    Palette(Color(0xFFFFFEFA),Color(0xFF18191C),Color(0xFF234E70),Color(0xFCFFFFFF),Color(0xFFF0F2F5)),
    Palette(Color(0xFFF8EED9),Color(0xFF382B1D),Color(0xFF75522B),Color(0xFCFFF9EC),Color(0xFFF0E3CA)),
    Palette(Color(0xFF202226),Color(0xFFF1F0EE),Color(0xFFA4D5FF),Color(0xFC32353B),Color(0xFF3C4048)),
    Palette(Color.Black,Color(0xFFF1F1F1),Color(0xFFB7DCFF),Color(0xFC1E1E20),Color(0xFF28282B))
)
internal fun paper(s:State)=palettes[s.theme].bg
internal val colors=compositionLocalOf{palettes.first()}
internal val titleFont=staticCompositionLocalOf<FontFamily>{FontFamily.Serif}
internal val prose=staticCompositionLocalOf<FontFamily>{FontFamily.Serif}
/** The font of labels and buttons, or null for the system's own. */
internal val face=staticCompositionLocalOf<FontFamily?>{null}
/** Letters without serifs, for a page or a small line above a title. */
internal val plain @Composable get()=face.current?:FontFamily.SansSerif
/** What the card at the top of the library says. A finished book has nothing to continue. */
internal fun invitation(percent:Int)=if(percent>=100)"Finished" else if(percent>0)"Continue reading" else "Start reading"
internal val moving=compositionLocalOf{true}
internal val muted:Color @Composable get()=colors.current.ink.copy(alpha=.68f)
internal fun Modifier.frost(radius:Int=32):Modifier=composed{
    val shape=RoundedCornerShape(radius.dp)
    shadow(7.dp,shape,clip=false,ambientColor=Color(0x33172539),spotColor=Color(0x30172539))
        .clip(shape).background(colors.current.glass)
        .background(Brush.linearGradient(listOf(Color.White.copy(.095f),Color.Transparent,colors.current.accent.copy(.038f))))
        .border(1.dp,Brush.linearGradient(listOf(Color.White.copy(.68f),Color.White.copy(.08f),Color.White.copy(.37f))),shape)
}
internal fun Modifier.press(desc:String,scale:Float=.94f,long:(()->Unit)?=null,action:()->Unit): Modifier=composed {
    val events=remember{MutableInteractionSource()}
    val pressure=remember { Animatable(0f) }
    val motion=moving.current
    LaunchedEffect(events,motion) {
        pressure.snapTo(0f)
        if(motion)events.interactions.collectLatest { event ->
            when(event){
                is PressInteraction.Press -> pressure.animateTo(1f,tween(75))
                is PressInteraction.Release -> {
                    // A short tap in a scrolling parent can start and finish in one frame.
                    if(pressure.value<.52f)pressure.animateTo(.65f,tween(45))
                    pressure.animateTo(0f,spring(.78f,560f))
                }
                is PressInteraction.Cancel -> pressure.animateTo(0f,tween(90))
            }
        }
    }
    val held by events.collectIsFocusedAsState()
    graphicsLayer {
        val amount=pressure.value
        scaleX=1-(1-scale)*amount
        scaleY=scaleX
        alpha=1-.16f*amount.coerceIn(0f,1f)
    }.semantics{contentDescription=desc}.combinedClickable(
        interactionSource=events,indication=null,role=Role.Button,onLongClick=long,onClick=action)
        .then(if(desk.current&&held&&byKey.value)Modifier.border(2.dp,colors.current.accent,RoundedCornerShape(8.dp)) else Modifier)
}
@Composable internal fun Glyph(r:DrawableResource,n:Int=22,c:Color=colors.current.ink){
    Icon(painterResource(r),null,Modifier.size(n.dp),tint=c)
}
/** Shows a button's name when a mouse rests on it. Only a computer has one. */
internal val hint=staticCompositionLocalOf<(@Composable (String,@Composable ()->Unit)->Unit)?>{null}
@Composable internal fun Tap(r:DrawableResource,label:String,glass:Boolean=false,fn:()->Unit){
    // A mouse is finer than a finger.
    val button=@Composable{if(desk.current)Box(Modifier.size(34.dp).press(label,.94f,action=fn).hover(),contentAlignment=Alignment.Center){Glyph(r,19)}
        else Box(Modifier.size(48.dp).press(label,.88f,action=fn).then(if(glass) Modifier.frost() else Modifier),contentAlignment=Alignment.Center){ Glyph(r) }}
    hint.current?.invoke(label,button)?:button()
}
@Composable internal fun H(text:String,n:Int=26,max:Int=2){
    Text(text,fontFamily=titleFont.current,fontSize=n.sp,lineHeight=(n+3).sp,letterSpacing=(-n*.028f).sp,maxLines=max,overflow=TextOverflow.Ellipsis)
}
@Composable internal fun Detail(t:String,n:Int=14){
    Text(t,fontSize=n.sp,lineHeight=(n+4).sp,color=muted,maxLines=2,overflow=TextOverflow.Ellipsis)
}
/** Load a cover when it first appears, then keep it in a bounded cache. */
@Composable private fun coverImage(b:Book):ImageBitmap? {
    if(b.cover!=0)return null
    val (cache,load)=coverSource.current?:return null
    var image by remember(b.id){mutableStateOf(cache.peek(b.id))}
    if(image==null)LaunchedEffect(b.id){
        val loaded=try{load(b.id)}catch(e:CancellationException){throw e}catch(_:Exception){null}
        if(loaded!=null){cache.keep(b.id,loaded);image=loaded}
    }
    return image
}
internal val coverSource=staticCompositionLocalOf<Pair<Covers,suspend (String)->ImageBitmap?>?>{null}
@Composable internal fun artwork(b:Book)=(b.artwork?:coverImage(b))?.let{remember(it){BitmapPainter(it)}}?:
    when(b.cover){
        1->Res.drawable.cover1;2->Res.drawable.cover2;3->Res.drawable.cover3
        4->Res.drawable.cover4;5->Res.drawable.cover5;6->Res.drawable.cover6;else->null
    }?.let{painterResource(it)}

@Composable internal fun Cover(b:Book,mod:Modifier){
    val image=artwork(b)
    val shape=RoundedCornerShape(3.dp,6.dp,6.dp,3.dp)
    // A computer trims a page that is nearly a cover's shape, and lays any other on white paper.
    val shaped=image?.intrinsicSize?.let{it.width/it.height}?:0f
    val page=desk.current&&b.cover==0&&image!=null
    Box(mod.aspectRatio(2/3f).shadow(5.dp,shape).clip(shape).background(if(page)Color.White else Color(0xFF24405A))){
        // The foot of a wider page carries on below it, in its own paper's color.
        if(page&&shaped in .74f.. .85f)Image(image!!,null,Modifier.fillMaxSize(),alignment=Alignment.BottomCenter,contentScale=ContentScale.Crop)
        if(image!=null) Image(image,null,Modifier.fillMaxSize(),alignment=if(page&&shaped<.85f)Alignment.TopCenter else Alignment.Center,
            contentScale=if(b.cover!=0||page&&shaped in .6f.. .74f)ContentScale.Crop else ContentScale.Fit)
        else Column(Modifier.padding(8.dp),verticalArrangement=Arrangement.Center){
            Glyph(Res.drawable.icfiletext,24,Color.White)
            Text(b.title,color=Color.White,fontFamily=titleFont.current,fontSize=18.sp,maxLines=5)
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(.26f),.02f to Color.Transparent,.04f to Color.White.copy(.14f),.05f to Color.Black.copy(.2f),.08f to Color.Transparent)))
    }
}
/** The share read, inside the ring that shows it. */
@Composable internal fun Ring(n:Int){
    val fraction by animateFloatAsState(n/100f,if(moving.current)tween(420) else snap())
    val p=colors.current
    // Grow with large text, up to a point, so the number always fits inside.
    val scale=androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f,1.4f)
    Box(Modifier.size((52*scale).dp).drawBehind{
        val line=3.5.dp.toPx()
        val at=Offset(line/2,line/2)
        val area=androidx.compose.ui.geometry.Size(size.width-line,size.height-line)
        drawArc(p.ink.copy(.13f),0f,360f,false,at,area,style=androidx.compose.ui.graphics.drawscope.Stroke(line))
        if(fraction>0f)drawArc(p.accent,-90f,360*fraction,false,at,area,
            style=androidx.compose.ui.graphics.drawscope.Stroke(line,cap=StrokeCap.Round))
    },contentAlignment=Alignment.Center){
        val fit=scale/androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
        val size=(if(n<100)17 else 15)*fit
        // Text boxes leave uneven room above and below digits, so center the digits themselves.
        Layout({
            Text(n.toString(),fontSize=size.sp,fontWeight=FontWeight.Medium,maxLines=1,softWrap=false,
                style=androidx.compose.ui.text.TextStyle(fontFeatureSettings="tnum"))
            Text("%",fontSize=(8*fit).sp,fontWeight=FontWeight.Medium,color=muted,maxLines=1,softWrap=false)
        },Modifier.fillMaxSize().clearAndSetSemantics{contentDescription="$n% read"}){parts,limits->
            val (digits,sign)=parts.map{it.measure(androidx.compose.ui.unit.Constraints())}
            val gap=1.dp.roundToPx()
            val base=(limits.maxHeight/2f+size.sp.toPx()*.356f).toInt()
            layout(limits.maxWidth,limits.maxHeight){
                val left=(limits.maxWidth-digits.width-gap-sign.width)/2
                digits.place(left,base-digits[androidx.compose.ui.layout.FirstBaseline])
                sign.place(left+digits.width+gap,base-sign[androidx.compose.ui.layout.FirstBaseline])
            }
        }
    }
}
@Composable internal fun Progress(n:Int,width:Int){
    val fraction by animateFloatAsState(n/100f,if(moving.current)tween(240) else snap())
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
        Box(Modifier.width(width.dp).height(4.dp).clip(CircleShape).background(colors.current.ink.copy(alpha=.12f))){
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(colors.current.accent))
        }
        Detail("$n%",13)
    }
}
@Composable internal fun Milton(s:State,import:()->Unit){
    val dark=androidx.compose.foundation.isSystemInDarkTheme()
    if(s.systemDark!=dark)s.systemDark=dark
    val dest=palettes[s.theme]
    @Composable fun tone(c:Color)=animateColorAsState(c,if(s.motion)tween(210) else snap()).value
    val palette=Palette(tone(dest.bg),tone(dest.ink),tone(dest.accent),tone(dest.glass),tone(dest.field))
    val news=FontFamily(Font(Res.font.news))
    val novel=FontFamily(Font(Res.font.novel))
    val labels=face.current
    val base=MaterialTheme.typography
    // Material spaces its letters for small print. At these sizes the words fall apart.
    val type=Typography(bodyLarge=base.bodyLarge.copy(fontFamily=labels?:base.bodyLarge.fontFamily,letterSpacing=0.sp))
    MaterialTheme(typography=type,colorScheme=if(s.theme<2)lightColorScheme(primary=palette.accent) else darkColorScheme(primary=palette.accent)){
        CompositionLocalProvider(colors provides palette,LocalContentColor provides palette.ink,
            moving provides s.motion,coverSource provides s.loadCover?.let{s.covers to it},titleFont provides news,prose provides novel,desk provides s.computer){
            val mouse=if(!s.computer)Modifier else Modifier.pointerInput(s){
                awaitPointerEventScope{while(true){
                    val e=awaitPointerEvent(PointerEventPass.Initial)
                    e.changes.firstOrNull()?.let{s.pointer=it.position;if(s.pressed!=it.pressed)s.pressed=it.pressed}
                    if(e.type==PointerEventType.Press)byKey.value=false
                }}
            }
            BoxWithConstraints(Modifier.fillMaxSize().background(palette.bg).safeDrawingPadding().imePadding().then(mouse)){
                val book=s.reader?:s.books.firstOrNull{it.id==s.recent&&!it.stub}
                val layout=readingLayout(s,book)
                val opening=updateTransition(s.reader!=null,label="Reading")
                LaunchedEffect(s.reader,s.active,s.panel){
                    val current=s.reader
                    if(current!=null && s.active && s.panel==null){
                        var start=TimeSource.Monotonic.markNow()
                        try{
                            while(true){
                                delay(30000)
                                s.recordTime(current,start.elapsedNow().inWholeSeconds.toInt())
                                start=TimeSource.Monotonic.markNow()
                            }
                        }finally{s.recordTime(current,start.elapsedNow().inWholeSeconds.toInt())}
                    }
                }
                var drag by remember { mutableFloatStateOf(0f) }
                var tracking by remember { mutableStateOf(false) }
                val pull by animateFloatAsState(drag,if(tracking||!s.motion)snap() else spring(.88f,540f))
                val travel by opening.animateFloat(transitionSpec={
                    if(!s.motion)snap() else if(targetState)tween(270,easing=LinearOutSlowInEasing)
                    else tween(205,easing=FastOutLinearInEasing)
                },label="Cover expansion"){if(it)1f else 0f}
                val screenHeight=constraints.maxHeight.coerceAtLeast(1).toFloat()
                val screenWidth=constraints.maxWidth.coerceAtLeast(1).toFloat()
                val root=remember{mutableStateOf(Offset.Zero)}
                val swipe=Modifier.pointerInput(book,s.motion){
                    awaitEachGesture{
                        val down=awaitFirstDown(false,PointerEventPass.Initial)
                        val edge=down.position.y<64.dp.toPx()
                        if(s.listening||s.panel!=null||s.reader==null||s.selection!=null||
                            (!edge && (s.continuous||s.zoom>1f||book?.pdf!=null)))return@awaitEachGesture
                        try{
                            while(true){
                                val event=awaitPointerEvent(PointerEventPass.Initial)
                                if(event.changes.size!=1)break
                                val c=event.changes.first()
                                val d=c.position-down.position
                                if(!tracking){
                                    if(kotlin.math.abs(d.x)>viewConfiguration.touchSlop || d.y < -viewConfiguration.touchSlop ||
                                        c.uptimeMillis-down.uptimeMillis>300)break
                                    if(d.y>viewConfiguration.touchSlop)tracking=true
                                }
                                if(tracking){
                                    c.consume()
                                    drag=d.y.coerceAtLeast(0f)
                                }
                                if(!c.pressed){
                                    if(tracking && drag>minOf(94.dp.toPx(),screenHeight*.17f)){s.tick();s.back()}
                                    break
                                }
                            }
                        }finally{tracking=false;drag=0f}
                    }
                }
                var shelfBook by remember { mutableStateOf(s.recent) }
                LaunchedEffect(opening.currentState,opening.targetState,s.recent){
                    // Never reorder the visible covers underneath an opening book.
                    if(opening.currentState==opening.targetState)shelfBook=s.recent
                }
                LaunchedEffect(s.reader,book,layout,s.batterySaver,s.active){
                    if(s.reader==null && book!=null && !s.batterySaver && s.active){
                        delay(240)
                        val anchor=s.resume(book)
                        book.pdf?.warm(anchor)?:layout?.warm(anchor)
                    }
                }
                // Fade the cover grid first to keep its lettering from showing through prose.
                // Read the animated value only in the layer, never recompose the shelf per frame.
                val shelfAlpha by opening.animateFloat(transitionSpec={
                    if(!s.motion)snap() else if(targetState)tween(95) else tween(120,delayMillis=35)
                },label="Shelf visibility"){if(it)0f else 1f}
                Box(Modifier.fillMaxSize().onGloballyPositioned{root.value=it.positionInRoot()}
                    .graphicsLayer{alpha=maxOf(shelfAlpha,(pull/screenHeight*3f).coerceIn(0f,1f),s.leaving.coerceIn(0f,1f))}
                    .then(if(s.reader!=null)Modifier.clearAndSetSemantics{} else Modifier)){
                    if(s.computer)Bench(s,shelfBook,import) else Library(s,shelfBook,import)
                }
                // Keep the outgoing reader mounted until its return to the shelf finishes.
                if(opening.targetState || opening.currentState || travel>0f){
                    if(book!=null)key(book.id){
                        val rect=if(s.reader==null)s.coverBounds[book.id]?:s.origin else s.origin
                        val hasCover=rect!=null && rect.width>1 && rect.height>1
                        val painter=if(hasCover&&s.motion)artwork(book) else null
                        Box(Modifier.fillMaxSize().then(swipe).graphicsLayer{
                            val t=travel.coerceIn(0f,1f)
                            val shrink=if(s.motion)maxOf(pull/screenHeight,s.leaving*.12f).coerceIn(0f,.28f) else 0f
                            val partial=1f-t
                            val start=if(hasCover)rect!! else null
                            scaleX=(1f-(1f-(start?.width?.div(screenWidth)?:.95f))*partial)*(1f-shrink)
                            scaleY=(1f-(1f-(start?.height?.div(screenHeight)?:.95f))*partial)*(1f-shrink)
                            translationX=if(start==null)0f else (start.center.x-root.value.x-screenWidth/2)*partial
                            translationY=(if(start==null)0f else (start.center.y-root.value.y-screenHeight/2)*partial)+shrink*screenHeight*.78f
                            alpha=if(hasCover)1f else t
                            clip=true
                            shape=RoundedCornerShape((partial*16+shrink*100).dp)
                        }.background(palette.bg)){
                            Box(Modifier.matchParentSize().graphicsLayer{
                                alpha=if(painter==null)1f else ((travel-.68f)/.28f).coerceIn(0f,1f)
                            }.padding(top=bookTop)){Reader(s,book,layout)}
                            if(painter!=null && travel<.76f){
                                Image(painter,null,Modifier.matchParentSize().graphicsLayer{
                                    alpha=((.76f-travel)/.32f).coerceIn(0f,1f)
                                },contentScale=ContentScale.Crop)
                            }
                        }
                    }
                }
                if(s.computer)Overlays(s) else Sheets(s)
                if(s.message!=""){
                    LaunchedEffect(s.message){ delay(maxOf(2100L,s.message.length*60L));s.message="" }
                    Text(s.message,Modifier.align(Alignment.BottomCenter).padding(16.dp,if(s.computer)56.dp else 104.dp).frost().padding(18.dp,12.dp))
                }
            }
        }
    }
}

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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
internal val colors=compositionLocalOf{palettes.first()}
internal val titleFont=staticCompositionLocalOf<FontFamily>{FontFamily.Serif}
internal val prose=staticCompositionLocalOf<FontFamily>{FontFamily.Serif}
internal val moving=compositionLocalOf{true}
internal val muted:Color @Composable get()=colors.current.ink.copy(alpha=.68f)
internal fun Modifier.frost(radius:Int=32):Modifier=composed{
    val shape=RoundedCornerShape(radius.dp)
    shadow(7.dp,shape,clip=false,ambientColor=Color(0x33172539),spotColor=Color(0x30172539))
        .clip(shape).background(colors.current.glass).border(1.dp,Color.White.copy(alpha=.32f),shape)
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
    graphicsLayer {
        val amount=pressure.value
        scaleX=1-(1-scale)*amount
        scaleY=scaleX
        alpha=1-.16f*amount.coerceIn(0f,1f)
    }.semantics{contentDescription=desc}.combinedClickable(
        interactionSource=events,indication=null,role=Role.Button,onLongClick=long,onClick=action)
}
@Composable internal fun Glyph(r:DrawableResource,n:Int=22,c:Color=colors.current.ink){
    Icon(painterResource(r),null,Modifier.size(n.dp),tint=c)
}
@Composable internal fun Tap(r:DrawableResource,label:String,glass:Boolean=false,fn:()->Unit){
    Box(Modifier.size(48.dp).press(label,.88f,action=fn).then(if(glass) Modifier.frost() else Modifier),contentAlignment=Alignment.Center){ Glyph(r) }
}
@Composable internal fun H(text:String,n:Int=26,max:Int=2){
    Text(text,fontFamily=titleFont.current,fontSize=n.sp,lineHeight=(n+3).sp,letterSpacing=(-n*.028f).sp,maxLines=max,overflow=TextOverflow.Ellipsis)
}
@Composable internal fun Detail(t:String,n:Int=14){
    Text(t,fontSize=n.sp,lineHeight=(n+4).sp,color=muted,maxLines=2,overflow=TextOverflow.Ellipsis)
}
@Composable internal fun artwork(b:Book)=b.artwork?.let{remember(it){BitmapPainter(it)}}?:
    when(b.cover){
        1->Res.drawable.cover1;2->Res.drawable.cover2;3->Res.drawable.cover3
        4->Res.drawable.cover4;5->Res.drawable.cover5;6->Res.drawable.cover6;else->null
    }?.let{painterResource(it)}

@Composable internal fun Cover(b:Book,mod:Modifier){
    val image=artwork(b)
    val shape=RoundedCornerShape(3.dp,6.dp,6.dp,3.dp)
    Box(mod.aspectRatio(2/3f).shadow(5.dp,shape).clip(shape).background(Color(0xFF24405A))){
        if(image!=null) Image(image,null,Modifier.fillMaxSize(),contentScale=if(b.artwork==null)ContentScale.Crop else ContentScale.Fit)
        else Column(Modifier.padding(8.dp),verticalArrangement=Arrangement.Center){
            Glyph(Res.drawable.icfiletext,24,Color.White)
            Text(b.title,color=Color.White,fontFamily=titleFont.current,fontSize=18.sp,maxLines=5)
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(.26f),.02f to Color.Transparent,.04f to Color.White.copy(.14f),.05f to Color.Black.copy(.2f),.08f to Color.Transparent)))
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
    val dest=palettes[s.theme]
    @Composable fun tone(c:Color)=animateColorAsState(c,if(s.motion)tween(210) else snap()).value
    val palette=Palette(tone(dest.bg),tone(dest.ink),tone(dest.accent),tone(dest.glass),tone(dest.field))
    val news=FontFamily(Font(Res.font.news))
    val novel=FontFamily(Font(Res.font.novel))
    MaterialTheme(colorScheme=if(s.theme<2)lightColorScheme(primary=palette.accent) else darkColorScheme(primary=palette.accent)){
        CompositionLocalProvider(colors provides palette,LocalContentColor provides palette.ink,
            moving provides s.motion,titleFont provides news,prose provides novel){
            BoxWithConstraints(Modifier.fillMaxSize().background(palette.bg).safeDrawingPadding().imePadding()){
                val book=s.reader?:s.books.firstOrNull{it.id==s.recent}
                val layout=readingLayout(s,book)
                val opening=updateTransition(s.reader!=null,label="Reading")
                var shelfBook by remember { mutableStateOf(s.recent) }
                LaunchedEffect(opening.currentState,opening.targetState,s.recent){
                    // Never reorder the visible covers underneath an opening book.
                    if(opening.currentState==opening.targetState)shelfBook=s.recent
                }
                LaunchedEffect(s.reader,book,layout){
                    if(s.reader==null && book!=null){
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
                Box(Modifier.fillMaxSize().graphicsLayer{alpha=shelfAlpha}
                    .then(if(s.reader!=null)Modifier.clearAndSetSemantics{} else Modifier)){
                    Library(s,shelfBook,import)
                }
                opening.AnimatedVisibility(visible={it},
                    enter=fadeIn(tween(if(s.motion)150 else 0,delayMillis=if(s.motion)38 else 0))+scaleIn(tween(if(s.motion)200 else 0),initialScale=.983f),
                    exit=fadeOut(tween(if(s.motion)105 else 0))+scaleOut(tween(if(s.motion)155 else 0),targetScale=.989f)){
                    if(book!=null)key(book.id){Reader(s,book,layout)}
                }
                Sheets(s)
                if(s.message!=""){
                    LaunchedEffect(s.message){ delay(2100);s.message="" }
                    Text(s.message,Modifier.align(Alignment.BottomCenter).padding(16.dp,104.dp).frost().padding(18.dp,12.dp))
                }
            }
        }
    }
}

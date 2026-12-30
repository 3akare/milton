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
    var image by remember(pdf,index,width){mutableStateOf<ImageBitmap?>(null)}
    var failed by remember(pdf,index,width){mutableStateOf(false)}
    LaunchedEffect(pdf,index,width){
        try {image=pdf.render(index,width)}catch(e:CancellationException){throw e}catch(e:Exception){failed=true}
    }
    Box(mod,contentAlignment=Alignment.Center){
        val ready=image
        if(ready!=null) Image(ready,"Page ${index+1}",Modifier.fillMaxWidth(),contentScale=ContentScale.FillWidth)
        else if(failed) Detail("Page unavailable") else CircularProgressIndicator(Modifier.size(28.dp))
    }
}
@Composable internal fun Reader(s:State,b:Book){
    val p=colors.current
    val ms=if(s.motion)1 else 0
    val id=b.key(s.position)
    val saved=s.item("bookmark$id")=="1"
    val marked=s.item("highlight$id")=="1"
    val density=LocalDensity.current
    val measurer=rememberTextMeasurer(cacheSize=4)
    val news=titleFont.current
    val textStyle=TextStyle(
        fontFamily=if(s.sans)FontFamily.SansSerif else prose.current,
        fontSize=s.size.sp,lineHeight=(s.size*(1.22+s.spacing*.095)).sp,
        letterSpacing=0.sp,lineBreak=LineBreak.Simple, textAlign=TextAlign.Start
    )
    BoxWithConstraints(Modifier.fillMaxSize().background(p.bg)){
        val viewport=with(density){maxWidth.toPx()}
        val columnWidth=(maxWidth-s.margin.dp*2).coerceIn(1.dp,680.dp)
        val pixels=with(density){columnWidth.roundToPx().coerceAtLeast(1)}
        val height=with(density){(maxHeight-208.dp).roundToPx().coerceAtLeast(1)}
        val layout=remember(b,measurer,textStyle,pixels,height,news){
            if(b.pdf!=null)null else Layout(b,measurer,textStyle,news,pixels,height)
        }
        DisposableEffect(layout){s.turns.clear();onDispose{}}
        val pos=s.position.coerceIn(0,b.length-1)
        val next=layout?.page(pos)?.next ?: pos+1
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
                val previous=s.turns.removeLastOrNull() ?: layout?.previous(pos) ?: pos-1
                s.jump(previous,true)
            }
        }
        val gesture=Modifier.pointerInput(s.zoom,pos,layout){
            if(s.zoom==1f){
                var dx=0f
                detectHorizontalDragGestures(onDragStart={dx=0f},onDragEnd={
                    if(kotlin.math.abs(dx)>48.dp.toPx())turn(if(dx<0)1 else -1)
                }){_,d->dx+=d}
            }
        }
        AnimatedContent(pos,modifier=gesture,transitionSpec={
            val sign=if(targetState>initialState)1 else -1
            (fadeIn(tween(ms*190))+slideInHorizontally(tween(ms*240)){it*sign/7})
                .togetherWith(fadeOut(tween(ms*140))+slideOutHorizontally(tween(ms*185)){-it*sign/8})
        }){n->
            val scroller=rememberScrollState()
            val clickArea=Modifier.fillMaxSize().combinedClickable(
                interactionSource=remember{MutableInteractionSource()},indication=null,
                onClick={s.chrome=!s.chrome},onLongClick={s.panel=Panel.Notes})
            if(layout!=null){
                val leaf=layout.page(n)
                val highlighted=s.item("highlight"+b.key(n))=="1"
                val marker by animateColorAsState(if(highlighted) Color(0x69EDA824) else Color.Transparent,tween(ms*180))
                val styled=buildAnnotatedString{
                    append(leaf.content)
                    if(leaf.paragraphEnd>leaf.prefix)addStyle(SpanStyle(background=marker),leaf.prefix,leaf.paragraphEnd)
                    if(s.match.isNotEmpty()){
                        val hit=leaf.content.text.indexOf(s.match,leaf.prefix,true)
                        if(hit>=0)addStyle(SpanStyle(background=Color(0x6676ACFF)),hit,hit+s.match.length)
                    }
                }
                Column(clickArea.verticalScroll(scroller).padding(top=72.dp,bottom=128.dp),
                    horizontalAlignment=Alignment.CenterHorizontally){
                    Text(styled,Modifier.width(columnWidth),style=textStyle,color=p.ink)
                }
            }else if(b.pdf!=null){
                Box(clickArea.verticalScroll(scroller).horizontalScroll(rememberScrollState()).padding(vertical=70.dp)){
                    val width=androidx.compose.ui.platform.LocalDensity.current
                    PdfView(b.pdf,n,if(s.zoom>1)1850 else 1080,Modifier.width(with(width){(viewport*s.zoom).toDp()}))
                }
            }
        }
        AnimatedVisibility(!s.chrome,Modifier.align(Alignment.BottomCenter),enter=fadeIn(tween(ms*140)),exit=fadeOut(tween(ms*110))){
            Box(Modifier.background(p.bg).padding(12.dp)){Detail(if(b.pdf==null)b.label(pos) else "${pos+1}  /  ${b.count}",12)}
        }
        AnimatedVisibility(s.chrome,Modifier.align(Alignment.TopCenter),enter=fadeIn(tween(ms*140))+slideInVertically(tween(ms*210)){-it/4},exit=fadeOut(tween(ms*130))){
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(p.bg,p.bg.copy(.0f)))).padding(16.dp,10.dp),verticalAlignment=Alignment.CenterVertically){
                Tap(Res.drawable.icx,"Close book",true){s.back()}
                Text(b.title,Modifier.weight(1f).padding(horizontal=6.dp),fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
                val bump=remember{Animatable(1f)}
                LaunchedEffect(saved){
                    if(saved&&ms==1){bump.animateTo(1.22f,tween(90));bump.animateTo(1f,spring(.63f,620f))}
                    else bump.snapTo(1f)
                }
                Box(Modifier.scale(bump.value)){
                    Tap(if(saved)Res.drawable.icbookmarkfilled else Res.drawable.icbookmark,"Bookmark page",true){s.toggle("bookmark$id");s.recordAnchor()}
                }
            }
        }
        AnimatedVisibility(s.chrome,Modifier.align(Alignment.BottomCenter),
            enter=fadeIn(tween(ms*165))+slideInVertically(tween(ms*230)){it/4},
            exit=fadeOut(tween(ms*125))+slideOutVertically(tween(ms*155)){it/5}){
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(p.bg.copy(0f),p.bg,p.bg)))
                .padding(12.dp,12.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Tap(Res.drawable.icarrowleft,"Previous page"){turn(-1)}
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
                    Tap(Res.drawable.icarrowright,"Next page"){turn(1)}
                }
                Row(Modifier.frost().padding(6.dp,4.dp),verticalAlignment=Alignment.CenterVertically){
                    Tap(Res.drawable.iclist,"Contents"){s.panel=Panel.Contents}
                    if(b.pdf==null){
                        Tap(Res.drawable.icsearch,"Find text"){s.panel=Panel.Find}
                        Box(Modifier.size(48.dp).press("Appearance"){s.panel=Panel.Appearance},contentAlignment=Alignment.Center){H("Aa",21)}
                        Box(Modifier.background(if(marked)Color(0x58FCB430) else Color.Transparent,CircleShape)){
                            Tap(Res.drawable.ichighlighter,"Highlight first paragraph"){
                                s.toggle("highlight$id");s.recordAnchor();s.message=if(!marked)"First paragraph highlighted" else "Highlight removed"
                            }
                        }
                    }else{
                        Tap(Res.drawable.iczoomout,"Zoom out"){s.zoom=(s.zoom-.5f).coerceAtLeast(1f)}
                        Tap(Res.drawable.iczoomin,"Zoom in"){s.zoom=(s.zoom+.5f).coerceAtMost(3f)}
                    }
                    Tap(Res.drawable.icnotebookpen,"Notes"){s.panel=Panel.Notes}
                }
            }
        }
    }
}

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
    val id="${b.id}:${s.page}"
    val saved=s.item("bookmark$id")=="1"
    val marked=s.item("highlight$id")=="1"
    BoxWithConstraints(Modifier.fillMaxSize().background(p.bg).pointerInput(s.zoom,b){
        if(s.zoom==1f){
            var dx=0f
            detectHorizontalDragGestures(onDragStart={dx=0f},onDragEnd={
                if(kotlin.math.abs(dx)>48.dp.toPx())s.move(s.page+if(dx<0)1 else -1)
            }){_,d->dx+=d}
        }
    }){
        val viewport=with(androidx.compose.ui.platform.LocalDensity.current){maxWidth.toPx()}
        AnimatedContent(s.page,transitionSpec={
            val sign=if(targetState>initialState)1 else -1
            (fadeIn(tween(ms*190))+slideInHorizontally(tween(ms*240)){it*sign/7})
                .togetherWith(fadeOut(tween(ms*140))+slideOutHorizontally(tween(ms*185)){-it*sign/8})
        }){n->
            val scroller=rememberScrollState()
            val clickArea=Modifier.fillMaxSize().combinedClickable(
                interactionSource=remember{MutableInteractionSource()},indication=null,
                onClick={s.chrome=!s.chrome},onLongClick={s.panel=Panel.Notes})
            if(b.pdf==null){
                val highlighted=s.item("highlight${b.id}:$n")=="1"
                Column(clickArea.verticalScroll(scroller).padding(horizontal=s.margin.dp).padding(top=76.dp,bottom=155.dp)){
                    if(n==0){
                        Column(Modifier.fillMaxWidth().padding(bottom=22.dp),horizontalAlignment=Alignment.CenterHorizontally){
                            Text(if(b.cover==4)"CHAPTER 47" else b.title.uppercase(),color=muted,fontSize=11.sp,letterSpacing=1.6.sp,maxLines=1)
                            Spacer(Modifier.height(8.dp))
                            H(b.chapter,29)
                        }
                    }
                    val paras=b.pages[n].split(Regex("\\n{2,}"))
                    paras.forEachIndexed{i,t->
                        val marker by animateColorAsState(if(i==0&&highlighted) Color(0x69EDA824) else Color.Transparent,tween(ms*180))
                        Text(t,Modifier.background(marker,RoundedCornerShape(4.dp)),
                            fontFamily=if(s.sans)FontFamily.SansSerif else prose.current,
                            fontSize=s.size.sp,lineHeight=(s.size*(1.22+s.spacing*.095)).sp,
                            style=LocalTextStyle.current.copy(textIndent=TextIndent(firstLine=if(i==0)0.sp else 20.sp)))
                    }
                }
            }else{
                Box(clickArea.verticalScroll(scroller).horizontalScroll(rememberScrollState()).padding(vertical=70.dp)){
                    val width=androidx.compose.ui.platform.LocalDensity.current
                    PdfView(b.pdf,n,if(s.zoom>1)1850 else 1080,Modifier.width(with(width){(viewport*s.zoom).toDp()}))
                }
            }
        }
        AnimatedVisibility(!s.chrome,Modifier.align(Alignment.BottomCenter),enter=fadeIn(tween(ms*140)),exit=fadeOut(tween(ms*110))){
            Box(Modifier.background(p.bg).padding(12.dp)){Detail("${s.page+1}  /  ${b.count}",12)}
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
                    Tap(if(saved)Res.drawable.icbookmarkfilled else Res.drawable.icbookmark,"Bookmark page",true){s.toggle("bookmark$id")}
                }
            }
        }
        AnimatedVisibility(s.chrome,Modifier.align(Alignment.BottomCenter),
            enter=fadeIn(tween(ms*165))+slideInVertically(tween(ms*230)){it/4},
            exit=fadeOut(tween(ms*125))+slideOutVertically(tween(ms*155)){it/5}){
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(p.bg.copy(0f),p.bg,p.bg)))
                .padding(12.dp,12.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Tap(Res.drawable.icarrowleft,"Previous page"){s.move(s.page-1)}
                    var target by remember(s.page){mutableStateOf(s.page.toFloat())}
                    BoxWithConstraints(Modifier.weight(1f).height(48.dp),contentAlignment=Alignment.CenterStart){
                        val fraction=target/maxOf(1,b.count-1)
                        Box(Modifier.padding(horizontal=6.dp).fillMaxWidth().height(4.dp).clip(CircleShape).background(p.ink.copy(.15f))){
                            Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(p.accent))
                        }
                        Box(Modifier.offset(x=(maxWidth-16.dp)*fraction).size(16.dp).shadow(3.dp,CircleShape).background(p.accent,CircleShape))
                        Slider(target,{target=it},Modifier.fillMaxWidth().alpha(0f).semantics{contentDescription="Page"},enabled=b.count>1,valueRange=0f..maxOf(1,b.count-1).toFloat(),
                        onValueChangeFinished={s.move((target+.5f).toInt())})
                    }
                    Detail(" ${(target+.5f).toInt()+1}/${b.count}",12)
                    Tap(Res.drawable.icarrowright,"Next page"){s.move(s.page+1)}
                }
                Row(Modifier.frost().padding(6.dp,4.dp),verticalAlignment=Alignment.CenterVertically){
                    Tap(Res.drawable.iclist,"Contents"){s.panel=Panel.Contents}
                    if(b.pdf==null){
                        Tap(Res.drawable.icsearch,"Find text"){s.panel=Panel.Find}
                        Box(Modifier.size(48.dp).press("Appearance"){s.panel=Panel.Appearance},contentAlignment=Alignment.Center){H("Aa",21)}
                        Box(Modifier.background(if(marked)Color(0x58FCB430) else Color.Transparent,CircleShape)){
                            Tap(Res.drawable.ichighlighter,"Highlight first paragraph"){
                                s.toggle("highlight$id");s.message=if(!marked)"First paragraph highlighted" else "Highlight removed"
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

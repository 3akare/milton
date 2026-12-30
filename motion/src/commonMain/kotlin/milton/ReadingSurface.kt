package milton

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

@Composable internal fun ReadText(s:State,b:Book,leaf:Leaf,layout:Layout,n:Int){
    val p=colors.current
    val highlighted=s.item("highlight"+b.key(n))=="1"
    val marker by animateColorAsState(if(highlighted) Color(0x69EDA824) else Color.Transparent,
        if(s.motion)tween(180) else snap())
    val raw=s.item("ranges:"+b.id)
    val ranges=remember(raw,b){s.passages(b)}
    val styled=remember(leaf,marker,ranges,s.match){
        buildAnnotatedString{
            append(leaf.content)
            if(marker.alpha>0 && leaf.paragraphEnd>leaf.prefix)
                addStyle(SpanStyle(background=marker),leaf.prefix,leaf.paragraphEnd)
            ranges.filter{it.end>n&&it.at<leaf.next}.forEach{
                val lo=leaf.local(it.at)
                val hi=leaf.local(it.end)
                if(hi>lo)addStyle(SpanStyle(background=Color(0x70F5B832)),lo,hi)
            }
            if(s.match.isNotEmpty()){
                val hit=leaf.content.text.indexOf(s.match,leaf.prefix,true)
                if(hit>=0)addStyle(SpanStyle(background=Color(0x6676ACFF)),hit,hit+s.match.length)
            }
        }
    }
    val width=with(LocalDensity.current){layout.width.toDp()}
    val pictureHeight=with(LocalDensity.current){(layout.height*.31f).toDp()}
    val loader=b.illustrate
    if(loader!=null && leaf.pictures.isNotEmpty()){
        LazyRow(Modifier.width(width).height(pictureHeight),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            items(leaf.pictures){pic->
                val image by produceState<ImageBitmap?>(null,pic.path){
                    try{value=loader(pic.path)}catch(e:CancellationException){throw e}catch(_:Exception){}
                }
                Box(Modifier.width(width).fillMaxHeight(),contentAlignment=Alignment.Center){
                    val current=image
                    if(current!=null)Image(current,pic.description.ifBlank{"Book illustration"},Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
                    else Detail(pic.description)
                }
            }
        }
    }
    var range by remember(leaf,s.resetSelection){mutableStateOf(TextRange.Zero)}
    BasicTextField(
        value=TextFieldValue(styled,selection=range),readOnly=true,
        onValueChange={field->
            range=field.selection
            val lo=(range.min-leaf.prefix).coerceIn(0,leaf.offsets.lastIndex)
            val hi=(range.max-leaf.prefix).coerceIn(0,leaf.offsets.lastIndex)
            if(hi>lo&&leaf.offsets[hi]>leaf.offsets[lo]){
                s.selection=Passage(leaf.offsets[lo],leaf.offsets[hi])
                s.chrome=true
            }else s.selection=null
        },
        textStyle=layout.style.copy(color=p.ink),
        modifier=Modifier.width(width)
    )
}

// Observe short taps without stealing a drag, text selection or a long press.
internal fun Modifier.pageTaps(s:State)=pointerInput(s){
    awaitEachGesture{
        val down=awaitFirstDown(false,PointerEventPass.Initial)
        var tap=true
        do{
            val event=awaitPointerEvent(PointerEventPass.Initial)
            val c=event.changes.first()
            if(event.changes.size!=1 || (c.position-down.position).getDistance()>viewConfiguration.touchSlop ||
                c.uptimeMillis-down.uptimeMillis>300)tap=false
        }while(event.changes.any{it.pressed})
        if(tap){
            if(s.selection!=null)s.clearSelection() else s.chrome=!s.chrome
        }
    }
}

internal fun Modifier.pinch(s:State)=pointerInput(s){
    awaitEachGesture{
        awaitFirstDown(false)
        do{
            val event=awaitPointerEvent(PointerEventPass.Initial)
            if(event.changes.count{it.pressed}>=2){
                val scale=event.calculateZoom()
                if(scale.isFinite())s.zoom=(s.zoom*scale).coerceIn(1f,3f)
                event.changes.forEach{it.consume()}
            }
        }while(event.changes.any{it.pressed})
    }
}

@Composable internal fun FixedPage(s:State,pdf:Pdf,n:Int,viewport:Dp,continuous:Boolean){
    val horizontal=rememberScrollState()
    val vertical=rememberScrollState()
    val zoom=s.zoom
    val actions=Modifier.pointerInput(s,n){
        detectTapGestures(onTap={s.chrome=!s.chrome},onDoubleTap={
            s.zoom=if(s.zoom>1f)1f else 2f
            s.tick()
        },onLongPress={s.panel=Panel.Notes})
    }
    Box((if(continuous)Modifier.fillMaxWidth() else Modifier.fillMaxSize().verticalScroll(vertical).padding(vertical=70.dp))
        .then(actions).horizontalScroll(horizontal),contentAlignment=Alignment.Center){
        PdfView(pdf,n,if(zoom>1.18f)minOf(1850,pdf.baseWidth*2) else pdf.baseWidth,
            Modifier.width(viewport*zoom).then(if(continuous)Modifier.heightIn(min=viewport*.85f) else Modifier))
    }
}

@Composable internal fun Continuous(s:State,b:Book,layout:Layout?,viewport:Dp){
    val positions=remember(b,s.requestScroll,layout){
        if(b.pdf!=null)IntArray(b.count){it} else
            (b.starts.toList()+b.source?.chapters.orEmpty().map{it.start}+
                b.source?.pictures.orEmpty().map{it.at}+s.position).distinct().sorted().toIntArray()
    }
    key(s.requestScroll,layout){
        val initial=positions.binarySearch(s.position).coerceAtLeast(0)
        val state=rememberLazyListState(initial)
        LaunchedEffect(state){
            // Measuring a placeholder or loading a tall bitmap can move the list
            // without the reader moving. Only a real scroll may change the anchor.
            snapshotFlow{
                if(!state.isScrollInProgress)null
                else if(!state.canScrollForward)positions.lastIndex
                else state.firstVisibleItemIndex
            }.collect{i->
                if(i!=null && s.reader===b && positions[i]!=s.position)s.jump(positions[i],fromScroll=true)
            }
        }
        LazyColumn(state=state,modifier=Modifier.fillMaxSize().then(if(layout==null)Modifier.pinch(s) else Modifier.pageTaps(s)),
            contentPadding=PaddingValues(top=76.dp,bottom=148.dp),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(if(layout!=null)8.dp else 4.dp)){
            items(positions.size,key={positions[it]}){i->
                val n=positions[i]
                if(layout!=null){
                    val leaf=remember(n,positions){layout.block(n,positions.getOrNull(i+1)?:b.length)}
                    ReadText(s,b,leaf,layout,n)
                }else FixedPage(s,checkNotNull(b.pdf),n,viewport,true)
            }
        }
    }
}

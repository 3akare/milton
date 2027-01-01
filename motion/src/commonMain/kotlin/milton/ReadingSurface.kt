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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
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
    val held=s.selection?.takeIf{it in ranges}
    val marks=remember(ranges,leaf,n){ranges.filter{it.end>n&&it.at<leaf.next}.map{s.mark(b,it)}}
    val noted=marks.filter{it.passage!!.end<=leaf.next&&s.note(it).isNotBlank()}
    val styled=remember(leaf,marker,ranges,held,s.match){
        buildAnnotatedString{
            append(leaf.content)
            if(marker.alpha>0 && leaf.paragraphEnd>leaf.prefix)
                addStyle(SpanStyle(background=marker),leaf.prefix,leaf.paragraphEnd)
            ranges.filter{it.end>n&&it.at<leaf.next}.forEach{
                val lo=leaf.local(it.at)
                val hi=leaf.local(it.end)
                if(hi>lo)addStyle(SpanStyle(background=if(it==held)Color(0xB8F5B832) else Color(0x70F5B832)),lo,hi)
            }
            if(s.match.isNotEmpty()){
                val hit=leaf.content.text.indexOf(s.match,leaf.prefix,true)
                if(hit>=0)addStyle(SpanStyle(background=Color(0x6676ACFF)),hit,hit+s.match.length)
            }
        }
    }
    val links=remember(b,leaf,n){b.source?.links.orEmpty().filter{it.end>n&&it.start<leaf.next}}
    val linked=if(links.isEmpty())styled else remember(styled,links,p.accent){
        buildAnnotatedString{
            append(styled)
            links.forEach{l->
                val lo=leaf.local(l.start)
                val hi=leaf.local(l.end)
                if(hi>lo)addStyle(SpanStyle(color=p.accent),lo,hi)
            }
        }
    }
    val laid=remember(leaf){arrayOfNulls<TextLayoutResult>(1)}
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
    val density=LocalDensity.current
    val night=p.bg.luminance()<.5f
    fun spots(t:TextLayoutResult)=noted.mapIndexedNotNull{k,m->
        val hi=leaf.local(m.passage!!.end)
        val same=noted.take(k).count{it.passage!!.end==m.passage.end}
        noteSpot(t,leaf.local(m.passage.at),hi,density)?.let{m to it.translate(same*it.width*1.2f,0f)}
    }
    var range by remember(leaf,s.resetSelection){mutableStateOf(TextRange.Zero)}
    fun choose(next:TextRange){
        val had=!range.collapsed
        range=next
        val lo=(range.min-leaf.prefix).coerceIn(0,leaf.offsets.lastIndex)
        val hi=(range.max-leaf.prefix).coerceIn(0,leaf.offsets.lastIndex)
        if(hi>lo&&leaf.offsets[hi]>leaf.offsets[lo]){
            s.selection=Passage(leaf.offsets[lo],leaf.offsets[hi])
            s.chrome=true
        }else if(had)s.selection=null // A tap also moves the cursor here, after it has chosen a highlight.
    }
    BasicTextField(
        value=TextFieldValue(linked,selection=range),readOnly=true,
        onValueChange={choose(it.selection)},
        textStyle=layout.style.copy(color=p.ink),
        onTextLayout={laid[0]=it},
        modifier=Modifier.width(width).drawWithContent{
            drawContent()
            laid[0]?.let{t->spots(t).forEach{(_,r)->noteMark(r,if(night)markGlow else markInk)}}
        }.then(if(!s.computer)Modifier else Modifier.pointerInput(leaf){
            // The field itself forgets where a drag of the mouse began, and selects from its first word.
            awaitEachGesture{
                val down=awaitFirstDown(false,PointerEventPass.Initial)
                if(down.type!=PointerType.Mouse||!currentEvent.buttons.isPrimaryPressed)return@awaitEachGesture
                val first=laid[0]?.getOffsetForPosition(down.position)?:return@awaitEachGesture
                var selecting=false
                while(true){
                    val c=awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull{it.id==down.id}?:break
                    if((c.position-down.position).getDistance()>3.dp.toPx())selecting=true
                    if(selecting){
                        laid[0]?.let{choose(TextRange(first,it.getOffsetForPosition(c.position)))}
                        c.consume()
                    }
                    if(!c.pressed)break
                }
            }
        }).then(if(links.isEmpty()&&marks.isEmpty())Modifier else Modifier.semantics{
            customActions=marks.take(12).map{s.action(it)}+links.take(12).map{l->CustomAccessibilityAction("Open link: "+b.text.substring(l.start,l.end).trim().take(60)){s.follow(b,l);true}}
        }.pointerInput(leaf,links,marks,noted){
            // Runs after pageTaps sees the same touch, which then decides between a link and the controls.
            awaitEachGesture{
                val at=awaitFirstDown(false,PointerEventPass.Initial).position
                val text=laid[0]?:return@awaitEachGesture
                fun away(l:Link)=(leaf.local(l.start) until minOf(leaf.local(l.end),text.layoutInput.text.length)).minOfOrNull{i->
                    val box=text.getBoundingBox(i)
                    maxOf(box.left-at.x,at.x-box.right,box.top-at.y,at.y-box.bottom,0f)
                }?:Float.MAX_VALUE
                val near=links.map{it to away(it)}.minByOrNull{it.second}?.takeIf{it.second<10.dp.toPx()}
                val i=text.getOffsetForPosition(at)
                val line=text.getLineForVerticalPosition(at.y)
                val inside=at.y in 0f..text.size.height.toFloat()&&at.x in text.getLineLeft(line)..text.getLineRight(line)
                val own=if(!inside)null else marks.filter{m->i in leaf.local(m.passage!!.at) until leaf.local(m.passage.end)}
                    .minByOrNull{it.passage!!.end-it.passage.at}
                val flag=spots(text).map{(m,r)->m to (r.center-at).getDistance()}.minByOrNull{it.second}?.takeIf{it.second<20.dp.toPx()}
                if(near!=null&&near.second==0f)s.under=near.first
                else if(own!=null||flag!=null)s.touched=if(own==null||flag!=null&&flag.second<8.dp.toPx())flag?.first else own
                else s.under=near?.first
            }
        })
    )
}

/** The marker sits in the space above the line, over the end of the passage. Letters
 * there end below it, and those of the line above end higher up. */
private fun noteSpot(t:TextLayoutResult,lo:Int,hi:Int,density:Density):Rect? {
    val text=t.layoutInput.text
    var i=minOf(hi,text.length)-1
    while(i>lo&&text[i].isWhitespace())i--
    if(i<lo)return null
    val line=t.getLineForOffset(i)
    val box=t.getBoundingBox(i)
    return with(density){
        val size=text.spanStyles.lastOrNull{i in it.start until it.end&&it.item.fontSize.isSpecified}?.item?.fontSize?:t.layoutInput.style.fontSize
        val em=size.toPx()
        val bottom=t.getLineBaseline(line)-em*.77f
        val top=if(line==0)0f else t.getLineBaseline(line-1)+t.layoutInput.style.fontSize.toPx()*.25f
        val h=(bottom-top).coerceIn(6.dp.toPx(),11.dp.toPx())
        val w=h*1.4f
        val x=if(t.getBidiRunDirection(i)==androidx.compose.ui.text.style.ResolvedTextDirection.Rtl)box.left else box.right
        val left=(x-w*.2f).coerceIn(0f,maxOf(0f,t.size.width-w*.5f))
        Rect(left,bottom-h,left+w,bottom)
    }
}

// Observe short taps without stealing a drag, text selection or a long press.
internal fun Modifier.pageTaps(s:State)=pointerInput(s){
    awaitEachGesture{
        val down=awaitFirstDown(false,PointerEventPass.Initial)
        s.under=null
        s.touched=null
        var tap=true
        do{
            val event=awaitPointerEvent(PointerEventPass.Initial)
            val c=event.changes.first()
            if(event.changes.size!=1 || (c.position-down.position).getDistance()>viewConfiguration.touchSlop ||
                c.uptimeMillis-down.uptimeMillis>300)tap=false
        }while(event.changes.any{it.pressed})
        if(tap){
            val link=s.under
            val mark=s.touched
            val b=s.reader
            if(s.selection!=null)s.clearSelection()
            else if(link!=null&&b!=null)s.follow(b,link)
            else if(mark!=null)s.touch(mark)
            else s.chrome=!s.chrome
        }
    }
}

@Composable internal fun Continuous(s:State,b:Book,layout:Layout){
    val positions=layout.blocks
    key(s.requestScroll,layout){
        val initial=positions.binarySearch(s.position).let{if(it<0)-it-2 else it}.coerceAtLeast(0)
        val state=rememberLazyListState(initial,remember{
            val from=positions[initial]
            if(s.position==from)0 else layout.depth(from,layout.block(from,positions.getOrNull(initial+1)?:b.length),s.position)
        })
        LaunchedEffect(state){
            // Measuring a placeholder or loading a tall bitmap can move the list
            // without the reader moving. Only a real scroll may change the anchor.
            snapshotFlow{
                if(!state.isScrollInProgress)null
                else if(!state.canScrollForward&&state.canScrollBackward)positions.size
                else state.firstVisibleItemIndex
            }.collect{i->
                if(i==null||s.reader!==b)return@collect
                // Nobody presses an arrow at the end of a column, so reaching it is finishing the book.
                val end=i==positions.size
                val at=if(end)b.length-1 else positions[i]
                if(at!=s.position)s.jump(at,fromScroll=true)
                if(end)s.put("done:"+b.id,"1")
            }
        }
        ScrollKeys(s,state)
        LazyColumn(state=state,modifier=Modifier.fillMaxSize().pageTaps(s),
            contentPadding=PaddingValues(top=76.dp,bottom=148.dp),horizontalAlignment=Alignment.CenterHorizontally,
            // The blank line that the page would have between two paragraphs.
            verticalArrangement=Arrangement.spacedBy(with(LocalDensity.current){layout.style.lineHeight.toDp()})){
            items(positions.size,key={positions[it]}){i->
                val n=positions[i]
                val leaf=remember(n,positions){layout.block(n,positions.getOrNull(i+1)?:b.length)}
                ReadText(s,b,leaf,layout,n)
            }
        }
    }
}

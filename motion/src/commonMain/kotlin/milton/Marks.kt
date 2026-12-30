package milton

import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import milton.assets.*

/** A highlight on a fixed page. It keeps its own geometry and words, so it can
 * be drawn and listed without extracting text, and survives analyzer changes. */
internal data class Quad(val page:Int,val rects:List<Rect>,val label:String){
    override fun toString()="$page|"+rects.joinToString(";"){r->
        listOf(r.left,r.top,r.right,r.bottom).joinToString(","){((it*100000).roundToInt()/100000.0).toString()}
    }+"|"+label
    companion object{
        fun parse(line:String):Quad? {
            val parts=line.split('|',limit=3)
            if(parts.size!=3)return null
            val rects=parts[1].split(';').mapNotNull{r->
                r.split(',').mapNotNull{it.toFloatOrNull()}.takeIf{it.size==4&&it.all{v->v in -.1f..1.1f}}?.let{Rect(it[0],it[1],it[2],it[3])}
            }
            return if(rects.isEmpty())null else Quad(parts[0].toIntOrNull()?.takeIf{it>=0}?:return null,rects,parts[2])
        }
    }
}
/** Selected text on a fixed page. [hi] is exclusive. */
internal data class Grab(val page:Int,val text:PageText,val lo:Int,val hi:Int){
    val words get()=buildString{
        val map=text.all.map
        for(i in map.indices)if(map[i] in lo until hi)append(text.all.text[i])
    }.trim()
    val rects get()=text.rects(lo,hi)
}
internal data class Found(val page:Int,val rects:List<Rect>)

internal fun pageTap(s:State,b:Book,n:Int,at:Offset){
    if(s.grab!=null){s.grab=null;return}
    if(s.held!=null){s.held=null;return}
    val mark=s.quads(b).lastOrNull{q->q.page==n&&q.rects.any{it.inflate(.006f).contains(at)}}
    if(mark!=null){s.held=mark;s.chrome=true;return}
    s.chrome=!s.chrome
}
internal suspend fun grabWord(s:State,b:Book,n:Int,at:Offset){
    val text=try{b.pdf?.layer(n)}catch(e:CancellationException){throw e}catch(_:Exception){null}
    val word=text?.word(at)
    if(s.reader!==b)return
    if(word==null){
        if(text==null&&b.pdf?.printed==true)s.message="This page has no selectable text"
        return
    }
    s.held=null
    s.grab=Grab(n,text,word.first,word.last+1)
    s.chrome=true
    s.tick()
}

/** Drag either end of the selection. Runs first so it wins over pan and turn. */
internal fun Modifier.grabHandles(s:State,n:Int,toPage:(Offset)->Offset):Modifier=composed{
    val map by rememberUpdatedState(toPage)
    pointerInput(s,n){
        awaitEachGesture{
            val down=awaitFirstDown(false,PointerEventPass.Initial)
            val grab=s.grab?.takeIf{it.page==n}?:return@awaitEachGesture
            val unit=map(Offset(100f,100f))-map(Offset.Zero)
            fun px(o:Offset)=Offset(o.x/unit.x*100f,o.y/unit.y*100f)
            val point=px(map(down.position))
            val drop=9.dp.toPx()
            val start=px(grab.rects.first().bottomLeft)+Offset(0f,drop)
            val end=px(grab.rects.last().bottomRight)+Offset(0f,drop)
            val a=(point-start).getDistance()
            val b=(point-end).getDistance()
            if(minOf(a,b)>30.dp.toPx())return@awaitEachGesture
            val lead=a<b
            val fixed=if(lead)grab.hi-1 else grab.lo
            val lift=point-(if(lead)start else end)
            down.consume()
            while(true){
                val c=awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull{it.id==down.id}?:break
                if(!c.pressed){c.consume();break}
                val at=map(c.position-lift-Offset(0f,drop+7.dp.toPx()))
                grab.text.nearest(at)?.let{i->
                    val next=grab.copy(lo=minOf(i,fixed),hi=maxOf(i,fixed)+1)
                    if(next!=s.grab)s.grab=next
                }
                c.consume()
            }
        }
    }
}

/** Highlights, the search hit and the selection, drawn in page coordinates. */
@Composable internal fun pageMarks(s:State,b:Book,n:Int):DrawScope.()->Unit {
    val raw=s.item("quads:"+b.id)
    val quads=remember(raw){s.quads(b).filter{it.page==n}}
    val accent=colors.current.accent
    val dark=s.tint&&s.theme>1
    return {
        fun paint(r:Rect,c:Color,pad:Float=0f)=drawRect(c,Offset(r.left*size.width-pad,r.top*size.height-pad),
            Size(r.width*size.width+pad*2,r.height*size.height+pad*2),blendMode=if(dark)BlendMode.SrcOver else BlendMode.Multiply)
        quads.forEach{q->q.rects.forEach{paint(it,if(dark)Color(0x66C98A12) else if(q==s.held)Color(0xFFFFC94D) else Color(0xFFFFE08A))}}
        s.found?.takeIf{it.page==n}?.rects?.forEach{paint(it,if(dark)Color(0x6676ACFF) else Color(0xFFB5D2FF),1.dp.toPx()/s.zoom)}
        s.grab?.takeIf{it.page==n}?.let{g->
            val rects=g.rects
            rects.forEach{paint(it,if(dark)Color(0x5576ACFF) else Color(0xFFC4DBF5))}
            if(rects.isNotEmpty()){
                // Handles stay the same size on screen at every zoom.
                val k=1/s.zoom
                val ink=if(dark)accent else Color(0xFF2B6CB0)
                val a=rects.first()
                val z=rects.last()
                fun knob(x:Float,top:Float,bottom:Float){
                    drawLine(ink,Offset(x,top),Offset(x,bottom),1.8.dp.toPx()*k)
                    drawCircle(ink,6.dp.toPx()*k,Offset(x,bottom+5.dp.toPx()*k))
                }
                knob(a.left*size.width,a.top*size.height,a.bottom*size.height)
                knob(z.right*size.width,z.top*size.height,z.bottom*size.height)
            }
        }
    }
}

/** The same compact actions for reflowable text and fixed pages. Icons keep
 * every action reachable on narrow screens and at any font scale. */
@Composable internal fun SelectionBar(s:State,b:Book,mod:Modifier){
    val clipboard=LocalClipboardManager.current
    val text=s.selection
    val grab=s.grab
    val held=s.held
    val words=when{
        text!=null->b.text.substring(text.at,text.end)
        grab!=null->grab.words
        held!=null->held.label
        else->return
    }
    fun clear(){s.clearSelection();s.grab=null;s.held=null}
    Row(mod.frost().padding(horizontal=6.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically){
        val marked=text!=null&&text in s.passages(b)||held!=null
        Tap(if(marked)Res.drawable.ictrash2 else Res.drawable.ichighlighter,if(marked)"Remove highlight" else "Highlight selection"){
            when{
                text!=null->s.savePassage()
                grab!=null->s.addQuad(b,grab)
                held!=null->s.removeQuad(b,held)
            }
            s.grab=null
            s.held=null
        }
        Tap(Res.drawable.iccopy,"Copy"){
            clipboard.setText(AnnotatedString(words.trim()))
            s.message="Copied"
            clear()
        }
        Tap(Res.drawable.icbooka,"Define"){s.define(words.trim().take(120))}
        if(text!=null)Tap(Res.drawable.icbookmark,"Save passage"){s.pin(b,text.at,text.at,words);clear()}
        if(b.kind !in listOf("CBZ","CBR"))Tap(Res.drawable.icheadphones,"Listen from selection"){
            when{
                text!=null->s.listen(text.at)
                grab!=null->s.listen(grab.page,PageAnchor+grab.lo)
                held!=null->s.listen(held.page,1,hint=held.label)
            }
            s.grab=null
            s.held=null
        }
        Tap(Res.drawable.icx,"Clear selection"){clear()}
    }
}

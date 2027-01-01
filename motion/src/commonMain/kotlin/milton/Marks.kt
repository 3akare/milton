package milton

import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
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
    /** Page and geometry, which name this highlight even if its words are read differently later. */
    val place get()=toString().dropLast(label.length+1)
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

/** One highlight, in text or on a fixed page. Its note is stored under [key]. */
internal data class Mark(val at:Int,val words:String,val key:String,val passage:Passage?=null,val quad:Quad?=null)
/** One line of the Highlights & notes list. [key] names a flag or note from earlier builds, or a bookmark. */
internal class Entry(val at:Int,val sub:Int,val words:String,val kind:String,val note:String="",val mark:Mark?=null,val pin:Pin?=null,val key:String="")

internal val markInk=Color(0xFF8A5200)
internal val markGlow=Color(0xFFFFD166)
/** A small speech bubble. Its tail points at the end of the passage. */
internal fun DrawScope.noteMark(r:Rect,ink:Color){
    val body=r.height*.76f
    drawRoundRect(ink,r.topLeft,Size(r.width,body),androidx.compose.ui.geometry.CornerRadius(body*.36f))
    drawPath(Path().apply{
        moveTo(r.left+r.width*.14f,r.top+body*.6f)
        lineTo(r.left+r.width*.2f,r.bottom)
        lineTo(r.left+r.width*.58f,r.top+body*.9f)
        close()
    },ink)
}
/** Where each note on a fixed page is marked: the first gap after the passage that no
 * words use, or the margin before it when another column is in the way. */
internal fun noteSpots(quads:List<Quad>,text:PageText?,ratio:Float):List<Pair<Quad,Rect>> {
    val rows=text?.rows.orEmpty().filter{it.to>it.from}.map{it.box}
    val placed=mutableListOf<Pair<Quad,Rect>>()
    val w=.026f
    val gap=.005f
    for(q in quads){
        val end=q.rects.last()
        val h=w/ratio
        val top=(end.center.y-h/2).coerceIn(0f,1-h)
        val near=rows.filter{it.top<top+h&&it.bottom>top}
        fun hit(all:List<Rect>,x:Float)=all.filter{it.left<x+w&&it.right>x}
        fun clear(from:Float,way:Int):Float? {
            var x=from
            while(x>=0f&&x+w<=1f){
                val taken=hit(placed.map{it.second}.filter{it.top<top+h&&it.bottom>top},x)
                val words=hit(near,x)
                if(way>0&&words.any{it.left>end.right}||way<0&&words.any{it.right<end.left})return null
                val all=taken+words
                if(all.isEmpty())return x
                x=if(way>0)all.maxOf{it.right}+gap else all.minOf{it.left}-gap-w
            }
            return null
        }
        val x=clear(end.right+gap,1)?:clear(end.left-gap-w,-1)?:(1-w)
        placed.add(q to Rect(x,top,x+w,top+h))
    }
    return placed
}

internal fun pageTap(s:State,b:Book,n:Int,at:Offset){
    if(s.grab!=null){s.grab=null;return}
    if(s.held!=null){s.held=null;return}
    val here=s.quads(b).filter{it.page==n}
    val ratio=b.pdf?.ratio(n)?:1.4f
    val reach=.03f/s.zoom.coerceAtLeast(1f)
    val spot=noteSpots(here.filter{s.note(s.mark(b,it)).isNotBlank()},b.pdf?.known(n),ratio)
        .filter{(_,r)->at.x in r.left-reach..r.right+reach&&at.y in r.top-reach/ratio..r.bottom+reach/ratio}
        .minByOrNull{(it.second.center-at).getDistance()}?.first
    val quad=here.filter{q->q.rects.any{it.contains(at)}}.minByOrNull{q->q.rects.sumOf{it.width.toDouble()}}?:spot?:here.lastOrNull{q->q.rects.any{it.inflate(.006f).contains(at)}}
    if(quad!=null){s.touch(s.mark(b,quad));return}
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

/** Drag over words with a mouse to select them, as anywhere on a computer. A drag that starts elsewhere still moves a single page. */
internal fun Modifier.mouseSelect(s:State,b:Book,n:Int,toPage:(Offset)->Offset):Modifier=composed{
    val map by rememberUpdatedState(toPage)
    pointerInput(s,b,n){
        awaitEachGesture{
            val down=awaitFirstDown(false,PointerEventPass.Initial)
            if(down.type!=PointerType.Mouse||down.isConsumed||!currentEvent.buttons.isPrimaryPressed)return@awaitEachGesture
            val text=b.pdf?.known(n)?:return@awaitEachGesture
            val from=map(down.position)
            // In a column nothing else uses a drag, so it can start in the margin beside a line.
            if(text.rows.none{it.to>it.from&&if(s.continuous)from.y in it.box.top-.04f..it.box.bottom+.04f else it.box.inflate(.008f).contains(from)})return@awaitEachGesture
            val first=text.nearest(from)?:return@awaitEachGesture
            var selecting=false
            while(true){
                val c=awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull{it.id==down.id}?:break
                if(!selecting&&(c.position-down.position).getDistance()>3.dp.toPx()){selecting=true;s.held=null}
                if(selecting){
                    text.nearest(map(c.position))?.let{i->
                        val next=Grab(n,text,minOf(i,first),maxOf(i,first)+1)
                        if(next!=s.grab)s.grab=next
                    }
                    s.chrome=true
                    c.consume()
                }
                if(!c.pressed)break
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
    val noted=quads.filter{s.note(s.mark(b,it)).isNotBlank()}
    // Wait for the words before placing a marker, so that it never covers any.
    val spots by produceState(emptyList<Pair<Quad,Rect>>(),noted,b){
        val pdf=b.pdf
        value=if(noted.isEmpty()||pdf==null)emptyList() else {
            val text=pdf.known(n)?:try{pdf.layer(n)}catch(e:CancellationException){throw e}catch(_:Exception){null}
            noteSpots(noted,text,pdf.ratio(n))
        }
    }
    return {
        fun paint(r:Rect,c:Color,pad:Float=0f)=drawRect(c,Offset(r.left*size.width-pad,r.top*size.height-pad),
            Size(r.width*size.width+pad*2,r.height*size.height+pad*2),blendMode=if(dark)BlendMode.SrcOver else BlendMode.Multiply)
        quads.forEach{q->q.rects.forEach{paint(it,if(dark)Color(0x66C98A12) else if(q==s.held)Color(0xFFFFC94D) else Color(0xFFFFE08A))}}
        spots.forEach{(_,r)->noteMark(Rect(r.left*size.width,r.top*size.height,r.right*size.width,r.top*size.height+r.width*size.width*.9f),if(dark)markGlow else markInk)}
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

/** What a screen reader can do with the highlights on a page. */
internal fun Modifier.markActions(s:State,b:Book,n:Int):Modifier=composed{
    val raw=s.item("quads:"+b.id)
    val marks=remember(raw,n){s.quads(b).filter{it.page==n}.map{s.mark(b,it)}}
    if(marks.isEmpty())Modifier else Modifier.semantics{customActions=marks.take(12).map{s.action(it)}}
}
internal fun State.action(m:Mark)=CustomAccessibilityAction((if(note(m).isNotBlank())"Open note on: " else "Highlight options: ")+m.words.take(60)){touch(m);true}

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
    // With a mouse or keyboard, a focused button would take the selection away before acting on it.
    Row(mod.focusProperties{canFocus=false}.frost().padding(horizontal=6.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically){
        val mark=when{
            text!=null->if(text in s.passages(b))s.mark(b,text) else null
            held!=null->s.mark(b,held)
            else->null
        }
        val noted=mark!=null&&s.note(mark).isNotBlank()
        if(mark==null)Tap(Res.drawable.ichighlighter,"Highlight"){s.highlight(b);s.tick();clear()}
        // A highlight with a note is removed from its sheet, where the note can be seen.
        else if(!noted)Tap(Res.drawable.ictrash2,"Remove highlight"){s.unmark(b,mark);clear()}
        Tap(Res.drawable.icpencil,if(noted)"Edit note" else "Add note"){
            val m=s.highlight(b)
            clear()
            if(m!=null)s.openNote(m,true)
        }
        Tap(Res.drawable.iccopy,"Copy"){
            clipboard.setText(AnnotatedString(words.trim()))
            s.message="Copied"
            clear()
        }
        Tap(Res.drawable.icbooka,"Define"){s.define(words.trim().take(120))}
        if(b.kind !in listOf("CBZ","CBR"))Tap(Res.drawable.icheadphones,"Listen from here"){
            when{
                text!=null->s.listen(text.at)
                grab!=null->s.listen(grab.page,PageAnchor+grab.lo)
                held!=null->s.listen(held.page,1,hint=held.label)
            }
            s.grab=null
            s.held=null
        }
        Tap(Res.drawable.icx,"Close"){clear()}
    }
}

@Composable private fun Act(label:String,icon:org.jetbrains.compose.resources.DrawableResource?=null,fn:()->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=52.dp).press(label,.98f,action=fn),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
        if(icon!=null)Glyph(icon,20)
        Text(label,Modifier.weight(1f),fontSize=16.sp)
    }
}
@Composable private fun Quoted(words:String,max:Int){
    val wash=if(colors.current.bg.luminance()>.5f)Color(0x80F5B832) else Color(0x5CF5B832)
    Text(buildAnnotatedString{append(words);addStyle(SpanStyle(background=wash),0,words.length)},
        fontFamily=prose.current,fontSize=16.sp,lineHeight=23.sp,maxLines=max,overflow=TextOverflow.Ellipsis)
}

/** The words, the note, and one way to remove both. Saved with every change. */
@Composable internal fun NoteSheet(s:State,b:Book){
    val mark=s.noting?:return
    val focus=remember{FocusRequester()}
    val keyboard=LocalSoftwareKeyboardController.current
    var field by remember(mark){mutableStateOf(s.note(mark).let{TextFieldValue(it,TextRange(it.length))})}
    LaunchedEffect(mark){
        if(s.typing){
            withFrameNanos{}
            focus.requestFocus()
            keyboard?.show()
        }
    }
    Quoted(mark.words,4)
    OutlinedTextField(field,{field=it;s.putNote(mark,it.text)},
        Modifier.fillMaxWidth().padding(top=12.dp,bottom=4.dp).focusRequester(focus).semantics{contentDescription="Note"},
        placeholder={Text("Write a note")},minLines=3,maxLines=8,
        keyboardOptions=KeyboardOptions(capitalization=KeyboardCapitalization.Sentences))
    Act(if(field.text.isBlank())"Remove highlight" else "Remove highlight and note",Res.drawable.ictrash2){
        s.panel=null
        s.unmark(b,mark)
    }
}

/** Everything the reader has marked in this book, in book order. */
@Composable internal fun MarkList(s:State,b:Book){
    val list by remember(b){derivedStateOf{s.entries(b)}}
    if(list.isEmpty()){
        Text(if(s.computer)"Select words in the book to highlight them or add a note." else "Hold a word in the book to highlight it or add a note.",Modifier.padding(vertical=8.dp),fontSize=16.sp,lineHeight=23.sp,color=muted)
        return
    }
    s.share?.let{send->Act(if(s.computer)"Save highlights & notes" else "Share highlights & notes",Res.drawable.iccopy){send(b.title,s.written(b))}}
    var shown by remember(b){mutableIntStateOf(40)}
    list.take(shown).forEach{e->
        val place=b.label(e.at)
        Row(verticalAlignment=Alignment.CenterVertically){
            val said=listOf(e.words,if(e.note.isBlank())"" else "Note: "+e.note,place,e.kind).filter{it.isNotBlank()}.joinToString(". ")
            Column(Modifier.weight(1f).press(said,.985f){
                val pin=e.pin
                if(pin!=null)s.listen(pin.at,pin.start,false,pin.label) else {s.leap(e.at);s.panel=null}
            }.padding(vertical=11.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                if(e.words.isNotBlank()){
                    if(e.mark!=null||e.key.startsWith("highlight"))Quoted(e.words,4)
                    else Text(e.words,fontFamily=prose.current,fontSize=16.sp,lineHeight=23.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                }
                if(e.note.isNotBlank())Text(e.note.trim(),fontSize=16.sp,lineHeight=22.sp)
                Detail(if(e.kind.isEmpty())place else "$place  ·  ${e.kind}",13)
            }
            val mark=e.mark
            if(mark!=null&&e.note.isNotBlank())Tap(Res.drawable.icpencil,"Edit note"){s.openNote(mark,true)}
            else Tap(Res.drawable.ictrash2,"Remove"){s.remove(b,e)}
        }
    }
    if(list.size>shown)Act("Show more"){shown+=80}
}

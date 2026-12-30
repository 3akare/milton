@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class,androidx.compose.ui.InternalComposeUiApi::class)
package milton

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.scene.ComposeScenePointer
import androidx.compose.ui.unit.*
import kotlin.math.abs

/** A drawn page with real glyph geometry, a sharp-tile log and an outline. */
internal class TestPdf(override val count:Int=6):Pdf {
    val tiles=mutableListOf<Pair<Rect,Int>>()
    private val lines=listOf(
        Line("t",Rect(.1f,.06f,.9f,.1f),"heading","Reading on glass"),
        Line("a",Rect(.08f,.16f,.47f,.18f),"body","The left column holds the first"),
        Line("b",Rect(.08f,.19f,.47f,.21f),"body","part of the argument in full."),
        Line("c",Rect(.08f,.22f,.47f,.24f),"body","It carries on over to the other"),
        Line("d",Rect(.53f,.16f,.92f,.18f),"body","side, where a target word sits."),
        Line("e",Rect(.53f,.19f,.92f,.21f),"body","The right column then finishes."),
        Line("f",Rect(.53f,.22f,.92f,.24f),"body","Nothing here crosses the gutter."))
    override val baseWidth=588
    override fun ratio(index:Int)=1.4f
    private fun draw(w:Int,h:Int,scale:Float,dx:Float,dy:Float):ImageBitmap {
        val image=ImageBitmap(w,h)
        CanvasDrawScope().draw(Density(1f),LayoutDirection.Ltr,Canvas(image),Size(w.toFloat(),h.toFloat())){
            drawRect(Color.White)
            for(line in lines)for((i,c) in line.text.withIndex())if(c!=' '){
                val step=line.box.width/line.text.length
                drawRect(if(line.id=="t")Color(0xFF9A3412) else Color(0xFF222222),
                    Offset((line.box.left+i*step)*scale-dx,line.box.top*1.4f*scale-dy),Size(step*.7f*scale,line.box.height*1.1f*scale))
            }
            drawRect(Color(0xFF2563EB),Offset(.1f*scale-dx,.5f*scale-dy),Size(.8f*scale,.4f*scale))
        }
        return image
    }
    override suspend fun render(index:Int,width:Int)=draw(width,(width*1.4f).toInt(),width.toFloat(),0f,0f)
    override suspend fun tile(index:Int,box:Rect,width:Int):ImageBitmap {
        tiles.add(box to width)
        return draw((box.width*width).toInt(),(box.height*width*1.4f).toInt(),width.toFloat(),box.left*width,box.top*width*1.4f)
    }
    // Lines are given as fractions of the page, so scale the vertical axis to width units.
    private val text=analyze(lines.flatMap{l->glyphs(l).map{Glyph(it.text,it.left,it.top*1.4f,it.right,it.bottom*1.4f,it.size,bold=it.bold)}},1.4f)
    override suspend fun layer(index:Int)=text
    override fun known(index:Int)=text
    override suspend fun outline()=listOf(Heading(0,"Reading on glass"),Heading(2,"\tA nested section"),Heading(4,"Closing"))
}

internal fun checkZoom(s:State,scene:ImageComposeScene,density:Float,now:()->Long,frame:()->Unit,save:(String)->Unit){
    // Debounced work waits on real time, while frames follow the simulated clock.
    // [until] gives a busy machine up to six more seconds.
    fun hold(name:String,until:()->Boolean={true}){
        repeat(8){Thread.sleep(35);frame()}
        var left=170
        while(!until()&&left-->0){Thread.sleep(35);frame()}
        save(name)
    }
    val outer=s.reader!!
    val pdf=TestPdf()
    val b=Book("zoom.pdf","Zoom","Test",0,"",emptyList(),pdf)
    s.books.add(b)
    s.open(b)
    hold("zoomPage")
    var last=Offset.Zero
    fun send(type:PointerEventType,first:Offset?,second:Offset?=null){
        if(first!=null)last=first
        // A null keeps that finger's slot but reports it as lifted.
        scene.sendPointerEvent(type,listOf(first,second).take(if(second==null)1 else 2).mapIndexed{i,p->ComposeScenePointer(PointerId(i+10L),(p?:last)*density,p!=null,PointerType.Touch)},timeMillis=now()/1000000)
        frame()
    }
    // Pinch from 60 dp to 180 dp apart around one point of the text.
    val focus=Offset(110f,250f)
    send(PointerEventType.Press,focus-Offset(30f,0f))
    send(PointerEventType.Press,focus-Offset(30f,0f),focus+Offset(30f,0f))
    for(i in 1..10)send(PointerEventType.Move,focus-Offset(30f+6*i,0f),focus+Offset(30f+6*i,0f))
    val live=s.zoom
    check(live in 2.6f..3.1f){"Pinch gave $live"}
    scene.sendPointerEvent(PointerEventType.Release,listOf(ComposeScenePointer(PointerId(10),(focus-Offset(90f,0f))*density,false,PointerType.Touch),
        ComposeScenePointer(PointerId(11),(focus+Offset(90f,0f))*density,false,PointerType.Touch)),timeMillis=now()/1000000)
    fun sharp()=pdf.tiles.isNotEmpty()&&pdf.tiles.last().let{it.second>588*2&&it.first.width<.7f}
    hold("pinched",::sharp)
    check(abs(s.zoom-live)<.02f)
    check(sharp()){"No sharp tile: ${pdf.tiles}"}
    check(s.position==0&&s.reader===b)
    // A drag inside the zoomed page pans. It must not turn the page.
    send(PointerEventType.Press,Offset(200f,400f))
    for(i in 1..6)send(PointerEventType.Move,Offset(200f-i*18,400f-i*10))
    send(PointerEventType.Release,null)
    hold("panned")
    check(s.position==0&&s.zoom>2f)
    // From the right edge, the same drag turns it and the next page starts unzoomed.
    repeat(5){
        send(PointerEventType.Press,Offset(340f,400f))
        for(i in 1..8)send(PointerEventType.Move,Offset(340f-i*36,400f))
        send(PointerEventType.Release,null)
        hold("edge")
        if(s.position==1)return@repeat
    }
    check(s.position>=1&&s.zoom==1f){"Edge drag stayed at ${s.position}, zoom ${s.zoom}"}
    s.jump(0)
    hold("edgeDone")
    // Double tap fits the column under the finger.
    repeat(2){
        send(PointerEventType.Press,Offset(100f,240f))
        send(PointerEventType.Release,null)
    }
    hold("column"){s.zoom>2.2f&&pdf.tiles.last().first.let{it.left<=.06f&&it.right in .49f..(.6f)}}
    check(s.zoom in 2.2f..2.35f){"Column fit gave ${s.zoom}"}
    val fit=pdf.tiles.last().first
    check(fit.left<=.06f&&fit.right in .49f..(.6f)){"Column is off center: $fit"}
    // Buttons remain an alternative to the pinch.
    s.zoomStep=-1
    hold("stepOut")
    s.zoomStep=-1
    hold("stepOutAgain")
    check(s.zoom==1f){"Zoom out left ${s.zoom}"}
    // Long press selects a word and the bar highlights it.
    kotlinx.coroutines.runBlocking{grabWord(s,b,0,pdf.layer(0).let{t->t.box(t.find("target").single().first).center})}
    hold("selected")
    check(s.grab?.words=="target"){"${s.grab?.words}"}
    val mark=s.highlight(b)!!
    s.grab=null
    hold("pdfHighlight")
    check(s.quads(b).single().label=="target"&&s.hasMarks(b))
    s.putNote(mark,"A note beside the column")
    hold("pdfNoted")
    val spot=noteSpots(s.quads(b),pdf.known(0),1.4f).single().second.center
    val column=s.zoom
    // The page is centered between the bars.
    val at=Offset(spot.x*392,(844-392*1.4f)/2+spot.y*392*1.4f)
    send(PointerEventType.Press,at)
    send(PointerEventType.Release,null)
    hold("pdfNoteSheet"){s.panel==Panel.Note}
    check(s.panel==Panel.Note&&s.noting==mark&&s.zoom==column){"The marker at $at opened ${s.panel}"}
    s.panel=null
    hold("pdfNoteClosed")
    s.panel=Panel.Find
    s.lastFind="column"
    hold("pdfFindEmpty")
    s.panel=null
    hold("pdfFindClosed")
    s.panel=Panel.Find
    hold("pdfFind")
    s.panel=Panel.Contents
    hold("pdfOutline")
    s.panel=Panel.Notes
    hold("pdfNotes")
    s.panel=null
    s.tint=true
    s.theme=2
    hold("pdfDark")
    s.theme=1
    hold("pdfSepia")
    s.theme=0
    s.tint=false
    s.leap(4)
    hold("leap")
    check(s.origins==0)
    s.back()
    hold("zoomClosed")
    s.books.remove(b)
    s.open(outer)
    hold("zoomOuter")
    println("Pinch, sharp tiles, pan, edge turn, column fit, selection, highlights, search and tint passed")
}

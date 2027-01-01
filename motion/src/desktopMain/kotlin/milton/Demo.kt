@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package milton

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.unit.Density
import java.io.File

/** Frames for the picture in the README: open a book, turn a page, highlight, go dark, listen.
 * MILTON_DEMO=1 writes them, 25 a second, to build/demo. docs/cloud-build.md turns them into a GIF. */
internal fun recordDemo(){
    val out=File("build/demo").apply{deleteRecursively();mkdirs()}
    val density=1.5f
    val s=State()
    var said:()->Unit={}
    s.narrator=object:Narrator{
        override fun prepare(take:Take,part:Int,upcoming:List<Take>,ready:()->Unit,reached:(Int)->Unit,ended:()->Unit,failed:()->Unit){
            var n=part
            said={if(n<take.parts.lastIndex)reached(++n) else ended()}
            ready()
        }
        override fun transport(playing:Boolean,speed:Float){}
        override fun stop(){said={}}
    }
    s.auto=false
    val finger=mutableStateOf<Offset?>(null)
    val turns=OneThread()
    val scene=ImageComposeScene(588,1266,density=Density(density),coroutineContext=turns){
        Box{
            Milton(s){}
            Canvas(Modifier.fillMaxSize()){finger.value?.let{
                drawCircle(Color.Gray.copy(.38f),19*density,it*density)
                drawCircle(Color.White.copy(.5f),19*density,it*density,style=androidx.compose.ui.graphics.drawscope.Stroke(1.5f*density))
            }}
        }
    }
    var clock=0L
    var index=0
    fun frame(save:Boolean=true){
        clock+=40000000L
        turns.pump()
        scene.render(clock).use{img->
            if(save)img.encodeToData()!!.use{File(out,"%04d.png".format(index++)).writeBytes(it.bytes)}
        }
    }
    fun wait(frames:Int)=repeat(frames){frame()}
    fun touch(t:PointerEventType,x:Float,y:Float){
        finger.value=Offset(x,y).takeIf{t!=PointerEventType.Release}
        scene.sendPointerEvent(t,Offset(x,y)*density,type=PointerType.Touch,timeMillis=clock/1000000)
    }
    fun tap(x:Int,y:Int,then:Int){
        touch(PointerEventType.Press,x.toFloat(),y.toFloat())
        wait(3)
        touch(PointerEventType.Release,x.toFloat(),y.toFloat())
        wait(then)
    }
    fun drag(x:Float,y:Float,toX:Float,toY:Float,steps:Int)=repeat(steps){i->
        touch(PointerEventType.Move,x+(toX-x)*(i+1)/steps,y+(toY-y)*(i+1)/steps)
        frame()
    }
    try{
        // Books someone has been reading.
        for((book,part) in listOf(3 to .2f,2 to .6f,1 to .4f)){val b=s.books[book];s.open(b);s.jump((b.length*part).toInt());s.back()}
        s.open(s.books[0]);s.jump(0);s.back()
        repeat(40){frame(false);turns.pump(10)}
        wait(28)
        tap(150,145,26)
        check(s.reader?.id=="2701")
        touch(PointerEventType.Press,330f,500f);drag(330f,500f,90f,500f,7);touch(PointerEventType.Release,90f,500f)
        wait(24)
        check(s.position>0)
        // Holding is timed by the wall clock.
        touch(PointerEventType.Press,110f,260f)
        repeat(14){Thread.sleep(50);frame()}
        drag(110f,260f,290f,290f,12)
        touch(PointerEventType.Release,290f,290f)
        wait(12)
        check(s.selection!=null)
        tap(76,804,22)
        check(s.passages(s.reader!!).isNotEmpty()){"The highlight button has moved"}
        tap(222,798,20)
        check(s.panel==Panel.Appearance)
        tap(237,389,16)
        check(s.theme==2)
        tap(196,90,16)
        check(s.panel==null)
        tap(301,34,34)
        check(s.listening)
        repeat(3){said();wait(30)}
        tap(40,34,18)
        check(!s.listening)
        tap(40,34,34)
        check(s.reader==null)
    }finally{scene.close();println("$index frames")}
}

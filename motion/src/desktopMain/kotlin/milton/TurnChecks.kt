@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class,androidx.compose.ui.InternalComposeUiApi::class)
package milton

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.unit.*
import kotlin.math.abs

/** Every page is an even grey, so any frame that is not grey shows something between the pages. */
private class Plain(val slow:Boolean):Pdf {
    override val count=6
    override val baseWidth=392
    override val printed=false
    private val made=mutableMapOf<Pair<Int,Int>,ImageBitmap>()
    override fun ratio(index:Int)=2f
    override fun cached(index:Int,width:Int)=made[index to width]
    override suspend fun render(index:Int,width:Int):ImageBitmap {
        if(slow)kotlinx.coroutines.delay(60)
        return made.getOrPut(index to width){ImageBitmap(width,width*2).also{Canvas(it).drawRect(Rect(0f,0f,width.toFloat(),width*2f),Paint().apply{color=Color(0xFF909090)})}}
    }
}

/** Swipes through still pages in each theme and measures the brightness across every frame. */
internal fun checkTurns(){
    for(theme in 0..3)for(reduced in listOf(false,true)){
        val s=State()
        s.theme=theme
        s.reduce=reduced
        val b=Book("plain.pdf","Plain","Test",0,"",emptyList(),Plain(false))
        s.books.add(b)
        val turns=OneThread()
        val scene=ImageComposeScene(392,800,density=Density(1f),coroutineContext=turns){Milton(s){}}
        var clock=0L
        s.clock={clock/1000000}
        var low=1f
        var high=0f
        var watch=false
        fun frame(){
            clock+=16_666_667L
            turns.pump()
            scene.render(clock).use{img->
                if(watch){
                    val map=img.toComposeImageBitmap().toPixelMap()
                    // Sample the middle of the page, clear of the bars above and below it.
                    for(y in listOf(300,400,500))for(x in 0 until 392){
                        val here=map[x,y].red
                        low=minOf(low,here);high=maxOf(high,here)
                    }
                }
            }
        }
        fun rest(){repeat(12){Thread.sleep(20);frame()}}
        repeat(20){frame()}
        s.open(b)
        repeat(60){frame()}
        rest()
        watch=true
        fun send(type:PointerEventType,x:Float){scene.sendPointerEvent(type,Offset(x,400f),timeMillis=clock/1000000,type=PointerType.Touch);frame()}
        for(way in listOf(-1,-1,1)){
            val from=if(way<0)330f else 60f
            send(PointerEventType.Press,from)
            for(i in 1..8)send(PointerEventType.Move,from+way*i*30)
            send(PointerEventType.Release,from+way*240)
            repeat(40){frame()}
            rest()
        }
        check(s.position==1){"Three swipes ended on ${s.position} in theme $theme"}
        val page=0x90/255f
        println("Theme $theme, reduced $reduced: page $page, frames from $low to $high")
        // The soft edge of the sliding page may darken a few pixels slightly. Nothing may brighten.
        check(high-page<.01f&&low>page*.84f){"A page turn flashed in theme $theme: $low to $high around $page"}
        scene.close()
    }
    println("Page turns never flashed in any theme")
}

@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package milton

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.geometry.Offset
import java.io.File
import kotlinx.coroutines.Dispatchers

/** Renders the shared screen with a controlled frame clock and simulated taps. */
fun main(){
    val out=File("build/review").apply{mkdirs()}
    val s=State()
    val density=1.5f
    val scene=ImageComposeScene(588,1266,density=Density(density), coroutineContext=Dispatchers.Unconfined) { Milton(s){} }
    var clock=0L
    var index=0
    val movie=System.getenv("MILTON_REEL")=="1"
    fun frame(save:Boolean=true){
        clock+=41666667L
        scene.render(clock).use{ img->
            if(movie&&save)img.encodeToData()!!.use{File(out,"f${index++}.png").writeBytes(it.bytes)}
        }
    }
    fun hold(name:String,frames:Int=15){
        if(!movie)repeat(3){clock+=180000000;frame(false)}
        scene.render(clock).use{img->img.encodeToData()!!.use{File(out,"$name.png").writeBytes(it.bytes)}}
        println("$name  panel=${s.panel} page=${s.page} theme=${s.theme} chrome=${s.chrome}")
        if(movie)repeat(frames){
            File(out,"$name.png").copyTo(File(out,"f${index++}.png"),true)
        }
    }
    fun tap(x:Int,y:Int,settle:Int=12,quick:Boolean=false){
        fun touch(type:PointerEventType){
            scene.sendPointerEvent(type,Offset(x*density,y*density),type=PointerType.Touch,timeMillis=clock/1000000)
        }
        touch(PointerEventType.Press)
        // Encode time is wall time for long-press detection. Never encode while holding the page.
        if (!quick) repeat(if(movie)3 else 1){frame()}
        touch(PointerEventType.Release)
        repeat(if(movie)settle else 2){frame()}
    }
    try{
        repeat(4){frame(false)}
        hold("library",23)
        tap(150,145)
        check(s.reader!=null)
        hold("reader",18)
        tap(350,34)
        check(s.item("bookmark2701:0")=="1")
        hold("bookmark",9)
        tap(196,805)
        check(s.panel==Panel.Appearance)
        hold("settings",18)
        tap(195,682)
        hold("type",8)
        check(s.sans)
        tap(300,680)
        tap(149,445)
        hold("paper",10)
        check(s.theme==1)
        tap(320,443)
        hold("nightSettings",10)
        check(s.theme==3)
        tap(335,371)
        hold("night",15)
        check(s.panel==null)
        tap(353,741)
        hold("turn",11)
        check(s.page==1)
        tap(182,350,quick=true)
        hold("quiet",25)
        check(!s.chrome)
    }finally{scene.close()}
}

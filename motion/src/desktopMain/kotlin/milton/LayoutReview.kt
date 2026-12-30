@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package milton

import androidx.compose.runtime.*
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import java.io.File

/** Capture shared layouts for visual inspection. This is not an Android
 * performance test or an automated accessibility pass. */
internal fun reviewLayouts(){
    val dir=File("build/layout-review").apply{mkdirs()}
    for((width,height,scale) in listOf(Triple(320,640,1.3f),Triple(392,844,2f),Triple(844,392,1f))){
        val s=State()
        val turns=OneThread()
        val scene=ImageComposeScene(width,height,density=Density(1f,fontScale=scale),coroutineContext=turns){Milton(s){}}
        var time=0L
        fun save(name:String){
            repeat(5){time+=250000000;turns.pump(25);scene.render(time).close()}
            scene.render(time).use{img->img.encodeToData()!!.use{File(dir,"$width-$name.png").writeBytes(it.bytes)}}
            println("$width $name")
        }
        try{
            save("library")
            s.tab=1
            save("collections")
            s.open(s.books[0])
            save("reader")
            s.selection=Passage(0,32)
            save("selection")
            s.clearSelection()
            s.panel=Panel.Appearance
            save("appearance")
            s.panel=null
            var rich by mutableStateOf(false)
            s.browse={}
            s.narrator=object:Narrator{
                override val natural get()=rich
                override val addNatural={}
                override fun prepare(text:String,upcoming:List<String>,voice:Int,ready:()->Unit,ended:()->Unit,failed:()->Unit){ready()}
                override fun transport(playing:Boolean,speed:Float){}
                override fun stop(){}
            }
            s.listen(autoplay=false)
            save("listen")
            repeat(4){s.talk!!.sleepLater()}
            save("listen")
            s.panel=Panel.Voices
            save("voices")
            rich=true
            save("voices-all")
            s.panel=null
        }finally{scene.close()}
    }
}

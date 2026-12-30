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
            s.search(true)
            s.query="carroll"
            save("search")
            s.search(false)
            s.addFolder={};s.backUp={};s.version="0.9";s.licences={emptyList()}
            s.folders["a"]="Papers"
            s.settings=true
            save("settings")
            s.theme=2;save("settings-dark");s.theme=0
            s.settings=false
            s.tab=1
            s.addShelf("Weekend",s.books[2]);s.addShelf("Weekend",s.books[3])
            save("collections")
            s.filter="folder:Weekend"
            s.panel=Panel.Shelf
            save("collection")
            s.panel=null
            s.open(s.books[0])
            save("reader")
            s.selection=Passage(0,32)
            save("selection")
            val b=s.reader!!
            val word=b.text.indexOf("lounging")
            s.selection=Passage(word,word+8)
            s.putNote(s.highlight(b)!!,"")
            val from=b.text.indexOf("vacantly")
            s.selection=Passage(from,b.text.indexOf('.',from)+1)
            val mark=s.highlight(b)!!
            s.clearSelection()
            s.putNote(mark,"The calm before the first lowering. Compare with the opening of the next chapter.")
            s.chrome=false
            for((i,name) in listOf("light","sepia","dark","oled").withIndex()){s.theme=i;save("noted-$name")}
            s.theme=0
            s.size=14
            s.spacing=1
            save("noted-tight")
            s.size=20
            s.spacing=3
            s.toggle("bookmark"+b.key(s.position))
            s.put("note"+b.key(b.offset(1)),"A page note from an earlier version")
            s.pin(b,word+200,word+200,"A passage saved while listening to the book")
            s.message=""
            for((i,name) in listOf(0 to "light",2 to "dark")){
                s.theme=i
                s.openNote(mark,true)
                save("note-$name")
                s.panel=Panel.Notes
                save("marks-$name")
                s.panel=null
            }
            s.theme=0
            s.panel=Panel.Appearance
            save("appearance")
            s.panel=null
            s.browse={}
            s.narrator=object:Narrator{
                override fun prepare(take:Take,part:Int,upcoming:List<Take>,ready:()->Unit,reached:(Int)->Unit,ended:()->Unit,failed:()->Unit){ready()}
                override fun transport(playing:Boolean,speed:Float){}
                override fun stop(){}
            }
            s.listen(autoplay=false)
            save("listen")
            s.talk!!.sleep(4)
            save("listen")
        }finally{scene.close()}
    }
}

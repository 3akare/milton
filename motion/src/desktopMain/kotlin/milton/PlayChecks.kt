@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package milton

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Follows the play button through a wait, and keeps a strip of its frames for review. */
internal fun checkPlay(){
    for(reduced in listOf(false,true)){
        val turns=OneThread()
        var playing by mutableStateOf(false)
        var loading by mutableStateOf(false)
        val scene=ImageComposeScene(144,144,density=Density(3f),coroutineContext=turns){
            CompositionLocalProvider(moving provides !reduced){Box(Modifier.fillMaxSize()){PlayButton(playing,loading){}}}
        }
        var clock=0L
        val strip=mutableListOf<BufferedImage>()
        fun frames(n:Int):List<Int>{
            val seen=mutableListOf<Int>()
            repeat(n){
                clock+=16_666_667L
                turns.pump()
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                scene.render(clock).use{
                    val image=it.toComposeImageBitmap().toAwtImage()
                    seen+=image.getRGB(0,0,144,144,null,0,144).contentHashCode()
                    if(strip.size<160)strip+=image
                }
            }
            return seen
        }
        fun rest(n:Int=40)=frames(n).last()
        val play=rest(5)
        // Real time passes too, because short delays run on the clock of the machine.
        fun wait(ms:Long){Thread.sleep(ms)}
        playing=true
        val pause=rest()
        check(pause!=play){"Play and pause look the same"}
        loading=true
        frames(2);wait(60)
        check(frames(2).last()==pause){"A short wait showed the ring"}
        loading=false
        wait(250)
        check(rest()==pause){"A short wait left a mark"}
        loading=true
        frames(2);wait(260)
        val ring=frames(80)
        check(ring.takeLast(30).toSet().size>20){"The ring stands still while speech is prepared"}
        loading=false
        check(rest(60)==pause){"The ring did not part into the pause bars"}
        check(frames(5).toSet().size==1){"The button keeps moving after sound starts"}
        loading=true
        frames(2);wait(260);frames(50)
        playing=false
        check(rest(60)==play){"Pausing during a wait did not return to play"}
        scene.close()
        val every=strip.filterIndexed{i,_->i%4==0}
        val sheet=BufferedImage(144*10,144*((every.size+9)/10),BufferedImage.TYPE_INT_RGB)
        sheet.createGraphics().apply{every.forEachIndexed{i,image->drawImage(image,i%10*144,i/10*144,null)};dispose()}
        File("build/review").mkdirs()
        ImageIO.write(sheet,"png",File("build/review/play${if(reduced)"Still" else ""}.png"))
    }
    println("The play button follows every wait and settles")
}

@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package milton

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.readmilton.study.*
import java.io.File
import java.io.RandomAccessFile
import kotlinx.coroutines.*
import kotlinx.coroutines.swing.Swing
import org.jetbrains.skia.EncodedImageFormat

/** A pretend speaker that takes sound at the speed a real one plays it, and writes down what would be heard. */
private class Tape(private val to:File,override val rate:Int):Outlet{
    private var began=0L
    private var sent=0L
    private val due get()=if(began==0L)0L else (System.nanoTime()-began)*rate/1_000_000_000
    private val kept=ArrayList<ShortArray>()
    override val waiting get()=(sent-due).coerceIn(0,rate.toLong()).toInt()
    override fun write(piece:ShortArray){
        // A gap in the supply is heard as silence, so it is written as silence.
        if(began==0L)began=System.nanoTime()
        val gap=due-sent
        if(gap>0){put(ShortArray(gap.toInt()));sent+=gap}
        put(piece)
        sent+=piece.size
        while(waiting>rate*12/100)Thread.sleep(4)
    }
    private fun put(piece:ShortArray){kept.add(piece)}
    override fun drop(){
        var left=waiting
        while(left>0&&kept.isNotEmpty()){val last=kept.removeLast();if(last.size>left)kept.add(last.copyOf(last.size-left));left-=last.size}
        began=0;sent=0
    }
    override fun close(){
        flush()
        began=0;sent=0
    }
    private fun flush(){
        val before=if(to.isFile)readWave(to).sound else ShortArray(0)
        writeWave(before+kept.fold(ArrayList<Short>()){all,p->all.apply{for(x in p)add(x)}}.toShortArray(),rate,to)
        kept.clear()
    }
}

/** Checks the computer app's own parts together: the library, the PDF engine, the scan reader and the voice, in one
 * program with the screens. Arguments: a folder to work in, then books. With "window" first, it only opens the real
 * window, with a pretend speaker, for a machine that has none. */
internal object Trial{
    @JvmStatic fun main(args:Array<String>){
        val window=args.first()=="window"
        val home=File(args[if(window)1 else 0])
        val books=args.drop(if(window)2 else 1).map(::File)
        val heard=File(home,"heard.wav")
        home.mkdirs()
        val open={Computer(Homes(home,File(home,"cache"))){DesktopVoice(it,Speaker{rate->Tape(heard,rate)})}}
        if(window){present(open());System.exit(0)}
        val fine=runBlocking(Dispatchers.Swing){runCatching{run(home,books,heard,open)}.onFailure{it.printStackTrace()}.isSuccess}
        System.exit(if(fine)0 else 1)
    }
    private suspend fun until(what:String,seconds:Int=60,done:()->Boolean){
        val end=System.nanoTime()+seconds*1_000_000_000L
        while(!done()){check(System.nanoTime()<end){"Waited $seconds seconds for: $what"};delay(30)}
    }
    /** Faster speech must be shorter by the right amount, at the same pitch, without clicks. */
    private fun quick(clip:Clip){
        fun jump(s:ShortArray)=(1 until s.size).maxOf{kotlin.math.abs(s[it]-s[it-1])}
        /** The voice's pitch at one moment, as a number of samples, or 0 where there is no clear one. */
        fun pitch(s:ShortArray,at:Int):Int {
            val lags=clip.rate/320..clip.rate/75
            if(at<0||at+2048+lags.last>=s.size)return 0
            val power=(0 until 2048).sumOf{s[at+it].toDouble()*s[at+it]}
            if(power<2048*600.0*600)return 0
            return lags.map{lag->
                val both=(0 until 2048).sumOf{s[at+it].toDouble()*s[at+it+lag]}
                lag to both/kotlin.math.sqrt(power*(1+(0 until 2048).sumOf{s[at+it+lag].toDouble()*s[at+it+lag]}))
            }.maxBy{it.second}.let{if(it.second>.75)it.first else 0}
        }
        /** How much of the faster speech has the pitch of the same moment in the clip. An average of each whole clip
         * is no measure of it: a voice rises and falls, and a few words more or less tip the average. */
        fun same(fast:ShortArray,speed:Float):Float {
            val near=(0 until fast.size step 1024).mapNotNull{
                val a=pitch(clip.sound,(it*speed+1024*(speed-1)).toInt())
                val b=pitch(fast,it)
                if(a==0||b==0)null else kotlin.math.abs(b-a)<=a*.12f
            }
            check(near.size>4){"Too little speech to compare"}
            return near.count{it}/near.size.toFloat()
        }
        for(speed in listOf(1.5f,2f)){
            val made=Stretch(clip.sound,clip.rate,0)
            val out=ArrayList<Short>()
            while(!made.done)for(x in made.next(speed))out.add(x)
            val fast=out.toShortArray()
            val ratio=clip.sound.size.toFloat()/fast.size
            val same=same(fast,speed)
            println("  $speed times: ratio $ratio, same pitch in ${(same*100).toInt()}%, largest step ${jump(clip.sound)} and ${jump(fast)}")
            check(ratio in speed*.96f..speed*1.04f)
            check(same>.9f){"The pitch moved"}
            check(jump(fast)<=jump(clip.sound)*1.25f){"Clicks"}
        }
    }
    private suspend fun run(home:File,files:List<File>,heard:File,open:()->Computer){
        println("${System.getProperty("os.name")} ${System.getProperty("os.version")} ${System.getProperty("os.arch")}")
        var pc=open()
        pc.start()
        var scene=ImageComposeScene(1180,820,Density(1f),Dispatchers.Swing){Desk(pc){}}
        var clock=0L
        suspend fun shot(name:String,frames:Int=40){
            repeat(frames){scene.render(clock).close();clock+=16_000_000;delay(8)}
            File(home,"$name.png").writeBytes(scene.render(clock).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
        try{
            shot("library-empty")
            for(f in files){
                val t=System.nanoTime()
                pc.s.reader=null
                pc.import(listOf(f))
                val b=checkNotNull(pc.s.reader){"${f.name} did not open: ${pc.s.message}"}
                check(pc.s.books.any{it.id==b.id})
                println("${f.name}: ${b.kind}, ${b.count} pages in ${(System.nanoTime()-t)/1_000_000} ms")
                b.pdf?.let{pdf->
                    until("page one of ${f.name}"){scene.render(clock).close();clock+=16_000_000;listOf(pdf.baseWidth,1600,1200).any{pdf.cached(0,it)!=null}}
                    println("  page one after ${(System.nanoTime()-t)/1_000_000} ms")
                }
                shot("open-"+f.nameWithoutExtension,60)
                b.pdf?.takeIf{it.printed}?.let{pdf->
                    val words=withContext(Dispatchers.Default){var n=0;for(i in 0 until minOf(3,b.count))n+=pdf.layer(i)?.spoken?.text?.length?:0;n}
                    println("  $words characters of text on the first pages")
                    check(words>0){"${f.name} has no words"}
                }
            }
            val s=pc.s
            val b=s.reader!!
            val t=System.nanoTime()
            s.listen()
            shot("listening-start",2)
            until("the play button",20){scene.render(clock).close();clock+=16_000_000;s.talk!=null}
            s.talk!!.play(true)
            until("the first sound",60){scene.render(clock).close();clock+=16_000_000;s.talk!!.ready&&s.narrator?.loading==false}
            println("First sound after ${(System.nanoTime()-t)/1_000_000} ms")
            val first=s.talk!!.index
            val end=System.nanoTime()+14_000_000_000
            while(System.nanoTime()<end){scene.render(clock).close();clock+=16_000_000;delay(8);check(s.talk!!.error.isEmpty()){s.talk!!.error}}
            shot("listening")
            check(s.talk!!.index>first){"The voice did not go past the first sentence"}
            s.talk!!.play(false)
            delay(400)
            val sound=readWave(heard)
            val loud=sound.sound.count{kotlin.math.abs(it.toInt())>800}
            println("Heard ${sound.sound.size*10/sound.rate/10f} s, $loud loud samples")
            check(loud>sound.rate){"Almost nothing was heard"}
            quick(readWave(pc.shelf.speech.listFiles()!!.filter{it.name.endsWith(".wav")}.maxBy{it.length()}))
            s.endListening()
            s.jump(minOf(2,b.count-1))
            shot("page")
            val at=s.position
            s.back()
            shot("library")
            scene.close()
            val closing=System.nanoTime()
            pc.close()
            println("Closed in ${(System.nanoTime()-closing)/1_000_000} ms")
            // Ending the program would let go of the files.
            pc.engine.release()
            // Everything must still be there the next time.
            pc=open()
            pc.start()
            scene=ImageComposeScene(1180,820,Density(1f),Dispatchers.Swing){Desk(pc){}}
            val again=checkNotNull(pc.s.books.find{it.id==b.id}){"The book is gone after a restart"}
            check(pc.s.books.count{it.cover==0}==files.distinctBy{it.readBytes().contentHashCode()}.size)
            check(pc.s.recent==b.id)
            pc.s.open(again)
            until("the book to open again"){pc.s.reader?.id==b.id}
            check(pc.s.position==at){"Opened at ${pc.s.position}, left at $at"}
            val zip=File(home,"backup.zip")
            check(pc.shelf.backUp(zip){}==files.size)
            pc.s.back()
            pc.s.removeBook(pc.s.books.first{it.id==b.id})
            until("the book to go"){pc.s.books.none{it.id==b.id}}
            println("  "+pc.shelf.restore(zip){})
            check(pc.shelf.list().any{it.id==b.id}){"The backup did not bring the book back"}
            if(System.getProperty("os.name").startsWith("Windows")){
                // Nobody is here to choose, so only look at it.
                Thread{println("  folder: "+Folders.choose(null))}.apply{isDaemon=true}.start()
                delay(5000)
                javax.imageio.ImageIO.write(java.awt.Robot().createScreenCapture(java.awt.Rectangle(java.awt.Toolkit.getDefaultToolkit().screenSize)),"png",File(home,"folder.png"))
            }
            println("Computer checks passed")
        }finally{scene.close();pc.close()}
    }
}

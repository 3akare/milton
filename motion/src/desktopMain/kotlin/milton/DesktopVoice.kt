package app.readmilton.study

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.k2fsa.sherpa.onnx.*
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.swing.SwingUtilities
import milton.*

/** One recording to play: [parts], which begin at sentence [first] of the take, from the one numbered [seek] within it.
 * [rest] is the silence after it. */
private class Passed(val parts:List<String>,val first:Int,val rest:Int,val seek:Int=0){
    val text=parts.joinToString(" ")
}

/** The phone's voice on a computer. It always has time for the best quality, so it needs none of the phone's shortcuts.
 * Speech is kept on disk, so nothing is made twice. The worker owns the model. Everything else belongs to the screen. */
internal class DesktopVoice(private val clips:File,private val speaker:Speaker=Speaker(),private val ui:(()->Unit)->Unit={SwingUtilities.invokeLater(it)}):Narrator,AutoCloseable{
    private val worker=ScheduledThreadPoolExecutor(1){job->Thread(job,"Milton voice").apply{isDaemon=true}}.apply{executeExistingDelayedTasksAfterShutdownPolicy=false}
    private var model:OfflineTts?=null
    private var idle:ScheduledFuture<*>?=null
    private var waiting:List<Passed> =emptyList()
    private var busy=false
    private var onReady:()->Unit={}
    private var onReached:(Int)->Unit={}
    private var onEnded:()->Unit={}
    private var onFailed:()->Unit={}
    private var told=0
    @Volatile private var generation=0
    @Volatile private var asked=0
    @Volatile private var playing=false
    override var loading by mutableStateOf(false)
        private set
    init{clips.mkdirs()}

    private fun open():OfflineTts {
        model?.let{return it}
        Parts.runtime
        fun part(name:String)=Parts.file("voice/$name").path
        val voice=OfflineTtsSupertonicModelConfig(part("duration_predictor.int8.onnx"),part("text_encoder.int8.onnx"),
            part("vector_estimator.int8.onnx"),part("vocoder.int8.onnx"),part("tts.json"),part("unicode_indexer.bin"),part("voice.bin"))
        val threads=(Runtime.getRuntime().availableProcessors()/2).coerceIn(2,6)
        return OfflineTts(null,OfflineTtsConfig(OfflineTtsModelConfig(supertonic=voice,numThreads=threads))).also{model=it}
    }
    /** The model takes about 250 MB. Give it back when nobody has listened for a while. */
    private fun rest(){
        idle?.cancel(false)
        idle=worker.schedule({if(!playing){model?.release();model=null}},3,TimeUnit.MINUTES)
    }
    private fun clip(text:String)=File(clips,ClipKey+MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(16).joinToString(""){"%02x".format(it)}+".wav")
    /** Where the sentences of a clip begin, in samples. */
    private fun notes(clip:File)=File(clip.path+".s")
    private fun saved(text:String)=clip(text).isFile
    private fun make(piece:Passed){
        val f=clip(piece.text)
        if(f.isFile)return
        val audio=open().generateWithConfig(piece.text,GenerationConfig(sid=Speaker6,speed=1f,numSteps=Steps,extra=mapOf("lang" to "en")))
        check(audio.samples.isNotEmpty())
        val sound=trimmed(audio.samples,audio.sampleRate,piece.rest)
        if(piece.parts.size>1)notes(f).writeText(starts(sound,audio.sampleRate,piece.parts).joinToString(" "))
        val part=File(clips,"part")
        writeWave(ShortArray(sound.size){(sound[it]*Gain*32767).toInt().coerceIn(-32767,32767).toShort()},audio.sampleRate,part)
        check(part.renameTo(f))
        trim()
        rest()
    }
    private var sinceTrim=0
    private fun trim(){
        if(sinceTrim++%40!=0)return
        val all=clips.listFiles{f->f.name.endsWith(".wav")}.orEmpty().sortedBy{it.lastModified()}
        var total=all.sumOf{it.length()}
        for(f in all){
            if(total<=ClipLimit)break
            total-=f.length()
            f.delete()
            notes(f).delete()
        }
    }
    /** How to play [take] from sentence [part]: what is saved, or else its first sentence and then the rest. */
    private fun plan(take:Take,part:Int):List<Passed> {
        for(from in part downTo 0){
            val some=take.from(from)
            if(saved(some.text))return listOf(Passed(some.parts,from,take.rest,part-from))
        }
        val rest=take.from(part)
        return lots(rest).map{r->Passed(rest.parts.slice(r),part+r.first,if(r.last==rest.parts.lastIndex)take.rest else Take.Turn)}
    }
    private fun store(take:Take)=saved(take.text)||runCatching{make(Passed(take.parts,0,take.rest))}.onFailure(::report).isSuccess
    private fun report(e:Throwable){System.err.println("Speech failed: $e")}
    override fun early(takes:List<Take>,part:Int){
        val id=++asked
        val first=takes.firstOrNull()?:return
        val now=generation
        worker.execute{
            fun gone()=id!=asked||now!=generation
            for(piece in plan(first,part))if(gone()||runCatching{make(piece)}.onFailure(::report).isFailure)return@execute
            var lead=0f
            for(take in takes.drop(1)){
                if(gone()||lead>Lead||!store(take))return@execute
                lead+=take.text.length/Take.Pace
            }
            if(!gone())runCatching{open()}
        }
    }
    override fun prepare(take:Take,part:Int,upcoming:List<Take>,ready:()->Unit,reached:(Int)->Unit,ended:()->Unit,failed:()->Unit){
        cancel()
        asked++
        val id=generation
        onReady=ready;onReached=reached;onEnded=ended;onFailed=failed
        told=part
        val parts=plan(take,part)
        waiting=parts
        advance(id)
        worker.execute{
            for(piece in parts){
                if(id!=generation)return@execute
                val fine=runCatching{make(piece)}.onFailure(::report).isSuccess
                ui{if(id==generation){if(!fine)fail() else if(!busy)advance(id)}}
                if(!fine)return@execute
            }
            fill(upcoming,id)
        }
    }
    private fun fill(takes:List<Take>,id:Int){
        var lead=0f
        for(take in takes){
            if(id!=generation||lead>Lead||!store(take))return
            lead+=take.text.length/Take.Pace
        }
    }
    override fun ahead(upcoming:List<Take>){val id=generation;worker.execute{fill(upcoming,id)}}
    private fun cancel(){
        generation++
        waiting=emptyList()
        busy=false
        speaker.clear()
        loading=false
    }
    private fun fail(){stop();onFailed()}
    /** Start the next piece if it exists. The worker calls again when it arrives. */
    private fun advance(id:Int){
        val piece=waiting.firstOrNull()?:return
        val f=clip(piece.text)
        if(!f.isFile){loading=playing;return}
        waiting=waiting.drop(1)
        busy=true
        f.setLastModified(System.currentTimeMillis())
        val sound=try{readWave(f)}catch(_:Exception){f.delete();fail();return}
        val marks=if(piece.parts.size<2)intArrayOf(0) else runCatching{notes(f).readText().split(' ').map{it.toInt()}.toIntArray()}.getOrNull()?.takeIf{it.size==piece.parts.size}
            ?:piece.parts.runningFold(0){sum,p->sum+p.length+1}.dropLast(1).map{(it.toLong()*sound.sound.size/(piece.text.length+1)).toInt()}.toIntArray()
        loading=false
        speaker.start(sound,marks.getOrElse(piece.seek){0},marks,
            told={n->ui{if(id==generation){val at=piece.first+maxOf(n,piece.seek);if(at>told){told=at;onReached(at)}}}},
            ended={ui{if(id==generation){busy=false;if(waiting.isEmpty())onEnded() else advance(id)}}},
            failed={ui{if(id==generation)fail()}})
        onReady()
    }
    override fun transport(playing:Boolean,speed:Float){
        this.playing=playing
        speaker.speed=speed
        speaker.play(playing)
        loading=playing&&!busy&&waiting.isNotEmpty()
        if(!playing)rest()
    }
    override fun stop(){cancel();playing=false;speaker.play(false);rest()}
    override fun close(){
        stop()
        speaker.close()
        worker.execute{model?.release();model=null}
        worker.shutdown()
        worker.awaitTermination(3,TimeUnit.SECONDS)
    }
    private companion object{
        /** The same voice, steps, loudness and names as on Android. */
        const val Speaker6=6
        const val Steps=5
        const val ClipKey="super6b-"
        const val Gain=1.4f
        const val ClipLimit=800L*1024*1024
        /** Seconds of speech to have ready beyond the sentence being read. */
        const val Lead=150f
    }
}

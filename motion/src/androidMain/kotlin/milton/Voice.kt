package app.readmilton.study

import android.app.ActivityManager
import android.content.*
import android.media.*
import android.os.*
import androidx.compose.runtime.*
import com.k2fsa.sherpa.onnx.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.*
import milton.*

/** One recording to play. It says [parts], which begin at sentence [first] of the take, and starts at the
 * one numbered [seek] within it. [rest] is the silence after it. */
private class Chunk(val parts:List<String>,val first:Int,val rest:Int,val seek:Int=0){
    val text=parts.joinToString(" ")
    val seconds get()=text.length/Take.Pace
}

/** Speech is made a paragraph at a time and kept on disk, so nothing is made twice. When sound is due
 * sooner than that, the same words are made in single sentences.
 * Only the worker owns the ONNX session. Audio, state and callbacks belong to Main. */
internal class Voice(context:Context,private val interrupted:()->Unit):Narrator {
    private val app=context.applicationContext
    private val worker=Executors.newSingleThreadExecutor()
    private val ui=Handler(Looper.getMainLooper())
    private val manager=app.getSystemService(AudioManager::class.java)
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener({change->
            when(change){
                AudioManager.AUDIOFOCUS_GAIN->if(held){held=false;sound()}
                // A call or a spoken direction borrows the speaker. Carry on when it is done.
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK->{
                    held=true
                    if(prepared)runCatching{player?.pause()}
                }
                AudioManager.AUDIOFOCUS_LOSS->{focused=false;halt()}
            }
        },ui).build()
    private var held=false
    /** Keeps synthesis going between sentences with the screen off. */
    private val awake=app.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"milton:speech")
        .apply{setReferenceCounted(false)}
    private val unplugged=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){if(playing)halt()}
    }
    private var focused=false
    private var player:MediaPlayer?=null
    private var prepared=false
    @Volatile private var playing=false
    @Volatile private var speed=1f
    private var engine:OfflineTts?=null
    /** The pieces of the current take that have not started yet, and the one that has. */
    private var waiting:List<Chunk> =emptyList()
    private var now:Chunk?=null
    /** Where each sentence of [now] begins, in milliseconds. */
    private var marks=intArrayOf()
    /** The sentence last reported to [onReached]. */
    private var told=0
    private var onReached:(Int)->Unit={}
    private var onReady:()->Unit={}
    private var onEnded:()->Unit={}
    private var onFailed:()->Unit={}
    @Volatile private var generation=0
    @Volatile private var making:File?=null
    private val clips=File(app.cacheDir,"speech").apply{mkdirs()}
    override var loading by mutableStateOf(false)
        private set
    /** Counts requests made before Play, so a page turn drops the old ones. */
    @Volatile private var asked=0
    /** The worker and the threads the model started, which share one priority. */
    @Volatile private var threads=intArrayOf()
    /** Speech made for later gives way to everything on screen. */
    @Volatile private var quiet=false
    private val idle=Runnable{if(!playing)rest()}
    /** Turns finished speech into small files while the next is being made. */
    private val packer=Executors.newSingleThreadExecutor{job->Thread{Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);job.run()}}
    private val follow=object:Runnable{
        override fun run(){
            val piece=now?:return
            val at=if(prepared&&playing)runCatching{player?.currentPosition}.getOrNull() else null
            if(at!=null){
                var part=piece.seek
                for(i in marks.indices)if(at>=marks[i]&&i>part)part=i
                tell(piece.first+part)
            }
            if(now===piece&&playing)ui.postDelayed(this,60)
        }
    }
    private fun tell(part:Int){if(part>told){told=part;onReached(part)}}
    /** When the reader asked for sound that has not come yet, and how long the last wait was. */
    private var since=0L
    private var waited=0f
    private var gaps=0
    /** The last take ran out by itself, so a wait now is a gap in the reading. */
    private var chained=false
    /** Recent seconds of speech made, and the seconds that took. */
    private var spoken=0f
    private var spent=0f
    /** Characters to have ready before sound starts. Above zero only on a phone slower than speech. */
    private var gather=0

    init{
        app.registerReceiver(unplugged,IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        // Once the app has drawn, clear what older versions left.
        ui.postDelayed(::settle,3000)
    }
    private fun halt(){
        playing=false
        loading=false
        held=false
        letSleep()
        if(prepared)runCatching{player?.pause()}
        interrupted()
    }
    private fun letSleep(){if(awake.isHeld)awake.release()}
    /** How long speech takes to make for each second of it, at [Best] steps. Zero until measured. */
    private val prefs=app.getSharedPreferences("voice",Context.MODE_PRIVATE)
    @Volatile private var pace=prefs.getFloat("pace2",0f)
    /** Fewer steps finish sooner and sound a little rougher. Time in hand buys the best. */
    private fun steps(lead:Float):Int {
        val lag=pace*maxOf(speed,1f)
        return if(pace==0f)4 else if(lag<.6f||lead>60&&lag<1f)Best else if(lag<.8f)4 else 3
    }
    private fun share(steps:Int)=1-.1f*(Best-steps)
    /** Seconds to make [text]. An unmeasured phone is taken for a slow one. */
    private fun cost(text:String)=text.length/Take.Pace*(if(pace==0f).7f else pace*share(steps(0f)))
    override val report get()="10 s of speech takes ${"%.1f".format(pace*10)} s to make. Last start ${"%.1f".format(waited)} s. Gaps $gaps. ${quick()} fast cores."
    private fun hush(on:Boolean){
        quiet=on
        level()
    }
    private fun level(){
        // One step above the level where Android keeps work to the slow cores.
        for(t in threads)runCatching{Process.setThreadPriority(t,if(quiet)Process.THREAD_PRIORITY_BACKGROUND-1 else Process.THREAD_PRIORITY_DEFAULT)}
    }
    private fun tasks()=File("/proc/self/task").list().orEmpty().mapNotNull{it.toIntOrNull()}.toSet()

    private fun settle()=worker.execute{
        // Up to 0.8 the voices were unpacked here. They came with those versions and nothing uses them now.
        for(old in listOf("kokoro-986f8279","kokoro-986f8279.part","quick-1","quick-1.part"))File(app.noBackupFilesDir,old).deleteRecursively()
        app.cacheDir.listFiles{f->f.name.startsWith("read-")&&f.name.endsWith(".wav")}?.forEach{it.delete()}
        clips.listFiles{f->!f.name.startsWith(ClipKey)}?.forEach{it.delete()}
    }
    private fun open():OfflineTts {
        engine?.let{return it}
        fun part(name:String)="voice/$name"
        // Read in place from the APK, so there is no first-time setup and no second copy.
        val voice=OfflineTtsSupertonicModelConfig(part("duration_predictor.int8.onnx"),part("text_encoder.int8.onnx"),
            part("vector_estimator.int8.onnx"),part("vocoder.int8.onnx"),part("tts.json"),part("unicode_indexer.bin"),part("voice.bin"))
        val me=Process.myTid()
        fun name(t:Int)=runCatching{File("/proc/self/task/$t/comm").readText()}.getOrNull()
        val before=tasks()
        return OfflineTts(app.assets,OfflineTtsConfig(OfflineTtsModelConfig(supertonic=voice,numThreads=quick()))).also{
            engine=it
            // The model's threads carry the name of the one that started them.
            val mine=name(me)
            threads=((tasks()-before).filter{t->name(t)==mine}+me).toIntArray()
            level()
        }
    }
    /** How many of the phone's cores are its fast ones. Slow cores hold the others back. */
    private fun quick():Int {
        val all=Runtime.getRuntime().availableProcessors()
        val speeds=(0 until all).mapNotNull{runCatching{File("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_max_freq").readText().trim().toInt()}.getOrNull()}
        val fast=speeds.count{it>speeds.min()}
        return (if(fast>0)fast else all/2).coerceIn(2,4)
    }
    /** The model needs about 250 MB. Leave that alone when the phone is short of it. */
    private fun room():Boolean {
        if(engine!=null)return true
        val memory=ActivityManager.MemoryInfo().also{app.getSystemService(ActivityManager::class.java).getMemoryInfo(it)}
        return !memory.lowMemory&&memory.availMem-memory.threshold>=300L*1024*1024
    }
    /** Whether the phone can spare work that nobody is waiting for. */
    private fun fit():Boolean {
        if(Build.VERSION.SDK_INT>=29&&app.getSystemService(PowerManager::class.java).currentThermalStatus>=PowerManager.THERMAL_STATUS_MODERATE)return false
        val battery=app.getSystemService(BatteryManager::class.java)
        return battery.isCharging||battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) !in 1..15
    }
    override fun early(takes:List<Take>,part:Int){
        val id=++asked
        ui.removeCallbacks(idle)
        val first=takes.firstOrNull()
        if(first==null){ui.postDelayed(idle,60_000);return}
        val now=generation
        if(!room())return
        hush(true)
        worker.execute{
            fun gone()=id!=asked||now!=generation
            var lead=0f
            for(piece in plan(first,part)){
                if(gone()||runCatching{make(piece,lead)}.isFailure)return@execute
                lead+=piece.seconds
            }
            for(take in takes.drop(1)){
                if(gone()||lead>60&&!fit())return@execute
                if(!store(take,lead,::gone))return@execute
                lead+=take.text.length/Take.Pace
            }
            // With everything saved the model may not be loaded yet. The next page will need it.
            if(!gone())runCatching{open()}
        }
    }
    private fun saved(text:String)=clip(text).isFile
    private fun ready(text:String)=clip(text).let{it.isFile||it==making}
    private fun small(take:Take,from:Int=0)=lots(take).map{r->
        Chunk(take.parts.slice(r),from+r.first,if(r.last==take.parts.lastIndex)take.rest else Take.Turn)}
    /** How to play [take] from sentence [part]: what is saved, or else what will be heard soonest. */
    private fun plan(take:Take,part:Int):List<Chunk> {
        for(from in part downTo 0){
            val some=take.from(from)
            if(ready(some.text))return listOf(Chunk(some.parts,from,take.rest,part-from))
        }
        val rest=take.from(part)
        val small=small(rest,part)
        if(small.size>1&&(small.any{ready(it.text)}||cost(rest.text)>2.5f)){
            // A sentence in the middle of a small piece that is saved.
            val head=small[0]
            return halves(head)+small.drop(1)
        }
        return halves(Chunk(rest.parts,part,take.rest))
    }
    /** One long sentence on a slow phone starts with its first clause. */
    private fun halves(piece:Chunk):List<Chunk> {
        if(piece.parts.size>1||ready(piece.text))return listOf(piece)
        val two=opening(piece.text)
        if(two.size<2||!two.all{saved(it)}&&cost(piece.text)<4)return listOf(piece)
        return listOf(Chunk(listOf(two[0]),piece.first,Take.Clause),Chunk(listOf(two[1]),piece.first,piece.rest))
    }
    /** Make [take] for later, whole if [lead] seconds of speech in hand allow it. False to give up. */
    private fun store(take:Take,lead:Float,gone:()->Boolean):Boolean {
        val small=small(take)
        if(saved(take.text)||small.all{saved(it.text)})return true
        val whole=small.size==1||cost(take.text)<lead/maxOf(speed,1f)*.8f&&small.none{saved(it.text)}
        for(piece in if(whole)listOf(Chunk(take.parts,0,take.rest)) else small)
            if(gone()||runCatching{make(piece,lead)}.onFailure{android.util.Log.w("Milton","Speech failed",it)}.isFailure)return false
        return true
    }
    private fun clip(text:String):File {
        val digest=MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return File(clips,ClipKey+digest.take(16).joinToString(""){"%02x".format(it)})
    }
    /** Where the sentences of a clip begin. */
    private fun notes(clip:File)=File(clip.path+".s")
    /** Runs on the worker. The clip appears under its final name only when complete. */
    private fun make(piece:Chunk,lead:Float){
        val f=clip(piece.text)
        if(f.isFile)return
        making=f
        val tts=open()
        val steps=steps(lead)
        val start=SystemClock.elapsedRealtime()
        val audio=tts.generateWithConfig(piece.text,GenerationConfig(sid=Speaker,speed=1f,numSteps=steps,extra=mapOf("lang" to "en")))
        check(audio.samples.isNotEmpty())
        val took=(SystemClock.elapsedRealtime()-start)/1000f
        val lasts=audio.samples.size.toFloat()/audio.sampleRate
        val rate=audio.sampleRate
        val sound=trimmed(audio.samples,rate,piece.rest)
        if(piece.parts.size>1)notes(f).writeText(starts(sound,rate,piece.parts).joinToString(" "){(it*1000L/rate).toString()})
        val pcm=ShortArray(sound.size){(sound[it]*Gain*32767).toInt().coerceIn(-32767,32767).toShort()}
        // Plain samples can be played at once. Packing them takes a while on a slow phone.
        val part=File(clips,"part")
        wave(pcm,rate,part)
        check(part.renameTo(f))
        packer.execute{
            val small=File(clips,"pack")
            runCatching{compress(pcm,rate,small);if(f.isFile)small.renameTo(f)}
            small.delete()
        }
        ui.post{
            // Judge recent work only, so one busy moment does not stick.
            spoken=spoken*.7f+lasts
            spent=spent*.7f+took/share(steps)
            if(spoken>5f){
                val old=pace
                pace=spent/spoken
                if(kotlin.math.abs(pace-old)>.03f)prefs.edit().putFloat("pace2",pace).apply()
            }
        }
        trim()
    }
    private fun wave(pcm:ShortArray,rate:Int,to:File){
        val b=ByteBuffer.allocate(44+pcm.size*2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36+pcm.size*2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(rate).putInt(rate*2).putShort(2).putShort(16).put("data".toByteArray()).putInt(pcm.size*2)
        b.asShortBuffer().put(pcm)
        to.writeBytes(b.array())
    }
    /** Mono AAC. About a tenth the size of the raw samples. */
    private fun compress(samples:ShortArray,rate:Int,to:File){
        val codec=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer=MediaMuxer(to.path,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try{
            val format=MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC,rate,1)
            format.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            format.setInteger(MediaFormat.KEY_BIT_RATE,64000)
            codec.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info=MediaCodec.BufferInfo()
            var at=0
            var fed=false
            var track=-1
            val limit=SystemClock.elapsedRealtime()+20000
            while(true){
                check(SystemClock.elapsedRealtime()<limit)
                if(!fed){
                    val i=codec.dequeueInputBuffer(5000)
                    if(i>=0){
                        val b:ByteBuffer=codec.getInputBuffer(i)!!.order(ByteOrder.nativeOrder())
                        val n=minOf(b.remaining()/2,samples.size-at)
                        for(k in 0 until n)b.putShort(samples[at+k])
                        val time=at*1000000L/rate
                        at+=n
                        fed=at==samples.size
                        codec.queueInputBuffer(i,0,n*2,time,if(fed)MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                    }
                }
                val o=codec.dequeueOutputBuffer(info,5000)
                if(o==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){track=muxer.addTrack(codec.outputFormat);muxer.start()}
                else if(o>=0){
                    if(info.size>0&&info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG==0)muxer.writeSampleData(track,codec.getOutputBuffer(o)!!,info)
                    codec.releaseOutputBuffer(o,false)
                    if(info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM!=0)break
                }
            }
            muxer.stop()
        }finally{
            runCatching{codec.stop()}
            codec.release()
            runCatching{muxer.release()}
        }
    }
    private var sinceTrim=0
    private fun trim(){
        if(sinceTrim++%40!=0)return
        val all=clips.listFiles{f->!f.name.endsWith(".s")}.orEmpty().sortedBy{it.lastModified()}
        var total=all.sumOf{it.length()}
        for(f in all){
            if(total<=ClipLimit)break
            total-=f.length()
            f.delete()
            notes(f).delete()
        }
    }
    private fun cancel(){
        generation++
        prepared=false
        waiting=emptyList()
        now=null
        ui.removeCallbacks(follow)
        gather=0
        player?.release()
        player=null
        loading=false
    }
    override fun prepare(take:Take,part:Int,upcoming:List<Take>,ready:()->Unit,reached:(Int)->Unit,ended:()->Unit,failed:()->Unit){
        cancel()
        val id=generation
        onReady=ready
        onReached=reached
        onEnded=ended
        onFailed=failed
        told=part
        asked++
        ui.removeCallbacks(idle)
        hush(false)
        val parts=plan(take,part)
        since=SystemClock.elapsedRealtime()
        if(chained&&playing&&!saved(parts[0].text))gaps++
        waiting=parts
        // A phone slower than speech would stop after every sentence. Let it get ahead first, then play for a while.
        val lag=pace*speed*share(3)
        gather=if(lag>.95f&&!parts.all{saved(it.text)})minOf(headStart(lag),parts.sumOf{it.text.length}+upcoming.sumOf{it.text.length}) else 0
        advance(id)
        val begun=SystemClock.elapsedRealtime()
        worker.execute{
            fun gone()=id!=generation
            var made=0
            /** Speech in hand, less what has been heard since. */
            fun lead()=made/Take.Pace-(if(playing)(SystemClock.elapsedRealtime()-begun)/1000f*speed else 0f)
            fun done(ok:Boolean,length:Int,due:Boolean){
                made+=length
                val have=made
                ui.post{
                    if(gone())return@post
                    // A failure further ahead is retried when its turn comes. Play what there is.
                    if(!ok&&due){fail();return@post}
                    if(!ok||have>=gather)gather=0
                    if(player==null)advance(id)
                }
            }
            for(piece in parts){
                if(gone())return@execute
                val ok=runCatching{make(piece,lead())}.onFailure{android.util.Log.w("Milton","Speech failed",it)}.isSuccess
                done(ok,piece.text.length,true)
                if(!ok)return@execute
            }
            fill(upcoming,::gone,::lead){ok,length->done(ok,length,false)}
        }
    }
    private fun fill(takes:List<Take>,gone:()->Boolean,lead:()->Float,done:(Boolean,Int)->Unit={_,_->}){
        for(take in takes){
            val ahead=lead()
            // Paused, a minute in hand is enough. The next passage carries on from there.
            if(gone()||ahead>60&&(!playing||!fit()))return
            // With half a minute in hand, leave the fast cores to the screen.
            if(quiet!=ahead>30)hush(ahead>30)
            val ok=store(take,ahead,gone)
            if(gone())return
            done(ok,take.text.length)
            if(!ok)return
        }
    }
    override fun ahead(upcoming:List<Take>){
        val id=generation
        worker.execute{fill(upcoming,{id!=generation},{if(playing)31f else 61f})}
    }
    private fun fail(){stop();onFailed()}
    /** Start the next piece if it exists. The worker calls again when it arrives. */
    private fun advance(id:Int){
        val piece=waiting.firstOrNull()?:return
        val f=clip(piece.text)
        if(gather>0||!f.isFile){loading=playing;return}
        waiting=waiting.drop(1)
        now=piece
        f.setLastModified(System.currentTimeMillis())
        try{
            val mp=MediaPlayer()
            player=mp
            prepared=false
            mp.setAudioAttributes(attributes)
            mp.setDataSource(f.path)
            mp.setOnCompletionListener{
                if(id==generation){
                    if(waiting.isEmpty()){
                        chained=true
                        onEnded()
                        chained=false
                    }else {mp.release();player=null;prepared=false;advance(id)}
                }
            }
            mp.setOnErrorListener{_,_,_->if(id==generation){f.delete();notes(f).delete();fail()};true}
            mp.setOnPreparedListener{
                if(id==generation){
                    marks=if(piece.parts.size<2)intArrayOf() else runCatching{notes(f).readText().split(' ').map{it.toInt()}.toIntArray()}.getOrNull()?.takeIf{it.size==piece.parts.size}
                        ?:piece.parts.runningFold(0){sum,p->sum+p.length+1}.dropLast(1).map{(it.toLong()*mp.duration/(piece.text.length+1)).toInt()}.toIntArray()
                    marks.getOrNull(piece.seek)?.takeIf{it>0}?.let{mp.seekTo(it.toLong(),MediaPlayer.SEEK_CLOSEST)}
                    prepared=true
                    loading=false
                    tell(piece.first+piece.seek)
                    onReady()
                    sound()
                }
            }
            mp.prepareAsync()
        }catch(_:Exception){f.delete();fail()}
    }
    override fun transport(playing:Boolean,speed:Float){
        if(playing&&!this.playing)since=SystemClock.elapsedRealtime()
        this.playing=playing
        this.speed=speed
        // Renewed for each sentence. The limit covers a stuck synthesis.
        if(playing)awake.acquire(10*60_000L) else letSleep()
        if(!playing)loading=false else if(player==null&&waiting.isNotEmpty())loading=true
        sound()
    }
    private fun sound(){
        val mp=if(prepared)player else null
        try{
            if(playing){
                if(mp==null||held)return
                if(!focused)focused=manager.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                if(!focused){halt();return}
                mp.playbackParams=PlaybackParams().setPitch(1f).setSpeed(speed)
                mp.start()
                if(since>0){waited=(SystemClock.elapsedRealtime()-since)/1000f;since=0}
                if(marks.size>1){ui.removeCallbacks(follow);ui.post(follow)}
            }else {
                if(mp?.isPlaying==true)mp.pause()
                abandon()
            }
        }catch(_:Exception){abandon();halt()}
    }
    private fun abandon(){
        if(focused)manager.abandonAudioFocusRequest(focus)
        focused=false
        held=false
    }
    override fun stop(){cancel();playing=false;letSleep();abandon()}
    /** Give the model's memory back. It loads again when more speech is needed.
     * Speech already made still plays, so this is safe while paused. */
    fun rest(){worker.execute{engine?.release();engine=null;threads=intArrayOf()}}
    fun dispose(){
        stop()
        app.unregisterReceiver(unplugged)
        ui.removeCallbacksAndMessages(null)
        worker.execute{engine?.release();engine=null}
        worker.shutdown()
        packer.shutdown()
    }
    private companion object{
        /** A calm male voice, one of the ten that come with the model. */
        const val Speaker=6
        /** The refining steps the model was made for. */
        const val Best=5
        /** Names saved speech by the voice that made it, whatever the number of steps. Change it with the voice. */
        const val ClipKey="super6b-"
        /** The voice is quiet. Its loudest test sentence reached 0.69. */
        const val Gain=1.4f
        const val ClipLimit=400L*1024*1024
    }
}

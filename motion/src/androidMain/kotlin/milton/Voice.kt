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

/** Speech is made one sentence at a time and kept on disk, so nothing is made twice.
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
    private var playing=false
    @Volatile private var speed=1f
    private var engine:OfflineTts?=null
    /** The pieces of the current sentence that have not started yet. */
    private var waiting:List<File> =emptyList()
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
    /** How long speech takes to make for each second of it, at five steps. Zero until measured. */
    private val prefs=app.getSharedPreferences("voice",Context.MODE_PRIVATE)
    @Volatile private var pace=prefs.getFloat("pace",0f)
    /** Close to or slower than playback, the model takes three steps instead of five. */
    private val hurried get()=pace*speed>.7f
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
    override fun early(texts:List<String>){
        val id=++asked
        ui.removeCallbacks(idle)
        ui.postDelayed(idle,120_000)
        val first=texts.firstOrNull()?:return
        val now=generation
        // The model needs about 250 MB. Leave that alone when the phone is short of it.
        val memory=ActivityManager.MemoryInfo().also{app.getSystemService(ActivityManager::class.java).getMemoryInfo(it)}
        if(memory.lowMemory||memory.availMem-memory.threshold<300L*1024*1024)return
        hush(true)
        worker.execute{
            val parts=pieces(first,::saved)
            for((i,text) in (parts+texts.drop(1)).withIndex())
                if(id!=asked||now!=generation||runCatching{if(i<parts.size)make(text) else store(text)}.isFailure)return@execute
        }
    }
    private fun saved(text:String)=clip(text).isFile
    /** Make a sentence for later, unless it is saved whole or in its two parts. */
    private fun store(text:String){if(!pieces(text,::saved).all(::saved))make(text)}
    private fun clip(text:String):File {
        val digest=MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return File(clips,ClipKey+digest.take(16).joinToString(""){"%02x".format(it)})
    }
    /** Runs on the worker. The clip appears under its final name only when complete. */
    private fun make(text:String){
        val f=clip(text)
        if(f.isFile)return
        making=f
        val part=File(clips,"part")
        part.delete()
        val tts=open()
        val steps=if(hurried)3 else 5
        val start=SystemClock.elapsedRealtime()
        val audio=tts.generateWithConfig(text,GenerationConfig(sid=Speaker,numSteps=steps,extra=mapOf("lang" to "en")))
        check(audio.samples.isNotEmpty())
        for(i in audio.samples.indices)audio.samples[i]=(audio.samples[i]*Gain).coerceIn(-1f,1f)
        if(runCatching{compress(audio.samples,audio.sampleRate,part)}.isFailure){
            part.delete()
            check(audio.save(part.path))
        }
        check(part.renameTo(f))
        val took=(SystemClock.elapsedRealtime()-start)/1000f
        val lasts=audio.samples.size.toFloat()/audio.sampleRate
        ui.post{
            // Judge recent work only, so one busy moment does not stick.
            spoken=spoken*.7f+lasts
            // Three steps took about three quarters of the time in tests.
            spent=spent*.7f+if(steps==3)took/.77f else took
            if(spoken>5f){
                val old=pace
                pace=spent/spoken
                if(kotlin.math.abs(pace-old)>.05f)prefs.edit().putFloat("pace",pace).apply()
            }
        }
        trim()
    }
    /** Mono AAC. About a tenth the size of the raw samples. */
    private fun compress(samples:FloatArray,rate:Int,to:File){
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
                        for(k in 0 until n)b.putShort((samples[at+k]*32767).toInt().toShort())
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
        val all=clips.listFiles().orEmpty().sortedBy{it.lastModified()}
        var total=all.sumOf{it.length()}
        for(f in all){
            if(total<=ClipLimit)break
            total-=f.length()
            f.delete()
        }
    }
    private fun cancel(){
        generation++
        prepared=false
        waiting=emptyList()
        gather=0
        player?.release()
        player=null
        loading=false
    }
    override fun prepare(text:String,upcoming:List<String>,ready:()->Unit,ended:()->Unit,failed:()->Unit){
        cancel()
        val id=generation
        onReady=ready
        onEnded=ended
        onFailed=failed
        asked++
        ui.removeCallbacks(idle)
        hush(false)
        // A saved or half-made sentence plays whole. Otherwise a short first clause starts sooner.
        val parts=if(clip(text)==making)listOf(text) else pieces(text,::saved)
        waiting=parts.map(::clip)
        // A phone slower than speech would stop after every sentence. Let it get ahead first, then play for a while.
        val lag=pace*speed*if(hurried).77f else 1f
        gather=if(lag>.95f&&!parts.all(::saved))minOf(headStart(lag),text.length+upcoming.sumOf{it.length}) else 0
        advance(id)
        worker.execute{
            var made=0
            for((i,part) in (parts+upcoming).withIndex()){
                if(id!=generation)return@execute
                val done=runCatching{if(i<parts.size)make(part) else store(part)}.onFailure{android.util.Log.w("Milton","Speech failed",it)}.isSuccess
                made+=part.length
                val have=made
                ui.post{
                    if(id!=generation)return@post
                    // A failure further ahead is retried when its turn comes. Play what there is.
                    if(!done&&i<parts.size){fail();return@post}
                    if(!done||have>=gather)gather=0
                    if(player==null)advance(id)
                }
                if(!done)return@execute
            }
        }
    }
    override fun ahead(upcoming:List<String>){
        val id=generation
        worker.execute{for(text in upcoming)if(id!=generation||runCatching{store(text)}.isFailure)return@execute}
    }
    private fun fail(){stop();onFailed()}
    /** Start the next piece if it exists. The worker calls again when it arrives. */
    private fun advance(id:Int){
        val f=waiting.firstOrNull()?:return
        if(gather>0||!f.isFile){loading=playing;return}
        waiting=waiting.drop(1)
        f.setLastModified(System.currentTimeMillis())
        try{
            val mp=MediaPlayer()
            player=mp
            prepared=false
            mp.setAudioAttributes(attributes)
            mp.setDataSource(f.path)
            mp.setOnCompletionListener{
                if(id==generation){
                    if(waiting.isEmpty())onEnded()
                    else {mp.release();player=null;prepared=false;advance(id)}
                }
            }
            mp.setOnErrorListener{_,_,_->if(id==generation){f.delete();fail()};true}
            mp.setOnPreparedListener{if(id==generation){prepared=true;loading=false;onReady();sound()}}
            mp.prepareAsync()
        }catch(_:Exception){f.delete();fail()}
    }
    override fun transport(playing:Boolean,speed:Float){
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
    }
    private companion object{
        /** A calm male voice, one of the ten that come with the model. */
        const val Speaker=6
        /** Names saved speech by the voice that made it, whatever the number of steps. Change it with the voice. */
        const val ClipKey="super6-"
        /** The voice is quiet. Its loudest test sentence reached 0.69. */
        const val Gain=1.4f
        const val ClipLimit=400L*1024*1024
    }
}

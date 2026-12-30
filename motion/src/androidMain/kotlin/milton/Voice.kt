package app.readmilton.study

import android.content.*
import android.media.*
import android.os.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.*
import com.k2fsa.sherpa.onnx.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.*
import java.util.zip.ZipInputStream
import milton.Narrator
import milton.opening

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
    private var speed=1f
    private var engine:OfflineTts?=null
    private var phone:TextToSpeech?=null
    /** The pieces of the current sentence that have not started yet. */
    private var waiting:List<File> =emptyList()
    private var onReady:()->Unit={}
    private var onEnded:()->Unit={}
    private var onFailed:()->Unit={}
    @Volatile private var generation=0
    @Volatile private var making:File?=null
    private val clips=File(app.cacheDir,"speech").apply{mkdirs()}
    override var status by mutableStateOf("")
        private set
    override var slow by mutableStateOf(false)
        private set
    private var spoken=0f
    private var spent=0f

    init{
        app.registerReceiver(unplugged,IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        // Version 0.5 left single-use clips here.
        worker.execute{app.cacheDir.listFiles{f->f.name.startsWith("read-")&&f.name.endsWith(".wav")}?.forEach{it.delete()}}
    }
    private fun halt(){
        playing=false
        held=false
        letSleep()
        if(prepared)runCatching{player?.pause()}
        interrupted()
    }
    private fun letSleep(){if(awake.isHeld)awake.release()}
    private fun say(id:Int,text:String)=ui.post{if(id==generation)status=text}

    private fun unpack(id:Int):File {
        val folder=File(app.noBackupFilesDir,"kokoro-986f8279")
        val ready=File(folder,"complete")
        if(ready.exists())return folder
        var done=0L
        var shown=-1L
        ZipInputStream(app.assets.open("kokoro.zip").buffered(65536)).use{zip->
            val block=ByteArray(65536)
            while(true){
                val entry=zip.nextEntry?:break
                val out=File(folder,entry.name)
                require(out.canonicalPath.startsWith(folder.canonicalPath+File.separator))
                out.parentFile?.mkdirs()
                out.outputStream().use{to->
                    while(true){
                        val n=zip.read(block)
                        if(n<0)break
                        to.write(block,0,n)
                        done+=n
                        val percent=(done*100/VoiceBytes).coerceAtMost(99)
                        if(percent!=shown){shown=percent;say(id,"First-time voice setup · $percent%")}
                    }
                }
            }
        }
        check(ready.createNewFile())
        return folder
    }
    private fun open(id:Int):OfflineTts {
        engine?.let{return it}
        val folder=unpack(id)
        say(id,"Loading the voice…")
        fun asset(name:String)=File(folder,name).absolutePath
        val model=OfflineTtsKokoroModelConfig(model=asset("model.int8.onnx"),voices=asset("voices.bin"),
            tokens=asset("tokens.txt"),dataDir=asset("espeak-ng-data"),lang="en")
        val threads=(Runtime.getRuntime().availableProcessors()/2).coerceIn(2,4)
        val config=OfflineTtsConfig(model=OfflineTtsModelConfig(kokoro=model,numThreads=threads))
        return OfflineTts(null,config).also{check(it.numSpeakers()>26);engine=it}
    }
    private fun system():TextToSpeech {
        phone?.let{return it}
        val latch=CountDownLatch(1)
        var ok=false
        val tts=TextToSpeech(app){ok=it==TextToSpeech.SUCCESS;latch.countDown()}
        if(!latch.await(15,TimeUnit.SECONDS)||!ok){tts.shutdown();error("No phone voice")}
        // Book text stays on the phone.
        if(tts.voice?.isNetworkConnectionRequired==true)
            tts.voices?.firstOrNull{!it.isNetworkConnectionRequired&&it.locale.language==tts.voice.locale.language}?.let{tts.voice=it}
        if(tts.voice?.isNetworkConnectionRequired!=false){tts.shutdown();error("No offline phone voice")}
        phone=tts
        return tts
    }
    private fun clip(text:String,voice:Int):File {
        val digest=MessageDigest.getInstance("SHA-256").digest("1|$voice|$text".toByteArray())
        return File(clips,digest.take(16).joinToString(""){"%02x".format(it)})
    }
    /** Runs on the worker. The clip appears under its final name only when complete. */
    private fun make(text:String,voice:Int,id:Int):File {
        val f=clip(text,voice)
        if(f.isFile)return f
        making=f
        val part=File(clips,"part")
        part.delete()
        if(voice==2){
            val tts=system()
            say(id,"Preparing speech…")
            val latch=CountDownLatch(1)
            var ok=false
            tts.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                override fun onStart(id:String?){}
                override fun onDone(id:String?){ok=true;latch.countDown()}
                @Deprecated("Deprecated in Java") override fun onError(id:String?){latch.countDown()}
            })
            check(tts.synthesizeToFile(text,Bundle(),part,"clip")==TextToSpeech.SUCCESS)
            check(latch.await(30,TimeUnit.SECONDS)&&ok&&part.length()>44)
        }else {
            val tts=open(id)
            say(id,"Preparing speech…")
            val start=SystemClock.elapsedRealtime()
            val audio=tts.generate(text,if(voice==0)3 else 26,1f)
            check(audio.samples.isNotEmpty())
            val took=(SystemClock.elapsedRealtime()-start)/1000f
            val lasts=audio.samples.size.toFloat()/audio.sampleRate
            ui.post{
                // Judge recent work only, so one busy moment does not stick.
                spoken=spoken*.7f+lasts
                spent=spent*.7f+took
                slow=spoken>5f&&spent*speed>spoken*.95f
            }
            if(runCatching{compress(audio.samples,audio.sampleRate,part)}.isFailure){
                part.delete()
                check(audio.save(part.path))
            }
        }
        check(part.renameTo(f))
        trim()
        return f
    }
    /** Mono AAC. About a tenth the size of the raw samples. */
    private fun compress(samples:FloatArray,rate:Int,to:File){
        val codec=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer=MediaMuxer(to.path,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try{
            val format=MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC,rate,1)
            format.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            format.setInteger(MediaFormat.KEY_BIT_RATE,56000)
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
                        for(k in 0 until n)b.putShort((samples[at+k].coerceIn(-1f,1f)*32767).toInt().toShort())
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
        player?.release()
        player=null
        status=""
    }
    override fun prepare(text:String,upcoming:List<String>,voice:Int,ready:()->Unit,ended:()->Unit,failed:()->Unit){
        cancel()
        val id=generation
        onReady=ready
        onEnded=ended
        onFailed=failed
        // A saved or half-made sentence plays whole. Otherwise a short first clause starts sooner.
        val parts=if(clip(text,voice).let{it.isFile||it==making})listOf(text) else opening(text)
        waiting=parts.map{clip(it,voice)}
        advance(id)
        worker.execute{
            for((i,part) in (parts+upcoming).withIndex()){
                if(id!=generation)return@execute
                try{
                    make(part,voice,id)
                    ui.post{if(id==generation){status="";if(i<parts.size&&player==null)advance(id)}}
                }catch(e:Throwable){
                    android.util.Log.w("Milton","Speech failed",e)
                    // A failure further ahead is retried when its turn comes.
                    if(i<parts.size)ui.post{if(id==generation)fail()}
                    return@execute
                }
            }
        }
    }
    override fun ahead(upcoming:List<String>,voice:Int){
        val id=generation
        worker.execute{for(text in upcoming){if(id!=generation||runCatching{make(text,voice,id)}.isFailure)return@execute}
            ui.post{if(id==generation&&player!=null)status=""}}
    }
    private fun fail(){stop();onFailed()}
    /** Start the next piece if it exists. The worker calls again when it arrives. */
    private fun advance(id:Int){
        val f=waiting.firstOrNull()?:return
        if(!f.isFile)return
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
            mp.setOnPreparedListener{if(id==generation){prepared=true;status="";onReady();sound()}}
            mp.prepareAsync()
        }catch(_:Exception){f.delete();fail()}
    }
    override fun transport(playing:Boolean,speed:Float){
        this.playing=playing
        this.speed=speed
        // Renewed for each sentence. The limit covers a stuck synthesis.
        if(playing)awake.acquire(10*60_000L) else letSleep()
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
    /** Give the model's memory back. It loads again when listening resumes. */
    fun rest(){
        generation++
        worker.execute{engine?.release();engine=null}
    }
    fun dispose(){
        stop()
        app.unregisterReceiver(unplugged)
        worker.execute{engine?.release();engine=null;phone?.shutdown();phone=null}
        worker.shutdown()
    }
    private companion object{
        const val VoiceBytes=160_453_833L
        const val ClipLimit=400L*1024*1024
    }
}

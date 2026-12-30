package app.readmilton.study

import android.content.Context
import android.media.*
import android.os.Handler
import android.os.Looper
import com.k2fsa.sherpa.onnx.*
import java.io.File
import java.util.concurrent.Executors
import java.util.zip.ZipInputStream
import milton.Narrator

/** Only the worker owns the ONNX session. Audio and callbacks belong to Main. */
internal class Voice(context:Context,private val interrupted:()->Unit):Narrator {
    private val app=context.applicationContext
    private val worker=Executors.newSingleThreadExecutor()
    private val ui=Handler(Looper.getMainLooper())
    private val manager=app.getSystemService(AudioManager::class.java)
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener({change->if(change<0){if(prepared)player?.pause();interrupted()}},ui).build()
    private var focused=false
    private var player:MediaPlayer?=null
    private var prepared=false
    private var pending:File?=null
    private var engine:OfflineTts?=null
    private var buffered:Pair<Pair<Int,String>,File>?=null
    @Volatile private var generation=0
    private fun open():OfflineTts {
        engine?.let{return it}
        val folder=File(app.noBackupFilesDir,"kokoro-986f8279")
        synchronized(Voice::class.java){
            val ready=File(folder,"complete")
            if(!ready.exists()){
                ZipInputStream(app.assets.open("kokoro.zip").buffered()).use{zip->
                    while(true){
                        val entry=zip.nextEntry?:break
                        val out=File(folder,entry.name)
                        require(out.canonicalPath.startsWith(folder.canonicalPath+File.separator))
                        out.parentFile?.mkdirs()
                        out.outputStream().buffered().use{zip.copyTo(it,65536)}
                    }
                }
                check(ready.createNewFile())
            }
        }
        fun asset(name:String)=File(folder,name).absolutePath
        val model=OfflineTtsKokoroModelConfig(model=asset("model.int8.onnx"),voices=asset("voices.bin"),
            tokens=asset("tokens.txt"),dataDir=asset("espeak-ng-data"),lang="en")
        val config=OfflineTtsConfig(model=OfflineTtsModelConfig(kokoro=model,numThreads=2))
        return OfflineTts(null,config).also{check(it.numSpeakers()>26);engine=it}
    }
    private fun make(text:String,voice:Int):File {
        val audio=open().generate(text,if(voice==0)3 else 26,1f)
        check(audio.samples.isNotEmpty())
        val f=File.createTempFile("read-", ".wav",app.cacheDir)
        try{check(audio.save(f.path));return f}catch(e:Throwable){f.delete();throw e}
    }
    private fun cancel(){
        generation++
        prepared=false
        player?.release()
        player=null
        pending?.delete()
        pending=null
    }
    override fun prepare(text:String,next:String?,voice:Int,ready:()->Unit,ended:()->Unit,failed:()->Unit){
        cancel()
        val id=generation
        worker.execute{
            if(id!=generation)return@execute
            try{
                val cached=buffered
                buffered=null
                val file=if(cached!=null && cached.first==(voice to text) && cached.second.exists())cached.second
                    else {cached?.second?.delete();make(text,voice)}
                ui.post{
                    if(id!=generation){file.delete();return@post}
                    pending=file
                    try{
                        val mp=MediaPlayer()
                        player=mp
                        mp.setAudioAttributes(attributes)
                        mp.setDataSource(file.path)
                        mp.setOnCompletionListener{if(id==generation)ended()}
                        mp.setOnErrorListener{_,_,_->if(id==generation){stop();failed()};true}
                        mp.setOnPreparedListener{if(id==generation){prepared=true;ready()}}
                        mp.prepareAsync()
                    }catch(_:Exception){stop();failed()}
                }
                if(next!=null && id==generation){
                    runCatching{make(next,voice)}.onSuccess{f->
                        // A slow synthesis can finish after playback has advanced.
                        // The serial worker checks the exact voice and text before reuse.
                        buffered=(voice to next) to f
                    }
                }
            }catch(_:Throwable){ui.post{if(id==generation){stop();failed()}}}
        }
    }
    override fun transport(playing:Boolean,speed:Float){
        val mp=if(prepared)player else null
        try{
            if(playing && mp!=null){
                if(!focused)focused=manager.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                if(!focused){interrupted();return}
                mp.playbackParams=PlaybackParams().setPitch(1f).setSpeed(speed)
                mp.start()
            }else {
                if(mp?.isPlaying==true)mp.pause()
                abandon()
            }
        }catch(_:Exception){abandon();interrupted()}
    }
    private fun abandon(){
        if(focused)manager.abandonAudioFocusRequest(focus)
        focused=false
    }
    override fun stop(){cancel();abandon()}
    fun dispose(){
        stop()
        worker.execute{buffered?.second?.delete();engine?.release();engine=null}
        worker.shutdown()
    }
}

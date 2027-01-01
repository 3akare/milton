package app.readmilton.study

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import kotlin.math.PI
import kotlin.math.cos

/** Plays [sound] faster or slower at the same pitch. It lays short pieces over each other where their waves agree. */
internal class Stretch(private val sound:ShortArray,rate:Int,start:Int=0){
    private val hop=rate/80
    private val reach=rate/100
    private var at=start.toDouble()
    /** Where the last piece would carry on. */
    private var natural=start
    private val fade=FloatArray(hop){(.5-.5*cos(PI*(it+.5)/hop)).toFloat()}
    /** The place in [sound] that the next piece begins at. */
    val place get()=at.toInt().coerceAtMost(sound.size)
    val done get()=at>=sound.size
    private fun s(i:Int)=if(i in sound.indices)sound[i].toInt() else 0
    fun next(speed:Float):ShortArray {
        val from=if(speed==1f)natural else best(at.toInt())
        val out=ShortArray(hop){i->
            if(from==natural)s(from+i).toShort()
            else (s(natural+i)*(1-fade[i])+s(from+i)*fade[i]).toInt().coerceIn(-32768,32767).toShort()
        }
        natural=from+hop
        at=if(speed==1f)natural.toDouble() else at+hop*speed
        return out
    }
    private fun best(want:Int):Int {
        var top=Double.NEGATIVE_INFINITY
        var found=want
        fun score(from:Int):Double {
            var both=0.0
            var size=1.0
            for(i in 0 until hop step 3){val b=s(from+i).toDouble();both+=s(natural+i)*b;size+=b*b}
            return both/kotlin.math.sqrt(size)
        }
        for(from in want-reach..want+reach step 4)score(from).let{if(it>top){top=it;found=from}}
        for(from in found-3..found+3)score(from).let{if(it>top){top=it;found=from}}
        return found
    }
}

internal class Clip(val sound:ShortArray,val rate:Int)
internal fun writeWave(sound:ShortArray,rate:Int,to:File){
    val b=ByteBuffer.allocate(44+sound.size*2).order(ByteOrder.LITTLE_ENDIAN)
    b.put("RIFF".toByteArray()).putInt(36+sound.size*2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
        .putInt(rate).putInt(rate*2).putShort(2).putShort(16).put("data".toByteArray()).putInt(sound.size*2)
    b.asShortBuffer().put(sound)
    to.writeBytes(b.array())
}
/** Only the files that [writeWave] makes. */
internal fun readWave(from:File):Clip {
    val b=ByteBuffer.wrap(from.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
    require(b.capacity()>44&&b.getInt(40)==b.capacity()-44)
    val rate=b.getInt(24)
    b.position(44)
    return Clip(ShortArray((b.capacity()-44)/2).also{b.asShortBuffer().get(it)},rate)
}

/** Somewhere for sound to go. [waiting] is what has been sent and not heard yet, in samples. */
internal interface Outlet{
    val rate:Int
    val waiting:Int
    fun write(piece:ShortArray)
    /** Silence at once. */
    fun drop()
    fun close()
}
private class SoundCard(override val rate:Int):Outlet{
    private val line=AudioFormat(rate.toFloat(),16,1,true,false).let{f->AudioSystem.getSourceDataLine(f).apply{open(f,rate*2*12/100);start()}}
    override val waiting get()=(line.bufferSize-line.available())/2
    override fun write(piece:ShortArray){
        val bytes=ByteBuffer.allocate(piece.size*2).order(ByteOrder.LITTLE_ENDIAN).apply{asShortBuffer().put(piece)}.array()
        line.write(bytes,0,bytes.size)
    }
    override fun drop()=line.flush()
    override fun close(){line.stop();line.flush();line.close()}
}

/** Plays one clip after another on the computer's speaker. Everything is told from its own thread. */
internal class Speaker(private val open:(Int)->Outlet={SoundCard(it)}){
    private class Turn(val clip:Clip,val from:Int,val marks:IntArray,val told:(Int)->Unit,val ended:()->Unit,val failed:()->Unit)
    private val lock=Object()
    private var turn:Turn?=null
    private var playing=false
    private var over=false
    @Volatile var speed=1f
    private val thread=Thread(::run,"Milton speaker").apply{isDaemon=true;priority=Thread.MAX_PRIORITY;start()}
    /** Play [clip] from sample [from]. [told] hears of each of [marks] as it is passed. */
    fun start(clip:Clip,from:Int,marks:IntArray,told:(Int)->Unit,ended:()->Unit,failed:()->Unit)=synchronized(lock){
        turn=Turn(clip,from,marks,told,ended,failed)
        lock.notifyAll()
    }
    fun play(on:Boolean)=synchronized(lock){playing=on;lock.notifyAll()}
    fun clear()=synchronized(lock){turn=null;lock.notifyAll()}
    fun close(){synchronized(lock){over=true;turn=null;lock.notifyAll()};thread.join(1000)}
    private fun run(){
        var line:Outlet?=null
        var now:Turn?=null
        var stretch:Stretch?=null
        var passed=-1
        fun hangUp(){line?.let{runCatching{it.close()}};line=null}
        while(true){
            val due=synchronized(lock){
                if(over){hangUp();return}
                // What was sent but not heard yet belongs to the old sentence, unless that one ended by itself.
                if(turn!==now&&now!=null){line?.drop();now=null}
                if(!playing){
                    val heard=line
                    val last=now
                    // Go on later from what was heard last. The speaker may change meanwhile, so it is opened again.
                    if(heard!=null&&last!=null)stretch=Stretch(last.clip.sound,last.clip.rate,
                        ((stretch?.place?:0)-(heard.waiting*speed).toInt()).coerceAtLeast(last.from))
                    hangUp()
                    lock.wait()
                }else if(turn==null){lock.wait(4000);if(turn==null)hangUp()}
                turn.takeIf{playing}
            }?:continue
            try{
                if(due!==now){now=due;stretch=Stretch(due.clip.sound,due.clip.rate,due.from);passed=-1}
                val s=stretch!!
                val to=line?.takeIf{it.rate==due.clip.rate}?:run{hangUp();open(due.clip.rate).also{line=it}}
                val n=due.marks.indexOfLast{it<=s.place}
                if(n>passed){passed=n;due.told(n)}
                to.write(s.next(speed))
                if(s.done){
                    val mine=synchronized(lock){(turn===due).also{if(it){turn=null}}}
                    now=null
                    if(mine)due.ended()
                }
            }catch(e:Exception){
                hangUp()
                val mine=synchronized(lock){(turn===due).also{if(it)turn=null}}
                now=null
                if(mine)due.failed()
            }
        }
    }
}

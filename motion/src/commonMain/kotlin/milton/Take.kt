package milton

import kotlin.math.abs
import kotlin.math.sqrt

/** What the voice says in one go: whole sentences from one paragraph, so it hears how each leads into
 * the next. [rest] is the silence after it in milliseconds. */
internal class Take(val parts:List<String>,val rest:Int=Turn){
    val text=parts.joinToString(" ")
    fun from(part:Int)=if(part==0)this else Take(parts.drop(part),rest)
    companion object{
        /** Between two sentences of a paragraph, at the end of one, and inside a long sentence. */
        const val Turn=140
        const val Paragraph=420
        const val Clause=0
        /** Roughly how many characters are spoken in a second. */
        const val Pace=14f
    }
}

/** Mark where each take starts: at a paragraph, a new page, and wherever the next sentence would not fit. */
internal fun grouped(list:List<Cue>):List<Cue> {
    var size=0
    return list.mapIndexed{i,cue->
        val before=list.getOrNull(i-1)
        val opens=before==null||cue.fresh||cue.page!=before.page||size+1+cue.say.length>Longest
        size=cue.say.length+if(opens)0 else size+1
        if(opens==cue.opens)cue else cue.copy(opens=opens)
    }
}
/** The lines spoken together with line [at]. */
internal fun List<Cue>.takeAt(at:Int):IntRange {
    var from=at
    while(from>0&&!this[from].opens)from--
    var to=at
    while(to<lastIndex&&!this[to+1].opens)to++
    return from..to
}
internal fun List<Cue>.take(range:IntRange):Take {
    val next=getOrNull(range.last+1)
    val open=this[range.last].say.last().let{it.isLetterOrDigit()||it in ",;-–—"}
    return Take(slice(range).map{it.say},if(next==null||next.fresh)Take.Paragraph else if(open)Take.Clause else Take.Turn)
}
/** The takes from line [from] on, up to about [room] characters. */
internal fun List<Cue>.takesFrom(from:Int,room:Int):List<Take> = buildList {
    var i=from
    var used=0
    while(i<this@takesFrom.size){
        val range=takeAt(i)
        val take=take(range)
        used+=take.text.length
        if(used>room&&isNotEmpty())break
        add(take)
        i=range.last+1
    }
}

/** The same take in single sentences, for when there is no time to make all of it before sound is due.
 * A very short sentence stays with the next, because the voice stumbles on one word alone. */
internal fun lots(take:Take):List<IntRange> = buildList {
    var from=0
    for(i in take.parts.indices){
        val long=(from..i).sumOf{take.parts[it].length}
        if(long>=45||i==take.parts.lastIndex){
            if(i==take.parts.lastIndex&&long<45&&isNotEmpty())add(removeAt(lastIndex).first..i) else add(from..i)
            from=i+1
        }
    }
}

/** Where each of [parts] begins in the speech made for all of them, in samples. A sentence ends in the
 * longest pause near the place where its share of the letters runs out. */
internal fun starts(sound:FloatArray,rate:Int,parts:List<String>):IntArray {
    val out=IntArray(parts.size)
    if(parts.size<2||sound.isEmpty())return out
    val step=rate/100
    val loud=FloatArray(sound.size/step+1)
    for(i in loud.indices){
        var sum=0f
        val from=i*step
        val to=minOf(sound.size,from+step)
        for(k in from until to)sum+=sound[k]*sound[k]
        loud[i]=if(to>from)sqrt(sum/(to-from)) else 0f
    }
    val floor=maxOf(.004f,loud.max()*.045f)
    // Pauses as first and last quiet frame.
    val pauses=mutableListOf<IntRange>()
    var i=0
    while(i<loud.size){
        if(loud[i]>=floor){i++;continue}
        var to=i
        while(to+1<loud.size&&loud[to+1]<floor)to++
        if(to-i>=5&&i>0&&to<loud.lastIndex)pauses.add(i..to)
        i=to+1
    }
    val all=parts.sumOf{it.length+1}.toFloat()
    var read=0
    var last=0
    for(n in 1..parts.lastIndex){
        read+=parts[n-1].length+1
        val guess=read/all*loud.size
        val reach=maxOf(120f,loud.size*.12f)
        val best=pauses.filter{it.first>last&&abs(it.last-guess)<reach}.maxByOrNull{(minOf(it.last-it.first,70))-abs(it.last-guess)*.22f}
        last=best?.last?:maxOf(last+1,guess.toInt())
        out[n]=(maxOf(0,last-2)*step).coerceAtMost(sound.size-1)
    }
    return out
}

/** Cut the silence the model leaves at both ends to a breath, and end with [rest] milliseconds of it. */
internal fun trimmed(sound:FloatArray,rate:Int,rest:Int):FloatArray {
    val floor=.012f
    var from=0
    while(from<sound.size&&abs(sound[from])<floor)from++
    if(from==sound.size)return sound
    var to=sound.size
    while(to>from&&abs(sound[to-1])<floor)to--
    from=maxOf(0,from-rate/40)
    to=minOf(sound.size,to+rate/14)
    val out=FloatArray(to-from+rate/1000*rest)
    sound.copyInto(out,0,from,to)
    return out
}

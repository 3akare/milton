package milton

import kotlin.math.abs
import kotlin.math.sin

/** What is spoken together, and where each sentence of it begins. */
internal fun checkTakes(){
    fun said(text:String)=grouped(cues(text).map{it.copy(say=spoken(it.words))})
    fun takes(text:String)=said(text).takesFrom(0,99_999).map{it.parts}
    // One thought that the page divides stays one thought.
    for(text in listOf("The ball\nis in the bag.","The ball\n\nis in the bag.","The ball\n \n\n is in the bag.")){
        val got=said(text).single()
        check(got.say=="The ball is in the bag."&&"\n\n" !in got.shown){got}
    }
    check(takes("The committee agreed to send the report to the\n\nMinistry of Works. It was late.")==listOf(listOf("The committee agreed to send the report to the Ministry of Works.","It was late.")))
    // Headings, lists, captions and speech keep their own endings.
    check(said("Results\n\nThe test passed.").map{it.say}==listOf("Results.","The test passed."))
    check(said("We need\n\na) time\n\nb) money").map{it.words}==listOf("We need","a) time","b) money"))
    check(said("What this is for\n\nReaders come first.").size==2)
    check(said("Buy these\n• milk\n• bread").size==3)
    check(said("“No.”\n\n“Yes, it is.”").size==2)
    // Sentences of one paragraph go together, up to what the voice can say at once.
    val five=(1..5).joinToString(" "){"Sentence number $it says a little more about the very same thing than before."}
    val groups=takes("$five\n\nA new paragraph starts here. It has two sentences.")
    check(groups.map{it.size}==listOf(3,2,2)){groups}
    check(groups.all{g->g.sumOf{it.length+1}-1<=Longest})
    val list=said("$five\n\nA new one.")
    check(list.map{it.opens}==listOf(true,false,false,true,false,true)&&list.takeAt(4)==3..4)
    check(list.take(3..4).rest==Take.Paragraph&&list.take(0..2).rest==Take.Turn)
    // Shorter pieces for a slow start never leave one word alone.
    check(lots(Take(listOf("Yes.","That is all he ever said about the matter to anyone.","No.")))==listOf(0..2))
    check(lots(Take(listOf("He waited by the door for a long time that evening.","Nobody came to meet him, and the lamp went out.","So he left.")))==listOf(0..0,1..2))
    // A pause near the right place marks the next sentence, and a comma's shorter pause does not.
    val rate=8000
    fun tone(ms:Int)=FloatArray(rate/1000*ms){sin(it*.35f)*.4f}
    fun hush(ms:Int)=FloatArray(rate/1000*ms){.001f}
    val sound=tone(1800)+hush(90)+tone(900)+hush(420)+tone(1500)+hush(380)+tone(1200)
    val at=starts(sound,rate,listOf("x".repeat(42),"y".repeat(21),"z".repeat(18))).map{it*1000/rate}
    check(at[0]==0&&abs(at[1]-3210)<60&&abs(at[2]-5090)<60){at}
    check(starts(tone(3000),rate,listOf("abcd","abcd")).let{abs(it[1]*1000/rate-1500)<200})
    val cut=trimmed(hush(500)+tone(1000)+hush(700),rate,300)
    check(cut.size*1000/rate in 1300..1420){cut.size*1000/rate}
    println("Takes, joined lines, slow starts and sentence marks passed")
}

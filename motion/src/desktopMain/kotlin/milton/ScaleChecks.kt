package milton

import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.unit.Density

/** The library with a few books and with thousands. A long shelf must scroll like a short one. */
@OptIn(ExperimentalComposeUiApi::class)
internal fun checkScale(){
    class Cost(val open:Double,val scroll:Double,val search:Double,val sort:Double)
    fun measure(count:Int):Cost {
        val s=State()
        s.books.addAll(0,List(count){n->Book("book$n.epub",listOf("The ","a ","")[n%3]+"Title ${n*7919%count}","Writer ${n%211}",0,"",emptyList(),indexedCount=12,indexedLength=90_000)})
        val turns=OneThread()
        val scene=ImageComposeScene(588,1266,density=Density(1.5f),coroutineContext=turns){Milton(s){}}
        var clock=0L
        fun frame():Double {
            clock+=16_666_667
            val from=System.nanoTime()
            turns.pump()
            scene.render(clock).close()
            return (System.nanoTime()-from)/1e6
        }
        fun median(all:List<Double>)=all.sorted()[all.size/2]
        try{
            val open=(0 until 4).sumOf{frame()}
            repeat(20){frame()}
            val scroll=(0 until 12).flatMap{
                fun touch(t:PointerEventType,y:Float)=scene.sendPointerEvent(t,Offset(290f,y),type=PointerType.Touch,timeMillis=clock/1_000_000)
                touch(PointerEventType.Press,900f)
                val times=(1..8).map{i->touch(PointerEventType.Move,900f-i*80);frame()}
                touch(PointerEventType.Release,260f)
                times
            }
            val sort=median(listOf(1,2,0,1,2).map{s.sort=it;frame()})
            s.search(true)
            repeat(30){frame()}
            val search=median("title 12".indices.map{s.query="title 12".take(it+1);frame()})
            check(s.books.size==count+6||s.books.size>=count)
            return Cost(open,median(scroll),search,sort)
        }finally{scene.close()}
    }
    measure(60)
    val few=measure(60)
    val many=measure(5000)
    fun line(c:Cost)="open %.0f ms, scroll %.1f ms, search %.1f ms, sort %.1f ms".format(c.open,c.scroll,c.search,c.sort)
    println("60 books: ${line(few)}\n5000 books: ${line(many)}")
    check(many.scroll<few.scroll*2+8){"Scrolling slows down with the size of the library"}
    check(many.search<few.search*3+60&&many.sort<few.sort*3+60){"Search or sorting is slow in a large library"}
}

package milton

import androidx.compose.ui.geometry.Rect
import java.io.File

/** Minimal JSON reader for the checked-in fixture, to avoid a test dependency. */
private class Json(private val s:String){
    var i=0
    private fun skip(){while(i<s.length&&s[i].isWhitespace())i++}
    fun value():Any?{
        skip()
        return when(val c=s[i]){
            '{'->{i++;buildMap{while(true){skip();if(s[i]=='}'){i++;break};if(s[i]==','){i++;continue}
                val k=value() as String;skip();check(s[i++]==':');put(k,value())}}}
            '['->{i++;buildList{while(true){skip();if(s[i]==']'){i++;break};if(s[i]==','){i++;continue};add(value())}}}
            '"'->{i++;buildString{while(s[i]!='"'){if(s[i]=='\\'){i++;append(when(s[i]){'n'->'\n';'t'->'\t';'u'->{i+=4;s.substring(i-3,i+1).toInt(16).toChar()};else->s[i]})}else append(s[i]);i++};i++}}
            else->{val a=i;while(i<s.length&&(s[i].isLetterOrDigit()||s[i] in "+-."))i++;s.substring(a,i).let{it.toDoubleOrNull()?:it}.also{check(i>a){"bad json at $c"}}}
        }
    }
}
internal class Line(val id:String,val box:Rect,val style:String,val text:String)
/** Spread a line's characters evenly through its box, as a simple font would. */
internal fun glyphs(l:Line):List<Glyph> {
    val step=l.box.width/l.text.length
    val size=l.box.height
    return l.text.mapIndexed{i,c->Glyph(c.toString(),l.box.left+i*step,l.box.top,l.box.left+(i+1)*step,l.box.bottom,size,
        l.style=="monospace",l.style=="heading",l.style=="math")}
}
private fun List<Line>.page(figures:List<Rect> = emptyList(),repeated:Set<String> = emptySet())=analyze(flatMap{glyphs(it)},1f,figures,repeated)

internal fun checkPages(){
    @Suppress("UNCHECKED_CAST")
    val root=Json(File("checks/fixtures/research-columns.json").readText()).value() as Map<String,Any?>
    fun rect(v:Any?)=(v as List<*>).map{(it as Double).toFloat()}.let{Rect(it[0],it[1],it[2],it[3])}
    val lines=(root["lines"] as List<*>).map{l->(l as List<*>).let{Line(it[0] as String,rect(it[1]),it[2] as String,it[3] as String)}}
    val figures=(root["regions"] as List<*>).map{rect((it as Map<*,*>)["box"])}
    val expected=root["expected"] as Map<*,*>
    val say=(expected["defaultCues"] as List<*>).map{(it as Map<*,*>)["say"] as String}
    val order=(expected["sourceOrder"] as List<*>).map{it as String}
    fun squash(t:String)=t.filterNot{it.isWhitespace()}
    for(seed in listOf(null,1,2,3)){
        val input=if(seed==null)lines else lines.shuffled(kotlin.random.Random(seed))
        val page=input.page(figures)
        val got=cues(page.spoken.text).map{spoken(it.words)}
        check(got==say){"Spoken order differs for seed $seed\n"+got.joinToString("\n")}
        check(squash(page.text)==squash(order.joinToString(""){id->lines.first{it.id==id}.text})){"Source order\n"+page.text}
    }
    val naive=lines.sortedWith(compareBy({it.box.top},{it.box.left})).joinToString(" "){it.text}
    check("phrase [3, 4]. We recorded The median" in naive)
    // Every character's box must point back at the glyph that drew it.
    val page=lines.page(figures)
    val hit=page.find("phrase").single()
    val source=lines.first{it.id=="l2"}
    check(page.rects(hit.first,hit.last+1).single().let{it.left>=source.box.left-.001f&&it.right<=source.box.right&&it.top==source.box.top})
    check(page.word(page.box(hit.first+2).center)==hit)
    check(page.find("to find a phrase").size==1){"A phrase must match across a line break"}
    check(page.column(page.box(hit.first).center)!!.let{it.left<.1f&&it.right<.5f})

    // Single column with an indented paragraph, a wrapped hyphen and a running head.
    fun line(y:Int,text:String,left:Float=.1f,style:String="body",size:Float=.018f)=Line("",Rect(left,y*.022f,left+text.length*.0092f,y*.022f+size),style,text)
    val single=listOf(line(2,"Journal of Reading"),line(6,"The first paragraph runs across the page with an auto-"),line(7,"matic break and keeps going until it reaches the end."),
        line(8,"A second paragraph is indented and holds a state-of-the-art",.13f),line(9,"idea whose value was −4 °C at p < 0.05 for everyone in it."),
        line(10,"The third sentence is here to give the column some weight."),line(11,"And one more line to finish the page with [2, 5] ms.")
    ).page(repeated=setOf(edgeLabel("Journal of Reading")))
    val spoken=cues(single.spoken.text)
    check(spoken.none{"Journal" in it.words})
    check(spoken.first().words.contains("automatic break"))
    check(single.spoken.text.split("\n\n").size==2){single.spoken.text}
    check(spoken("value was −4 °C at p < 0.05")=="value was minus four degrees Celsius at p is less than zero point zero five."){spoken("value was −4 °C at p < 0.05")}

    // A table inside one column must not split the page into columns.
    val table=(0..5).flatMap{i->listOf(line(20+i,"Cell $i",.15f),line(20+i,"${i*7}",.5f),line(20+i,"${i*3}%",.8f))}
    val mixed=((5..14).map{line(it,"Full width prose line number $it carries on across the page here.")}+table+
        (30..36).map{line(it,"More prose at line $it follows the table and spans the page too.")}).page()
    check(mixed.text.lines().first{"Cell 2" in it}.contains("14")){mixed.text}

    // Three columns, uneven lengths.
    val three=(0..2).flatMap{c->(0..(9-c)).map{r->Line("$c$r",Rect(.05f+c*.32f,.1f+r*.03f,.33f+c*.32f,.118f+r*.03f),"body","column $c row $r text body.")}}
    val read=three.shuffled(kotlin.random.Random(5)).page().text.lines().filter{it.isNotBlank()}
    check(read==three.map{it.text}){read.joinToString("\n")}

    // References go quiet, and an appendix starts again.
    val refs=(listOf(line(5,"The body closes with a full sentence of ordinary prose here."),line(8,"References",style="heading"))+
        (9..13).map{line(it,"[${it}] A. Author. A title of a cited work. Venue, 2020.")}+
        listOf(line(16,"Appendix A",style="heading"),line(17,"The appendix has more substance worth hearing."))).page()
    val heard=cues(refs.spoken.text).map{it.words}
    check(heard.none{"cited" in it}&&heard.last().startsWith("The appendix")){heard.joinToString("\n")}
    check(refs.find("cited work").size==5)

    val quad=Quad(3,listOf(Rect(.1f,.2f,.5f,.22f),Rect(.1f,.23f,.3f,.25f)),"words | with a bar")
    check(Quad.parse(quad.toString())==quad)
    // A 0.5 pin is found again by its words, whatever the new order is.
    check(passage(listOf(Cue(1,"One two three."),Cue(20,"The median fell by 12%. Next")),"The median fell by 12%.")==1)
    check(passage(listOf(Cue(1,"One two three.")),"Nothing alike here")==null)
    println("Research columns, single column, table, three columns, references, search boxes and old pins passed")
}

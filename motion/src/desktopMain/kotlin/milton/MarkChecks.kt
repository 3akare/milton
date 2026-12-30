@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package milton

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import app.readmilton.study.merge

/** Highlights and notes as stored: exact ranges, restarts, backups, export and older data. */
internal fun checkMarks(){
    val storage=mutableMapOf<String,String>()
    fun fresh()=State({storage[it]},{k,v->storage[k]=v})
    val s=fresh()
    val b=s.books.first()
    s.open(b)
    // Exactly the words chosen, from the middle of a paragraph.
    val at=b.text.indexOf("sultry")
    s.selection=Passage(at,at+6)
    val m=s.highlight(b)!!
    check(m.words=="sultry"&&storage["ranges:"+b.id]=="$at-${at+6}")
    check(s.highlight(b)==m&&s.passages(b).size==1){"The same words were highlighted twice"}
    s.putNote(m,"Hot\nand still ")
    check(storage["note${b.id}#$at-${at+6}"]=="Hot\nand still "&&s.hasMarks(b))
    s.selection=Passage(0,5)
    val plain=s.highlight(b)!!
    // A restart finds both, in book order, with the note beside its own words.
    val again=fresh()
    check(again.entries(b).map{it.words to it.note}==listOf(b.text.take(5).trim() to "","sultry" to "Hot\nand still ")){again.entries(b).map{it.words}}
    again.open(b)
    again.touch(m)
    check(again.panel==Panel.Note&&again.noting==m)
    again.panel=null
    again.touch(plain)
    check(again.panel==null&&again.selection==Passage(0,5))
    // Two phones: highlights join, and neither note is lost.
    val other=mapOf("ranges:"+b.id to "$at-${at+6},900-910",m.key to "Heat","note${b.id}#900-910" to "Only there")
    val joined=storage+merge(storage,other)
    check(joined["ranges:"+b.id]=="$at-${at+6},0-5,900-910"&&joined[m.key]=="Hot\nand still \n\nHeat"&&joined["note${b.id}#900-910"]=="Only there")
    check(merge(joined,other).isEmpty()){"Restoring twice changed a note"}
    s.written(b).let{check(it.indexOf("> sultry\n\nHot\nand still\n")>it.indexOf("> "+b.text.take(5).trim())){it}}
    s.unmark(b,m)
    check(storage["ranges:"+b.id]=="0-5"&&storage[m.key]==""&&s.entries(b).size==1)

    // A PDF note belongs to the highlight's own geometry.
    val pdf=TestPdf()
    val paper=Book("marks.pdf","Marks","Test",0,"",emptyList(),pdf)
    val text=pdf.known(0)
    fun grab(term:String)=text.find(term).single().let{Grab(0,text,it.first,it.last+1)}
    s.books.add(paper)
    // A line this version cannot read must stay where it is.
    storage["quads:"+paper.id]="future line"
    val p=fresh()
    p.books.add(paper)
    p.open(paper)
    p.grab=grab("target word")
    val right=p.highlight(paper)!!
    p.putNote(right,"In the right column")
    p.grab=grab("over to")
    p.highlight(paper)
    p.grab=grab("target word")
    check(p.highlight(paper)==right&&storage["quads:"+paper.id]!!.lines().size==3&&"future line" in storage["quads:"+paper.id]!!)
    val back=fresh()
    // Reading order puts the lower line of the left column first.
    check(back.entries(paper).map{it.words to it.note}==listOf("over to" to "","target word" to "In the right column"))
    check("> target word\n\nIn the right column" in back.written(paper))
    // No marker may cover words, wherever the passage ends.
    for(row in text.rows)for(end in listOf(row.from+3,row.to)){
        val quad=Quad(0,text.rects(row.from,end),"x")
        val spot=noteSpots(listOf(quad,quad.copy(label="y")),text,1.4f)
        check(spot.all{(_,r)->r.left>=0f&&r.right<=1f&&text.rows.none{it.box.overlaps(r)}}&&!spot[0].second.overlaps(spot[1].second)){"$spot"}
    }
    back.open(paper)
    val spot=noteSpots(listOf(right.quad!!),text,1.4f).single().second
    pageTap(back,paper,0,spot.center)
    check(back.panel==Panel.Note&&back.noting?.key==right.key)
    back.panel=null
    back.unmark(paper,right)
    check(storage[right.key]==""&&storage["quads:"+paper.id]!!.lines().let{it.size==2&&"future line" in it})

    // Page notes, paragraph highlights and bookmarks from earlier versions.
    val before=mutableMapOf("bookmark2701:2" to "1","note2701:1" to "Old page note","highlight2701:0" to "1","highlight2701:@77" to "1","anchors:2701" to "77",
        "note2701:@77" to "Old and precise")
    val copy=before.toMap()
    val old=State({before[it]},{k,v->before[k]=v})
    val list=old.entries(b)
    check(list.map{it.kind}==listOf("Paragraph","Page note","Paragraph","Page note","Bookmark")&&list[1].note=="Old and precise"&&list[3].note=="Old page note"){list.map{it.kind}}
    old.written(b).let{check("Old page note" in it&&"Old and precise" in it&&"Bookmarks: " in it){it}}
    check(before==copy){"Reading old notes changed them"}
    old.open(b)
    old.remove(b,list[1])
    check(before["note2701:@77"]==""&&before["anchors:2701"]=="77"&&before["note2701:1"]=="Old page note")
    old.remove(b,list[2])
    check(before["highlight2701:@77"]==""&&before["anchors:2701"]==""&&old.entries(b).size==3)
    println("Exact highlights, notes on text and PDF, restart, merge, export and older notes passed")
}

/** The same, by touch: hold a word, highlight it, add a note, and open it from the page. */
internal fun checkTouch(s:State,scene:ImageComposeScene,density:Float,now:()->Long,pump:()->Unit,hold:(String)->Unit){
    val b=s.books.first()
    fun touch(t:PointerEventType,at:Offset)=scene.sendPointerEvent(t,at*density,type=PointerType.Touch,timeMillis=now()/1000000)
    fun tap(at:Offset,name:String){touch(PointerEventType.Press,at);pump();touch(PointerEventType.Release,at);hold(name)}
    s.open(b)
    s.jump(0)
    hold("touchStart")
    val word=Offset(185f,466f)
    touch(PointerEventType.Press,word)
    repeat(14){Thread.sleep(50);pump()}
    touch(PointerEventType.Release,word)
    hold("touchSelection")
    val picked=s.selection
    check(picked!=null){"Holding a word selected nothing"}
    val said=b.text.substring(picked.at,picked.end)
    check(said.trim().all{it.isLetter()}&&said.isNotBlank()){"Holding a word selected “$said”"}
    tap(Offset(76f,684f),"touchHighlight")
    check(s.passages(b).contains(picked)&&s.selection==null){"${s.passages(b)}"}
    val mark=s.mark(b,picked)
    // Without a note, a tap offers the bar. Add a note from it.
    tap(word,"touchHeld")
    check(s.selection==picked&&s.panel==null){"${s.selection} ${s.panel}"}
    tap(Offset(124f,684f),"touchNote")
    check(s.panel==Panel.Note&&s.noting==mark)
    s.putNote(mark,"Written on the page.")
    s.panel=null
    hold("notedPassage")
    val position=s.position
    tap(word,"touchReopen")
    check(s.panel==Panel.Note&&s.position==position&&s.note(mark)=="Written on the page.")
    s.panel=null
    s.theme=3
    hold("notedNight")
    s.theme=0
    s.panel=Panel.Notes
    hold("markList")
    s.panel=null
    s.unmark(b,mark)
    s.back()
    hold("touchDone")
    println("Holding a word, highlighting it, and opening its note by touch passed")
}

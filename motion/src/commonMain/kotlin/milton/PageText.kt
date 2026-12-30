package milton

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

/** One positioned character run as drawn in the PDF. Every coordinate, and the
 * type size, is a fraction of the page width measured from the top left after
 * rotation. Height uses the same unit so geometry stays isotropic. */
internal class Glyph(val text:String,val left:Float,val top:Float,val right:Float,val bottom:Float,
    val size:Float,val mono:Boolean=false,val bold:Boolean=false,val math:Boolean=false)

internal enum class Kind { Heading, Body, Caption, Code, Math, Figure, Reference, Furniture;
    /** Read aloud by default. Everything else stays searchable and visible. */
    val spoken get()=this==Heading||this==Body||this==Caption
}
/** A visual line. [from, to) indexes [PageText.text]. [fresh] starts a paragraph. */
internal class Row(val from:Int,val to:Int,val box:Rect,val kind:Kind,val fresh:Boolean)

/** Joined prose with a map back to the page text for every character. */
internal class Flowed(val text:String,val map:IntArray)

/** Text of one page in reading order. Boxes are normalized to the page's own
 * width and height, ready to draw over a rendering of any size. */
internal class PageText(val text:String,private val boxes:FloatArray,val rows:List<Row>){
    val spoken by lazy{flow(true)}
    val all by lazy{flow(false)}
    private fun flow(speech:Boolean):Flowed {
        val out=StringBuilder()
        val map=ArrayList<Int>()
        fun put(c:Char,at:Int){out.append(c);map.add(at)}
        for(row in rows){
            if(speech&&!row.kind.spoken || row.from==row.to)continue
            if(out.isNotEmpty()){
                val hyphen=out.last()=='-' && out.length>1 && out[out.length-2].isLetter() && text[row.from].isLowerCase()
                when {
                    // A break after a hyphen is a wrapped word far more often than a compound.
                    hyphen->{out.setLength(out.length-1);map.removeAt(map.lastIndex)}
                    row.fresh->{put('\n',row.from);put('\n',row.from)}
                    else->put(' ',row.from)
                }
            }
            for(i in row.from until row.to)put(text[i],i)
        }
        return Flowed(out.toString(),map.toIntArray())
    }
    fun box(i:Int)=Rect(boxes[i*4],boxes[i*4+1],boxes[i*4+2],boxes[i*4+3])
    /** One rectangle per line, so a highlight covers the spaces as well. */
    fun rects(lo:Int,hi:Int):List<Rect> = rows.mapNotNull{row->
        val a=maxOf(lo,row.from)
        val b=minOf(hi,row.to)
        if(a>=b)null else Rect(box(a).left,row.box.top,box(b-1).right,row.box.bottom)
    }
    fun nearest(p:Offset):Int? {
        val row=rows.filter{it.to>it.from}.minByOrNull{r->
            val dx=maxOf(r.box.left-p.x,p.x-r.box.right,0f)
            val dy=maxOf(r.box.top-p.y,p.y-r.box.bottom,0f)
            dx*dx+dy*dy*2
        }?:return null
        return (row.from until row.to).minByOrNull{abs(box(it).center.x-p.x)}
    }
    fun word(p:Offset):IntRange? {
        val i=nearest(p)?:return null
        val near=box(i).inflate(.035f)
        if(!near.contains(p))return null
        fun part(c:Char)=c.isLetterOrDigit()||c=='\''||c=='’'||c=='-'
        if(!part(text[i]))return i..i
        var a=i
        var b=i
        while(a>0&&part(text[a-1]))a--
        while(b<text.lastIndex&&part(text[b+1]))b++
        return a..b
    }
    /** The text column under a point, used to fit it to the screen on a double tap. */
    fun column(p:Offset):Rect? {
        val seed=rows.filter{it.kind.spoken && p.y in it.box.top-.012f..it.box.bottom+.012f && p.x in it.box.left-.02f..it.box.right+.02f}
            .maxByOrNull{it.box.width}?:return null
        val peers=rows.filter{it.kind.spoken && minOf(it.box.right,seed.box.right)-maxOf(it.box.left,seed.box.left)>.5f*it.box.width &&
            it.box.width<seed.box.width*1.35f+.05f}
        return Rect(peers.minOf{it.box.left},seed.box.top,peers.maxOf{it.box.right},seed.box.bottom)
    }
    fun find(term:String):List<IntRange> {
        val query=term.trim().replace(Regex("\\s+")," ")
        if(query.isEmpty())return emptyList()
        val hits=mutableListOf<IntRange>()
        var from=0
        while(hits.size<200){
            val at=all.text.indexOf(query,from,true)
            if(at<0)break
            hits.add(all.map[at]..all.map[at+query.length-1])
            from=at+query.length
        }
        return hits
    }
    fun snippet(hit:IntRange):String {
        val at=all.map.indexOfFirst{it>=hit.first}.coerceAtLeast(0)
        val lead=all.text.lastIndexOf(' ',(at-24).coerceAtLeast(0)).coerceAtLeast(0)
        return all.text.substring(lead,minOf(all.text.length,at+70)).replace(Regex("\\s+")," ").trim()
    }
}

private class Piece(val glyphs:MutableList<Glyph>){
    var box=glyphs.first().let{Rect(it.left,it.top,it.right,it.bottom)}
    val size get()=glyphs.maxOf{it.size}
    var base=glyphs.first().bottom
    fun add(g:Glyph){
        // Follow the main text's baseline, not that of a leading superscript.
        if(g.size>size*1.15f)base=g.bottom
        glyphs.add(g)
        box=box.include(Rect(g.left,g.top,g.right,g.bottom))
    }
}
/** A line fragment, or everything inside one box. A boxed panel is prose. A figure stays quiet. */
private class Block(val box:Rect,val pieces:List<Piece>,val figure:Boolean=false,val boxed:Boolean=figure)
private fun block(pieces:List<Piece>,figure:Boolean,around:Rect?=null)=
    Block(pieces.fold(around?:pieces.first().box){a,p->a.include(p.box)},pieces,figure,true)
private fun Rect.include(o:Rect)=Rect(minOf(left,o.left),minOf(top,o.top),maxOf(right,o.right),maxOf(bottom,o.bottom))

private fun fragments(glyphs:List<Glyph>):List<Piece> {
    val pieces=mutableListOf<Piece>()
    val seen=hashSetOf<Triple<String,Int,Int>>()
    var last:Glyph?=null
    for(g in glyphs){
        if(g.size<=0||g.right<=g.left)continue
        if(g.text.isBlank()){
            // A drawn space continues its line, however wide justification makes it.
            if(last!=null && abs(g.bottom-last.bottom)<.3f*g.size && g.left-last.right in -.2f*g.size..g.size*.5f)last=g
            continue
        }
        // Some producers draw bold text twice, slightly offset.
        val cell=g.size*.3f
        if(!seen.add(Triple(g.text,(g.left/cell).toInt(),(g.bottom/cell).toInt())))continue
        val run=pieces.lastOrNull()
        val gap=last?.let{g.left-it.right}?:0f
        val em=minOf(g.size,run?.size?:g.size).coerceAtLeast(maxOf(g.size,run?.size?:0f)*.6f)
        if(run!=null && abs(g.bottom-run.base)<.5f*maxOf(g.size,run.size) && gap> -.4f*em && gap<.85f*em)run.add(g)
        else pieces.add(Piece(mutableListOf(g)))
        last=g
    }
    return pieces
}

/** The x position of a gutter that most fragments respect, or null. */
private fun gutter(blocks:List<Block>):Float? {
    if(blocks.size<6)return null
    val left=blocks.minOf{it.box.left}
    val right=blocks.maxOf{it.box.right}
    val width=right-left
    var best:Float?=null
    var most=0f
    for(step in 0..60){
        val x=left+width*(.2f+.6f*step/60)
        var crossing=0
        var before=0
        var after=0
        var beforeWidth=0f
        var afterWidth=0f
        var edgeA=left
        var edgeB=right
        for(b in blocks){
            when {
                b.box.right<=x->{before++;beforeWidth+=b.box.width;edgeA=maxOf(edgeA,b.box.right)}
                b.box.left>=x->{after++;afterWidth+=b.box.width;edgeB=minOf(edgeB,b.box.left)}
                else->crossing++
            }
        }
        if(before<3||after<3||crossing>.4f*blocks.size)continue
        // Prose fills its column. Cells of a table or a list of numbers do not.
        if(beforeWidth/before<.42f*(x-left)||afterWidth/after<.42f*(right-x))continue
        // A wide gap with a column inside it is not a gutter, so the bonus is small.
        val clear=((edgeB-edgeA)/width).coerceAtMost(.08f)
        val balance=minOf(before,after).toFloat()/maxOf(before,after)
        val score=(blocks.size-1.6f*crossing)/blocks.size+clear*2+balance*.2f
        if(score>most){most=score;best=(edgeA+edgeB)/2}
    }
    return best
}

private fun rowsOf(blocks:List<Block>):List<Pair<List<Glyph>,Boolean>> {
    val rows=mutableListOf<MutableList<Piece>>()
    for(piece in blocks.filter{!it.boxed}.flatMap{it.pieces}.sortedBy{it.base}){
        val i=(rows.lastIndex downTo maxOf(0,rows.size-4)).firstOrNull{i->
            abs(rows[i].first().base-piece.base)<.38f*maxOf(piece.size,rows[i].first().size) &&
                rows[i].none{minOf(it.box.right,piece.box.right)-maxOf(it.box.left,piece.box.left)>.3f*piece.size}
        }
        if(i==null)rows.add(mutableListOf(piece)) else rows[i].add(piece)
    }
    // A box is read as a whole, so a sidebar never mixes with the lines beside it.
    val boxes=blocks.filter{it.boxed}.sortedBy{it.box.top}.groupBy{b->
        val beside=rows.indices.filter{i->rows[i].first().box.center.y in b.box.top..b.box.bottom}
        when {
            beside.isEmpty()->rows.indexOfFirst{it.first().box.top>b.box.top}.let{if(it<0)rows.size else it}
            beside.map{i->rows[i].minOf{it.box.left}}.average()>=b.box.left->beside.first()
            else->beside.last()+1
        }
    }
    val out=mutableListOf<Pair<List<Glyph>,Boolean>>()
    for(i in 0..rows.size){
        for(b in boxes[i].orEmpty()){
            val inner=b.pieces.map{Block(it.box,listOf(it))}
            if(b.figure)rowsOf(inner).forEach{out.add(it.first to true)} else out.addAll(order(inner))
        }
        if(i<rows.size)out.add(rows[i].sortedBy{it.box.left}.flatMap{it.glyphs} to false)
    }
    return out
}

private val Piece.words get()=glyphs.joinToString(""){it.text}
private fun List<Piece>.lettering()=sumOf{p->p.glyphs.count{g->g.text.all{it.isLetter()}}}.toFloat()/sumOf{it.glyphs.size}
private val numeric=Regex("^[-+−(]?[$€£]?[0-9.,]+")
/** Rows of aligned cells holding figures. The axes of a chart have one such row at most. */
private fun tabular(pieces:List<Piece>):Boolean {
    val rows=mutableListOf<MutableList<Piece>>()
    for(p in pieces.sortedBy{it.base})rows.lastOrNull()?.takeIf{abs(it[0].base-p.base)<.4f*p.size}?.add(p)?:rows.add(mutableListOf(p))
    val same=rows.filter{it.size>2}.groupBy{it.size}.values.maxByOrNull{it.size}?:return false
    if(same.size<3||same.flatten().count{numeric.containsMatchIn(it.words)}<same.size*same[0].size*.3f)return false
    val sorted=same.map{row->row.sortedBy{it.box.left}}
    fun spread(of:(Rect)->Float,i:Int)=sorted.maxOf{of(it[i].box)}-sorted.minOf{of(it[i].box)}
    return sorted[0].indices.all{i->minOf(spread({it.left},i),spread({it.center.x},i),spread({it.right},i))<.015f}
}
/** What a painted box holds. Panels, sidebars and tables are read, and so is a sentence inside a picture. */
private fun boxed(area:Rect,list:List<Piece>,most:Boolean):List<Block> {
    if(most)return list.map{Block(it.box,listOf(it))}
    val wide=list.count{it.box.width>area.width*.6f&&it.glyphs.size>12}
    val prose=list.filter{it.glyphs.size>36&&it.box.width>.25f&&listOf(it).lettering()>.7f}
    val edge=list.groupBy{(it.box.left/.012f).toInt()}.values.maxBy{it.size}
    val column=edge.size>3&&edge.sumOf{it.glyphs.size}>list.sumOf{it.glyphs.size}*.7f&&edge.lettering()>.6f
    if(wide>4||prose.size>2||column||tabular(list))return listOf(block(list,false,area))
    if(prose.isEmpty())return listOf(block(list,true,area))
    // Take the sentence and its last short line. Leave the labels around it.
    val said=prose.toMutableList()
    for(p in list.sortedBy{it.base})if(p !in said&&said.any{p.box.top-it.box.bottom in -.3f*p.size..p.size*.9f&&
        abs(p.box.left-it.box.left)<.012f&&abs(p.size-it.size)<.1f*p.size})said.add(p)
    if(said.sumOf{it.glyphs.size}>list.sumOf{it.glyphs.size}*.5f)return listOf(block(list,false,area))
    val rest=list-said.toSet()
    return listOfNotNull(block(said,false),if(rest.isEmpty())null else block(rest,true))
}
/** Numbers printed down the margin of a transcript or a proof, one for each line of the page. */
private fun margin(pieces:List<Piece>):Set<Piece> {
    val numbers=pieces.filter{it.glyphs.size<3&&it.words.all{c->c.isDigit()}}
    for(run in numbers.groupBy{(it.box.center.x/.03f).toInt()}.values){
        if(run.size<20)continue
        val down=run.sortedBy{it.base}
        val steps=down.zipWithNext().count{(a,b)->b.words.toInt()==a.words.toInt()+1}
        val alone=down.count{n->pieces.none{it!==n&&abs(it.base-n.base)<n.size*.6f}}
        // A ranked table has something beside every number.
        if(down[0].words.toInt()<3&&steps>run.size*.8f&&(alone>0||pieces.all{it.glyphs[0].mono}))return run.toSet()
    }
    return emptySet()
}

private fun order(blocks:List<Block>,depth:Int=0):List<Pair<List<Glyph>,Boolean>> {
    val x=if(depth<3)gutter(blocks) else null
    if(x==null)return rowsOf(blocks)
    val out=mutableListOf<Pair<List<Glyph>,Boolean>>()
    val band=mutableListOf<Block>()
    fun flush(){
        if(band.isEmpty())return
        val (a,b)=band.partition{it.box.center.x<x}
        out.addAll(order(a,depth+1))
        out.addAll(order(b,depth+1))
        band.clear()
    }
    val spanning=mutableListOf<Block>()
    for(b in blocks.sortedBy{it.box.top}){
        val crosses=b.box.left<x-.004f&&b.box.right>x+.004f
        if(crosses){flush();spanning.add(b)}
        else {
            // Keep fragments of the same spanning line together.
            val line=spanning.lastOrNull()
            if(line!=null&&!line.boxed&&!b.boxed&&band.isEmpty()&&abs(line.pieces[0].base-b.pieces[0].base)<.3f*b.pieces[0].size){spanning.add(b);continue}
            if(spanning.isNotEmpty()){out.addAll(rowsOf(spanning));spanning.clear()}
            band.add(b)
        }
    }
    if(spanning.isNotEmpty())out.addAll(rowsOf(spanning))
    flush()
    return out
}

private val captionStart=Regex("^(Figure|Fig\\.|Table|Algorithm|Listing)\\s*[0-9]+[a-z]?\\s*[.:|–-]?",RegexOption.IGNORE_CASE)
private val pageNumber=Regex("^(page\\s*)?[0-9ivxlc]{1,5}(\\s*(of|/)\\s*[0-9]{1,5})?$",RegexOption.IGNORE_CASE)
private val referenceTitle=Regex("^([0-9]+\\.?\\s*)?(references|bibliography|works cited|literature cited)$",RegexOption.IGNORE_CASE)
private val afterReferences=Regex("^([A-Z0-9]+\\.?\\s*)?(appendix|supplement|acknowledg)",RegexOption.IGNORE_CASE)
private const val symbols="=+−±×÷∑∏∫√∞≈≠≤≥∈∉⊂⊆∪∩∀∃∂∇→←↔⇒⇔∝·∗^_{}|⟨⟩‖"
private fun isMath(row:List<Glyph>,text:String):Boolean {
    val dense=text.filterNot{it.isWhitespace()}
    if(dense.length<3)return false
    val marks=dense.count{it in symbols || it in 'Ͱ'..'Ͽ' || it in '⁰'..'ₜ' || it in '∀'..'⋿'}
    val words=Regex("\\p{L}{4,}").findAll(text).count()
    val fonts=row.count{it.math}.toFloat()/row.size
    return words<2 && (marks.toFloat()/dense.length>.13f || fonts>.5f && marks>0)
}
/** Digits vary between running heads, so compare the words only. */
internal fun edgeLabel(text:String)=text.filter{it.isLetter()}.lowercase()

/**
 * Recover reading order and block types from positioned text. Pure geometry,
 * shared by Android and the host tests. [ratio] is page height over width.
 * [figures] are graphic bounds in glyph units. [repeated] holds edgeLabel()
 * values already seen at the edge of a neighboring page.
 */
internal fun analyze(glyphs:List<Glyph>,ratio:Float,figures:List<Rect> = emptyList(),repeated:Set<String> = emptySet()):PageText {
    val all=fragments(glyphs)
    if(all.isEmpty())return PageText("",FloatArray(0),emptyList())
    val numbered=margin(all)
    val pieces=all.filter{it !in numbered}
    val inside=figures.map{mutableListOf<Piece>()}
    val loose=mutableListOf<Block>()
    for(p in pieces){
        val i=figures.indexOfFirst{it.contains(p.box.center)}
        if(i>=0)inside[i].add(p) else loose.add(Block(p.box,listOf(p)))
    }
    // A box holding most of the page is the page. Shaded panels, tables and slides must never be silent.
    val amount=pieces.sumOf{it.glyphs.size}
    val open=loose.map{it.pieces[0]}
    inside.forEachIndexed{i,list->
        if(list.isEmpty())return@forEachIndexed
        // Cells of a table that is only partly shaded or ruled finish the lines outside it.
        val cells=list.size>1&&list.all{p->open.any{abs(it.base-p.base)<.06f*p.size}}
        loose.addAll(boxed(figures[i],list,cells||list.sumOf{it.glyphs.size}>amount*.4f))
    }
    val lines=order(loose)+numbered.map{it.glyphs to false}
    val sizes=lines.filterNot{it.second}.flatMap{(row,_)->row.map{it.size}}.sorted()
    val body=sizes.getOrNull(sizes.size/2)?:pieces.first().size
    val listing=listings(lines.map{it.first})

    val text=StringBuilder()
    val boxes=ArrayList<Float>()
    val rows=mutableListOf<Row>()
    var previous:Row?=null
    var previousSize=body
    var references=false
    val scrambled=hashSetOf<Row>()
    for((n,entry) in lines.withIndex()){
        val (row,figure)=entry
        val from=text.length
        var last:Glyph?=null
        var bounds:Rect?=null
        for(g in row){
            val before=last
            if(before!=null && g.left-before.right>.17f*minOf(g.size,before.size)){
                text.append(' ')
                boxes.addAll(listOf(before.right,g.top/ratio,g.left,g.bottom/ratio))
            }
            val step=(g.right-g.left)/g.text.length
            g.text.forEachIndexed{i,c->
                text.append(c)
                boxes.addAll(listOf(g.left+i*step,g.top/ratio,g.left+(i+1)*step,g.bottom/ratio))
            }
            val box=Rect(g.left,g.top/ratio,g.right,g.bottom/ratio)
            bounds=bounds?.include(box)?:box
            last=g
        }
        val box=bounds?:continue
        // Letters whose font never says what they are would be spoken as noise. One repeated code is that font's space.
        val odd=text.substring(from).filter{it.isISOControl()||it.category==CharCategory.PRIVATE_USE||it.category==CharCategory.UNASSIGNED||it=='\uFFFD'}
        val noise=odd.isNotEmpty()&&(odd.length>(text.length-from)*.2f&&odd.toSet().size>2||(from until text.length).none{text[it].isLetter()})
        if(!noise)for(i in from until text.length)if(text[i].isISOControl())text[i]=' '
        val line=text.substring(from)
        val size=row.map{it.size}.sorted()[row.size/2]
        val bold=row.count{it.bold}>.7f*row.size
        val edge=box.bottom<.075f||box.top>.925f
        if(references && afterReferences.containsMatchIn(line))references=false
        val heading=line.length<140 && line.any{it.isLetter()} && (size>body*1.13f || bold&&size>=body*.98f&&line.length<90&&!line.endsWith('.'))
        var kind=when {
            figure||noise->Kind.Figure
            n>=lines.size-numbered.size->Kind.Furniture
            edge&&(pageNumber.matches(line.trim())||edgeLabel(line).let{it.length>3&&it in repeated})->Kind.Furniture
            captionStart.containsMatchIn(line)&&line.length>8&&(size<body*.98f||previous?.kind!=Kind.Body||
                captionStart.find(line)!!.value.last() in ".:|")->Kind.Caption
            listing[n]->Kind.Code
            isMath(row,line)->Kind.Math
            references->Kind.Reference
            heading->Kind.Heading
            else->Kind.Body
        }
        if(referenceTitle.matches(line.trim())){references=true;kind=Kind.Heading}
        val above=previous
        val height=size/ratio
        val follows=above!=null && box.top>=above.box.top-height*.2f
        val space=if(above==null)0f else box.top-above.box.bottom
        // Caption text wraps in the same small type directly beneath its label.
        if(kind==Kind.Body && above?.kind==Kind.Caption && follows && space<height*.75f && abs(size-previousSize)<body*.04f && size<body*.98f)kind=Kind.Caption
        val ended=above!=null && text.substring(above.from,above.to).trimEnd().lastOrNull()?.let{it in ".!?:"}==true
        val fresh=above==null || kind!=above.kind || kind==Kind.Heading&&space>height*.9f || !follows&&ended ||
            follows&&space>height*.85f || ended&&box.left>above.box.left+size*.8f&&box.left<above.box.right
        val next=Row(from,text.length,box,kind,fresh)
        rows.add(next)
        if(noise)scrambled.add(next)
        text.append('\n')
        boxes.addAll(listOf(box.right,box.top,box.right,box.bottom))
        previous=next
        previousSize=size
    }
    // A form, a poster or a diagram with no caption can be nearly all labels. Then the labels are the page.
    fun words(list:List<Row>)=list.sumOf{r->word.findAll(text.substring(r.from,r.to)).count()}
    val labels=rows.filter{it.kind==Kind.Figure&&it !in scrambled}
    val lost=scrambled.size>rows.size*.3f||rows.any{it.kind==Kind.Caption&&text.startsWith("fig",it.from,true)}
    val read=if(!lost&&words(labels)>words(rows.filter{it.kind.spoken}))rows.map{if(it in labels)Row(it.from,it.to,it.box,Kind.Body,true) else it} else rows
    return PageText(text.toString(),boxes.toFloatArray(),joined(text,read))
}
private val word=Regex("\\p{L}{2,}")

/** Fixed-width lines that hold a program or raw output. Typewriter prose, and names set in
 * a fixed-width font within a sentence, are ordinary words. */
private fun listings(lines:List<List<Glyph>>):BooleanArray {
    fun dense(row:List<Glyph>)=row.sumOf{g->g.text.count{it in "{}()[]<>=;_/\\*#$|&+@^~"}}
    val mono=lines.map{row->row.count{it.mono}>.7f*row.size}
    val lettered=lines.flatten().filter{g->g.text.any{it.isLetterOrDigit()}}
    val out=BooleanArray(lines.size)
    // In a typewriter document the fixed-width type is the prose.
    if(lettered.count{it.mono}>lettered.size*.6f&&dense(lines.flatten())<lettered.size*.04f)return out
    var from=0
    while(from<lines.size){
        if(!mono[from]){from++;continue}
        var to=from+1
        while(to<lines.size&&mono[to]&&lines[to][0].let{g->g.top-lines[to-1][0].bottom<g.size*2.5f&&g.top>lines[to-1][0].top-g.size*.5f})to++
        val part=lines.subList(from,to).flatten()
        val said=lines.subList(from,to).any{row->word.containsMatchIn(row.joinToString(""){it.text})}
        if(!said||dense(part)>=part.size*.025f)for(i in from until to)out[i]=true
        from=to
    }
    return out
}

/** A sentence interrupted by an equation, listing, figure or column break
 * carries on, instead of being read as two paragraphs. */
private fun joined(text:CharSequence,rows:List<Row>):List<Row> {
    var body:Row?=null
    return rows.map{row->
        val before=body
        val result=if(row.kind==Kind.Body && row.fresh && before!=null){
            val open=text.substring(before.from,before.to).trimEnd().lastOrNull()?.let{it.isLetterOrDigit()||it in ",;-"}==true
            val carries=text[row.from].isLowerCase()||text[row.from].isDigit()
            if(open&&carries)Row(row.from,row.to,row.box,row.kind,false) else row
        }else row
        if(row.kind==Kind.Body)body=row else if(row.kind==Kind.Heading)body=null
        result
    }
}

private val units=mapOf("ms" to "milliseconds","s" to "seconds","kg" to "kilograms","mg" to "milligrams","g" to "grams",
    "km" to "kilometers","cm" to "centimeters","mm" to "millimeters","nm" to "nanometers","m" to "meters","Hz" to "hertz",
    "kHz" to "kilohertz","MHz" to "megahertz","GHz" to "gigahertz","KB" to "kilobytes","MB" to "megabytes","GB" to "gigabytes",
    "dB" to "decibels","°C" to "degrees Celsius","°F" to "degrees Fahrenheit")
private val unitPattern=units.keys.sortedByDescending{it.length}.joinToString("|"){Regex.escape(it)}
private const val number="[−–-]?[0-9]+(?:[.,][0-9]+)*"
private val interval=Regex("[\\[(]($number)\\s*,\\s*($number)[\\])](?=\\s*(?:%|(?:$unitPattern)\\b))")
private val intervalWord=Regex("\\b(interval|range|CI|between|from|within|in)((?:\\s+\\w+)?\\s*)[\\[(]($number)\\s*,\\s*($number)[\\])]")
private val citation=Regex("\\s*\\[[0-9]+(?:\\s*[,;–-]\\s*[0-9]+)*]")
private val authorYear=Regex("\\s*\\((?:(?:see|e\\.g\\.,|cf\\.)\\s*)?\\p{Lu}[^()]{1,120}?,?\\s(?:19|20)[0-9]{2}[a-z]?(?:;[^()]{1,160})?\\)")
private val measured=Regex("($number)\\s*($unitPattern)(?![\\p{L}0-9])")
private val address=Regex("(?:https?://|www\\.|doi:\\s*)\\S+")

/** Wording for the voice. The transcript keeps the author's text. Only change
 * notation that has a single reading, and leave everything else alone. */
internal fun speech(words:String):String {
    var t=words
    t=intervalWord.replace(t){m->m.groupValues.let{"${it[1]}${it[2]}${it[3]} to ${it[4]}"}}
    t=interval.replace(t){m->"${m.groupValues[1]} to ${m.groupValues[2]}"}
    t=citation.replace(t,"")
    t=authorYear.replace(t,"")
    t=address.replace(t,"")
    t=measured.replace(t){m->"${m.groupValues[1]} ${units[m.groupValues[2]]}"}
    t=t.replace(Regex("(?<=[0-9])\\s*%")," percent").replace(Regex("[−–](?=[0-9])")){m->
            if(m.range.first>0&&t[m.range.first-1].isDigit())" to " else "minus "}
        .replace(Regex("(?<=[\\w)])\\s*<\\s*(?=[−.0-9])")," is less than ")
        .replace(Regex("(?<=[\\w)])\\s*>\\s*(?=[−.0-9])")," is greater than ")
        .replace(Regex("\\s*≤\\s*")," is at most ").replace(Regex("\\s*≥\\s*")," is at least ")
        .replace(Regex("\\s*±\\s*")," plus or minus ").replace(Regex("\\s*≈\\s*")," is about ")
        .replace(Regex("(?<=[\\w)])\\s+=\\s+(?=[−.\\w])")," equals ")
        .replace(Regex("\\bet al\\.")," and others").replace(Regex("\\be\\.g\\.,?"),"for example,").replace(Regex("\\bi\\.e\\.,?"),"that is,")
    return t.replace(Regex("\\s+")," ").replace(Regex("\\s+([.,;:!?])"),"$1").trim()
}

package milton

import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

/** The next anchor is a source offset, independent of the page's visual line count. */
internal data class Leaf(val content:AnnotatedString,val next:Int,val prefix:Int,val paragraphEnd:Int,
    val offsets:IntArray,val pictures:List<Illustration>) {
    fun local(at:Int):Int{
        val i=offsets.binarySearch(at)
        return (prefix+(if(i<0)-i-1 else i)).coerceAtMost(content.length)
    }
}

internal class Layout(
    val book:Book, private val measurer:TextMeasurer, val style:TextStyle,
    val news:FontFamily, val width:Int, val height:Int,
    private val lookahead:Int=5400,
    private val label:FontFamily=FontFamily.SansSerif
) {
    private val source=book.text
    private val marks=book.source?.marks.orEmpty()
    private val cache=mutableMapOf<Int,Leaf>()
    private val kept=marks.filter{it.tag=="pre"}
    private fun keeps(at:Int)=kept.any{at in it.start until it.end}
    private val breaks by lazy {
        // A title, subtitle and byline should stay together on the same leaf.
        val headings=marks.filter{it.tag.startsWith("h")}
        var lastEnd=-1
        buildList {
            for(heading in headings){
                var at=heading.start
                while(at<heading.end && source[at].isWhitespace())at++
                if(at==heading.end)continue
                if(lastEnd<0 || (lastEnd until at).any{!source[it].isWhitespace()})add(at)
                lastEnd=heading.end
            }
        }
    }

    val openings by lazy{(breaks+book.source?.chapters.orEmpty().map{it.start}+book.source?.pictures.orEmpty().map{it.at}).toSet()}
    /** Where each piece of the long column begins. A heading or a picture always begins one. */
    val blocks by lazy {
        (book.blocks.toList()+openings).distinct().sorted().toIntArray()
    }
    /** How far down its piece a place lies, so that the column can open at its line. */
    fun depth(from:Int,leaf:Leaf,at:Int):Int {
        if(at<=from)return 0
        val text=measurer.measure(leaf.content,style,constraints=Constraints(maxWidth=width))
        return text.getLineTop(text.getLineForOffset(leaf.local(at))).toInt()+if(leaf.pictures.isEmpty())0 else (height*.31f).toInt()
    }

    // Only the main thread touches the cache. The worker owns its measurements
    // and immutable result, so a slow speculation never blocks a visible page.
    private fun keep(from:Int,leaf:Leaf):Leaf{
        if(cache.size>=16)cache.remove(cache.keys.first())
        cache[from]=leaf
        return leaf
    }
    fun page(from:Int):Leaf = cache[from]?:keep(from,measure(from))
    suspend fun warm(from:Int){
        if(from !in source.indices || from in cache)return
        val leaf=withContext(Dispatchers.Default){measure(from)}
        if(from !in cache)keep(from,leaf)
    }
    /** Prepare the page behind, measuring off the main thread like [warm]. */
    suspend fun warmPrevious(from:Int,known:Int?){
        if(from<=0)return
        if(known!=null){warm(known);return}
        var a=earlier(from)
        while(true){
            warm(a)
            val leaf=page(a)
            if(leaf.next>=from)return
            a=leaf.next
        }
    }
    fun block(from:Int,stop:Int):Leaf=measure(from,stop-from,true)
    private fun measure(from:Int,window:Int=lookahead,continuous:Boolean=false):Leaf {
        val heading=if(from in breaks)marks.firstOrNull{
            it.tag.startsWith("h") && from in it.start until it.end
        }else null
        val art=book.source?.pictures.orEmpty()
        val pictures=art.filter{it.at==from}
        val available=if(pictures.isEmpty())height else (height*.66f).toInt()
        val nextHeading=minOf(breaks.firstOrNull{it>from}?:source.length,art.firstOrNull{it.at>from}?.at?:source.length)
        var limit=minOf(from+window,nextHeading)
        if(limit<source.length && source[limit].isLowSurrogate())limit--
        // Compress source whitespace while retaining a map from each output boundary.
        val offsets=IntArray(limit-from+1)
        val chars=StringBuilder()
        var i=from
        while(i<limit){
            offsets[chars.length]=i
            if(source[i].isWhitespace() && kept.isNotEmpty() && keeps(i)){
                // A page never opens with blank lines, but keeps its indentation.
                if(chars.isNotEmpty()||source[i]!='\n')chars.append(source[i])
                i++
            }else if(source[i].isWhitespace()){
                val start=i
                var breaks=0
                while(i<limit&&source[i].isWhitespace()){
                    if(source[i]=='\n')breaks++
                    i++
                }
                if(chars.isNotEmpty()&&i<limit){
                    if(heading!=null && start<heading.end && breaks>0){
                        chars.append('\n')
                    }else if(breaks>=2){
                        chars.append('\n')
                        offsets[chars.length]=start
                        chars.append('\n')
                    }else chars.append(' ')
                }
            }else chars.append(source[i++])
        }
        offsets[chars.length]=i
        val title=from==0 && book.cover!=0
        val prefix=if(title)(if(book.cover==4)"CHAPTER 47" else book.title.uppercase().take(36))+"\n"+book.chapter.take(64)+"\n" else ""
        val start=prefix.length
        val text=buildAnnotatedString {
            append(prefix)
            append(chars.toString())
            if(start>0){
                val line=prefix.indexOf('\n')
                addStyle(SpanStyle(fontFamily=label,fontSize=11.sp,letterSpacing=1.5.sp,fontWeight=FontWeight.Medium),0,line)
                addStyle(SpanStyle(fontFamily=news,fontSize=29.sp,letterSpacing=(-.6).sp),line+1,start)
                addStyle(ParagraphStyle(textAlign=TextAlign.Center,lineHeight=32.sp),0,start)
            }
            fun boundary(raw:Int):Int{
                val k=offsets.binarySearch(raw,0,chars.length+1)
                return start+if(k>=0)k else -k-1
            }
            for(mark in marks){
                if(mark.start>=limit)break
                if(mark.end<=from)continue
                val lo=boundary(maxOf(from,mark.start))
                val hi=boundary(minOf(limit,mark.end))
                if(lo>=hi)continue
                if(mark.tag=="pre")continue
                val span=when(mark.tag){
                    "strong","b" -> SpanStyle(fontWeight=FontWeight.Bold)
                    "em","i","blockquote" -> SpanStyle(fontStyle=FontStyle.Italic)
                    "sup","sub" -> SpanStyle(fontSize=style.fontSize*.7f,
                        baselineShift=if(mark.tag=="sup")BaselineShift.Superscript else BaselineShift.Subscript)
                    "code" -> SpanStyle(fontFamily=FontFamily.Monospace,fontSize=style.fontSize*.84f,background=androidx.compose.ui.graphics.Color(0x1F808890))
                    "t2" -> SpanStyle(fontFamily=news,fontSize=style.fontSize*1.26f,letterSpacing=(-.3).sp)
                    "t3" -> SpanStyle(fontFamily=news,fontSize=style.fontSize*1.13f,letterSpacing=(-.2).sp)
                    "t4","t5","t6" -> SpanStyle(fontWeight=FontWeight.Bold)
                    "small" -> SpanStyle(fontSize=style.fontSize*.86f)
                    "caps" -> SpanStyle(fontFeatureSettings="smcp")
                    "s","strike" -> SpanStyle(textDecoration=TextDecoration.LineThrough)
                    "u" -> SpanStyle(textDecoration=TextDecoration.Underline)
                    else -> SpanStyle(fontFamily=news,fontSize=style.fontSize*1.32f,letterSpacing=(-.4).sp)
                }
                addStyle(span,lo,hi)
                if(mark==heading && lo==0){
                    val blockEnd=if(hi<chars.length && chars[hi]=='\n')hi+1 else hi
                    addStyle(ParagraphStyle(textAlign=TextAlign.Center,lineHeight=style.fontSize*1.6f),0,blockEnd)
                    val firstLine=chars.indexOf("\n")
                    if(firstLine in 1 until hi && chars.substring(0,firstLine).startsWith("Chapter ",true)){
                        addStyle(SpanStyle(fontFamily=label,fontSize=style.fontSize*.57f,
                            letterSpacing=1.5.sp,fontWeight=FontWeight.Medium),0,firstLine)
                    }
                }
            }
        }
        var end=text.length
        if(!continuous){
            val measured=measurer.measure(text,style,constraints=Constraints(maxWidth=width))
            // Most phone pages need only a fraction of the maximum input. Retry on
            // unusually narrow glyphs or whitespace instead of ending a leaf early.
            if(limit<nextHeading && window<5400 && measured.size.height<=available)
                return measure(from,minOf(5400,window*2))
            var line=measured.getLineForVerticalPosition(available.toFloat())
            while(line>0&&measured.getLineBottom(line)>available)line--
            end=measured.getLineEnd(line).coerceIn(start,text.length)
            if(end==start&&chars.isNotEmpty()){
                // In very short windows keep a complete line and allow a vertical scroll.
                end=measured.getLineEnd(measured.getLineForOffset(start))
            }
        }
        val cut=(end-start).coerceIn(0,chars.length)
        var next=if(cut==chars.length)limit else offsets[cut]
        val reached=next
        while(next<source.length&&source[next].isWhitespace())next++
        if(kept.isNotEmpty()&&next<source.length&&next>reached&&keeps(next-1)){
            // Step back to the start of an indented line.
            while(next>reached&&source[next-1]!='\n'&&source[next-1].isWhitespace())next--
        }
        // A trailing newline would create a phantom empty line when the leaf is laid out again.
        while(end>start && text[end-1].isWhitespace())end--
        val visible=text.subSequence(0,end)
        val para=visible.text.indexOf("\n\n",start)
        return Leaf(visible,next.coerceAtLeast(from+1),start,if(para<0)end else para,offsets.copyOf(end-start+1),pictures)
    }
    private fun earlier(from:Int):Int{
        var a=maxOf(0,from-4800)
        if(a!=0){
            val boundary=source.indexOf(' ',a)
            if(boundary in a until (from-1))a=boundary+1
            if(source[a].isLowSurrogate())a--
        }
        return a
    }
    // On a cold resume or after changing type, work forward from a nearby break.
    // A reflowed page can overlap the old anchor, but must never skip a passage.
    fun previous(from:Int):Int{
        if(from==0)return 0
        var a=earlier(from)
        while(true){
            val leaf=page(a)
            if(leaf.next>=from)return a
            a=leaf.next
        }
    }
}

package milton

import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*

/** The next anchor is a source offset, independent of the page's visual line count. */
internal data class Leaf(val content:AnnotatedString,val next:Int,val prefix:Int,val paragraphEnd:Int)

internal class Layout(
    val book:Book, private val measurer:TextMeasurer, val style:TextStyle,
    val news:FontFamily, val width:Int, val height:Int
) {
    private val source=book.text
    private val marks=book.source?.marks.orEmpty()
    private val cache=mutableMapOf<Int,Leaf>()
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

    fun page(from:Int):Leaf {
        cache[from]?.let{return it}
        val heading=if(from in breaks)marks.firstOrNull{
            it.tag.startsWith("h") && from in it.start until it.end
        }else null
        val nextHeading=breaks.firstOrNull{it>from}?:source.length
        var limit=minOf(from+5400,nextHeading)
        if(limit<source.length && source[limit].isLowSurrogate())limit--
        // Compress source whitespace while retaining a map from each output boundary.
        val offsets=IntArray(limit-from+1)
        val chars=StringBuilder()
        var i=from
        while(i<limit){
            offsets[chars.length]=i
            if(source[i].isWhitespace()){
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
        val title=from==0&&book.kind!="EPUB"
        val prefix=if(title)(if(book.cover==4)"CHAPTER 47" else book.title.uppercase().take(36))+"\n"+book.chapter.take(64)+"\n" else ""
        val start=prefix.length
        val text=buildAnnotatedString {
            append(prefix)
            append(chars.toString())
            if(start>0){
                val line=prefix.indexOf('\n')
                addStyle(SpanStyle(fontFamily=FontFamily.SansSerif,fontSize=11.sp,letterSpacing=1.5.sp,fontWeight=FontWeight.Medium),0,line)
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
                val span=when(mark.tag){
                    "strong","b" -> SpanStyle(fontWeight=FontWeight.Bold)
                    "em","i","blockquote" -> SpanStyle(fontStyle=FontStyle.Italic)
                    "u" -> SpanStyle(textDecoration=TextDecoration.Underline)
                    else -> SpanStyle(fontFamily=news,fontSize=style.fontSize*1.32f,letterSpacing=(-.4).sp)
                }
                addStyle(span,lo,hi)
                if(mark==heading && lo==0){
                    val blockEnd=if(hi<chars.length && chars[hi]=='\n')hi+1 else hi
                    addStyle(ParagraphStyle(textAlign=TextAlign.Center,lineHeight=style.fontSize*1.6f),0,blockEnd)
                    val firstLine=chars.indexOf("\n")
                    if(firstLine in 1 until hi && chars.substring(0,firstLine).startsWith("Chapter ",true)){
                        addStyle(SpanStyle(fontFamily=FontFamily.SansSerif,fontSize=style.fontSize*.57f,
                            letterSpacing=1.5.sp,fontWeight=FontWeight.Medium),0,firstLine)
                    }
                }
            }
        }
        val measured=measurer.measure(text,style,constraints=Constraints(maxWidth=width))
        var line=measured.getLineForVerticalPosition(height.toFloat())
        while(line>0&&measured.getLineBottom(line)>height)line--
        var end=measured.getLineEnd(line).coerceIn(start,text.length)
        if(end==start&&chars.isNotEmpty()){
            // In very short windows keep a complete line and allow a vertical scroll.
            end=measured.getLineEnd(measured.getLineForOffset(start))
        }
        val cut=(end-start).coerceIn(0,chars.length)
        var next=if(cut==chars.length)limit else offsets[cut]
        while(next<source.length&&source[next].isWhitespace())next++
        // A trailing newline would create a phantom empty line when the leaf is laid out again.
        while(end>start && text[end-1].isWhitespace())end--
        val visible=text.subSequence(0,end)
        val para=visible.text.indexOf("\n\n",start)
        val result=Leaf(visible,next.coerceAtLeast(from+1),start,if(para<0)end else para)
        if(cache.size>20)cache.clear()
        cache[from]=result
        return result
    }
    // On a cold resume or after changing type, work forward from a nearby break.
    // A reflowed page can overlap the old anchor, but must never skip a passage.
    fun previous(from:Int):Int{
        if(from==0)return 0
        var a=maxOf(0,from-4800)
        if(a!=0){
            val boundary=source.indexOf(' ',a)
            if(boundary in a until (from-1))a=boundary+1
            if(source[a].isLowSurrogate())a--
        }
        while(true){
            val leaf=page(a)
            if(leaf.next>=from)return a
            a=leaf.next
        }
    }
}

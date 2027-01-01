package milton

import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import milton.assets.*

private class Hit(val page:Int,val range:IntRange,val snippet:String,val rects:List<androidx.compose.ui.geometry.Rect>)

/** With a keyboard, a field is ready as soon as it opens. On a phone that would raise one over the page. */
@Composable internal fun Modifier.typeAtOnce(s:State):Modifier {
    if(!s.computer)return this
    val focus=remember{androidx.compose.ui.focus.FocusRequester()}
    LaunchedEffect(Unit){runCatching{focus.requestFocus()}}
    return focusRequester(focus)
}
/** Search a PDF page by page, nearest pages first shown in page order. Results
 * appear as they are found and a new term cancels the old search. */
@Composable internal fun PdfFind(s:State,b:Book,pdf:Pdf){
    var term by remember{mutableStateOf(s.lastFind)}
    val hits=remember{mutableStateListOf<Hit>()}
    var checked by remember{mutableIntStateOf(0)}
    var readable by remember{mutableStateOf(false)}
    var done by remember{mutableStateOf(false)}
    Field(term,{term=it},"Word or phrase",Modifier.typeAtOnce(s),Res.drawable.icsearch)
    LaunchedEffect(term){
        hits.clear()
        checked=0
        done=false
        s.lastFind=term
        if(term.trim().length<2)return@LaunchedEffect
        delay(220)
        val plain=s.pageWords(b)
        for(page in 0 until b.count){
            ensureActive()
            // Skip a page that a previous search already showed cannot match.
            val query=term.trim().replace(Regex("\\s+")," ")
            val known=plain[page]
            if(known==null||known.contains(query,true)){
                val layer=try{pdf.layer(page)}catch(e:CancellationException){throw e}catch(_:Exception){null}
                val found=withContext(Dispatchers.Default){
                    layer?.find(query).orEmpty().map{Hit(page,it,layer!!.snippet(it),layer.rects(it.first,it.last+1))}
                }
                plain[page]=layer?.all?.text.orEmpty()
                hits.addAll(found)
            }
            if(plain[page]!!.isNotEmpty())readable=true
            checked=page+1
            if(hits.size>=500)break
        }
        done=true
    }
    val state=when{
        term.trim().length<2->""
        !done->"${hits.size} found  ·  checking page ${checked+1} of ${b.count}"
        hits.isEmpty()&&!readable->"No words found in this PDF."
        hits.isEmpty()->"No matches"
        hits.size>=500->"First ${hits.size} matches"
        else->"${hits.size} ${if(hits.size==1)"match" else "matches"}"
    }
    if(state.isNotEmpty())Box(Modifier.padding(vertical=8.dp).semantics{liveRegion=LiveRegionMode.Polite}){Detail(state)}
    var shown by remember(term){mutableIntStateOf(40)}
    hits.take(shown).forEach{hit->
        Spot(standing(hit.snippet,term.trim()),"${hit.page+1}"){
            s.leap(hit.page)
            s.found=Found(hit.page,hit.rects)
            s.panel=null
        }
    }
    if(hits.size>shown)Line("Show more"){shown+=40}
}

/** Two equal choices, used where a sheet has two views of the same thing. */
@Composable internal fun Segments(labels:List<String>,chosen:Int,pick:(Int)->Unit){
    val p=colors.current
    Row(Modifier.fillMaxWidth().padding(vertical=8.dp).clip(RoundedCornerShape(15.dp)).background(p.field).padding(4.dp)){
        labels.forEachIndexed{i,label->
            Box(Modifier.weight(1f).heightIn(min=if(desk.current)30.dp else 48.dp).semantics{selected=i==chosen}.press(label,.98f){pick(i)}
                .clip(RoundedCornerShape(12.dp)).background(if(i==chosen)p.glass else p.glass.copy(alpha=0f)),contentAlignment=Alignment.Center){
                Text(label,fontSize=15.sp,fontWeight=if(i==chosen)FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

/** The document's own outline when it has one, with page thumbnails beside it. */
@Composable internal fun PdfContents(s:State,b:Book,pdf:Pdf){
    val outline by produceState<List<Heading>?>(null,pdf){
        value=try{pdf.outline()}catch(e:CancellationException){throw e}catch(_:Exception){emptyList()}
    }
    var view by remember{mutableIntStateOf(0)}
    val list=outline.orEmpty()
    if(list.isNotEmpty())Segments(listOf("Outline","Pages"),view){view=it}
    if(list.isNotEmpty()&&view==0){
        val here=list.indexOfLast{it.start<=s.position}
        var shown by remember{mutableIntStateOf(maxOf(60,here+20))}
        list.take(shown).forEachIndexed{i,h->
            val depth=h.title.takeWhile{it=='\t'}.length
            Spot(androidx.compose.ui.text.AnnotatedString(h.title.trim()),"${h.start+1}",i==here,depth==0,depth=depth){
                s.leap(h.start)
                s.panel=null
            }
        }
        if(list.size>shown)Line("Show more"){shown+=80}
        return
    }
    val slice=remember(s.page){mutableIntStateOf(s.page/9)}
    val first=slice.intValue*9
    Row(verticalAlignment=Alignment.CenterVertically){
        Tap(Res.drawable.icarrowleft,"Previous pages"){slice.intValue=maxOf(slice.intValue-1,0)}
        Detail("${first+1} – ${minOf(first+9,b.count)} of ${b.count}")
        Tap(Res.drawable.icarrowright,"Next pages"){slice.intValue=minOf(slice.intValue+1,(b.count-1)/9)}
    }
    val filter=if(s.tint&&pdf.printed)pageFilter(colors.current,s.theme) else null
    (first until minOf(first+9,b.count)).chunked(3).forEach{row->
        Row(Modifier.fillMaxWidth().padding(bottom=6.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            repeat(3){i->
                val n=row.getOrNull(i)
                if(n==null)Spacer(Modifier.weight(1f)) else Column(Modifier.weight(1f).semantics{selected=n==s.position}.press("Page ${n+1}"){s.leap(n);s.panel=null},
                    horizontalAlignment=Alignment.CenterHorizontally){
                    val shape=RoundedCornerShape(5.dp)
                    PageImage(pdf,n,Modifier.fillMaxWidth().aspectRatio((1/pdf.ratio(n)).coerceIn(.4f,2.5f)).clip(shape)
                        .border(if(n==s.position)2.dp else 1.dp,if(n==s.position)colors.current.accent else muted.copy(.25f),shape),filter,160)
                    Detail("${n+1}",12)
                }
            }
        }
    }
}

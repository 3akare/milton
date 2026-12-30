package milton

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.jetbrains.compose.resources.*
import milton.assets.*

@Composable internal fun Library(s:State,shelfBook:String,import:()->Unit){
    val p=colors.current
    val current=s.books.firstOrNull{it.id==shelfBook}?:s.books.first()
    val tint=when(current.cover){
        1->Color(0xFFE4E8F2)
        2->Color(0xFFE2EBD9)
        3->Color(0xFFF9DFCE)
        5->Color(0xFFDBE9E6)
        6->Color(0xFFF7E4DA)
        else->Color(0xFFDDECF8)
    }
    val wash by animateColorAsState(if(s.theme==0)tint else p.field,if(s.motion)tween(280) else snap())
    val shelf=rememberGraphicsLayer()
    val canBlur=remember{BlurEffect(1f,1f).isSupported()} && !s.batterySaver
    val names=listOf("Library","Collections","Search")
    val icons=listOf(Res.drawable.iclibrary,Res.drawable.iclayers,Res.drawable.icsearch)
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(wash,p.bg),endY=with(androidx.compose.ui.platform.LocalDensity.current){365.dp.toPx()}))){
        val columns=(maxWidth.value/166f).toInt().coerceIn(2,8)
        val scroll=rememberLazyListState()
        LaunchedEffect(s.tab,s.filter){scroll.scrollToItem(0)}
        val capture=if(canBlur)Modifier.drawWithContent{
            shelf.record { this@drawWithContent.drawContent() }
            drawLayer(shelf)
        }else Modifier
        LazyColumn(Modifier.fillMaxSize().then(capture),state=scroll,
            contentPadding=PaddingValues(start=20.dp,end=20.dp,top=17.dp,bottom=110.dp)){
            item("header"){
                Row(Modifier.fillMaxWidth().heightIn(min=68.dp),verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.weight(1f)){
                        AnimatedContent(names[s.tab],transitionSpec={fadeIn(tween(if(s.motion)150 else 0)) togetherWith fadeOut(tween(if(s.motion)95 else 0))}){H(it,37)}
                    }
                    Row(Modifier.frost()){
                        Tap(Res.drawable.iclistfilter,"Library options"){s.panel=Panel.Sort}
                        Tap(Res.drawable.icplus,"Import a file",fn=import)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if(s.tab==0){
                    Box(Modifier.fillMaxWidth().press("Continue reading "+current.title,.982f){s.open(current)}
                        .clip(RoundedCornerShape(23.dp)).background(wash)
                        .border(1.dp,p.glass.copy(.62f),RoundedCornerShape(23.dp))){
                        artwork(current)?.let{
                            Image(it,null,Modifier.matchParentSize(),alignment=BiasAlignment(0f,.48f),
                                contentScale=ContentScale.Crop,alpha=if(s.theme<2).39f else .26f)
                        }
                        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                            0f to p.glass,.43f to wash,.66f to wash.copy(.84f),1f to wash.copy(.02f))))
                        Row(Modifier.fillMaxWidth().padding(15.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically){
                            Cover(current,Modifier.width(63.dp).onGloballyPositioned{s.coverBounds[current.id]=it.boundsInRoot()})
                            Column(Modifier.weight(1f)){
                                Detail("Continue reading",13)
                                Spacer(Modifier.height(5.dp))
                                H(current.title,23,2)
                                Spacer(Modifier.height(4.dp))
                                BookStatus(s,current,66,current.author)
                            }
                            Box(Modifier.size(48.dp).frost(),contentAlignment=Alignment.Center){Glyph(Res.drawable.icbookopen,20)}
                        }
                    }
                }
                if(s.tab==2) OutlinedTextField(s.query,{s.query=it},Modifier.fillMaxWidth(),singleLine=true,shape=CircleShape,placeholder={Text("Title, author or format")},leadingIcon={Glyph(Res.drawable.icsearch)})
            }
            if(s.tab==1&&s.filter==""){
                item("collections"){
                    Line("Reading history",Res.drawable.icbookopen){s.panel=Panel.History}
                    listOf("Favorites","In progress","Bookmarks & notes","My imports").forEachIndexed { i,t->
                        Line(t,listOf(Res.drawable.icheart,Res.drawable.icbookopen,Res.drawable.icbookmark,Res.drawable.icfiletext)[i]){s.filter=t}
                    }
                    HorizontalDivider()
                    Spacer(Modifier.height(16.dp))
                    H("My collections",23)
                    if(s.shelves.isEmpty())Detail("Hold a book cover to create a collection.")
                    s.shelves.forEach{name->Line(name,Res.drawable.icfolder){s.filter="folder:"+name}}
                }
            }else{
                item("sort"){
                    Row(Modifier.fillMaxWidth().padding(top=13.dp,bottom=6.dp).heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
                        if(s.filter!="") Tap(Res.drawable.icarrowleft,"Back"){s.filter=""}
                        Box(Modifier.weight(1f)){H(when(s.tab){0->"More books";1->s.filter.removePrefix("folder:");else->"Results"},if(s.tab==1)20 else 25)}
                        Row(Modifier.height(48.dp).press("Sort"){s.panel=Panel.Sort},verticalAlignment=Alignment.CenterVertically){
                            Text(listOf("Recent","Title","Author")[s.sort],fontSize=14.sp)
                            Glyph(Res.drawable.icchevrondown,17)
                        }
                    }
                }
                val matches=s.books.filter{b->when(s.tab){
                    0 -> current!=b
                    1 -> when(s.filter){
                        "Favorites"->s.item("favorite"+b.id)=="1"
                        "In progress"->s.progress(b) in 1..99
                        "My imports"->b.cover==0
                        else->if(s.filter.startsWith("folder:"))s.item("shelf:"+s.filter.removePrefix("folder:")+":"+b.id)=="1"
                            else s.saved(b).isNotEmpty()
                    }
                    else->"${b.title} ${b.author} ${b.kind}".contains(s.query.trim(),true)
                }}
                val sorted=when(s.sort){1->matches.sortedBy{it.title};2->matches.sortedBy{it.author};else->{
                    val recent=s.history.withIndex().associate{it.value to it.index}
                    matches.sortedBy{recent[it.id]?:Int.MAX_VALUE}
                }}
                if(matches.isEmpty())item("empty"){
                    Detail(if(s.tab==1)"Books in this collection will appear here." else "No matching books")
                }
                items(sorted.chunked(columns),key={row->row.first().id}){ group->
                    Row(Modifier.fillMaxWidth().padding(vertical=5.dp),horizontalArrangement=Arrangement.spacedBy(18.dp)){
                        repeat(columns){i->
                            val b=group.getOrNull(i)
                            Column(Modifier.weight(1f)){
                                if(b!=null){
                                    fun options(){s.selected=b;s.panel=Panel.Options}
                                    Cover(b,Modifier.fillMaxWidth().onGloballyPositioned{s.coverBounds[b.id]=it.boundsInRoot()}.press(b.title,.969f,::options){
                                        s.open(b)
                                        if(s.filter=="Bookmarks & notes")s.panel=Panel.Notes
                                    })
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                        Box(Modifier.weight(1f)){
                                            BookStatus(s,b,34,b.kind)
                                        }
                                        Tap(Res.drawable.icellipsis,"Options for "+b.title,fn=::options)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Sample only the band behind the dock. Older devices keep the solid glass tint.
        Box(Modifier.align(Alignment.BottomCenter).padding(18.dp,12.dp).widthIn(max=435.dp).fillMaxWidth()
            .shadow(9.dp,CircleShape).clip(CircleShape).border(1.dp,Color.White.copy(.53f),CircleShape)){
            if(canBlur)Box(Modifier.matchParentSize().blur(16.dp).drawBehind{
                translate((size.width-shelf.size.width)/2f,size.height-shelf.size.height-12.dp.toPx()){
                    drawLayer(shelf)
                }
            })
            BoxWithConstraints(Modifier.fillMaxWidth().background(p.glass.copy(if(canBlur).79f else .98f)).padding(5.dp)){
                val width=maxWidth/3
                val position by animateDpAsState(width*s.tab,if(s.motion)spring(.82f,470f) else snap())
                Box(Modifier.offset(x=position).width(width).height(59.dp).clip(CircleShape).background(p.accent.copy(alpha=.12f)))
                Row{
                    names.forEachIndexed{i,t->
                        val active=i==s.tab
                        val selection by animateFloatAsState(if(active)1f else 0f,if(s.motion)tween(160) else snap())
                        // Follow the animated palette directly, without a second delayed color transition.
                        val ink=lerp(p.ink,p.accent,selection)
                        Column(Modifier.width(width).height(59.dp).semantics{selected=active}.press(t){
                            s.tab=i;s.filter="";s.query=""
                        },verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                            Glyph(icons[i],22,ink)
                            Text(t,fontSize=12.sp,lineHeight=17.sp,color=ink,fontWeight=FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun BookStatus(s:State,b:Book,width:Int,placeholder:String){
    val percent by remember(s,b){derivedStateOf{s.progress(b)}}
    if(percent>0)Progress(percent,width) else Detail(placeholder,13)
}

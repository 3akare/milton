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
    BoxWithConstraints(Modifier.fillMaxSize().background(p.bg)){
        val columns=(maxWidth.value/166f).toInt().coerceIn(2,8)
        // Keep each destination's list and scroll position independent of the title.
        val library=rememberLazyListState()
        val collections=rememberLazyListState()
        val results=rememberLazyListState()
        val folder=rememberLazyListState()
        val scope=rememberCoroutineScope()
        val focus=androidx.compose.ui.platform.LocalFocusManager.current
        // Large system text already enlarges the title. Keep the longest one whole.
        val titleSize=((if(maxWidth<365.dp)30 else 37)/(androidx.compose.ui.platform.LocalDensity.current.fontScale/1.25f).coerceAtLeast(1f)).toInt()
        val tab=updateTransition(s.tab,label="Destination")
        val motion=s.motion
        val activeScroll=when(s.tab){0->library;1->if(s.filter.isEmpty())collections else folder;else->results}
        LaunchedEffect(s.filter){if(s.filter.isNotEmpty())folder.scrollToItem(0)}
        LaunchedEffect(s.query){if(s.tab==2)results.scrollToItem(0)}
        val capture=if(canBlur)Modifier.drawWithContent{
            shelf.record { this@drawWithContent.drawContent() }
            drawLayer(shelf)
        }else Modifier
        Column(Modifier.fillMaxSize().then(capture)){
            Row(Modifier.fillMaxWidth().padding(start=20.dp,end=20.dp,top=17.dp)
                .heightIn(min=68.dp),verticalAlignment=Alignment.CenterVertically){
                // A fixed leading edge and height prevent a short title from
                // recentring or resizing as the longer one leaves.
                Box(Modifier.weight(1f).heightIn(min=54.dp),contentAlignment=Alignment.CenterStart){
                    tab.AnimatedContent(transitionSpec={
                        (fadeIn(tween(if(motion)125 else 0,if(motion)65 else 0)) togetherWith
                            fadeOut(tween(if(motion)80 else 0))).using(null)
                    },contentAlignment=Alignment.CenterStart){index->
                        H(names[index],titleSize,1)
                    }
                }
                Row(Modifier.frost()){
                    Tap(Res.drawable.icsettings,"Settings"){s.panel=Panel.LibrarySettings}
                    Tap(Res.drawable.icplus,"Import a file",fn=import)
                }
            }
            tab.AnimatedContent(Modifier.fillMaxSize(),transitionSpec={
                (fadeIn(tween(if(motion)145 else 0,if(motion)48 else 0)) togetherWith
                    fadeOut(tween(if(motion)80 else 0))).using(null)
            }){destination->
                val filter=if(destination==1)s.filter else ""
                val scroll=when(destination){0->library;1->if(filter.isEmpty())collections else folder;else->results}
                LazyColumn(Modifier.fillMaxSize(),state=scroll,
                    contentPadding=PaddingValues(start=20.dp,end=20.dp,top=10.dp,bottom=(94+17*androidx.compose.ui.platform.LocalDensity.current.fontScale).dp)){
                    item("header"){
                        if(destination==0){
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
                                    // The title sits on the card's middle, however its neighbors wrap.
                                    Layout({
                                        Detail("Continue reading",13)
                                        H(current.title,23,2)
                                        Text(current.author.takeIf{it!="On this device"}.orEmpty(),fontSize=13.sp,lineHeight=17.sp,
                                            color=muted,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    },Modifier.weight(1f)){parts,limits->
                                        val (label,title,author)=parts.map{it.measure(limits.copy(minHeight=0))}
                                        val gap=5.dp.roundToPx()
                                        val room=maxOf(label.height,author.height)+gap
                                        layout(limits.maxWidth,title.height+2*room){
                                            label.place(0,room-gap-label.height)
                                            title.place(0,room)
                                            author.place(0,room+title.height+gap)
                                        }
                                    }
                                    val percent by remember(s,current){derivedStateOf{s.progress(current)}}
                                    Ring(percent)
                                }
                            }
                        }
                        if(destination==2) OutlinedTextField(s.query,{s.query=it},Modifier.fillMaxWidth(),singleLine=true,shape=CircleShape,placeholder={Text("Title, author or format")},leadingIcon={Glyph(Res.drawable.icsearch)})
                    }
                    if(destination==1&&filter==""){
                        item("collections"){
                            Line("Reading history",Res.drawable.iclist,opens=true){s.panel=Panel.History}
                            listOf("Favorites","In progress","Highlights & notes","My imports").forEachIndexed { i,t->
                                Line(t,listOf(Res.drawable.icheart,Res.drawable.icbookopen,Res.drawable.icbookmark,Res.drawable.icfiletext)[i],opens=true){s.filter=t}
                            }
                            HorizontalDivider()
                            Spacer(Modifier.height(16.dp))
                            H("My collections",23)
                            if(s.shelves.isEmpty())Detail("Hold a book cover to create a collection.")
                            s.shelves.forEach{name->Line(name,Res.drawable.icfolder,opens=true){s.filter="folder:"+name}}
                        }
                    }else{
                        item("sort"){
                            Row(Modifier.fillMaxWidth().padding(top=13.dp,bottom=6.dp).heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
                                if(filter!="") Tap(Res.drawable.icarrowleft,"Back"){s.filter=""}
                                Box(Modifier.weight(1f)){H(when(destination){0->"More books";1->filter.removePrefix("folder:");else->"Results"},if(destination==1)20 else 25)}
                                Row(Modifier.height(48.dp).press("Sort"){s.panel=Panel.Sort},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                    Glyph(Res.drawable.iclistfilter,17)
                                    Text(listOf("Recent","Title","Author")[s.sort],fontSize=14.sp)
                                }
                            }
                        }
                        val matches=s.books.filter{b->when(destination){
                            0 -> current!=b
                            1 -> when(filter){
                                "Favorites"->s.item("favorite"+b.id)=="1"
                                "In progress"->s.progress(b) in 1..99
                                "My imports"->b.cover==0
                                else->if(filter.startsWith("folder:"))s.item("shelf:"+filter.removePrefix("folder:")+":"+b.id)=="1"
                                    else s.hasMarks(b)
                            }
                            else->"${b.title} ${b.author} ${b.kind}".contains(s.query.trim(),true)
                        }}
                        val sorted=when(s.sort){1->matches.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER){it.title});2->matches.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER){it.author});else->{
                            val recent=s.history.withIndex().associate{it.value to it.index}
                            matches.sortedBy{recent[it.id]?:Int.MAX_VALUE}
                        }}
                        if(matches.isEmpty())item("empty"){
                            Detail(if(destination==1)"Books in this collection will appear here." else "No matching books")
                        }
                        items(sorted.chunked(columns),key={row->row.first().id}){ group->
                            Row(Modifier.fillMaxWidth().padding(vertical=5.dp),horizontalArrangement=Arrangement.spacedBy(18.dp)){
                                repeat(columns){i->
                                    val b=group.getOrNull(i)
                                    Column(Modifier.weight(1f)){
                                        if(b!=null){
                                            fun options(){s.selected=b;s.panel=Panel.Options}
                                            Cover(b,Modifier.fillMaxWidth().onGloballyPositioned{s.coverBounds[b.id]=it.boundsInRoot()}.press(b.title,.969f,::options){
                                                s.open(b,filter=="Highlights & notes")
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
                // Whole words or none. The title above still names the open tab.
                val scale=androidx.compose.ui.platform.LocalDensity.current.fontScale
                val labels=width.value-10f>=11*6.7f*scale
                val high=if(labels)(42+17*scale).dp else 56.dp
                val position by animateDpAsState(width*s.tab,if(s.motion)spring(.82f,470f) else snap())
                Box(Modifier.offset(x=position).width(width).height(high).clip(CircleShape).background(p.accent.copy(alpha=.12f)))
                Row{
                    names.forEachIndexed{i,t->
                        val active=i==s.tab
                        val selection by animateFloatAsState(if(active)1f else 0f,if(s.motion)tween(160) else snap())
                        // Follow the animated palette directly, without a second delayed color transition.
                        val ink=lerp(p.ink,p.accent,selection)
                        Column(Modifier.width(width).height(high).semantics{selected=active}.press(t){
                            focus.clearFocus()
                            if(i!=s.tab){
                                s.tab=i
                            }else if(i==1&&s.filter.isNotEmpty())s.filter=""
                            else scope.launch{
                                if(motion)activeScroll.animateScrollToItem(0) else activeScroll.scrollToItem(0)
                            }
                        },verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                            Glyph(icons[i],22,ink)
                            if(labels)Text(t,softWrap=false,fontSize=12.sp,lineHeight=17.sp,color=ink,fontWeight=FontWeight.Medium)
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

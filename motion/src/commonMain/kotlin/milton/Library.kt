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
import androidx.compose.ui.focus.focusRequester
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
    val names=listOf("Library","Collections","Settings")
    val icons=listOf(Res.drawable.iclibrary,Res.drawable.iclayers,Res.drawable.icsettings)
    BoxWithConstraints(Modifier.fillMaxSize().background(p.bg)){
        val columns=(maxWidth.value/166f).toInt().coerceIn(2,8)
        // Keep each destination's list and scroll position independent of the title.
        val library=rememberLazyListState()
        val collections=rememberLazyListState()
        val settings=rememberLazyListState()
        val lists=listOf(library,collections,settings)
        val scope=rememberCoroutineScope()
        val focus=androidx.compose.ui.platform.LocalFocusManager.current
        // Large system text already enlarges the title. Keep the longest one whole.
        val titleSize=((if(maxWidth<365.dp)30 else 37)/(androidx.compose.ui.platform.LocalDensity.current.fontScale/1.25f).coerceAtLeast(1f)).toInt()
        val inset=((maxWidth-660.dp)/2).coerceAtLeast(0.dp)
        val tab=updateTransition(s.tab,label="Destination")
        val motion=s.motion
        val activeScroll=lists[s.tab]
        LaunchedEffect(s.query,s.searching){library.scrollToItem(0)}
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
                        // On a wide screen Settings is a column in the middle, and its title begins where the column does.
                        Box(Modifier.padding(start=if(index==2)inset else 0.dp)){H(names[index],titleSize,1)}
                    }
                }
                if(s.tab==0)Row(Modifier.frost()){
                    Tap(Res.drawable.icsearch,"Search"){s.search(!s.searching)}
                    Tap(Res.drawable.icplus,"Add a book",fn=import)
                }
            }
            tab.AnimatedContent(Modifier.fillMaxSize(),transitionSpec={
                (fadeIn(tween(if(motion)145 else 0,if(motion)48 else 0)) togetherWith
                    fadeOut(tween(if(motion)80 else 0))).using(null)
            }){destination->
                val scroll=lists[destination]
                val searching=destination==0&&s.searching
                Column(Modifier.fillMaxSize()){
                // The field takes the place of "More books", above the covers it filters, and stays put while they scroll.
                AnimatedVisibility(searching,enter=if(motion)fadeIn(tween(170))+expandVertically(tween(230)) else EnterTransition.None,
                    exit=if(motion)fadeOut(tween(90))+shrinkVertically(tween(180)) else ExitTransition.None){SearchField(s)}
                LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=scroll,
                    contentPadding=PaddingValues(start=20.dp,end=20.dp,top=10.dp,bottom=(94+17*androidx.compose.ui.platform.LocalDensity.current.fontScale).dp)){
                    item("header"){
                        // A book that was never opened has nothing to continue.
                        val percent by remember(s,current){derivedStateOf{s.progress(current)}}
                        val invite=invitation(percent)
                        if(destination==0)AnimatedVisibility(!searching,enter=if(motion)fadeIn(tween(200))+expandVertically(tween(230)) else EnterTransition.None,
                            exit=if(motion)fadeOut(tween(110))+shrinkVertically(tween(230)) else ExitTransition.None){
                            Box(Modifier.fillMaxWidth().press(invite+" "+current.title,.982f){s.open(current)}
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
                                        Detail(invite,13)
                                        H(current.title,23,2)
                                        Text(current.writer,fontSize=13.sp,lineHeight=17.sp,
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
                                    Ring(percent)
                                }
                            }
                        }
                    }
                    if(destination==2)item("settings"){Settings(s)}
                    else if(destination==1){
                        item("collections"){
                            fun show(list:String){s.filter=list;s.panel=Panel.Shelf}
                            // A big library has many pages to ask, so it is counted one book at a time.
                            val noted by produceState(0,s.panel){value=s.books.toList().count{yield();s.hasMarks(it)}}
                            Line("Favorites",Res.drawable.icheart,count=s.books.count{s.item("favorite"+it.id)=="1"}){show("Favorites")}
                            Line("Highlights & notes",Res.drawable.icnotebookpen,count=noted){show("Highlights & notes")}
                            Row(Modifier.fillMaxWidth().padding(top=18.dp),verticalAlignment=Alignment.CenterVertically){
                                Box(Modifier.weight(1f)){H("My collections",25)}
                                // Its cross ends where the numbers below it do.
                                Box(Modifier.offset(x=13.dp)){Tap(Res.drawable.icplus,"New collection"){s.naming=if(s.naming==null)"" else null}}
                            }
                            s.naming?.let{name->
                                val box=remember{androidx.compose.ui.focus.FocusRequester()}
                                LaunchedEffect(Unit){runCatching{box.requestFocus()}}
                                fun done(){s.newShelf(name);s.naming=null}
                                Field(name,{s.naming=it.take(40)},"Name",Modifier.padding(vertical=4.dp).focusRequester(box),Res.drawable.icfolder,done=::done){
                                    if(name.isNotBlank())Tap(Res.drawable.iccheck,"Create collection",fn=::done)
                                }
                            }
                            if(s.shelves.isEmpty()&&s.naming==null)Text("No collections yet",Modifier.padding(vertical=8.dp),fontSize=14.sp,lineHeight=20.sp,color=muted)
                            s.shelves.forEach{name->Line(name,Res.drawable.icfolder,count=s.books.count{s.item("shelf:$name:"+it.id)=="1"}){show("folder:"+name)}}
                        }
                    }else{
                        item("sort"){
                            Row(Modifier.fillMaxWidth().padding(top=13.dp,bottom=6.dp).heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
                                Box(Modifier.weight(1f)){H(if(!searching)"More books" else if(s.query.isBlank())"All books" else "Results",25)}
                                Row(Modifier.height(48.dp).press("Sort"){s.panel=Panel.Sort},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                    Glyph(Res.drawable.iclistfilter,17)
                                    Text(listOf("Recent","Title","Author")[s.sort],fontSize=14.sp)
                                }
                            }
                        }
                        val words=s.query.trim().split(' ').filter{it.isNotEmpty()}
                        val matches=s.books.filter{b->if(searching)"${b.title} ${b.author} ${b.kind}".let{t->words.all{t.contains(it,true)}} else current!=b}
                        val sorted=when(s.sort){1->matches.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER){it.title});2->matches.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER){it.author});else->{
                            val recent=s.history.withIndex().associate{it.value to it.index}
                            matches.sortedBy{recent[it.id]?:Int.MAX_VALUE}
                        }}
                        if(matches.isEmpty())item("empty"){
                            Detail(if(searching)"No matches" else "No other books yet")
                        }
                        items(sorted.chunked(columns),key={row->row.first().id}){ group->
                            Row(Modifier.fillMaxWidth().padding(vertical=5.dp),horizontalArrangement=Arrangement.spacedBy(18.dp)){
                                repeat(columns){i->
                                    val b=group.getOrNull(i)
                                    Column(Modifier.weight(1f)){
                                        if(b!=null){
                                            fun options(){focus.clearFocus();s.selected=b;s.within="";s.panel=Panel.Options}
                                            Cover(b,Modifier.fillMaxWidth().onGloballyPositioned{s.coverBounds[b.id]=it.boundsInRoot()}.press(b.title,.969f,::options){
                                                focus.clearFocus()
                                                s.open(b)
                                            })
                                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                                // The first page of a paper is too small here to say which one it is.
                                                Column(Modifier.weight(1f).clearAndSetSemantics{}){
                                                    Text(b.title,fontSize=14.sp,lineHeight=19.sp,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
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
        }
        // An open keyboard leaves little room. The dock would cover the very books being looked for.
        val keyboard=WindowInsets.ime
        val density=androidx.compose.ui.platform.LocalDensity.current
        val typing by remember(keyboard,density){derivedStateOf{keyboard.getBottom(density)>0}}
        AnimatedVisibility(!typing,Modifier.align(Alignment.BottomCenter),enter=fadeIn(tween(if(motion)160 else 0)),exit=ExitTransition.None){
        // Sample only the band behind the dock. Older devices keep the solid glass tint.
        Box(Modifier.padding(18.dp,12.dp).widthIn(max=340.dp).fillMaxWidth()
            .shadow(9.dp,CircleShape).clip(CircleShape).background(p.bg).border(1.dp,Color.White.copy(.53f),CircleShape)){
            if(canBlur)Box(Modifier.matchParentSize().blur(16.dp).drawBehind{
                translate((size.width-shelf.size.width)/2f,size.height-shelf.size.height-12.dp.toPx()){
                    drawLayer(shelf)
                }
            })
            BoxWithConstraints(Modifier.fillMaxWidth().background(p.glass.copy(if(canBlur).79f else .98f)).padding(5.dp)){
                val width=maxWidth/names.size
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
                            if(s.searching)s.search(false)
                            s.naming=null
                            if(i!=s.tab)s.tab=i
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
}

@Composable private fun SearchField(s:State){
    val focus=remember{androidx.compose.ui.focus.FocusRequester()}
    LaunchedEffect(Unit){runCatching{focus.requestFocus()}}
    Field(s.query,{s.query=it},"Title or author",Modifier.padding(horizontal=20.dp,vertical=4.dp).focusRequester(focus),Res.drawable.icsearch,CircleShape){
        Tap(Res.drawable.icx,"Close search"){s.search(false)}
    }
}
@Composable private fun BookStatus(s:State,b:Book,width:Int,placeholder:String){
    val percent by remember(s,b){derivedStateOf{s.progress(b)}}
    if(percent>0)Progress(percent,width) else Detail(placeholder,13)
}

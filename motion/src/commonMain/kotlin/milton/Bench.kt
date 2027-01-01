package milton

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.*
import milton.assets.*

/* The library, menus and panels on a computer. A phone has Library.kt and Sheets.kt. The design is
 * concepts/Milton-Desktop-hybrid.png: places on the left, books on the right, and no dock. */

/** A mouse and a keyboard: smaller targets, names on hover, menus where the pointer is. */
internal val desk=staticCompositionLocalOf{false}
/** Room at the top that the window's own buttons lie over, on a Mac. */
internal val titleBar=staticCompositionLocalOf{0.dp}
/** The same over an open book, whose own bar may sit closer. */
internal val bookTop @Composable get()=(titleBar.current-9.dp).coerceAtLeast(0.dp)
/** A scroll bar for a grid. Only the computer's own code has one. */
internal val scrollBar=staticCompositionLocalOf<@Composable BoxScope.(LazyGridState)->Unit>{{}}
/** Whether the last thing used was the keyboard. Only then does a button show that it has the focus. */
internal val byKey=mutableStateOf(false)

/** What is open at the pointer or under a button: a book's menu, a collection's, or the sort orders. */
internal class Menu(val at:Offset,val book:Book?=null,val shelf:String="",val sort:Boolean=false,val sleep:Boolean=false)

/** A soft background under the pointer. */
@Composable internal fun Modifier.hover(radius:Int=8):Modifier {
    if(!desk.current)return this
    val events=remember{MutableInteractionSource()}
    val on by events.collectIsHoveredAsState()
    val shade=colors.current.ink.copy(if(on).065f else 0f)
    return hoverable(events).background(shade,RoundedCornerShape(radius.dp))
}
/** The right mouse button, with its place in the window. */
internal fun Modifier.rightClick(key:Any?,open:(Offset)->Unit):Modifier=composed{
    val act by rememberUpdatedState(open)
    val here=remember{arrayOfNulls<LayoutCoordinates>(1)}
    onGloballyPositioned{here[0]=it}.pointerInput(key){
        awaitPointerEventScope{
            while(true){
                val e=awaitPointerEvent(PointerEventPass.Initial)
                if(e.type==PointerEventType.Press&&e.buttons.isSecondaryPressed){
                    e.changes.forEach{it.consume()}
                    here[0]?.takeIf{it.isAttached}?.let{act(it.localToRoot(e.changes.first().position))}
                }
            }
        }
    }
}
/** Keeps where a button is, so what it opens can hang from it. */
internal fun Modifier.place(keep:(Rect)->Unit)=onGloballyPositioned{keep(it.boundsInRoot())}

/** Enter finishes a one-line field. */
private fun Modifier.onEnter(fn:()->Unit)=onPreviewKeyEvent{
    val enter=it.key==Key.Enter||it.key==Key.NumPadEnter
    if(enter&&it.type==KeyEventType.KeyDown)fn()
    enter
}

@Composable internal fun side(p:Palette)=if(p.bg.luminance()>.5f)lerp(p.bg,p.field,.8f) else lerp(p.bg,p.field,.42f)

@Composable internal fun Bench(s:State,shelfBook:String,add:()->Unit){
    val p=colors.current
    val focus=LocalFocusManager.current
    LaunchedEffect(Unit){
        s.moves.collect{m->
            if(s.reader!=null)return@collect
            byKey.value=true
            focus.moveFocus(when(m){Move.Next->FocusDirection.Right;Move.Previous->FocusDirection.Left;Move.Up->FocusDirection.Up;else->FocusDirection.Down})
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(p.bg)){
        // A narrow window gives up the sidebar before it shrinks the covers.
        val wide=maxWidth>=800.dp
        LaunchedEffect(wide){if(wide)s.rail=false}
        Row(Modifier.fillMaxSize()){
            if(wide)Sidebar(s,if(titleBar.current>0.dp)Modifier else Modifier.padding(start=10.dp,top=10.dp,bottom=10.dp))
            Shelves(s,shelfBook,add,!wide,Modifier.weight(1f).fillMaxHeight())
        }
        val ms=if(s.motion)1 else 0
        AnimatedVisibility(s.rail,enter=fadeIn(tween(ms*120)),exit=fadeOut(tween(ms*120))){
            Box(Modifier.fillMaxSize().background(Color.Black.copy(.18f)).pointerInput(Unit){detectTapGestures{s.rail=false}})
        }
        AnimatedVisibility(s.rail,enter=slideInHorizontally(tween(ms*210)){-it},exit=slideOutHorizontally(tween(ms*160)){-it}){
            Sidebar(s,if(titleBar.current>0.dp)Modifier.shadow(18.dp) else Modifier.padding(10.dp).shadow(18.dp,RoundedCornerShape(16.dp)))
        }
    }
}

@Composable private fun Sidebar(s:State,mod:Modifier){
    val p=colors.current
    // On a Mac the window's own buttons lie on the sidebar, so it fills that side of the window.
    val flush=titleBar.current>0.dp
    val shape=RoundedCornerShape(if(flush)0.dp else 16.dp)
    Column(mod.width(228.dp).fillMaxHeight().clip(shape).background(side(p)).border(1.dp,p.ink.copy(.055f),shape).padding(horizontal=10.dp)){
        Spacer(Modifier.height(titleBar.current))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())){
            Box(Modifier.padding(start=12.dp,top=if(flush)12.dp else 18.dp,bottom=18.dp)){H("Milton",29,1)}
            Place(s,"Library",Res.drawable.iclibrary,"",s.books.size)
            Place(s,"Reading",Res.drawable.icbookopen,"Reading")
            Place(s,"Favorites",Res.drawable.icheart,"Favorites")
            Place(s,"Finished",Res.drawable.iccirclecheck,"Finished")
            Place(s,"Highlights & notes",Res.drawable.icnotebookpen,"Highlights & notes")
            Row(Modifier.fillMaxWidth().padding(start=12.dp,top=20.dp,bottom=2.dp),verticalAlignment=Alignment.CenterVertically){
                Text("Collections",Modifier.weight(1f),fontSize=12.5.sp,color=muted,fontWeight=FontWeight.SemiBold)
                Tap(Res.drawable.icplus,"New collection"){s.naming=""}
            }
            s.shelves.forEach{name->
                if(s.naming==name)NameField(s,name) else Place(s,name,Res.drawable.icfolder,"folder:$name",
                    menu={s.menu=Menu(it,shelf=name)})
            }
            if(s.naming=="")NameField(s,"")
        }
        Box(Modifier.padding(vertical=10.dp)){Place(s,"Settings",Res.drawable.icsettings,null)}
    }
}
/** One row of the sidebar. [filter] is null for Settings. */
@Composable private fun Place(s:State,label:String,icon:DrawableResource,filter:String?,count:Int=0,menu:((Offset)->Unit)?=null){
    val p=colors.current
    val here=if(filter==null)s.settings else !s.settings&&(if(s.query.isNotBlank())"" else s.filter)==filter
    val fill=if(p.bg.luminance()>.5f)Color.White else Color.White.copy(.1f)
    Row(Modifier.fillMaxWidth().padding(vertical=1.dp).height(36.dp).semantics{selected=here}
        .then(if(menu!=null)Modifier.rightClick(label,menu) else Modifier)
        .press(label,1f){
            s.search(false)
            if(filter==null)s.tab=2 else{s.tab=0;s.filter=filter}
            s.rail=false
        }.clip(RoundedCornerShape(9.dp)).background(if(here)fill else fill.copy(0f)).then(if(here)Modifier else Modifier.hover(9)).padding(horizontal=12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Glyph(icon,18,if(here)p.accent else p.ink.copy(.82f))
        Text(label,Modifier.weight(1f),fontSize=14.5.sp,maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=if(here)FontWeight.SemiBold else FontWeight.Medium)
        if(count>0)Text("$count",fontSize=12.5.sp,color=muted)
    }
}
/** Names a new collection, or renames [old], in place. */
@Composable private fun NameField(s:State,old:String){
    val p=colors.current
    val focus=remember{FocusRequester()}
    var text by remember{mutableStateOf(TextFieldValue(old,TextRange(0,old.length)))}
    var had by remember{mutableStateOf(false)}
    fun done(){
        if(s.naming!=old)return
        s.naming=null
        val name=text.text.trim()
        if(name.isEmpty())return
        if(old.isEmpty())s.filter="folder:"+s.newShelf(name)
        else s.renameShelf(old,name).let{if(s.filter=="folder:$old")s.filter="folder:$it"}
        s.tab=0
    }
    LaunchedEffect(Unit){focus.requestFocus()}
    Row(Modifier.fillMaxWidth().padding(vertical=1.dp).height(36.dp).border(1.5.dp,p.accent,RoundedCornerShape(9.dp)).padding(horizontal=12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Glyph(Res.drawable.icfolder,18)
        BasicTextField(text,{text=it.copy(it.text.take(40))},Modifier.weight(1f).focusRequester(focus).semantics{contentDescription="Collection name"}
            .onFocusChanged{if(it.isFocused)had=true else if(had)done()}.onEnter(::done),
            singleLine=true,textStyle=LocalTextStyle.current.copy(color=p.ink,fontSize=14.5.sp),cursorBrush=SolidColor(p.accent))
    }
}

/** The right side: one place's books, or the settings. */
@Composable private fun Shelves(s:State,shelfBook:String,add:()->Unit,narrow:Boolean,mod:Modifier){
    val p=colors.current
    val finding=s.query.isNotBlank()
    val place=if(finding)"" else s.filter
    val margin=if(narrow)22.dp else 32.dp
    Column(mod.padding(top=titleBar.current)){
        Row(Modifier.fillMaxWidth().padding(start=if(narrow)14.dp else margin,end=margin-4.dp,top=if(titleBar.current>0.dp)2.dp else 18.dp).height(56.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(narrow)Tap(Res.drawable.icsidebar,"Show places"){s.rail=true}
            Box(Modifier.weight(1f)){H(if(s.settings)"Settings" else place.removePrefix("folder:").ifEmpty{"Library"},if(narrow)28 else 36,1)}
            if(!s.settings){
                SearchBox(s,Modifier.width(if(narrow)170.dp else 224.dp))
                Tap(Res.drawable.icplus,"Add books",fn=add)
            }
        }
        if(s.settings){
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start=margin,end=margin,bottom=40.dp)){Box(Modifier.widthIn(max=600.dp)){Settings(s)}}
            return@Column
        }
        BoxWithConstraints(Modifier.fillMaxSize()){
            val gap=if(narrow)20.dp else 28.dp
            val columns=if(s.rows)1 else ((maxWidth-margin*2+gap)/(148.dp+gap)).toInt().coerceIn(2,9)
            val grid=rememberLazyGridState()
            LaunchedEffect(place,s.query){grid.scrollToItem(0)}
            val current=s.books.firstOrNull{it.id==shelfBook}?:s.books.first()
            val words=s.query.trim().split(' ').filter{it.isNotEmpty()}
            val home=place.isEmpty()&&!finding
            val matches=s.books.filter{b->when{
                finding->"${b.title} ${b.author} ${b.kind}".let{t->words.all{t.contains(it,true)}}
                home->b!=current
                else->s.listed(b)
            }}
            val recent=s.history.withIndex().associate{it.value to it.index}
            val sorted=when(s.sort){
                1->matches.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER){it.title})
                2->matches.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER){it.author})
                else->matches.sortedBy{recent[it.id]?:Int.MAX_VALUE}
            }
            LazyVerticalGrid(GridCells.Fixed(columns),Modifier.fillMaxSize(),grid,PaddingValues(start=margin,end=margin,top=10.dp,bottom=36.dp),
                horizontalArrangement=Arrangement.spacedBy(gap),verticalArrangement=Arrangement.spacedBy(if(s.rows)0.dp else 16.dp)){
                if(home)item("resume",{GridItemSpan(maxLineSpan)}){Resume(s,current)}
                item("sort",{GridItemSpan(maxLineSpan)}){
                    Row(Modifier.fillMaxWidth().padding(top=if(home&&s.rows)24.dp else if(home)8.dp else 0.dp,bottom=if(s.rows)8.dp else 0.dp).height(40.dp),verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.weight(1f)){
                            if(home)H("More books",25,1)
                            else Text(if(sorted.isEmpty())"" else "${sorted.size} ${if(sorted.size==1)"book" else "books"}",fontSize=13.5.sp,color=muted)
                        }
                        if(sorted.isNotEmpty()){
                            var at by remember{mutableStateOf(Rect.Zero)}
                            Row(Modifier.height(34.dp).place{at=it}.press("Sort",1f){s.menu=Menu(at.bottomLeft,sort=true)}.hover().padding(horizontal=10.dp),
                                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                Text(orders[s.sort],fontSize=14.sp,fontWeight=FontWeight.Medium)
                                Glyph(Res.drawable.icchevrondown,15)
                            }
                            Tap(if(s.rows)Res.drawable.icgrid2x2 else Res.drawable.iclist,if(s.rows)"Show covers" else "Show a list"){s.rows=!s.rows;s.save("rows",s.rows.toString())}
                        }
                    }
                }
                if(sorted.isEmpty())item("empty",{GridItemSpan(maxLineSpan)}){
                    Text(when{
                        finding->"No matching books"
                        home->"Books you add will appear here. You can also drag them in."
                        place=="Reading"->"Books you have started appear here."
                        place=="Finished"->"Books you have read to the end appear here."
                        place=="Favorites"->"Right-click a book, then Add to favorites."
                        place=="Highlights & notes"->"Select words in a book to highlight them or add a note."
                        else->"Right-click a book, then Add to collection."
                    },fontSize=14.5.sp,color=muted)
                }
                items(sorted,{it.id}){b->
                    val open={s.open(b,place=="Highlights & notes")}
                    val menu={at:Offset->s.menu=Menu(at,b,place.takeIf{it.startsWith("folder:")}?.removePrefix("folder:").orEmpty())}
                    if(s.rows)BookRow(s,b,open,menu) else BookCell(s,b,open,menu)
                }
            }
            scrollBar.current(this,grid)
        }
    }
}
private val orders=listOf("Recent","Title","Author")

/** The author, unless Milton does not know one. */
private val Book.by get()=author.takeIf{it.isNotBlank()&&it!="On this device"}.orEmpty()

/** Where they stopped last time. */
@Composable private fun Resume(s:State,b:Book){
    val p=colors.current
    val light=p.bg.luminance()>.5f
    val wash=if(s.theme==0)when(b.cover){1->Color(0xFFE4E8F2);2->Color(0xFFE2EBD9);3->Color(0xFFF9DFCE);5->Color(0xFFDBE9E6);6->Color(0xFFF7E4DA);else->Color(0xFFDFECF7)} else p.field
    val shape=RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().press((if(s.progress(b)>0)"Continue reading " else "Start reading ")+b.title,.994f){s.open(b)}.clip(shape).background(wash).border(1.dp,p.ink.copy(.05f),shape)){
        // A drawn cover makes a fine backdrop. A page of print, enlarged, does not.
        if(b.cover!=0||b.kind in listOf("EPUB","CBZ","CBR"))artwork(b)?.let{
            Image(it,null,Modifier.matchParentSize(),alignment=BiasAlignment(0f,.48f),contentScale=ContentScale.Crop,alpha=if(light).5f else .34f)
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to wash,.44f to wash,.85f to wash.copy(.1f),1f to wash.copy(0f))))
        }
        Row(Modifier.fillMaxWidth().padding(22.dp,16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(20.dp)){
            Cover(b,Modifier.width(74.dp).onGloballyPositioned{s.coverBounds[b.id]=it.boundsInRoot()})
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
                val percent by remember(s,b){derivedStateOf{s.progress(b)}}
                Text(if(percent>0)"Continue reading" else "Start reading",fontSize=13.sp,color=muted,fontWeight=FontWeight.Medium)
                H(b.title,28,1)
                if(percent>0)Progress(percent,160) else Detail(b.by,13)
            }
            Row(Modifier.height(40.dp).clip(CircleShape).background(if(light)Color.White else Color.White.copy(.14f)).hover(20).padding(horizontal=18.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                Glyph(Res.drawable.icbookopen,18)
                Text(if(s.progress(b)>0)"Resume" else "Read",fontSize=14.sp,fontWeight=FontWeight.SemiBold)
            }
        }
    }
}
@Composable private fun Status(s:State,b:Book){
    val percent by remember(s,b){derivedStateOf{s.progress(b)}}
    if(percent>=100)Detail("Finished",12) else if(percent>0)Progress(percent,42) else Detail(b.kind,12)
}
@Composable private fun More(b:Book,menu:(Offset)->Unit){
    var at by remember{mutableStateOf(Rect.Zero)}
    Box(Modifier.offset(x=8.dp).place{at=it}){Tap(Res.drawable.icellipsis,"Options for "+b.title){menu(at.bottomLeft)}}
}
@Composable private fun BookCell(s:State,b:Book,open:()->Unit,menu:(Offset)->Unit){
    Column(Modifier.rightClick(b.id,menu)){
        Cover(b,Modifier.fillMaxWidth().onGloballyPositioned{s.coverBounds[b.id]=it.boundsInRoot()}.press(b.title,.98f,action=open))
        Row(Modifier.fillMaxWidth().padding(top=6.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(b.title,fontSize=13.5.sp,lineHeight=18.sp,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
                Box(Modifier.height(18.dp),contentAlignment=Alignment.CenterStart){Status(s,b)}
            }
            More(b,menu)
        }
    }
}
@Composable private fun BookRow(s:State,b:Book,open:()->Unit,menu:(Offset)->Unit){
    Row(Modifier.rightClick(b.id,menu).fillMaxWidth().press(b.title,1f,action=open).hover(10).padding(8.dp,7.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
        Cover(b,Modifier.width(34.dp).onGloballyPositioned{s.coverBounds[b.id]=it.boundsInRoot()})
        Column(Modifier.weight(1f)){
            Text(b.title,fontSize=14.5.sp,lineHeight=20.sp,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
            if(b.by.isNotEmpty())Text(b.by,fontSize=13.sp,lineHeight=18.sp,color=muted,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        Box(Modifier.width(96.dp)){Status(s,b)}
        More(b,menu)
    }
}

@Composable private fun SearchBox(s:State,mod:Modifier){
    val p=colors.current
    val focus=remember{FocusRequester()}
    val manager=LocalFocusManager.current
    var inside by remember{mutableStateOf(false)}
    LaunchedEffect(s.searching){if(s.searching){if(!inside)focus.requestFocus()} else if(inside)manager.clearFocus()}
    val edge=if(inside)p.accent.copy(.75f) else p.ink.copy(.09f)
    Row(mod.height(36.dp).clip(CircleShape).background(side(p)).border(if(inside)1.5.dp else 1.dp,edge,CircleShape).padding(start=12.dp,end=if(s.query.isEmpty())8.dp else 2.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Glyph(Res.drawable.icsearch,16,muted)
        Box(Modifier.weight(1f),contentAlignment=Alignment.CenterStart){
            if(s.query.isEmpty())Text("Search library",fontSize=14.sp,color=muted,maxLines=1)
            // The key that brings the reader here types itself as well.
            BasicTextField(s.query,{if(it!="/"||s.query.isNotEmpty()){s.query=it;if(it.isNotBlank())s.tab=0}},Modifier.fillMaxWidth().focusRequester(focus).semantics{contentDescription="Search library"}
                .onFocusChanged{inside=it.isFocused;if(it.isFocused)s.searching=true else if(s.query.isBlank())s.searching=false},
                singleLine=true,textStyle=LocalTextStyle.current.copy(color=p.ink,fontSize=14.sp),cursorBrush=SolidColor(p.accent))
        }
        if(s.query.isNotEmpty())Box(Modifier.size(32.dp).press("Clear search"){s.search(false)},contentAlignment=Alignment.Center){Glyph(Res.drawable.icx,14,muted)}
        else if(!inside)Box(Modifier.size(20.dp).border(1.dp,p.ink.copy(.14f),RoundedCornerShape(5.dp)),contentAlignment=Alignment.Center){Text("/",fontSize=11.sp,lineHeight=13.sp,color=muted)}
    }
}

/** A card that hangs from a button or the pointer, kept inside the window. */
@Composable internal fun Modifier.card(radius:Int=12):Modifier {
    val p=colors.current
    val shape=RoundedCornerShape(radius.dp)
    return shadow(22.dp,shape,ambientColor=Color(0x55101820),spotColor=Color(0x55101820)).clip(shape)
        .background(p.glass.copy(1f)).border(1.dp,p.ink.copy(.1f),shape).pointerInput(Unit){awaitPointerEventScope{while(true)awaitPointerEvent().changes.forEach{if(it.pressed)it.consume()}}}
}
@Composable private fun Hang(from:Rect,width:Dp,above:Boolean=false,content:@Composable ()->Unit){
    Layout({Box(Modifier.width(width)){content()}},Modifier.fillMaxSize()){parts,limits->
        val edge=10.dp.roundToPx()
        val item=parts.first().measure(Constraints(maxWidth=limits.maxWidth-2*edge,maxHeight=(limits.maxHeight-2*edge).coerceAtLeast(0)))
        layout(limits.maxWidth,limits.maxHeight){
            val x=from.left.toInt().coerceIn(edge,maxOf(edge,limits.maxWidth-edge-item.width))
            val y=(if(above)from.top.toInt()-item.height-edge else from.bottom.toInt()+4.dp.roundToPx()).coerceIn(edge,maxOf(edge,limits.maxHeight-edge-item.height))
            item.place(x,y)
        }
    }
}
/** One line of a menu. */
@Composable private fun Pick(label:String,icon:DrawableResource?=null,checked:Boolean?=null,fn:()->Unit){
    Row(Modifier.fillMaxWidth().height(32.dp).press(label,1f,action=fn).hover(7).padding(horizontal=10.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        if(checked!=null)Box(Modifier.size(15.dp)){if(checked)Glyph(Res.drawable.iccheck,15)}
        if(icon!=null)Glyph(icon,16)
        Text(label,Modifier.weight(1f),fontSize=14.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
@Composable private fun Divide()=HorizontalDivider(Modifier.padding(10.dp,5.dp),color=colors.current.ink.copy(.09f))

/** Menus, pop-overs and questions. They take the place of the phone's sheets. */
@Composable internal fun Overlays(s:State){
    val ms=if(s.motion)1 else 0
    val menu=s.menu
    val panel=s.panel
    val held=remember{mutableStateOf<Panel?>(null)}
    if(panel!=null)SideEffect{held.value=panel}
    val asks=(panel?:held.value) in listOf(Panel.Remove,Panel.Unshelve,Panel.Note,Panel.Link)
    // A press anywhere else closes what is open, and does nothing more.
    if(menu!=null||panel!=null&&!asks)Box(Modifier.fillMaxSize().pointerInput(Unit){
        awaitPointerEventScope{while(true){val e=awaitPointerEvent();if(e.type==PointerEventType.Press){e.changes.forEach{it.consume()};s.menu=null;s.panel=null}}}
    })
    AnimatedVisibility(panel!=null&&asks,enter=fadeIn(tween(ms*130)),exit=fadeOut(tween(ms*110))){
        Box(Modifier.fillMaxSize().background(Color.Black.copy(.22f)).pointerInput(Unit){detectTapGestures{s.panel=null}})
    }
    AnimatedVisibility(panel!=null,enter=fadeIn(tween(ms*110))+scaleIn(tween(ms*140),.985f),exit=fadeOut(tween(ms*90))){
        val shown=panel?:held.value?:return@AnimatedVisibility
        if(shown in listOf(Panel.Remove,Panel.Unshelve,Panel.Note,Panel.Link))Box(Modifier.fillMaxSize().padding(20.dp),contentAlignment=Alignment.Center){Ask(s,shown)}
        else BoxWithConstraints(Modifier.fillMaxSize()){
            val tall=maxHeight*.76f
            val from=s.anchors[shown]?:Rect(constraints.maxWidth.toFloat(),60f,constraints.maxWidth.toFloat(),60f)
            Hang(from,if(shown==Panel.Appearance)340.dp else 400.dp){
                Column(Modifier.card(16).heightIn(max=tall).padding(horizontal=18.dp)){
                    Box(Modifier.padding(top=14.dp,bottom=6.dp)){H(sheetTitle(s,shown,s.reader),20,1)}
                    key(shown){Column(Modifier.weight(1f,false).verticalScroll(rememberScrollState()).padding(bottom=14.dp)){SheetBody(s,shown,s.reader)}}
                }
            }
        }
    }
    if(menu!=null)Hang(Rect(menu.at,menu.at),if(menu.sort)150.dp else 230.dp,menu.sleep){
        Column(Modifier.card().padding(5.dp).heightIn(max=420.dp).verticalScroll(rememberScrollState())){MenuBody(s,menu)}
    }
}
@Composable private fun MenuBody(s:State,menu:Menu){
    fun act(fn:()->Unit):()->Unit={s.menu=null;fn()}
    val b=menu.book
    if(menu.sort)orders.forEachIndexed{i,t->Pick(t,checked=s.sort==i,fn=act{s.sort=i})}
    else if(menu.sleep)s.talk?.let{talk->
        listOf("Off","15 minutes","30 minutes","1 hour",if(talk.paged)"End of this page" else "End of this chapter").forEachIndexed{i,t->Pick(t,checked=talk.nap==i,fn=act{talk.sleep(i)})}
    }else if(b==null){
        Pick("Rename",Res.drawable.icpencil,fn=act{s.naming=menu.shelf})
        Pick("Delete collection",Res.drawable.ictrash2,fn=act{s.doomed=menu.shelf;s.panel=Panel.Unshelve})
    }else{
        var filing by remember(menu){mutableStateOf(false)}
        if(!filing){
            Pick(if(s.progress(b)>0)"Resume" else "Open",Res.drawable.icbookopen,fn=act{s.open(b)})
            Divide()
            val key="favorite"+b.id
            val on=s.item(key)=="1"
            Pick(if(on)"Remove from favorites" else "Add to favorites",if(on)Res.drawable.icheartfilled else Res.drawable.icheart,fn=act{s.toggle(key)})
            Pick("Add to collection…",Res.drawable.icfolder){filing=true}
            if(menu.shelf.isNotEmpty())Pick("Remove from “${menu.shelf}”",Res.drawable.icminus,fn=act{s.put("shelf:${menu.shelf}:"+b.id,"")})
            Pick("Highlights & notes",Res.drawable.icnotebookpen,fn=act{s.open(b,true)})
            if(b.cover==0){
                Divide()
                Pick("Remove from Milton",Res.drawable.ictrash2,fn=act{s.selected=b;s.panel=Panel.Remove})
            }
        }else{
            s.shelves.forEach{name->val key="shelf:$name:"+b.id;Pick(name,checked=s.item(key)=="1"){s.toggle(key)}}
            if(s.shelves.isNotEmpty())Divide()
            val p=colors.current
            var name by remember{mutableStateOf("")}
            Row(Modifier.fillMaxWidth().height(34.dp).padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Glyph(Res.drawable.icplus,15)
                Box(Modifier.weight(1f)){
                    if(name.isEmpty())Text("New collection",fontSize=14.sp,color=muted)
                    BasicTextField(name,{name=it.take(40)},Modifier.fillMaxWidth().typeAtOnce(s).semantics{contentDescription="New collection"}.onEnter{if(name.isNotBlank()){s.addShelf(name,b);s.menu=null}},singleLine=true,
                        textStyle=LocalTextStyle.current.copy(color=p.ink,fontSize=14.sp),cursorBrush=SolidColor(p.accent))
                }
            }
        }
    }
}
@Composable private fun Answer(label:String,strong:Boolean,fn:()->Unit){
    val p=colors.current
    Box(Modifier.height(36.dp).press(label,.98f,action=fn).clip(RoundedCornerShape(9.dp)).background(if(strong)p.accent else p.ink.copy(.07f)).hover(9).padding(horizontal=18.dp),contentAlignment=Alignment.Center){
        Text(label,fontSize=14.sp,fontWeight=FontWeight.SemiBold,color=if(strong)p.bg else p.ink)
    }
}
/** A question or a note, in the middle of the window. */
@Composable private fun Ask(s:State,panel:Panel){
    val b=if(panel==Panel.Remove)s.selected else s.reader
    Column(Modifier.widthIn(max=if(panel==Panel.Note)460.dp else 400.dp).card(18).padding(22.dp,18.dp)){
        H(when(panel){Panel.Remove->"Remove “${b?.title}”?";Panel.Unshelve->"Delete “${s.doomed}”?";else->sheetTitle(s,panel,b)},21,2)
        Spacer(Modifier.height(10.dp))
        when(panel){
            Panel.Remove,Panel.Unshelve->{
                Text(if(panel==Panel.Remove)"Its notes and highlights go too. The original file stays where it is." else "Its books stay in Milton.",fontSize=14.5.sp,lineHeight=21.sp,color=muted)
                Row(Modifier.fillMaxWidth().padding(top=20.dp),Arrangement.spacedBy(10.dp,Alignment.End)){
                    Answer("Cancel",false){s.panel=null}
                    Answer(if(panel==Panel.Remove)"Remove" else "Delete",true){
                        s.panel=null
                        if(panel==Panel.Remove)b?.let(s.removeBook) else{s.dropShelf(s.doomed);if(s.filter=="folder:"+s.doomed)s.filter=""}
                    }
                }
            }
            else->Column(Modifier.verticalScroll(rememberScrollState())){SheetBody(s,panel,b)}
        }
    }
}

/** The bar over an open book: the way back, the book's own parts, its title, and the tools. */
@Composable internal fun DeskBar(back:String,leave:()->Unit,title:String,left:@Composable RowScope.()->Unit={},right:@Composable RowScope.()->Unit){
    val p=colors.current
    Column(Modifier.fillMaxWidth().background(p.bg)){
        Box(Modifier.fillMaxWidth().height(51.dp).padding(horizontal=12.dp)){
            Row(Modifier.align(Alignment.CenterStart),verticalAlignment=Alignment.CenterVertically){
                Row(Modifier.height(34.dp).press(back,.98f,action=leave).hover().padding(start=5.dp,end=11.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                    Glyph(Res.drawable.icchevronleft,19)
                    Text(back,fontSize=14.5.sp,fontWeight=FontWeight.Medium)
                }
                Spacer(Modifier.width(6.dp))
                left()
            }
            Text(title,Modifier.align(Alignment.Center).fillMaxWidth(.4f),fontSize=14.5.sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center,maxLines=1,overflow=TextOverflow.Ellipsis)
            Row(Modifier.align(Alignment.CenterEnd),verticalAlignment=Alignment.CenterVertically,content=right)
        }
        HorizontalDivider(color=p.ink.copy(.08f))
    }
}
/** A button whose pop-over hangs from it. */
@Composable internal fun Opens(s:State,panel:Panel,icon:DrawableResource?,label:String){
    Box(Modifier.onGloballyPositioned{s.anchors[panel]=it.boundsInRoot()}){
        if(icon!=null)Tap(icon,label){s.panel=panel}
        else Box(Modifier.size(34.dp).press(label){s.panel=panel}.hover(),contentAlignment=Alignment.Center){H("Aa",18,1)}
    }
}
/** Places the actions for selected words just below the pointer that selected them. */
@Composable internal fun NearPointer(s:State,content:@Composable ()->Unit){
    var at by remember{mutableStateOf<Offset?>(null)}
    // Wait for the mouse button, then stay put, so that the actions are still there to be pressed.
    LaunchedEffect(s.selection,s.grab,s.held){at=null;snapshotFlow{s.pressed}.first{!it};at=s.pointer}
    val spot=at?:return
    val above=bookTop
    Layout(content,Modifier.fillMaxSize()){parts,limits->
        val item=parts.firstOrNull()?.measure(Constraints(maxWidth=limits.maxWidth))
        val edge=10.dp.roundToPx()
        layout(limits.maxWidth,limits.maxHeight){
            item?.place((spot.x.toInt()-item.width/2).coerceIn(edge,maxOf(edge,limits.maxWidth-edge-item.width)),
                (spot.y.toInt()-above.roundToPx()+22.dp.roundToPx()).let{if(it+item.height>limits.maxHeight-60.dp.roundToPx())it-item.height-58.dp.roundToPx() else it}.coerceAtLeast(0))
        }
    }
}

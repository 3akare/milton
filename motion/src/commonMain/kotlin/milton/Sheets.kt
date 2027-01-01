package milton

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.jetbrains.compose.resources.*
import milton.assets.*

/** A row in a sheet or list. The chosen one carries a check. An arrow would promise another page, and
 * every row here opens a sheet or acts at once. */
@Composable internal fun Line(label:String,icon:DrawableResource?=null,checked:Boolean=false,count:Int=0,fn:()->Unit){
    val fine=desk.current
    Row(Modifier.fillMaxWidth().heightIn(min=if(fine)38.dp else 55.dp).press(label,if(fine)1f else .98f,action=fn).hover(),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(if(fine)11.dp else 14.dp)){
        if(icon!=null)Glyph(icon,if(fine)18 else 21)
        Text(label,Modifier.weight(1f),fontSize=if(fine)14.5.sp else 16.sp)
        if(count>0)Detail(count.toString(),if(fine)13 else 15)
        if(checked)Glyph(Res.drawable.iccheck,19,muted)
    }
}
/** A place in the book: some of its words, and how far in they are. */
@Composable internal fun Spot(words:AnnotatedString,place:String,here:Boolean=false,strong:Boolean=false,lines:Int=2,depth:Int=0,go:()->Unit){
    val fine=desk.current
    Row(Modifier.fillMaxWidth().heightIn(min=if(fine)32.dp else 48.dp).hover().semantics{selected=here}.press(words.text+". "+place,.985f,action=go)
        .padding(start=(depth*18).dp,top=if(fine)5.dp else 8.dp,bottom=if(fine)5.dp else 8.dp),verticalAlignment=Alignment.CenterVertically){
        Text(words,Modifier.weight(1f).padding(end=14.dp),fontSize=if(fine)14.sp else if(depth==0)16.sp else 15.sp,lineHeight=if(fine)19.sp else 22.sp,
            color=if(here)colors.current.accent else colors.current.ink,fontWeight=if(strong||here)FontWeight.Medium else FontWeight.Normal,
            maxLines=lines,overflow=TextOverflow.Ellipsis)
        Detail(place,13)
    }
}
/** The looked-for words stand out in the words around them. */
internal fun standing(text:String,term:String)=buildAnnotatedString{
    append(text)
    var at=if(term.isEmpty())-1 else text.indexOf(term,ignoreCase=true)
    while(at>=0){addStyle(SpanStyle(fontWeight=FontWeight.Bold),at,at+term.length);at=text.indexOf(term,at+term.length,true)}
}
/** Every box to type in: soft, like the buttons around it, with a ring while it listens to the keyboard. */
@Composable private fun Soft(empty:Boolean,hint:String,inside:Boolean,shape:Shape,lead:DrawableResource?,trail:(@Composable ()->Unit)?,inner:@Composable ()->Unit){
    val p=colors.current
    val fine=desk.current
    Row(Modifier.fillMaxWidth().heightIn(min=if(fine)38.dp else 52.dp).clip(shape).background(p.field)
        .border(if(inside)1.5.dp else 1.dp,if(inside)p.accent.copy(.8f) else p.ink.copy(.07f),shape)
        .padding(start=if(fine)12.dp else 16.dp,end=if(trail!=null)2.dp else if(fine)12.dp else 16.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(if(fine)9.dp else 12.dp)){
        if(lead!=null)Glyph(lead,if(fine)16 else 20,muted)
        Box(Modifier.weight(1f).padding(vertical=if(fine)8.dp else 13.dp)){
            if(empty)Text(hint,fontSize=if(fine)14.5.sp else 16.sp,lineHeight=if(fine)20.sp else 23.sp,color=muted,maxLines=1,overflow=TextOverflow.Ellipsis)
            inner()
        }
        trail?.invoke()
    }
}
@Composable private fun typed()=LocalTextStyle.current.copy(color=colors.current.ink,fontSize=if(desk.current)14.5.sp else 16.sp,lineHeight=if(desk.current)20.sp else 23.sp)
@Composable internal fun Field(text:String,change:(String)->Unit,hint:String,mod:Modifier=Modifier,lead:DrawableResource?=null,
    shape:Shape=RoundedCornerShape(if(desk.current)10.dp else 16.dp),done:(()->Unit)?=null,trail:(@Composable ()->Unit)?=null){
    var inside by remember{mutableStateOf(false)}
    BasicTextField(text,change,mod.fillMaxWidth().semantics{contentDescription=hint}.onFocusChanged{inside=it.isFocused},singleLine=true,textStyle=typed(),
        cursorBrush=SolidColor(colors.current.accent),
        keyboardOptions=KeyboardOptions(imeAction=if(done==null)ImeAction.Search else ImeAction.Done,capitalization=if(done==null)KeyboardCapitalization.None else KeyboardCapitalization.Sentences),
        keyboardActions=KeyboardActions(onDone={done?.invoke()})){Soft(text.isEmpty(),hint,inside,shape,lead,trail,it)}
}
/** The same for more than a line. */
@Composable internal fun Page(text:TextFieldValue,change:(TextFieldValue)->Unit,hint:String,mod:Modifier=Modifier){
    var inside by remember{mutableStateOf(false)}
    BasicTextField(text,change,mod.fillMaxWidth().semantics{contentDescription=hint}.onFocusChanged{inside=it.isFocused},minLines=3,maxLines=8,textStyle=typed(),
        cursorBrush=SolidColor(colors.current.accent),keyboardOptions=KeyboardOptions(capitalization=KeyboardCapitalization.Sentences)){
        Soft(text.text.isEmpty(),hint,inside,RoundedCornerShape(if(desk.current)10.dp else 16.dp),null,null,it)
    }
}
@Composable internal fun Toggle(label:String,value:Boolean,fn:()->Unit){
    val p=colors.current
    val t by animateFloatAsState(if(value)1f else 0f,if(moving.current)spring(.84f,710f) else snap())
    val fine=desk.current
    Row(Modifier.fillMaxWidth().heightIn(min=if(fine)42.dp else 56.dp).semantics { role=Role.Switch;toggleableState=ToggleableState(value);stateDescription=if(value)"On" else "Off" }.press(label,.986f,action=fn),
        verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),fontSize=if(fine)14.5.sp else 16.sp)
        // The same switch, drawn smaller.
        Box((if(fine)Modifier.size(39.dp,23.dp).requiredSize(52.dp,31.dp).scale(.75f) else Modifier.size(52.dp,31.dp)).clip(CircleShape).background(lerp(p.ink.copy(.22f),Color(0xFF268765),t.coerceIn(0f,1f)))){
            Box(Modifier.offset(x=(3+21*t).dp,y=3.dp).size(25.dp)
                .graphicsLayer{scaleX=1+.12f*(1-kotlin.math.abs(2*t-1))}
                .shadow(3.dp,CircleShape).background(Color.White,CircleShape))
        }
    }
}
@Composable internal fun Step(label:String,n:Int,change:(Int)->Unit){
    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth().padding(vertical=2.dp)){
        Text(label,Modifier.weight(1f),fontSize=if(desk.current)14.5.sp else 16.sp)
        // Round the buttons are 48 high for a finger. The shape behind them is slimmer, so that three of them keep apart.
        val back=colors.current.field
        val slim=if(desk.current)0.dp else 4.dp
        Row(Modifier.drawBehind{drawRoundRect(back,Offset(0f,slim.toPx()),size.copy(height=size.height-2*slim.toPx()),androidx.compose.ui.geometry.CornerRadius(size.height/2))},verticalAlignment=Alignment.CenterVertically){
            Tap(Res.drawable.icminus,"Decrease ${label.lowercase()}"){change(-1)}
            Text(n.toString(),Modifier.widthIn(min=34.dp),textAlign=TextAlign.Center,maxLines=1,softWrap=false)
            Tap(Res.drawable.icplus,"Increase ${label.lowercase()}"){change(1)}
        }
    }
}
@Composable internal fun Themes(s:State){
    Toggle("Use system theme",s.auto){val now=s.theme;if(s.auto)s.theme=now else s.auto=true;s.preferences()}
    Row(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        listOf("Light","Sepia","Dark","Black").forEachIndexed{i,name->
            val bg=listOf(Color.White,Color(0xFFF7EBD1),Color(0xFF292B30),Color.Black)[i]
            val size by animateFloatAsState(if(i==s.theme)1f else .935f,if(s.motion)spring(.78f,530f) else snap())
            Column(Modifier.weight(1f).scale(size).semantics{selected=i==s.theme}.press(name){s.theme=i;s.preferences()}
                .border(if(s.theme==i)2.dp else 1.dp,if(s.theme==i)colors.current.accent else muted.copy(.25f),RoundedCornerShape(17.dp))
                .padding(4.dp).clip(RoundedCornerShape(13.dp)).background(bg).padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally){
                val ink=if(i<2)Color(0xFF17191C) else Color.White
                Text("Aa",fontFamily=titleFont.current,fontSize=24.sp,color=ink)
                Text(name,fontSize=(12/(LocalDensity.current.fontScale/1.3f).coerceAtLeast(1f)).sp,color=ink,maxLines=1,softWrap=false)
            }
        }
    }
}
@Composable internal fun Type(s:State){
    Step("Text size",s.size){s.size=(s.size+it).coerceIn(14,34);s.preferences()}
    Step("Line spacing",s.spacing){s.spacing=(s.spacing+it).coerceIn(1,6);s.preferences()}
    Step("Margins",s.margin){s.margin=(s.margin+4*it).coerceIn(12,48);s.preferences()}
    Toggle("Sans serif",s.sans){s.sans=!s.sans;s.preferences()}
}
@Composable internal fun Scrolling(s:State)=Toggle("Continuous scrolling",s.continuous){
    s.continuous=!s.continuous;s.zoom=1f;s.clearSelection();s.preferences();s.tick()
}
@Composable internal fun Feel(s:State){
    Toggle("Reduce motion",s.reduce||s.systemReduce){if(!s.systemReduce){s.reduce=!s.reduce;s.preferences()}}
    if(s.systemReduce)Detail("Animations are off in your ${if(s.computer)"computer" else "phone"}’s settings.")
    if(!s.computer)Toggle("Vibration",s.feedback){s.feedback=!s.feedback;s.tick();s.preferences()}
}
/** What the open book can change without leaving it. [Settings] holds the same choices and the rest. */
@Composable private fun Appearance(s:State){
    Themes(s)
    if(s.reader!=null&&s.reader?.pdf==null)Type(s)
    s.reader?.takeIf{it.raw.isNotEmpty()}?.let{b->Toggle("Show Markdown source",s.source(b)){s.clearSelection();s.put("source:"+b.id,if(s.source(b))"" else "1");s.tick()}}
    s.reader?.guess?.takeIf{it.isNotEmpty()}?.let{Hint("Read as $it text. If letters look wrong, save the file as UTF-8 and add it again.")}
    // The light theme leaves pages as they are, so there is nothing to match.
    if(s.reader?.pdf?.printed==true&&s.theme!=0)Toggle("Match pages to theme",s.tint){s.tint=!s.tint;s.preferences()}
    s.reader?.let{b->if(b.kind in listOf("CBZ","CBR","EPUB","PDF"))Toggle("Pages turn right to left",s.rtl(b)){s.put("rtl:"+b.id,if(s.rtl(b))"0" else "1");s.tick()}}
    if(s.reader!=null)Scrolling(s)
    Feel(s)
}
@Composable internal fun Sheets(s:State){
    val show=s.panel!=null
    val ms=if(s.motion)1 else 0
    val held=remember{mutableStateOf<Panel?>(null)}
    val density=LocalDensity.current.density
    var height by remember{mutableIntStateOf(1)}
    var dy by remember{mutableFloatStateOf(0f)}
    var dragging by remember{mutableStateOf(false)}
    val eased by animateFloatAsState(dy,if(dragging||!s.motion)snap() else spring(.9f,560f))
    fun displacement()=if(dragging)dy else eased
    LaunchedEffect(show){if(show){dy=0f;dragging=false}}
    if(show) SideEffect {held.value=s.panel}
    AnimatedVisibility(show,enter=fadeIn(tween(ms*170)),exit=fadeOut(tween(ms*165))){
        Box(Modifier.fillMaxSize().graphicsLayer{alpha=(1f-displacement()/height).coerceIn(0f,1f)}.background(Color.Black.copy(.2f)).clickable(interactionSource=remember{MutableInteractionSource()},indication=null){s.panel=null})
    }
    AnimatedVisibility(show,enter=slideInVertically(tween(300*ms, easing=LinearOutSlowInEasing)){it},
        exit=slideOutVertically(tween(195*ms,easing=FastOutLinearInEasing)){it}){
        val panel=s.panel?:held.value?:return@AnimatedVisibility
        val b=if(panel==Panel.Options||panel==Panel.Shelves||panel==Panel.Remove)s.selected else s.reader
        Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomCenter){
            Column(Modifier.widthIn(max=550.dp).fillMaxWidth().fillMaxHeight(if(panel==Panel.Shelf).9f else .78f).wrapContentHeight(Alignment.Bottom)
                .padding(10.dp).onSizeChanged{height=it.height.coerceAtLeast(1)}
                // Track in the stationary parent coordinate space. The first pass lets
                // a tap reach the handle, but takes over after downward touch slop.
                .pointerInput(panel){
                    awaitEachGesture{
                        val down=awaitFirstDown(false,PointerEventPass.Initial)
                        if(down.position.y>72.dp.toPx()+displacement())return@awaitEachGesture
                        val tracker=VelocityTracker()
                        tracker.addPosition(down.uptimeMillis,down.position)
                        val start=displacement()
                        var dismissing=false
                        try{
                            while(true){
                                val event=awaitPointerEvent(PointerEventPass.Initial)
                                val c=event.changes.singleOrNull()?:break
                                if(c.id!=down.id)break
                                val d=c.position-down.position
                                tracker.addPosition(c.uptimeMillis,c.position)
                                if(!dragging){
                                    if(kotlin.math.abs(d.x)>viewConfiguration.touchSlop||d.y< -viewConfiguration.touchSlop)break
                                    if(d.y>viewConfiguration.touchSlop)dragging=true
                                }
                                if(dragging){
                                    dy=(start+d.y).coerceIn(0f,height.toFloat())
                                    c.consume()
                                }
                                if(!c.pressed){
                                    if(dragging){
                                        val v=tracker.calculateVelocity().y
                                        dismissing=v> -450*density && (dy>minOf(height*.31f,108*density) || (dy>8*density&&v>820*density))
                                        if(dismissing){s.panel=null;s.tick()}
                                    }
                                    break
                                }
                            }
                        }finally{
                            if(!dismissing)dy=0f
                            dragging=false
                        }
                    }
                }
                .graphicsLayer{translationY=displacement()}.frost(28).pointerInput(Unit){detectTapGestures{}}
                .padding(horizontal=20.dp)){
                // Keep the entire header out of the scrolling gesture detector.
                Box(Modifier.fillMaxWidth()){
                    Box(Modifier.align(Alignment.TopCenter).size(108.dp,48.dp)
                        .semantics{dismiss{s.panel=null;true}}
                        .clickable(remember{MutableInteractionSource()},null,role=Role.Button,onClickLabel="Close"){s.panel=null}
                        .padding(top=14.dp),contentAlignment=Alignment.TopCenter){
                        Box(Modifier.size(36.dp,4.dp).background(muted.copy(.32f),CircleShape))
                    }
                    val title=sheetTitle(s,panel,b)
                    Box(Modifier.padding(top=31.dp,bottom=8.dp)){H(title,24,if(panel==Panel.Notes)2 else 1)}
                }
                key(panel){
                Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()).padding(bottom=14.dp)){
                SheetBody(s,panel,b)
            }
        }
    }
    }
    }
}

internal fun sheetTitle(s:State,panel:Panel,b:Book?)=when(panel){
    Panel.Appearance->"Appearance"
    Panel.Options->b?.title.orEmpty()
    Panel.Remove->"Remove this book?"
    Panel.Sort->"Sort books"
    Panel.Shelves->"Add to collection"
    Panel.Shelf->s.filter.removePrefix("folder:")
    Panel.Unshelve->"Delete “${s.filter.removePrefix("folder:")}”?"
    Panel.Sleep->"Sleep timer"
    Panel.Find->"Find in book"
    Panel.Contents->if(b?.pdf!=null&&!s.computer)"Pages" else "Contents"
    Panel.Note->"Note"
    Panel.Notes->"Highlights & notes"
    Panel.Link->if(s.link?.web.isNullOrEmpty())"Note" else "Open this link?"
}
/** Said before a book goes, on a phone and on a computer. */
internal fun farewell(b:Book)="“${b.title}” and its notes, highlights and bookmarks will be deleted from Milton. Your original file won’t be touched."
@Composable internal fun SheetBody(s:State,panel:Panel,b:Book?){
    when(panel){
        Panel.Appearance->Appearance(s)
        Panel.Sort->{
            listOf("Recent","Title","Author").forEachIndexed{i,t->Line(t,checked=s.sort==i){s.sort=i;s.panel=null}}
        }
        Panel.Remove->if(b!=null){
            Text(farewell(b))
            Line("Remove from Milton",Res.drawable.ictrash2){s.panel=null;s.removeBook(b)}
            Line("Keep book"){s.panel=null}
        }
        Panel.Shelf->Shelf(s)
        Panel.Unshelve->{
            val label=s.filter.removePrefix("folder:")
            Text("Its books stay in Milton.")
            Line("Delete collection",Res.drawable.ictrash2){s.dropShelf(label);s.panel=null}
            Line("Keep collection"){s.panel=Panel.Shelf}
        }
        Panel.Sleep->s.talk?.let{talk->
            listOf("15 minutes","30 minutes","1 hour",if(talk.paged)"End of page" else "End of chapter").forEachIndexed{i,label->
                Line(label,checked=talk.nap==i+1){talk.sleep(i+1);s.panel=null}
            }
            Line("Off",checked=talk.nap==0){talk.sleep(0);s.panel=null}
        }
        Panel.Shelves->if(b!=null){
            var name by remember(b){mutableStateOf("")}
            fun create(){if(name.isNotBlank()){s.addShelf(name,b);name="";s.message="Added to collection";s.panel=null}}
            Field(name,{name=it.take(40)},"New collection",Modifier.padding(bottom=6.dp),done=::create)
            if(name.isNotBlank())Line("Create collection",Res.drawable.icplus,fn=::create)
            s.shelves.forEach{label->
                val key="shelf:$label:"+b.id
                Line(label,Res.drawable.icfolder,s.item(key)=="1"){s.toggle(key)}
            }
        }
        Panel.Options->if(b!=null){
            Detail(listOf(b.writer,b.kind).filter{it.isNotBlank()}.joinToString("  ·  "))
            if(s.within.isNotEmpty())Line("Remove from “${s.within}”",Res.drawable.icminus){
                s.put("shelf:${s.within}:"+b.id,"")
                s.tick()
                s.panel=Panel.Shelf
            }
            Line("Add to collection",Res.drawable.icfolder){s.panel=Panel.Shelves}
            val key="favorite"+b.id
            val on=s.item(key)=="1"
            Line(if(on)"Remove from favorites" else "Add to favorites",if(on)Res.drawable.icheartfilled else Res.drawable.icheart){s.toggle(key)}
            Line("Highlights & notes",Res.drawable.icnotebookpen){s.open(b,true)}
            if(b.cover==0)Line("Remove from Milton",Res.drawable.ictrash2){s.panel=Panel.Remove}
        }
        Panel.Notes->if(b!=null)MarkList(s,b)
        Panel.Note->if(b!=null)NoteSheet(s,b)
        Panel.Contents,Panel.Find->if(b!=null&&b.pdf!=null&&panel==Panel.Find)PdfFind(s,b,b.pdf)
        else if(b!=null&&b.pdf!=null&&panel==Panel.Contents){
            if(!s.computer)Line("Highlights & notes",Res.drawable.icnotebookpen){s.panel=Panel.Notes}
            PdfContents(s,b,b.pdf)
        }else if(b!=null){
            var term by remember(panel){mutableStateOf("")}
            if(panel==Panel.Find)Field(term,{term=it},"Word or phrase",Modifier.padding(bottom=6.dp).typeAtOnce(s),Res.drawable.icsearch)
            if(panel==Panel.Contents&&!s.computer)Line("Highlights & notes",Res.drawable.icnotebookpen){s.panel=Panel.Notes}
            val chapters=b.source?.chapters.orEmpty()
            val hits=remember(b,panel,term){
                when(panel){
                    Panel.Find->if(term.isBlank())emptyList() else buildList{
                        var offset=0
                        while(size<1000){
                            val hit=b.text.indexOf(term,offset,true)
                            if(hit<0)break
                            add(hit)
                            offset=hit+term.length
                        }
                    }
                    else->if(chapters.isNotEmpty()) (listOf(0)+chapters.map{it.start}).distinct()
                        // A row of dashes between two parts is not a place to go to.
                        else b.blocks.filter{n->n==b.blocks.first()||(n until minOf(b.length,n+40)).any{b.text[it].isLetter()}}
                }
            }
            if(hits.isEmpty()&&term.isNotBlank())Detail("No matches")
            val here=if(panel==Panel.Contents)hits.indexOfLast{it<=s.position} else -1
            var shown by remember(panel,term){mutableIntStateOf(maxOf(40,here+20))}
            hits.take(shown).forEachIndexed{i,n->
                val name=if(panel==Panel.Contents)chapters.find{it.start==n}?.title ?: if(n==0||n==b.blocks.first())"Beginning" else "" else ""
                // A book without chapters shows the first words of each part. A search shows the words around it.
                val from=if(panel==Panel.Find)b.text.lastIndexOf(' ',(n-24).coerceAtLeast(0)).coerceAtLeast(0) else n
                val words=name.ifBlank{b.text.substring(from,minOf(b.length,n+90)).trim().replace(Regex("\\s+")," ")}
                Spot(standing(words,term.trim()),b.label(n),i==here,name.isNotBlank()&&chapters.isNotEmpty(),if(name.isBlank()&&panel==Panel.Contents)1 else 2){
                    s.leap(n,if(panel==Panel.Find)term else "")
                    s.panel=null
                }
            }
            if(hits.size>shown)Line("Show more"){shown+=40}
        }
        Panel.Link->s.link?.let{l->
            val clipboard=androidx.compose.ui.platform.LocalClipboardManager.current
            if(l.web.isNotEmpty()){
                Text(l.web,maxLines=6,overflow=TextOverflow.Ellipsis)
                s.browse?.let{go->Line("Open link"){s.panel=null;go(l.web)}}
                Line("Copy link"){clipboard.setText(androidx.compose.ui.text.AnnotatedString(l.web));s.message="Copied";s.panel=null}
            }else if(b!=null){
                Text(remember(l,b){s.noteAt(b,l.to)},fontFamily=if(s.sans)plain else prose.current,fontSize=17.sp,lineHeight=25.sp)
                Line("Go to this note"){s.panel=null;s.leap(l.to)}
            }
        }
    }
}

/** Books of one list, latest first: favorites, books with highlights or notes, or a collection. */
@Composable private fun Shelf(s:State){
    val label=s.filter.removePrefix("folder:").takeIf{s.filter.startsWith("folder:")}
    val recent=remember(s.history){s.history.withIndex().associate{it.value to it.index}}
    val list=s.books.filter{s.listed(it)}.sortedBy{recent[it.id]?:Int.MAX_VALUE}
    if(list.isEmpty())Text(when(s.filter){
        "Favorites"->"No favorites yet"
        "Highlights & notes"->"No highlights or notes yet"
        else->"No books yet"
    },Modifier.padding(vertical=8.dp),color=muted,fontSize=14.sp,lineHeight=20.sp)
    list.take(300).forEach{book->
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Row(Modifier.weight(1f).press(book.title){s.open(book,s.filter=="Highlights & notes")}.padding(vertical=10.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                Cover(book,Modifier.width(42.dp))
                Column(Modifier.weight(1f)){
                    H(book.title,19,2)
                    Detail(listOfNotNull(book.writer.takeIf{it.isNotBlank()},s.progress(book).takeIf{it>0}?.let{"$it%"}).joinToString("  ·  ").ifEmpty{book.kind})
                }
            }
            Tap(Res.drawable.icellipsis,"Options for "+book.title){s.selected=book;s.within=label.orEmpty();s.panel=Panel.Options}
        }
    }
    if(label!=null){
        var name by remember(label){mutableStateOf<String?>(null)}
        HorizontalDivider(Modifier.padding(top=8.dp))
        name?.let{text->
            fun save(){if(text.isNotBlank())s.filter="folder:"+s.renameShelf(label,text)}
            Field(text,{name=it.take(40)},"Collection name",Modifier.padding(top=12.dp),done=::save)
            if(text.isNotBlank())Line("Save name",Res.drawable.iccheck,fn=::save)
        }?:Line("Rename collection",Res.drawable.icpencil){name=label}
        Line("Delete collection",Res.drawable.ictrash2){s.panel=Panel.Unshelve}
    }
}

/** An explanation, always shown in full. */
@Composable internal fun Hint(text:String)=Text(text,Modifier.padding(vertical=4.dp),fontSize=14.sp,lineHeight=20.sp,color=muted)

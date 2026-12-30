package milton

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.jetbrains.compose.resources.*
import milton.assets.*

@Composable internal fun Line(label:String,icon:DrawableResource?=null,checked:Boolean=false,fn:()->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=55.dp).press(label,.98f,action=fn),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
        if(icon!=null)Glyph(icon,21)
        Text(label,Modifier.weight(1f),fontSize=16.sp)
        Glyph(if(checked)Res.drawable.iccheck else Res.drawable.icchevronright,19,muted)
    }
}
@Composable private fun Toggle(label:String,value:Boolean,fn:()->Unit){
    val p=colors.current
    val t by animateFloatAsState(if(value)1f else 0f,if(moving.current)spring(.84f,710f) else snap())
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).semantics { role=Role.Switch;toggleableState=ToggleableState(value);stateDescription=if(value)"On" else "Off" }.press(label,.986f,action=fn),
        verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),fontSize=16.sp)
        Box(Modifier.size(52.dp,31.dp).clip(CircleShape).background(lerp(p.ink.copy(.22f),Color(0xFF268765),t.coerceIn(0f,1f)))){
            Box(Modifier.offset(x=(3+21*t).dp,y=3.dp).size(25.dp)
                .graphicsLayer{scaleX=1+.12f*(1-kotlin.math.abs(2*t-1))}
                .shadow(3.dp,CircleShape).background(Color.White,CircleShape))
        }
    }
}
@Composable private fun Step(label:String,n:Int,change:(Int)->Unit){
    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth().padding(vertical=2.dp)){
        Text(label,Modifier.weight(1f))
        Row(Modifier.clip(CircleShape).background(colors.current.field),verticalAlignment=Alignment.CenterVertically){
            Tap(Res.drawable.icminus,"Decrease $label"){change(-1)}
            Text(n.toString(),Modifier.widthIn(min=34.dp),textAlign=TextAlign.Center,maxLines=1,softWrap=false)
            Tap(Res.drawable.icplus,"Increase $label"){change(1)}
        }
    }
}
@Composable private fun Appearance(s:State){
    Toggle("Use system theme",s.auto){val now=s.theme;if(s.auto)s.theme=now else s.auto=true;s.preferences()}
    Row(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        listOf("Light","Sepia","Dark","OLED").forEachIndexed{i,name->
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
    if(s.reader!=null&&s.reader?.pdf==null){
        Step("Text size",s.size){s.size=(s.size+it).coerceIn(14,34);s.preferences()}
        Step("Line spacing",s.spacing){s.spacing=(s.spacing+it).coerceIn(1,6);s.preferences()}
        Step("Margins",s.margin){s.margin=(s.margin+4*it).coerceIn(12,48);s.preferences()}
        Toggle("Sans serif",s.sans){s.sans=!s.sans;s.preferences()}
    }
    if(s.reader?.pdf?.printed==true){
        Toggle("Match pages to theme",s.tint){s.tint=!s.tint;s.preferences()}
        if(s.theme==0)Detail("Choose Sepia, Dark or OLED to see tinted pages.")
    }
    s.reader?.let{b->if(b.kind in listOf("CBZ","CBR","EPUB","PDF"))Toggle("Pages turn right to left",s.rtl(b)){s.put("rtl:"+b.id,if(s.rtl(b))"0" else "1");s.tick()}}
    if(s.reader!=null)Toggle("Continuous scrolling",s.continuous){
        s.continuous=!s.continuous;s.zoom=1f;s.clearSelection();s.preferences();s.tick()
    }
    Toggle("Reduce motion",s.reduce||s.systemReduce){if(!s.systemReduce){s.reduce=!s.reduce;s.preferences()}}
    if(s.systemReduce)Detail("Animations are disabled in system settings.")
    Toggle("Haptic feedback",s.feedback){s.feedback=!s.feedback;s.tick();s.preferences()}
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
            Column(Modifier.widthIn(max=550.dp).fillMaxWidth().fillMaxHeight(.78f).wrapContentHeight(Alignment.Bottom)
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
                        .clickable(remember{MutableInteractionSource()},null,role=Role.Button,onClickLabel="Dismiss sheet"){s.panel=null}
                        .padding(top=14.dp),contentAlignment=Alignment.TopCenter){
                        Box(Modifier.size(36.dp,4.dp).background(muted.copy(.32f),CircleShape))
                    }
                    val title=when(panel){
                        Panel.Appearance->"Appearance"
                        Panel.LibrarySettings->"Settings"
                        Panel.Options->b?.title.orEmpty()
                        Panel.Storage->"Files & storage"
                        Panel.Remove->"Remove local copy?"
                        Panel.Sort->"Sort books"
                        Panel.Shelves->"Add to collection"
                        Panel.History->"Reading history"
                        Panel.Find->"Find in book"
                        Panel.Contents->if(b?.pdf!=null)"Pages" else "Contents"
                        Panel.Edit->"Page note"
                        Panel.Notes->"Bookmarks & notes"
                        Panel.Voices->"Voice"
                        Panel.Link->if(s.link?.web.isNullOrEmpty())"Note" else "Open this link?"
                    }
                    Box(Modifier.padding(top=31.dp,bottom=8.dp)){H(title,24,1)}
                }
                key(panel){
                Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()).padding(bottom=14.dp)){
                when(panel){
                    Panel.Appearance->Appearance(s)
                    Panel.LibrarySettings->{
                        Appearance(s)
                        if(s.addFolder!=null)Line("Files & storage",Res.drawable.icfolder){s.panel=Panel.Storage}
                        s.backUp?.let{save->
                            HorizontalDivider()
                            if(s.busy.isNotEmpty())Text(s.busy,Modifier.padding(vertical=14.dp))
                            else{
                                Line("Back up library",Res.drawable.iccopy){save()}
                                Line("Restore from a backup",Res.drawable.icbookopen){s.restore()}
                            }
                            Hint("One file with your books, notes, highlights and places. Restoring adds to this library and never removes anything.")
                        }
                    }
                    Panel.Sort->{
                        listOf("Recent","Title","Author").forEachIndexed{i,t->Line(t,checked=s.sort==i){s.sort=i;s.panel=null}}
                    }
                    Panel.Storage->{
                        val imported=s.books.count{it.cover==0}
                        Detail("$imported imported  ·  ${s.bytes/1048576} MB of book files")
                        Spacer(Modifier.height(14.dp))
                        Text("Milton keeps a private copy of each import. Originals stay where they are.")
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider()
                        s.folders.entries.sortedBy{it.value.lowercase()}.forEach{(address,name)->
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Text(name,Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis)
                                Tap(Res.drawable.icx,"Stop checking $name"){s.unlink(address)}
                            }
                        }
                        if(s.scanInfo.isNotEmpty())Detail(s.scanInfo)
                        if(s.folders.isNotEmpty()&&!s.scanning)Line("Check for new books",Res.drawable.icsearch){s.scanFolder()}
                        Line(if(s.folders.isEmpty())"Link a folder" else "Link another folder",Res.drawable.icfolder){s.addFolder?.invoke()}
                        if(s.folders.isEmpty())Hint("Milton checks linked folders and their subfolders when you return to the app.")
                        if(s.audioBytes>1048576)Line("Clear saved audio  ·  ${s.audioBytes/1048576} MB",Res.drawable.ictrash2){s.clearAudio()}
                        if(s.lost.isNotEmpty()){
                            HorizontalDivider()
                            Text("Missing files",Modifier.padding(top=14.dp))
                            s.lost.take(20).forEach{Detail(it)}
                            Text("Import the same file again and its notes and place come back.",Modifier.padding(vertical=8.dp),fontSize=14.sp,color=muted)
                        }
                        Line("View imported books",Res.drawable.icbookopen){s.panel=null;s.tab=1;s.filter="My imports"}
                    }
                    Panel.Remove->if(b!=null){
                        Text("Remove “${b.title}” and its reading data from Milton? The original file will stay untouched.")
                        Line("Remove from Milton",Res.drawable.ictrash2){s.panel=null;s.removeBook(b)}
                        Line("Keep book"){s.panel=null}
                    }
                    Panel.History->{
                        val lookup=s.books.associateBy{it.id}
                        val list=s.history.mapNotNull{lookup[it]}
                        val seconds=list.sumOf{s.seconds(it)}
                        Detail("${list.size} books  ·  ${seconds/3600} hr ${seconds/60%60} min read")
                        if(list.isEmpty())Detail("Books will appear here when you open them.")
                        list.take(100).forEach{book->
                            Row(Modifier.fillMaxWidth().press(book.title){s.open(book)}.padding(vertical=10.dp),
                                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                                Cover(book,Modifier.width(42.dp))
                                Column(Modifier.weight(1f)){
                                    H(book.title,19)
                                    val time=s.seconds(book)
                                    Detail("${s.progress(book)}%  ·  "+if(time<60)"$time sec" else "${time/60} min")
                                }
                                Glyph(Res.drawable.icchevronright,18)
                            }
                        }
                    }
                    Panel.Shelves->if(b!=null){
                        var name by remember(b){mutableStateOf("")}
                        OutlinedTextField(name,{name=it.take(40)},Modifier.fillMaxWidth(),singleLine=true,
                            placeholder={Text("New collection name")})
                        if(name.isNotBlank())Line("Create and add book",Res.drawable.icplus){
                            s.addShelf(name,b);name="";s.message="Added to collection";s.panel=null
                        }
                        s.shelves.forEach{label->
                            val key="shelf:$label:"+b.id
                            Line(label,Res.drawable.icfolder,s.item(key)=="1"){s.toggle(key)}
                        }
                    }
                    Panel.Options->if(b!=null){
                        Detail(b.author+"  ·  "+b.kind)
                        Line("Read",Res.drawable.icbookopen){s.open(b)}
                        Line("Add to collection",Res.drawable.icfolder){s.panel=Panel.Shelves}
                        val key="favorite"+b.id
                        val on=s.item(key)=="1"
                        Line(if(on)"Remove from favorites" else "Add to favorites",if(on)Res.drawable.icheartfilled else Res.drawable.icheart){s.toggle(key)}
                        Line("Bookmarks & notes",Res.drawable.icbookmark){s.open(b,true)}
                        if(b.cover==0)Line("Remove from Milton",Res.drawable.ictrash2){s.panel=Panel.Remove}
                    }
                    Panel.Notes,Panel.Contents,Panel.Find->if(b!=null&&b.pdf!=null&&panel==Panel.Find)PdfFind(s,b,b.pdf)
                    else if(b!=null&&b.pdf!=null&&panel==Panel.Contents){
                        Line("Bookmarks & notes",Res.drawable.icbookmark){s.panel=Panel.Notes}
                        PdfContents(s,b,b.pdf)
                    }else if(b!=null){
                        var term by remember(panel){mutableStateOf("")}
                        if(panel==Panel.Find)OutlinedTextField(term,{term=it},Modifier.fillMaxWidth(),placeholder={Text("Search text")},singleLine=true)
                        if(panel==Panel.Notes){
                            Line("Edit note for ${b.label(s.position)}",Res.drawable.icpencil){s.editing=s.item("note"+b.key(s.position));s.panel=Panel.Edit}
                            s.share?.let{send->if(s.hasMarks(b))Line("Share notes & highlights",Res.drawable.iccopy){send(b.title,s.written(b))}}
                            QuadList(s,b)
                            val pins=s.pins(b)
                            if(pins.isNotEmpty())Detail("Saved passages")
                            pins.forEach{pin->
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Column(Modifier.weight(1f).press("Return to passage"){
                                        s.listen(pin.at,pin.start,false,pin.label)
                                    }.padding(vertical=10.dp)){
                                        Text(pin.label,maxLines=2,overflow=TextOverflow.Ellipsis)
                                        Detail(b.label(pin.at),12)
                                    }
                                    Tap(Res.drawable.icbookmarkfilled,"Remove passage"){s.pin(b,pin.at,pin.start,pin.label)}
                                }
                            }
                            Detail("Saved pages")
                        }else if(panel==Panel.Contents)Line("Bookmarks & notes",Res.drawable.icbookmark){s.panel=Panel.Notes}
                        val chapters=b.source?.chapters.orEmpty()
                        val hits=remember(b,panel,term){
                            when(panel){
                                Panel.Notes->s.saved(b)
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
                                    else List(b.count){b.offset(it)}
                            }
                        }
                        if(hits.isEmpty() && !(panel==Panel.Notes&&(s.pins(b).isNotEmpty()||s.quads(b).isNotEmpty())))Detail(if(panel==Panel.Notes)"Bookmark a page or add a note to save it here." else if(term.isEmpty())"Enter a word or phrase." else "No matches")
                        run{
                            var batch by remember(panel,term){mutableStateOf(0)}
                            if(hits.size>40){
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Tap(Res.drawable.icarrowleft,"Previous results"){batch=maxOf(0,batch-1)}
                                    Detail("${batch*40+1} – ${minOf(hits.size,batch*40+40)} of ${hits.size}")
                                    Tap(Res.drawable.icarrowright,"Next results"){batch=minOf((hits.size-1)/40,batch+1)}
                                }
                            }
                            hits.drop(batch*40).take(40).forEach{n->
                                val info=when(panel){
                                    Panel.Contents->chapters.find{it.start==n}?.title ?: if(n==0)"Beginning" else ""
                                    Panel.Notes->s.item("note"+b.key(n))
                                    else->""
                                }.ifBlank{if(b.pdf!=null)"" else b.text.substring(n,minOf(b.length,n+48)).trim().replace(Regex("\\s+")," ")}
                                val label=if(panel==Panel.Contents&&chapters.isNotEmpty())info
                                    else b.label(n)+"   "+info.take(65)
                                Line(label,checked=n==s.position){
                                    s.leap(n,if(panel==Panel.Find)term else "")
                                    s.panel=null
                                }
                            }
                        }
                    }
                    Panel.Voices->{
                        val engine=s.narrator
                        fun pick(n:Int){s.talk?.speak(n);s.panel=null}
                        val now=s.talk?.voice
                        listOf(QuickVoice,QuickVoice+1).forEach{n->Line(voices[n],checked=now==n){pick(n)}}
                        if(engine?.natural==true)listOf(0,1).forEach{n->Line(voices[n],checked=now==n){pick(n)}}
                        Line(voices[PhoneVoice],checked=now==PhoneVoice){pick(PhoneVoice)}
                        Hint(if(engine?.natural==true)"Clara and Miles start sooner. Heart and George sound more natural." else "Every voice works offline.")
                        engine?.addNatural?.let{add->
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider()
                            if(engine.adding.isNotEmpty())Text(engine.adding,Modifier.padding(vertical=14.dp))
                            if(engine.natural)Line("Remove Heart and George",Res.drawable.ictrash2){
                                if((now?:PhoneVoice)<PhoneVoice)s.talk?.speak(QuickVoice)
                                engine.removeNatural()
                            }else if(!engine.adding.endsWith("%")){
                                Text("Heart and George",Modifier.padding(top=14.dp))
                                Hint("More natural, but slower to start. Download the file in your browser, then add it here.")
                                s.browse?.let{go->Line("Download, 124 MB",Res.drawable.icarrowright){go(VoiceFile)}}
                                Line("Add the file",Res.drawable.icfolder){add()}
                            }
                        }
                    }
                    Panel.Link->s.link?.let{l->
                        val clipboard=androidx.compose.ui.platform.LocalClipboardManager.current
                        if(l.web.isNotEmpty()){
                            Text(l.web,maxLines=6,overflow=TextOverflow.Ellipsis)
                            Hint("This leaves Milton and may use the internet.")
                            s.browse?.let{go->Line("Open outside Milton",Res.drawable.icbookopen){s.panel=null;go(l.web)}}
                            Line("Copy link",Res.drawable.iccopy){clipboard.setText(androidx.compose.ui.text.AnnotatedString(l.web));s.message="Copied";s.panel=null}
                        }else if(b!=null){
                            Text(remember(l,b){s.noteAt(b,l.to)},fontFamily=if(s.sans)androidx.compose.ui.text.font.FontFamily.SansSerif else prose.current,fontSize=17.sp,lineHeight=25.sp)
                            Line("Go to this note",Res.drawable.icarrowright){s.panel=null;s.leap(l.to)}
                        }
                    }
                    Panel.Edit->if(b!=null){
                        OutlinedTextField(s.editing,{s.editing=it.take(2000)},Modifier.fillMaxWidth(),minLines=3,maxLines=6,placeholder={Text("Write a thought…")})
                        Line("Save note",Res.drawable.iccheck){s.put("note"+b.key(s.position),s.editing.trim());s.recordAnchor();s.panel=null;s.tick()}
                        Line("Delete note",Res.drawable.ictrash2){s.put("note"+b.key(s.position),"");s.recordAnchor();s.panel=null}
                    }
                }
            }
        }
    }
    }
    }
}

/** An explanation, always shown in full. */
@Composable private fun Hint(text:String)=Text(text,Modifier.padding(vertical=4.dp),fontSize=14.sp,lineHeight=20.sp,color=muted)

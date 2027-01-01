@file:OptIn(ExperimentalFoundationApi::class,ExperimentalComposeUiApi::class)
package milton

import androidx.compose.foundation.*
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draganddrop.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPainter
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import app.readmilton.study.*
import java.awt.Desktop as Awt
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.URI
import javax.imageio.ImageIO
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val mac=Parts.mac
/** Files given to Milton: dropped on it, chosen, or opened with it. */
private val incoming=Channel<List<File>>(Channel.UNLIMITED)
private val names=java.io.FilenameFilter{_,n->BookType.named(n)!=null}

/** Everything the screen needs from this computer. The same [State] and screens as on Android sit on top. */
internal class Computer(val homes:Homes=Homes.here(),voices:(File)->Narrator={DesktopVoice(it)}):AutoCloseable{
    val engine=PdfEngine(Parts::bytes)
    val shelf=Shelf(homes,engine)
    private val voice=voices(shelf.speech)
    val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
    private val scans=Mutex()
    val s:State=State(shelf.keep::get,shelf.keep::set).apply{
        computer=true
        if(shelf.keep["continuous"]==null){continuous=true;shelf.keep["continuous"]="true"}
        wheel=if(mac)10f else 56f
        narrator=voice
        version=Parts.version
        loadCover={shelf.cover(it)}
        removeBook={b->scope.launch{this@Computer.remove(b)}}
        hydrate=this@Computer::open
        clearAudio={scope.launch{withContext(Dispatchers.IO){shelf.speech.listFiles().orEmpty().forEach{it.delete()}};storage();message="Saved audio cleared"}}
        scanFolder={scope.launch{scan()}}
        unlink={path->shelf.link(shelf.folders()-path);folders.remove(path);scanInfo=""}
        browse={address->runCatching{Awt.getDesktop().let{if(address.startsWith("mailto:",true))it.mail(URI(address)) else it.browse(URI(address))}}.onFailure{message="No app can open this link"}}
        define={word->
            val name=java.net.URLEncoder.encode(word.trim(),"UTF-8").replace("+","%20")
            runCatching{Awt.getDesktop().browse(URI(if(mac)"dict://$name" else "https://en.wiktionary.org/wiki/$name"))}.onFailure{message="No dictionary found"}
        }
        shelf.folders().forEach{folders[it]=File(it).name}
    }
    private var opening:Job?=null
    private fun open(b:Book,notes:Boolean){
        opening?.cancel()
        val visit=s.visit
        opening=scope.launch{
            s.message="Opening book…"
            try{
                val full=shelf.open(b)
                val at=s.books.indexOfFirst{it.id==b.id}
                if(at>=0){
                    s.books[at]=full
                    if(s.message=="Opening book…")s.message=""
                    // A newer open or Back wins over a slow one.
                    if(s.visit==visit)s.open(full,notes)
                }
            }catch(e:CancellationException){throw e}
            catch(_:Exception){s.message=if(File(shelf.books,b.id).isFile)"Milton can’t open this book. It may be damaged." else "This book’s file is missing. Add it again to get your notes and place back."}
        }
    }
    suspend fun storage():Unit=withContext(Dispatchers.IO){
        val (size,speech,lost)=Triple(shelf.size(),shelf.speechSize(),shelf.lost())
        withContext(Dispatchers.Main){s.bytes=size;s.audioBytes=speech;s.lost=lost}
    }
    private suspend fun fill(){
        val all=shelf.list()
        s.books.removeAll{it.cover==0}
        s.books.addAll(0,all)
        storage()
    }
    suspend fun start(){fill();scope.launch{scan()}}
    suspend fun import(files:List<File>){
        // A dropped folder stands for the books in it.
        val all=withContext(Dispatchers.IO){files.flatMap{f->if(f.isDirectory)f.walkTopDown().maxDepth(6).filter{it.isFile&&!it.name.startsWith(".")&&BookType.named(it.name)!=null}.take(2000).toList() else listOf(f)}}
        if(all.isEmpty()){s.message="No books Milton can read in there";return}
        val visit=s.visit
        var added=0;var errors=0
        for(f in all)try{
            s.message=if(all.size==1)"Opening file…" else "Adding ${added+errors+1} of ${all.size}…"
            val b=shelf.import(f)
            val here=s.books.find{it.id==b.id}
            if(here==null){s.books.add(0,if(all.size>1&&!b.stub)shelf.compact(b) else b);added++}
            if(all.size==1){
                val open=s.visit==visit
                s.message=if(here!=null)"Already in your library" else if(open&&b.guess.isNotEmpty())"Read as ${b.guess} text. If letters look wrong, save the file as UTF-8 and add it again." else if(open)"" else "Added to your library"
                if(open){s.panel=null;s.open(here?:b)}
            }
        }catch(e:CancellationException){throw e}
        catch(e:Exception){errors++;s.message=(e as? Refused)?.message?:"Milton can’t open this file. It may be damaged, locked or empty."}
        if(all.size>1)s.message=listOf(added to "added",all.size-errors-added to "already here",errors to "couldn’t be opened")
            .filter{it.first>0}.joinToString(" · "){"${it.first} ${it.second}"}
        storage()
    }
    suspend fun scan():Unit=scans.withLock{
        if(shelf.folders().isEmpty())return@withLock
        s.scanning=true
        s.scanInfo="Checking…"
        try{
            val found=shelf.scan{b->scope.launch{if(s.books.none{it.id==b.id})s.books.add(0,b)}}
            s.scanInfo=listOfNotNull("${found.failed} ${if(found.failed==1)"file" else "files"} couldn’t be opened".takeIf{found.failed>0},"Can’t open ${found.lost.joinToString()}. Link it again.".takeIf{found.lost.isNotEmpty()}).joinToString("\n")
            if(found.added.isNotEmpty())s.message="${found.added.size} added to your library"
            storage()
        }catch(e:CancellationException){throw e}
        catch(_:Exception){s.scanInfo="Couldn’t check for new books"}
        finally{s.scanning=false}
    }
    fun link(f:File){shelf.link(shelf.folders()+f.absolutePath);s.folders[f.absolutePath]=f.name;scope.launch{scan()}}
    private suspend fun remove(b:Book){
        shelf.remove(b.id)
        s.covers.drop(b.id)
        s.books.removeAll{it.id==b.id}
        s.put("history",(s.history-b.id).joinToString(","))
        if(s.recent==b.id){s.recent=s.history.firstOrNull()?:"2701";s.save("recent",s.recent)}
        s.selected=null
        storage()
        s.message="Book removed"
    }
    private fun library(label:String,work:suspend ()->String){
        if(s.busy.isNotEmpty())return
        s.busy=label
        scope.launch{
            s.message=try{work()}catch(e:CancellationException){throw e}catch(e:BadBackup){e.message.orEmpty()}
                catch(e:Exception){System.err.println("Backup: $e");"That didn’t work. Check free space and try again."}
            s.busy=""
        }
    }
    private fun say(t:String){scope.launch{if(s.busy.isNotEmpty())s.busy=t}}
    fun backUp(to:File)=library("Backing up…"){
        val n=shelf.backUp(to,::say)
        "Backed up $n ${if(n==1)"book" else "books"} and your notes"
    }
    fun restore(from:File)=library("Restoring…"){
        s.reader=null
        val said=shelf.restore(from,::say)
        s.reload()
        fill()
        said
    }
    override fun close(){
        s.endListening()
        (voice as? AutoCloseable)?.close()
        scope.cancel()
        shelf.flush()
    }
}

private fun choose(window:Frame,title:String,save:String?=null,filter:java.io.FilenameFilter?=null):List<File> {
    val box=FileDialog(window,title,if(save==null)FileDialog.LOAD else FileDialog.SAVE)
    box.isMultipleMode=save==null&&filter!=null
    if(filter!=null)box.filenameFilter=filter
    // Windows ignores the filter and wants a pattern.
    if(filter!=null&&!mac)box.file=BookType.entries.flatMap{it.names}.joinToString(";"){"*.$it"}
    if(save!=null)box.file=save
    box.isVisible=true
    return box.files.toList().also{box.dispose()}
}
private suspend fun chooseFolder(window:Frame):File? {
    if(!mac)return withContext(Dispatchers.IO){Folders.choose(window)}
    System.setProperty("apple.awt.fileDialogForDirectories","true")
    return try{choose(window,"Choose a folder with your books").firstOrNull()}finally{System.setProperty("apple.awt.fileDialogForDirectories","false")}
}

/** What the keys do. Text fields keep theirs: only an open page takes letters and arrows without Ctrl or Command. */
internal fun State.key(e:KeyEvent,add:()->Unit={}):Boolean {
    if(e.type!=KeyEventType.KeyDown)return false
    val command=if(mac)e.isMetaPressed else e.isCtrlPressed
    val b=reader
    if(e.key==Key.Escape){back();return true}
    if(command){
        when(e.key){
            Key.O->add()
            Key.F->if(b==null)search(true) else if(b.pdf?.printed!=false&&!listening){clearSelection();panel=Panel.Find}
            Key.Comma->if(b==null){search(false);tab=2}
            Key.N->if(b==null)naming="" else return false
            Key.D->if(b!=null&&!listening){toggle("bookmark"+b.key(position));recordAnchor()}
            Key.L->if(b!=null&&b.kind !in listOf("CBZ","CBR")){if(listening)endListening() else listen()}
            Key.C->{
                val words=grab?.words?:held?.label?:selection?.takeIf{b!=null&&b.pdf==null}?.let{b!!.text.substring(it.at,it.end)}?:return false
                java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(words.trim()),null)
                message="Copied"
            }
            Key.Equals,Key.Plus,Key.NumPadAdd->if(b?.pdf!=null)zoomStep=1 else if(b!=null){size=(size+1).coerceAtMost(36);preferences()}
            Key.Minus,Key.NumPadSubtract->if(b?.pdf!=null)zoomStep=-1 else if(b!=null){size=(size-1).coerceAtLeast(12);preferences()}
            else->return false
        }
        return true
    }
    if(e.key==Key.Tab)byKey.value=true
    if(b==null&&panel==null&&menu==null&&naming==null&&!searching&&!e.isShiftPressed&&!e.isAltPressed){
        if(e.key==Key.Slash){search(true);return true}
        if(!settings)moves.tryEmit(when(e.key){
            Key.DirectionRight->Move.Next
            Key.DirectionLeft->Move.Previous
            Key.DirectionDown->Move.Down
            Key.DirectionUp->Move.Up
            else->return false
        })
        return !settings
    }
    if(b==null||menu!=null||panel!=null||e.isShiftPressed||e.isAltPressed||e.isCtrlPressed||e.isMetaPressed)return false
    if(listening){
        when(e.key){
            Key.Spacebar->talk?.play(!playing)
            Key.DirectionRight->talk?.next()
            Key.DirectionLeft->talk?.previous()
            else->return false
        }
        return true
    }
    val rtl=rtl(b)
    moves.tryEmit(when(e.key){
        Key.DirectionRight->if(rtl)Move.Previous else Move.Next
        Key.DirectionLeft->if(rtl)Move.Next else Move.Previous
        Key.Spacebar,Key.PageDown->Move.Page
        Key.PageUp->Move.PageBack
        Key.DirectionDown->Move.Down
        Key.DirectionUp->Move.Up
        else->return false
    })
    return true
}

/** The labels' letters, the same on every computer. Words they lack come from the system's own fonts. */
private val sans=androidx.compose.ui.text.font.FontFamily(listOf("regular" to 400,"medium" to 500,"semibold" to 600).map{(name,weight)->
    androidx.compose.ui.text.platform.Font("sans-$name.ttf",androidx.compose.ui.text.font.FontWeight(weight))})

/** The window's contents, apart from the window, so a check can draw them. */
@Composable internal fun Desk(pc:Computer,top:Dp=0.dp,add:()->Unit){
    val s=pc.s
    val drop=remember{object:DragAndDropTarget{
        override fun onDrop(event:DragAndDropEvent):Boolean {
            val list=(event.dragData() as? DragData.FilesList)?.readFiles().orEmpty().mapNotNull{runCatching{File(URI(it))}.getOrNull()}
            if(list.isNotEmpty())incoming.trySend(list)
            return list.isNotEmpty()
        }
    }}
    CompositionLocalProvider(hint provides {label,button->
        TooltipArea({
            Box(Modifier.padding(4.dp).frost(9).padding(10.dp,5.dp)){Text(label,fontSize=12.sp)}
        },delayMillis=650,tooltipPlacement=TooltipPlacement.CursorPoint(offset=DpOffset(0.dp,18.dp)),content=button)
    },titleBar provides top,face provides sans,scrollBar provides {grid->
        VerticalScrollbar(rememberScrollbarAdapter(grid),Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical=6.dp,horizontal=3.dp),
            style=LocalScrollbarStyle.current.copy(thickness=7.dp,unhoverColor=colors.current.ink.copy(.16f),hoverColor=colors.current.ink.copy(.36f)))
    }){
        Box(Modifier.fillMaxSize().background(paper(s)).dragAndDropTarget({it.dragData() is DragData.FilesList},drop)){Milton(s,add)}
    }
    LaunchedEffect(s.settings){if(s.settings)pc.storage()}
    // Keep only the last few books whole in memory.
    LaunchedEffect(s.reader){
        val keep=s.history.take(3)
        s.books.toList().forEachIndexed{i,b->if(b.cover==0&&!b.stub&&b.id !in keep&&s.reader!==b)s.books[i]=pc.shelf.compact(b)}
    }
}

/** PDFBox writes a line for every small fault in a file. */
private val calm=java.util.logging.Logger.getLogger("org.apache.pdfbox").apply{level=java.util.logging.Level.OFF}

fun main(args:Array<String>){
    calm.isLoggable(java.util.logging.Level.OFF)
    val files=args.map(::File).filter{it.exists()}
    if(mac)System.setProperty("apple.awt.application.name","Milton")
    val homes=Homes.here()
    homes.data.mkdirs()
    // A second Milton would write over the first one's notes. It hands over its files and leaves.
    if(!Door.only(homes.data,files){incoming.trySend(it)})return
    if(files.isNotEmpty())incoming.trySend(files)
    runCatching{Awt.getDesktop().setOpenFileHandler{e->incoming.trySend(e.files)}}
    present(Computer(homes))
    System.exit(0)
}
/** Show the window until it is closed. */
internal fun present(pc:Computer){
    val saved=pc.shelf.keep["window"]?.split(',')?.mapNotNull{it.toIntOrNull()}?.takeIf{it.size==3}
    val icon=runCatching{ImageIO.read(Computer::class.java.getResourceAsStream("/milton.png")).toPainter()}.getOrNull()
    // What the screen has left beside the taskbar or the Dock. A small laptop has less than Milton would like.
    val room=java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    application(exitProcessOnExit=false){
        val frame=rememberWindowState(size=DpSize(minOf(saved?.get(0)?:1240,room.width).dp,minOf(saved?.get(1)?:820,room.height).dp),position=WindowPosition(Alignment.Center),
            placement=if(saved?.get(2)==1)WindowPlacement.Maximized else WindowPlacement.Floating)
        fun leave(){
            if(frame.placement==WindowPlacement.Floating)pc.shelf.keep["window"]="${frame.size.width.value.toInt()},${frame.size.height.value.toInt()},0"
            else if(saved!=null)pc.shelf.keep["window"]="${saved[0]},${saved[1]},1"
            // The window goes at once. The voice may need a moment to finish its sentence.
            Frame.getFrames().forEach{it.isVisible=false}
            pc.close()
            exitApplication()
        }
        var add by remember{mutableStateOf({})}
        Window(::leave,frame,title=pc.s.reader?.title?:"Milton",icon=icon,onPreviewKeyEvent={pc.s.key(it){add()}}){
            LaunchedEffect(Unit){
                window.minimumSize=java.awt.Dimension(380,520)
                add={choose(window,"Add books",filter=names).let{if(it.isNotEmpty())incoming.trySend(it)}}
                val s=pc.s
                var choosing=false
                s.addFolder={if(!choosing){choosing=true;pc.scope.launch{try{chooseFolder(window)?.let(pc::link)}finally{choosing=false}}}}
                s.backUp={choose(window,"Back up library","Milton backup ${java.time.LocalDate.now()}.zip").firstOrNull()?.let(pc::backUp)}
                s.restore={choose(window,"Restore from a backup").firstOrNull()?.let(pc::restore)}
                s.share={title,text->
                    val name=title.replace(Regex("[\\\\/:*?\"<>|]")," ").trim().take(80)
                    choose(window,"Save highlights & notes","$name.md").firstOrNull()?.let{f->
                        s.message=if(runCatching{f.writeText(text)}.isSuccess)"Saved" else "Couldn’t save there"
                    }
                }
                pc.start()
                for(batch in incoming){if(frame.isMinimized)frame.isMinimized=false;window.toFront();pc.import(batch)}
            }
            val page=paper(pc.s)
            LaunchedEffect(page,pc.s.theme){Bar.color(window,page.toArgb(),pc.s.theme>1)}
            // New books in a linked folder appear when the reader comes back to the window.
            DisposableEffect(window){
                val seen=object:java.awt.event.WindowAdapter(){
                    override fun windowActivated(e:java.awt.event.WindowEvent?){pc.s.scanFolder()}
                }
                window.addWindowListener(seen)
                onDispose{window.removeWindowListener(seen)}
            }
            Desk(pc,if(mac&&frame.placement!=WindowPlacement.Fullscreen)28.dp else 0.dp){add()}
        }
    }
}

package milton

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import milton.assets.*

/** Settings, a page of its own over the library. Places books come from belong under "Your books":
 * linked folders now, and a cloud drive when there is one. */
@Composable internal fun Settings(s:State){
    val ms=if(s.motion)1 else 0
    AnimatedVisibility(s.settings,
        enter=slideInHorizontally(tween(280*ms,easing=LinearOutSlowInEasing)){it/5}+fadeIn(tween(170*ms)),
        exit=slideOutHorizontally(tween(190*ms,easing=FastOutLinearInEasing)){it/5}+fadeOut(tween(150*ms))){
        // The library under this page must not take touches.
        Column(Modifier.fillMaxSize().background(colors.current.bg).pointerInput(Unit){awaitPointerEventScope{while(true)awaitPointerEvent()}},
            horizontalAlignment=Alignment.CenterHorizontally){
            Row(Modifier.fillMaxWidth().padding(start=12.dp,end=20.dp,top=17.dp).heightIn(min=68.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Tap(Res.drawable.icarrowleft,"Back to library",true){s.back()}
                Box(Modifier.semantics{heading()}){H("Settings",30,1)}
            }
            Column(Modifier.widthIn(max=620.dp).fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal=20.dp).padding(bottom=48.dp)){
                Section("Your books"){Places(s)}
                Section("Appearance"){Themes(s)}
                Section("Reading"){
                    Type(s)
                    Text("It was a cloudy, sultry afternoon; the seamen were lazily lounging about the decks.",
                        Modifier.fillMaxWidth().padding(vertical=10.dp).clip(RoundedCornerShape(18.dp)).background(colors.current.field)
                            .padding(s.margin.dp,16.dp).clearAndSetSemantics{},
                        fontFamily=if(s.sans)FontFamily.SansSerif else prose.current,fontSize=s.size.sp,
                        lineHeight=(s.size*(1.22+s.spacing*.095)).sp,maxLines=4,overflow=TextOverflow.Ellipsis)
                    Scrolling(s)
                }
                Section("Touch and motion"){Feel(s)}
                s.backUp?.let{save->Section("Backup"){
                    if(s.busy.isNotEmpty())Text(s.busy,Modifier.padding(vertical=17.dp))
                    else{
                        Line("Back up library"){save()}
                        Line("Restore from a backup"){s.restore()}
                    }
                    Hint("One file with your books, notes, highlights and places. Restoring adds to this library and never removes anything.")
                }}
                Section("Storage"){
                    val imported=s.books.count{it.cover==0}
                    Text("$imported ${if(imported==1)"book" else "books"}  ·  ${s.bytes/1048576} MB",Modifier.padding(vertical=8.dp))
                    Hint("Milton keeps its own copy of each book. The originals stay where they are.")
                    if(s.audioBytes>1048576)Line("Clear saved audio  ·  ${s.audioBytes/1048576} MB",Res.drawable.ictrash2){s.clearAudio()}
                }
                if(s.version.isNotEmpty())Section("About"){
                    // A tap tells how fast this phone makes speech, for when someone reports that listening is slow.
                    val told="Milton ${s.version}"
                    Text(told,Modifier.press(told,.98f){s.narrator?.report?.takeIf{it.isNotEmpty()}?.let{s.message=it}}.padding(vertical=8.dp))
                    Hint("Everything you hear is spoken by a machine, on this phone. The voice is Supertonic 2 by Supertone.")
                    if(s.licences!=null)Line("Licences"){s.panel=Panel.Licences}
                }
            }
        }
    }
}
@Composable private fun Section(title:String,content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().padding(top=22.dp)){
        Box(Modifier.padding(bottom=6.dp).semantics{heading()}){H(title,23,1)}
        content()
    }
}
/** Where books come from, and the ones that went missing. */
@Composable private fun Places(s:State){
    if(s.addFolder!=null){
        s.folders.entries.sortedBy{it.value.lowercase()}.forEach{(address,name)->
            Row(Modifier.heightIn(min=55.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                Glyph(Res.drawable.icfolder,21)
                Text(name,Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis)
                Tap(Res.drawable.icx,"Stop checking $name"){s.unlink(address)}
            }
        }
        if(s.folders.isNotEmpty()&&!s.scanning)Line("Check for new books",Res.drawable.icsearch){s.scanFolder()}
        if(s.scanInfo.isNotEmpty())Detail(s.scanInfo)
        Line(if(s.folders.isEmpty())"Link a folder" else "Link another folder",Res.drawable.icplus){s.addFolder?.invoke()}
        Hint("Put a book in a linked folder and it appears in Milton. Folders inside it count too.")
    }
    if(s.lost.isNotEmpty()){
        Text("Missing files",Modifier.padding(top=14.dp,bottom=4.dp))
        s.lost.take(20).forEach{Detail(it)}
        Hint("Import the same file again and its notes and place come back.")
    }
}
/** The parts Milton includes, and the terms of each. Tap one to read it. */
@Composable internal fun Licences(s:State){
    val all by produceState(emptyList<Pair<String,String>>()){value=withContext(Dispatchers.Default){s.licences?.invoke().orEmpty()}}
    var open by remember{mutableStateOf("")}
    all.forEach{(name,text)->
        Line(name){open=if(open==name)"" else name}
        if(open==name)Text(text,Modifier.padding(bottom=14.dp),fontSize=13.sp,lineHeight=19.sp,color=muted)
    }
}

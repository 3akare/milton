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

/** Settings, the third page in the dock. Places books come from belong under "Your books":
 * linked folders now, and a cloud drive when there is one. */
@Composable internal fun Settings(s:State){
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.TopCenter){
        Column(Modifier.widthIn(max=620.dp)){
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
            Section(if(s.computer)"Motion" else "Touch and motion"){Feel(s)}
            s.backUp?.let{save->Section("Backup"){
                if(s.busy.isNotEmpty())Text(s.busy,Modifier.padding(vertical=17.dp))
                else{
                    Line("Back up library"){save()}
                    Line("Restore from a backup"){s.restore()}
                }
                Hint("Milton doesn’t back up on its own. Restoring adds to your library and removes nothing.")
            }}
            Section("Storage"){
                val imported=s.books.count{it.cover==0}
                Text("$imported ${if(imported==1)"book" else "books"}  ·  ${s.bytes/1048576} MB",Modifier.padding(vertical=8.dp))
                if(s.audioBytes>1048576)Line("Clear saved audio  ·  ${s.audioBytes/1048576} MB",Res.drawable.ictrash2){s.clearAudio()}
            }
            if(s.version.isNotEmpty())Text("Milton ${s.version}",Modifier.fillMaxWidth().padding(top=36.dp),
                fontSize=13.sp,color=muted,textAlign=TextAlign.Center)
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
            Row(Modifier.heightIn(min=if(desk.current)38.dp else 55.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(if(desk.current)11.dp else 14.dp)){
                Glyph(Res.drawable.icfolder,if(desk.current)18 else 21)
                Text(name,Modifier.weight(1f),fontSize=if(desk.current)14.5.sp else 16.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                Box(Modifier.offset(x=if(desk.current)7.dp else 13.dp)){Tap(Res.drawable.icx,"Stop checking $name"){s.unlink(address)}}
            }
        }
        if(s.folders.isNotEmpty()&&!s.scanning)Line("Check for new books",Res.drawable.icsearch){s.scanFolder()}
        if(s.scanInfo.isNotEmpty())Detail(s.scanInfo)
        Line(if(s.folders.isEmpty())"Link a folder" else "Link another folder",Res.drawable.icplus){s.addFolder?.invoke()}
        Hint("New books in a linked folder are copied to Milton.")
    }
    if(s.lost.isNotEmpty()){
        Text("Missing books",Modifier.padding(top=14.dp,bottom=4.dp))
        s.lost.take(20).forEach{Detail(it)}
        Hint("Add the file again to get your notes and place back.")
    }
}

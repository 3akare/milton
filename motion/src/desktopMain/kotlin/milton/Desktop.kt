package milton

import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import androidx.compose.ui.input.key.*
import java.awt.FileDialog
import java.io.File

// Development window for layout checks. Android handles PDF rendering and storage.
fun main()=application{
    val s=remember{State()}
    Window(onCloseRequest=::exitApplication,title="Milton · Interaction study",
        state=rememberWindowState(width=432.dp,height=840.dp),
        onPreviewKeyEvent={e->
            if(e.type==KeyEventType.KeyUp&&e.key==Key.Escape){s.back();true}
            else false
        }){
        Milton(s){
            val chooser=FileDialog(window,"Choose a plain text file",FileDialog.LOAD)
            chooser.isVisible=true
            chooser.file?.let{
                val f=File(chooser.directory,it)
                runCatching{
                    require(f.length() in 1..1048576 && f.extension.lowercase()=="txt")
                    val pages=splitPages(f.readText().replace("\r",""))
                    require(pages.isNotEmpty())
                    val b=Book(f.absolutePath,f.nameWithoutExtension,"Temporary import",0,f.nameWithoutExtension,pages)
                    s.books.removeAll { other->other.id==b.id }
                    s.books.add(0,b)
                    s.open(b)
                }.onFailure{s.message="Choose a .txt file under 1 MB."}
            }
            chooser.dispose()
        }
    }
}

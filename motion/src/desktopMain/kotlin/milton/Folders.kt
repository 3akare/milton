package milton

import com.sun.jna.Function
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import java.awt.EventQueue
import java.awt.Frame
import java.io.File
import java.util.UUID
import javax.swing.JFileChooser
import javax.swing.UIManager

/** The system's own window for choosing a folder. Java has none for Windows or Linux. Do not call it from the screen's thread. */
internal object Folders{
    private const val Title="Choose a folder with your books"
    fun choose(owner:Frame?):File? {
        val system=System.getProperty("os.name")
        val native=if(system.startsWith("Windows"))runCatching{windows(owner)} else runCatching{linux()}
        return native.getOrElse{
            System.err.println("No folder window: $it")
            var found:File?=null
            EventQueue.invokeAndWait{
                runCatching{UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())}
                val box=JFileChooser().apply{fileSelectionMode=JFileChooser.DIRECTORIES_ONLY;dialogTitle=Title}
                if(box.showOpenDialog(owner)==JFileChooser.APPROVE_OPTION)found=box.selectedFile
            }
            found
        }
    }
    /** GNOME and most others have zenity, KDE has kdialog. */
    private fun linux():File? {
        for(command in listOf(listOf("zenity","--file-selection","--directory","--title=$Title"),listOf("kdialog","--title",Title,"--getexistingdirectory",System.getProperty("user.home")))){
            val run=try{ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start()}catch(_:java.io.IOException){continue}
            val said=run.inputStream.readBytes().decodeToString().trim()
            val code=run.waitFor()
            if(code==0&&said.isNotEmpty())return File(said)
            if(code==1)return null
        }
        error("neither zenity nor kdialog works")
    }
    private fun id(text:String)=UUID.fromString(text).let{u->Memory(16).apply{
        setInt(0,(u.mostSignificantBits ushr 32).toInt())
        setShort(4,(u.mostSignificantBits ushr 16).toShort())
        setShort(6,u.mostSignificantBits.toShort())
        for(i in 0..7)setByte(8L+i,(u.leastSignificantBits ushr (56-8*i)).toByte())
    }}
    /** Call the method at [index] of a COM object. */
    private fun Pointer.ask(index:Int,vararg args:Any?)=
        Function.getFunction(getPointer(0).getPointer(index*Native.POINTER_SIZE.toLong())).invokeInt(arrayOf(this,*args))
    private fun fine(code:Int){check(code>=0){"Windows said %08x".format(code)}}
    /** IFileOpenDialog, the window every Windows app shows. */
    private fun windows(owner:Frame?):File? {
        val ole=com.sun.jna.NativeLibrary.getInstance("ole32")
        fine(ole.getFunction("CoInitializeEx").invokeInt(arrayOf(null,2)))
        try{
            val made=PointerByReference()
            fine(ole.getFunction("CoCreateInstance").invokeInt(arrayOf(id("dc1c5a9c-e88a-4dde-a5a1-60f82a20aef7"),null,1,id("d57c7288-d4ad-4768-be02-9d969532d960"),made)))
            val box=made.value
            try{
                val options=IntByReference()
                fine(box.ask(10,options))
                // Folders only, and only ones with a real path.
                fine(box.ask(9,options.value or 0x20 or 0x40))
                fine(box.ask(17,WString(Title)))
                val shown=box.ask(3,owner?.let{Native.getWindowPointer(it)})
                if(shown==0x800704C7.toInt())return null
                fine(shown)
                val item=PointerByReference()
                fine(box.ask(20,item))
                try{
                    val path=PointerByReference()
                    fine(item.value.ask(5,0x80058000.toInt(),path))
                    return File(path.value.getWideString(0)).also{ole.getFunction("CoTaskMemFree").invokeVoid(arrayOf(path.value))}
                }finally{item.value.ask(2)}
            }finally{box.ask(2)}
        }finally{ole.getFunction("CoUninitialize").invokeVoid(arrayOf())}
    }
}

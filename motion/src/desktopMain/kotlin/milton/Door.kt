package milton

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import java.io.File
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.StandardOpenOption

/** Lets one Milton at a time use a library. */
internal object Door{
    private var held:FileLock?=null
    /** True for the first. A later one sends its [files] to the first through a file in the library, never over a network. */
    fun only(home:File,files:List<File>,given:(List<File>)->Unit):Boolean {
        val lock=FileChannel.open(File(home,"open.lock").toPath(),StandardOpenOption.CREATE,StandardOpenOption.WRITE)
        val at=File(home,"open.door")
        held=try{lock.tryLock()}catch(_:Exception){null}
        if(held==null){
            runCatching{
                SocketChannel.open(UnixDomainSocketAddress.of(at.path)).use{
                    it.write(ByteBuffer.wrap(files.joinToString("\n"){f->f.absolutePath}.toByteArray()))
                }
            }
            return false
        }
        runCatching{
            at.delete()
            val server=ServerSocketChannel.open(StandardProtocolFamily.UNIX).bind(UnixDomainSocketAddress.of(at.path))
            at.deleteOnExit()
            Thread({
                while(true)runCatching{
                    server.accept().use{c->given(Channels.newInputStream(c).readNBytes(1_000_000).decodeToString().lines().filter{it.isNotBlank()}.map(::File))}
                }.onFailure{if(!server.isOpen)return@Thread}
            },"Milton door").apply{isDaemon=true}.start()
        }
        return true
    }
}

/** Gives the window's own title bar the color of the page. */
internal object Bar{
    private interface Dwm:Library{fun DwmSetWindowAttribute(window:Pointer,what:Int,value:IntByReference,size:Int):Int}
    private val dwm by lazy{runCatching{Native.load("dwmapi",Dwm::class.java)}.getOrNull()}
    fun color(window:androidx.compose.ui.awt.ComposeWindow,argb:Int,dark:Boolean){
        val system=System.getProperty("os.name")
        if(system.startsWith("Mac"))window.rootPane.apply{
            putClientProperty("apple.awt.fullWindowContent",true)
            putClientProperty("apple.awt.transparentTitleBar",true)
            putClientProperty("apple.awt.windowTitleVisible",false)
            putClientProperty("apple.awt.windowAppearance",if(dark)"NSAppearanceNameVibrantDark" else "NSAppearanceNameVibrantLight")
        }else if(system.startsWith("Windows"))runCatching{
            val frame=Pointer(window.windowHandle)
            dwm?.DwmSetWindowAttribute(frame,20,IntByReference(if(dark)1 else 0),4)
            // Windows 11 takes any color, as blue, green, red. Windows 10 ignores this.
            dwm?.DwmSetWindowAttribute(frame,35,IntByReference((argb and 255 shl 16) or (argb and 0xFF00) or (argb shr 16 and 255)),4)
        }
    }
}

package milton

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.LinkedHashMap

internal data class PageKey(val file:String,val index:Int,val width:Int)

/** One byte budget for all books, zoom levels and thumbnails. The UI can look
 * up a bitmap without waiting for the renderer or touching the filesystem. */
internal class PagePool(val budget:Long) {
    private val entries=LinkedHashMap<PageKey,ImageBitmap>(16,.75f,true)
    private val renderer=Mutex()
    private var generation=0L
    private var bytes=0L
    private val ImageBitmap.cost get()=width.toLong()*height*4

    @Synchronized fun peek(key:PageKey)=entries[key]
    @Synchronized fun clear() {
        generation++
        entries.clear()
        bytes=0
    }
    @Synchronized private fun store(key:PageKey,image:ImageBitmap,version:Long){
        if(generation!=version || image.cost>budget)return
        entries.remove(key)?.let{bytes-=it.cost}
        while(bytes+image.cost>budget){
            val oldest=entries.entries.iterator()
            bytes-=oldest.next().value.cost
            oldest.remove()
        }
        entries[key]=image
        bytes+=image.cost
    }
    suspend fun load(key:PageKey,decode:()->ImageBitmap):ImageBitmap {
        peek(key)?.let{return it}
        val version=synchronized(this){generation}
        return withContext(Dispatchers.IO){
            renderer.withLock {
                // Visible and speculative requests for the same page share one render.
                coroutineContext.ensureActive()
                peek(key) ?: decode().also{store(key,it,version)}
            }
        }
    }
    /** Use the renderer for a one-off image that is too specific to share. */
    suspend fun <T> direct(draw:()->T):T=withContext(Dispatchers.IO){
        renderer.withLock{coroutineContext.ensureActive();draw()}
    }
    suspend fun releaseRenderer(close:()->Unit)=withContext(Dispatchers.IO){
        renderer.withLock { close() }
    }
}

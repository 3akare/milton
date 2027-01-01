package app.readmilton.study

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import milton.*
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

/** PDFium, the engine behind Android's own PDF pages. It may be used by one thread at a time, so every call holds its lock. */
private object Pdfium{
    init{
        Native.register(Pdfium::class.java,NativeLibrary.getInstance(Parts.library("pdfium").path))
        FPDF_InitLibrary()
    }
    external fun FPDF_InitLibrary()
    external fun FPDF_LoadDocument(path:ByteArray,password:Pointer?):Pointer?
    external fun FPDF_GetLastError():Int
    external fun FPDF_CloseDocument(doc:Pointer)
    external fun FPDF_GetPageCount(doc:Pointer):Int
    external fun FPDF_LoadPage(doc:Pointer,index:Int):Pointer?
    external fun FPDF_ClosePage(page:Pointer)
    external fun FPDF_GetPageWidthF(page:Pointer):Float
    external fun FPDF_GetPageHeightF(page:Pointer):Float
    external fun FPDF_GetPageSizeByIndexF(doc:Pointer,index:Int,size:Pointer):Int
    external fun FPDFBitmap_CreateEx(w:Int,h:Int,format:Int,data:Pointer,stride:Int):Pointer?
    external fun FPDFBitmap_Destroy(bitmap:Pointer)
    external fun FPDF_RenderPageBitmap(bitmap:Pointer,page:Pointer,x:Int,y:Int,w:Int,h:Int,turn:Int,flags:Int)
    const val Annotations=1
    const val Bgrx=3
    const val Locked=4
}
internal class Sheet(val width:Float,val height:Float,private val page:Pointer){
    val ratio get()=height/width
    /** Draw the page as if it were [full] pixels wide, and keep a [w] by [h] part of it from ([x], [y]). Blue, green, red. */
    fun draw(full:Int,x:Int,y:Int,w:Int,h:Int):ByteArray {
        val room=try{Memory(w*4L*h)}catch(e:OutOfMemoryError){throw IOException("Not enough memory for this page",e)}
        room.use{
            it.setMemory(0,w*4L*h,-1)
            val bitmap=Pdfium.FPDFBitmap_CreateEx(w,h,Pdfium.Bgrx,it,w*4)?:throw IOException("No room for this page")
            try{Pdfium.FPDF_RenderPageBitmap(bitmap,page,-x,-y,full,(full*ratio).roundToInt().coerceAtLeast(1),0,Pdfium.Annotations)}
            finally{Pdfium.FPDFBitmap_Destroy(bitmap)}
            return it.getByteArray(0,w*4*h)
        }
    }
}
internal class PdfFile(file:File):AutoCloseable{
    private val doc=synchronized(Pdfium){
        Pdfium.FPDF_LoadDocument((file.absolutePath+"\u0000").toByteArray(),null)
            ?:throw if(Pdfium.FPDF_GetLastError()==Pdfium.Locked)SecurityException("Locked") else IOException("Not a readable PDF")
    }
    val count=synchronized(Pdfium){Pdfium.FPDF_GetPageCount(doc)}
    /** Height over width, without reading the page. */
    fun ratio(index:Int):Float?=synchronized(Pdfium){Memory(8).use{
        if(Pdfium.FPDF_GetPageSizeByIndexF(doc,index,it)==0)null else it.getFloat(4).coerceAtLeast(1f)/it.getFloat(0).coerceAtLeast(1f)
    }}
    // Reading a full page can take longer than drawing it, and zooming draws the same one many times.
    private val ready=LinkedHashMap<Int,Pointer>()
    fun <T> page(index:Int,use:(Sheet)->T):T=synchronized(Pdfium){
        val page=ready.remove(index)?:Pdfium.FPDF_LoadPage(doc,index)?:throw IOException("Page ${index+1} is damaged")
        ready[index]=page
        while(ready.size>3)ready.remove(ready.keys.first())?.let(Pdfium::FPDF_ClosePage)
        use(Sheet(Pdfium.FPDF_GetPageWidthF(page).coerceAtLeast(1f),Pdfium.FPDF_GetPageHeightF(page).coerceAtLeast(1f),page))
    }
    override fun close()=synchronized(Pdfium){ready.values.forEach(Pdfium::FPDF_ClosePage);ready.clear();Pdfium.FPDF_CloseDocument(doc)}
}
private fun picture(data:ByteArray,w:Int,h:Int):ImageBitmap=Bitmap().apply{
    check(installPixels(ImageInfo(w,h,ColorType.BGRA_8888,ColorAlphaType.OPAQUE),data,w*4))
    setImmutable()
}.asComposeImageBitmap()

/** One open PDF for its pages and one for its words. */
internal class PdfEngine(asset:(String)->ByteArray):PdfText(asset){
    override val pool=PagePool(192L*1024*1024)
    private var active:File?=null
    private var open:PdfFile?=null
    /** Called only under the pool's renderer mutex. */
    fun document(file:File):PdfFile {
        if(active!=file||open==null){
            close()
            open=PdfFile(file)
            active=file
        }
        return checkNotNull(open)
    }
    private fun close(){
        open?.close()
        open=null
        active=null
    }
    suspend fun release(){
        pool.releaseRenderer(::close)
        shut()
        releaseText()
    }
}

internal class Pages(file:File,private val engine:PdfEngine,scans:File):PdfPages(file,engine,scans){
    @Volatile private var firstRatio=1.414f
    private val ratios=java.util.concurrent.ConcurrentHashMap<Int,Float>()
    override val count=try{PdfFile(file)}catch(_:SecurityException){throw Refused("This PDF is locked with a password")}.use{pdf->
        if(pdf.count>5000)throw Refused("This PDF has more than 5,000 pages")
        if(pdf.count>0)pdf.ratio(0)?.let{firstRatio=it}
        pdf.count
    }
    // A computer's screen is wide and sharp, and has the memory for it.
    override val baseWidth get()=1600
    override fun ratio(index:Int)=ratios[index]?:firstRatio
    private fun key(index:Int,width:Int)=PageKey(file.name,index,width)
    override fun cached(index:Int,width:Int)=engine.pool.peek(key(index,width))
    override suspend fun render(index:Int,width:Int)=engine.pool.load(key(index,width)){
        engine.document(file).page(index){page->
            ratios[index]=page.ratio
            // A long strip such as a receipt gets narrower at the height limit. It must not be squashed.
            val w=if(width*page.ratio<=6000)width else (6000/page.ratio).toInt().coerceAtLeast(1)
            val h=(w*page.ratio).roundToInt().coerceIn(1,6000)
            picture(page.draw(w,0,0,w,h),w,h)
        }
    }
    override suspend fun tile(index:Int,box:Rect,width:Int):ImageBitmap?=engine.pool.direct{
        engine.document(file).page(index){page->
            val w=(box.width*width).roundToInt().coerceIn(1,6000)
            val h=(box.height*width*page.ratio).roundToInt().coerceIn(1,6000)
            if(w.toLong()*h>30_000_000)null
            else picture(page.draw(width,(box.left*width).roundToInt(),(box.top*width*page.ratio).roundToInt(),w,h),w,h)
        }
    }
    override suspend fun photo(index:Int):Gray=engine.pool.direct{
        engine.document(file).page(index){page->
            ratios[index]=page.ratio
            // A spread of two pages gets more pixels.
            val w=minOf(if(page.ratio<.9f)2400f else 1600f,kotlin.math.sqrt(4_500_000/page.ratio)).toInt()
            val h=(w*page.ratio).toInt().coerceAtLeast(1)
            val data=page.draw(w,0,0,w,h)
            Gray(w,h,ByteArray(w*h){i->
                fun part(k:Int)=data[i*4+k].toInt() and 255
                ((part(2)*77+part(1)*151+part(0)*28) shr 8).toByte()
            })
        }
    }
}

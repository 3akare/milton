package app.readmilton.study

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import milton.*

/** One open renderer, shared by every PDF. */
internal class PdfEngine(asset:(String)->ByteArray):PdfText(asset){
    override val pool=PagePool((Runtime.getRuntime().maxMemory()/8).coerceAtMost(36L*1024*1024))
    private var active:File?=null
    private var renderer:PdfRenderer?=null

    fun open(file:File):PdfRenderer {
        val fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
        return try { PdfRenderer(fd) } catch(e:Exception){fd.close();throw e}
    }
    // Called only under the pool's renderer mutex, never on the UI thread.
    fun document(file:File):PdfRenderer {
        if(active!=file || renderer==null){
            close()
            renderer=open(file)
            active=file
        }
        return checkNotNull(renderer)
    }
    fun close(){
        renderer?.close()
        renderer=null
        active=null
    }
    /** Listening with the screen off still needs the text, and opening a long book again is slow. */
    suspend fun release(keepText:Boolean=false){
        pool.releaseRenderer(::close)
        if(!keepText)shut()
        if(!keepText)releaseText()
    }
    fun bitmap(w:Int,h:Int):Bitmap {
        val made=try{Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)}catch(_:OutOfMemoryError){
            pool.clear()
            try{Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)}catch(e:OutOfMemoryError){throw IOException("Not enough memory for this page",e)}
        }
        return made.apply{eraseColor(android.graphics.Color.WHITE)}
    }
}

internal class Pages(file:File,private val engine:PdfEngine,scans:File):PdfPages(file,engine,scans){
    @Volatile private var firstRatio=1.414f
    private val ratios=java.util.concurrent.ConcurrentHashMap<Int,Float>()
    override val count=try{engine.open(file)}catch(_:SecurityException){throw Refused("This PDF is locked with a password")}.use{pdf->
        if(pdf.pageCount>0)pdf.openPage(0).use{firstRatio=it.height.toFloat()/it.width.coerceAtLeast(1)}
        if(pdf.pageCount>5000)throw Refused("This PDF has more than 5,000 pages")
        pdf.pageCount
    }
    // Leave room for the current page, its neighbors and small thumbnails.
    override val baseWidth=when {
        engine.pool.budget<14L*1024*1024->720
        engine.pool.budget<22L*1024*1024->900
        else->1080
    }
    override fun ratio(index:Int)=ratios[index]?:firstRatio
    private fun key(index:Int,width:Int)=PageKey(file.name,index,width)
    override fun cached(index:Int,width:Int)=engine.pool.peek(key(index,width))
    override suspend fun render(index:Int,width:Int)=engine.pool.load(key(index,width)){
        engine.document(file).openPage(index).use{page->
            ratios[index]=page.height.toFloat()/page.width.coerceAtLeast(1)
            // A long strip such as a receipt gets narrower at the height limit. It must not be squashed.
            val tall=width.toLong()*page.height/page.width.coerceAtLeast(1)
            val bitmap=if(tall<=4000)engine.bitmap(width,tall.toInt().coerceAtLeast(1))
                else engine.bitmap((width*4000L/tall).toInt().coerceAtLeast(1),4000)
            page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }
    }
    override suspend fun tile(index:Int,box:Rect,width:Int):ImageBitmap?=engine.pool.direct{
        engine.document(file).openPage(index).use{page->
            val scale=width.toFloat()/page.width
            val w=(box.width*width).roundToInt().coerceIn(1,4096)
            val h=(box.height*page.height*scale).roundToInt().coerceIn(1,4096)
            if(w.toLong()*h>16_000_000)return@use null
            val bitmap=engine.bitmap(w,h)
            page.render(bitmap,null,Matrix().apply{
                setScale(scale,scale)
                postTranslate(-box.left*width,-box.top*page.height*scale)
            },PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }
    }

    /** The page in gray, large enough to read. A spread of two pages gets more pixels. */
    override suspend fun photo(index:Int):Gray=engine.pool.direct{
        engine.document(file).openPage(index).use{page->
            val ratio=page.height.toFloat()/page.width.coerceAtLeast(1)
            ratios[index]=ratio
            val w=minOf(if(ratio<.9f)2400f else 1600f,kotlin.math.sqrt(4_500_000/ratio)).toInt()
            val h=(w*ratio).toInt().coerceAtLeast(1)
            val bitmap=engine.bitmap(w,h)
            try{
                page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val row=IntArray(w)
                val out=ByteArray(w*h)
                for(y in 0 until h){
                    bitmap.getPixels(row,0,w,0,y,w,1)
                    for(x in 0 until w){val c=row[x];out[y*w+x]=(((c shr 16 and 255)*77+(c shr 8 and 255)*151+(c and 255)*28) shr 8).toByte()}
                }
                Gray(w,h,out)
            }finally{bitmap.recycle()}
        }
    }
}

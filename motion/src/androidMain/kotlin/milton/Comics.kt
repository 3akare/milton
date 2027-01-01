package app.readmilton.study

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.zip.ZipFile
import milton.*

internal fun decodePicture(data:ByteArray,width:Int):ImageBitmap {
    val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true;inSampleSize=1}
    BitmapFactory.decodeByteArray(data,0,data.size,opts)
    require(opts.outWidth in 1..16000 && opts.outHeight in 1..16000)
    opts.inJustDecodeBounds=false
    while(opts.outWidth/opts.inSampleSize>width*1.6 || opts.outHeight/opts.inSampleSize>minOf(3600,width*3))
        opts.inSampleSize*=2
    val bmp=requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,opts))
    bmp.prepareToDraw()
    return bmp.asImageBitmap()
}

internal class Comics(private val file:File,private val pool:PagePool,spare:File):Pdf {
    private val rar=file.extension=="cbr"
    /** ComicInfo.xml marks manga that reads from right to left. */
    val rtl=!rar&&runCatching{ZipFile(file).use{zip->
        zip.entries().asSequence().firstOrNull{it.name.substringAfterLast('/').equals("ComicInfo.xml",true)}?.let{zip.readBounded(it.name,500_000).decodeToString()}
    }?.contains(Regex("<Manga>\\s*YesAndRightToLeft"))==true}.getOrDefault(false)
    private val archive=if(rar)RarPages(file,spare) else null
    private val names=archive?.names?:ZipFile(file).use{zip->
        require(zip.size()<=10000)
        imageOrder(zip.entries().asSequence().map{it.name}.toList())
    }
    override val count=names.size.also{require(it in 1..5000)}
    override val printed get()=false
    @Volatile private var last=1.5f
    override fun ratio(index:Int)=last
    override suspend fun tile(index:Int,box:androidx.compose.ui.geometry.Rect,width:Int):ImageBitmap?=pool.direct{
        val data=bytes(index)
        val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(data,0,data.size,opts)
        // The shared rendering may already hold every pixel in the scan.
        if(opts.outWidth<=0||opts.outWidth<=baseWidth)return@direct null
        val region=android.graphics.Rect((box.left*opts.outWidth).toInt(),(box.top*opts.outHeight).toInt(),
            (box.right*opts.outWidth).toInt().coerceAtMost(opts.outWidth),(box.bottom*opts.outHeight).toInt().coerceAtMost(opts.outHeight))
        @Suppress("DEPRECATION") val decoder=android.graphics.BitmapRegionDecoder.newInstance(data,0,data.size,false)?:return@direct null
        try{
            var sample=1
            while(region.width()/(sample*2)>=box.width*width||region.width().toLong()*region.height()/(sample*sample)>12_000_000)sample*=2
            decoder.decodeRegion(region,BitmapFactory.Options().apply{inSampleSize=sample})?.asImageBitmap()
        }finally{decoder.recycle()}
    }
    override val baseWidth=if(pool.budget<20L*1024*1024)760 else 1080
    private fun bytes(n:Int)=archive?.bytes(n)?:ZipFile(file).use{it.readBounded(names[n])}
    fun cover()=decodePicture(bytes(0),300)
    override fun cached(index:Int,width:Int)=pool.peek(PageKey(file.name,index,width))
    override suspend fun render(index:Int,width:Int)=pool.load(PageKey(file.name,index,width)){
        decodePicture(bytes(index),width).also{last=it.height.toFloat()/it.width}
    }
}
